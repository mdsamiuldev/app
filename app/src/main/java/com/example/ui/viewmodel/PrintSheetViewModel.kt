package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.processing.A4LayoutMode
import com.example.processing.BitmapProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class PrintSheetUiState(
    val sourcePhotos: List<Bitmap> = emptyList(),
    val nidFrontBitmap: Bitmap? = null,
    val nidBackBitmap: Bitmap? = null,
    val layoutMode: A4LayoutMode = A4LayoutMode.PASSPORT_GRID,
    val copiesPerPhoto: Int = 8,
    val showCutGuides: Boolean = true,
    val previewSheet: Bitmap? = null,
    val isRendering: Boolean = false
)

class PrintSheetViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(PrintSheetUiState())
    val state: StateFlow<PrintSheetUiState> = _state.asStateFlow()

    fun setPhotosFromSharedQueue(bitmaps: List<Bitmap>) {
        if (bitmaps.isEmpty()) return
        _state.update {
            it.copy(
                sourcePhotos = bitmaps,
                nidFrontBitmap = it.nidFrontBitmap ?: bitmaps.firstOrNull(),
                nidBackBitmap = it.nidBackBitmap ?: bitmaps.getOrNull(1),
                copiesPerPhoto = if (bitmaps.size > 1) 4 else 12
            )
        }
        rebuildPreview()
    }

    fun pickPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val appContext = getApplication<Application>()
            val loaded = withContext(Dispatchers.IO) {
                uris.take(10).mapNotNull { BitmapProcessor.decodeSampledBitmap(appContext, it, maxDim = 1200) }
            }
            if (loaded.isNotEmpty()) {
                _state.update {
                    it.copy(
                        sourcePhotos = loaded,
                        copiesPerPhoto = if (loaded.size > 1) 4 else 12
                    )
                }
                rebuildPreview()
            }
        }
    }

    fun pickNidFront(uri: Uri) {
        viewModelScope.launch {
            val appContext = getApplication<Application>()
            val bmp = withContext(Dispatchers.IO) {
                BitmapProcessor.decodeSampledBitmap(appContext, uri, maxDim = 1400)
            }
            if (bmp != null) {
                _state.update { it.copy(nidFrontBitmap = bmp) }
                rebuildPreview()
            }
        }
    }

    fun pickNidBack(uri: Uri) {
        viewModelScope.launch {
            val appContext = getApplication<Application>()
            val bmp = withContext(Dispatchers.IO) {
                BitmapProcessor.decodeSampledBitmap(appContext, uri, maxDim = 1400)
            }
            if (bmp != null) {
                _state.update { it.copy(nidBackBitmap = bmp) }
                rebuildPreview()
            }
        }
    }

    fun setLayoutMode(mode: A4LayoutMode) {
        _state.update { it.copy(layoutMode = mode) }
        rebuildPreview()
    }

    fun setCopiesPerPhoto(count: Int) {
        _state.update { it.copy(copiesPerPhoto = count.coerceIn(1, 30)) }
        rebuildPreview()
    }

    fun toggleCutGuides() {
        _state.update { it.copy(showCutGuides = !it.showCutGuides) }
        rebuildPreview()
    }

    private fun currentRenderInputs(cur: PrintSheetUiState): List<Bitmap> = when (cur.layoutMode) {
        A4LayoutMode.NID_FRONT_BACK -> listOfNotNull(cur.nidFrontBitmap, cur.nidBackBitmap)
            .ifEmpty { cur.sourcePhotos.take(2) }
        A4LayoutMode.PASSPORT_GRID, A4LayoutMode.STAMP_GRID -> cur.sourcePhotos
    }

    private fun rebuildPreview() {
        val cur = _state.value
        val inputs = currentRenderInputs(cur)
        if (inputs.isEmpty()) {
            _state.update { it.copy(previewSheet = null) }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val sheet = withContext(Dispatchers.Default) {
                BitmapProcessor.composeA4Sheet(
                    photos = inputs,
                    mode = cur.layoutMode,
                    copiesPerPhoto = cur.copiesPerPhoto,
                    showCutGuides = cur.showCutGuides,
                    highRes = false
                )
            }
            _state.update { it.copy(previewSheet = sheet, isRendering = false) }
        }
    }

    fun saveHighResA4ToGallery(onSaved: (String) -> Unit, onError: (String) -> Unit) {
        val cur = _state.value
        val inputs = currentRenderInputs(cur)
        if (inputs.isEmpty()) return

        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val appContext = getApplication<Application>()
            val result = withContext(Dispatchers.IO) {
                val highRes = BitmapProcessor.composeA4Sheet(
                    photos = inputs,
                    mode = cur.layoutMode,
                    copiesPerPhoto = cur.copiesPerPhoto,
                    showCutGuides = cur.showCutGuides,
                    highRes = true
                )
                BitmapProcessor.saveBitmapToGallery(appContext, highRes, prefix = "StudioSync_A4")
            }
            _state.update { it.copy(isRendering = false) }
            result.onSuccess { onSaved(it) }
                .onFailure { onError(it.localizedMessage ?: "Failed to save A4 sheet.") }
        }
    }

    fun exportForPrint(onReady: (Bitmap) -> Unit) {
        val cur = _state.value
        val inputs = currentRenderInputs(cur)
        if (inputs.isEmpty()) return

        viewModelScope.launch {
            _state.update { it.copy(isRendering = true) }
            val highRes = withContext(Dispatchers.Default) {
                BitmapProcessor.composeA4Sheet(
                    photos = inputs,
                    mode = cur.layoutMode,
                    copiesPerPhoto = cur.copiesPerPhoto,
                    showCutGuides = cur.showCutGuides,
                    highRes = true
                )
            }
            _state.update { it.copy(isRendering = false) }
            onReady(highRes)
        }
    }
}
