package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiPhotoEnhancerService
import com.example.processing.BackgroundTone
import com.example.processing.BatchPhotoItem
import com.example.processing.BatchSyncStatus
import com.example.processing.BitmapProcessor
import com.example.processing.CropPreset
import com.example.processing.EditAdjustments
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class BatchStudioUiState(
    val items: List<BatchPhotoItem> = emptyList(),
    val activeIndex: Int = 0,
    val masterAdjustments: EditAdjustments = EditAdjustments(),
    val showFaceGuide: Boolean = true,
    val isBatchProcessing: Boolean = false,
    val processingProgressText: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
) {
    val activeItem: BatchPhotoItem?
        get() = items.getOrNull(activeIndex)
}

class BatchStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val aiService = AiPhotoEnhancerService()
    private val _uiState = MutableStateFlow(BatchStudioUiState())
    val uiState: StateFlow<BatchStudioUiState> = _uiState.asStateFlow()

    fun addPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val existingCount = _uiState.value.items.size
        val remainingSlots = (10 - existingCount).coerceAtLeast(0)
        val toLoad = uris.take(remainingSlots)
        if (toLoad.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBatchProcessing = true, errorMessage = null) }
            val appContext = getApplication<Application>()
            val currentAdj = _uiState.value.masterAdjustments

            val loadedItems = withContext(Dispatchers.IO) {
                toLoad.mapIndexedNotNull { idx, uri ->
                    val bmp = BitmapProcessor.decodeSampledBitmap(appContext, uri, maxDim = 1200)
                        ?: return@mapIndexedNotNull null
                    val isFirst = existingCount == 0 && idx == 0
                    val preview = if (isFirst) {
                        BitmapProcessor.applyAdjustments(bmp, currentAdj, maxOutputDim = 1200)
                    } else {
                        bmp
                    }
                    BatchPhotoItem(
                        id = UUID.randomUUID().toString(),
                        uri = uri,
                        displayName = "Photo ${existingCount + idx + 1}",
                        sourceBitmap = bmp,
                        workingBaseBitmap = bmp,
                        previewBitmap = preview,
                        status = if (isFirst) BatchSyncStatus.MASTER else BatchSyncStatus.PENDING
                    )
                }
            }

            _uiState.update { state ->
                val merged = state.items + loadedItems
                state.copy(
                    items = merged,
                    activeIndex = if (state.items.isEmpty() && merged.isNotEmpty()) 0 else state.activeIndex,
                    isBatchProcessing = false
                )
            }
        }
    }

    fun selectActivePhoto(index: Int) {
        if (index in _uiState.value.items.indices) {
            _uiState.update { it.copy(activeIndex = index) }
        }
    }

    fun removePhoto(index: Int) {
        _uiState.update { state ->
            val updated = state.items.toMutableList().apply {
                if (index in indices) removeAt(index)
            }.mapIndexed { i, item ->
                if (i == 0) item.copy(status = BatchSyncStatus.MASTER) else item
            }
            val nextIdx = state.activeIndex.coerceIn(0, (updated.size - 1).coerceAtLeast(0))
            state.copy(items = updated, activeIndex = nextIdx)
        }
    }

    fun toggleFaceGuide() {
        _uiState.update { it.copy(showFaceGuide = !it.showFaceGuide) }
    }

    fun updateMasterAdjustments(transform: (EditAdjustments) -> EditAdjustments) {
        val newAdj = transform(_uiState.value.masterAdjustments)
        _uiState.update { it.copy(masterAdjustments = newAdj, errorMessage = null) }
        rerenderActivePreview(newAdj)
    }

    fun applyAdjustmentsFromPreset(adjustments: EditAdjustments) {
        _uiState.update { it.copy(masterAdjustments = adjustments, errorMessage = null) }
        rerenderActivePreview(adjustments)
    }

    fun resetMasterAdjustments() {
        val reset = EditAdjustments(cropPreset = CropPreset.ORIGINAL, sharpness = 0f)
        _uiState.update { it.copy(masterAdjustments = reset, errorMessage = null) }
        rerenderActivePreview(reset)
    }

    private fun rerenderActivePreview(adjustments: EditAdjustments) {
        val state = _uiState.value
        val activeIdx = state.activeIndex
        val activeItem = state.items.getOrNull(activeIdx) ?: return

        viewModelScope.launch {
            val rendered = withContext(Dispatchers.Default) {
                BitmapProcessor.applyAdjustments(
                    activeItem.workingBaseBitmap,
                    adjustments,
                    maxOutputDim = 1200
                )
            }
            _uiState.update { cur ->
                val list = cur.items.toMutableList()
                if (activeIdx in list.indices) {
                    list[activeIdx] = list[activeIdx].copy(previewBitmap = rendered)
                }
                cur.copy(items = list)
            }
        }
    }

    fun syncMasterEditToAll(onSynced: (Int) -> Unit) {
        val state = _uiState.value
        if (state.items.isEmpty()) return
        val adj = state.masterAdjustments

        viewModelScope.launch {
            _uiState.update {
                it.copy(isBatchProcessing = true, processingProgressText = null, errorMessage = null)
            }
            val updated = withContext(Dispatchers.Default) {
                state.items.mapIndexed { idx, item ->
                    val edited = BitmapProcessor.applyAdjustments(
                        item.workingBaseBitmap,
                        adj,
                        maxOutputDim = 1400
                    )
                    item.copy(
                        previewBitmap = edited,
                        status = if (idx == 0) BatchSyncStatus.MASTER else BatchSyncStatus.SYNCED
                    )
                }
            }
            _uiState.update {
                it.copy(items = updated, isBatchProcessing = false, processingProgressText = null)
            }
            onSynced(updated.size)
        }
    }

    fun applyAiBackgroundToCurrentPhoto() {
        val state = _uiState.value
        val idx = state.activeIndex
        val item = state.items.getOrNull(idx) ?: return
        val targetBg = state.masterAdjustments.backgroundTone
        if (targetBg == BackgroundTone.ORIGINAL) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBatchProcessing = true,
                    processingProgressText = "1 / 1",
                    errorMessage = null
                )
            }
            val aiResult = aiService.applyStudioBackground(item.sourceBitmap, targetBg)
            aiResult.onSuccess { bgBitmap ->
                val finalPreview = withContext(Dispatchers.Default) {
                    BitmapProcessor.applyAdjustments(bgBitmap, state.masterAdjustments, maxOutputDim = 1400)
                }
                _uiState.update { cur ->
                    val list = cur.items.toMutableList()
                    if (idx in list.indices) {
                        list[idx] = list[idx].copy(
                            workingBaseBitmap = bgBitmap,
                            previewBitmap = finalPreview,
                            aiBackgroundAppliedTone = targetBg
                        )
                    }
                    cur.copy(items = list, isBatchProcessing = false, processingProgressText = null)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isBatchProcessing = false,
                        processingProgressText = null,
                        errorMessage = err.localizedMessage ?: "AI background failed"
                    )
                }
            }
        }
    }

    fun syncAiBackgroundAndEditsToAll(onSynced: (Int) -> Unit) {
        val state = _uiState.value
        if (state.items.isEmpty()) return
        val adj = state.masterAdjustments
        val targetBg = adj.backgroundTone

        if (targetBg == BackgroundTone.ORIGINAL) {
            syncMasterEditToAll(onSynced)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isBatchProcessing = true, errorMessage = null) }
            val workingList = state.items.toMutableList()
            var succeeded = 0

            for (i in workingList.indices) {
                val current = workingList[i]
                _uiState.update {
                    it.copy(processingProgressText = "${i + 1} / ${workingList.size}")
                }
                try {
                    val baseWithBg = if (current.aiBackgroundAppliedTone == targetBg) {
                        current.workingBaseBitmap
                    } else {
                        val res = aiService.applyStudioBackground(current.sourceBitmap, targetBg)
                        res.getOrElse { throw it }
                    }
                    val rendered = withContext(Dispatchers.Default) {
                        BitmapProcessor.applyAdjustments(baseWithBg, adj, maxOutputDim = 1400)
                    }
                    workingList[i] = current.copy(
                        workingBaseBitmap = baseWithBg,
                        previewBitmap = rendered,
                        aiBackgroundAppliedTone = targetBg,
                        status = if (i == 0) BatchSyncStatus.MASTER else BatchSyncStatus.SYNCED
                    )
                    succeeded++
                    _uiState.update { it.copy(items = workingList.toList()) }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(
                            items = workingList.toList(),
                            isBatchProcessing = false,
                            processingProgressText = null,
                            errorMessage = e.localizedMessage ?: "AI sync interrupted at photo ${i + 1}"
                        )
                    }
                    return@launch
                }
            }

            _uiState.update {
                it.copy(isBatchProcessing = false, processingProgressText = null)
            }
            onSynced(succeeded)
        }
    }

    fun saveAllToGallery(onSaved: (Int) -> Unit) {
        val state = _uiState.value
        if (state.items.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isBatchProcessing = true, errorMessage = null) }
            val appContext = getApplication<Application>()
            var savedCount = 0

            val updated = withContext(Dispatchers.IO) {
                state.items.mapIndexed { index, item ->
                    val res = BitmapProcessor.saveBitmapToGallery(
                        context = appContext,
                        bitmap = item.previewBitmap,
                        prefix = "StudioSync_Batch_${index + 1}"
                    )
                    if (res.isSuccess) {
                        savedCount++
                        item.copy(status = BatchSyncStatus.EXPORTED)
                    } else {
                        item
                    }
                }
            }

            _uiState.update { it.copy(items = updated, isBatchProcessing = false) }
            if (savedCount > 0) {
                onSaved(savedCount)
            } else {
                _uiState.update { it.copy(errorMessage = "Failed to save batch photos.") }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}
