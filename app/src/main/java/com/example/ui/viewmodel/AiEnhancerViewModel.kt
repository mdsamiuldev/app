package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiPhotoEnhancerService
import com.example.processing.AiEnhancementMode
import com.example.processing.BackgroundTone
import com.example.processing.BitmapProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AiEnhanceUiState {
    data object Idle : AiEnhanceUiState
    data object Loading : AiEnhanceUiState
    data class Success(val original: Bitmap, val enhanced: Bitmap) : AiEnhanceUiState
    data class Error(val message: String) : AiEnhanceUiState
}

data class AiLabScreenState(
    val sourceBitmap: Bitmap? = null,
    val selectedMode: AiEnhancementMode = AiEnhancementMode.NID_DEBLUR,
    val selectedBgTone: BackgroundTone = BackgroundTone.PASSPORT_BLUE,
    val enhanceState: AiEnhanceUiState = AiEnhanceUiState.Idle
)

class AiEnhancerViewModel(application: Application) : AndroidViewModel(application) {
    private val aiService = AiPhotoEnhancerService()
    private val _state = MutableStateFlow(AiLabScreenState())
    val state: StateFlow<AiLabScreenState> = _state.asStateFlow()

    fun loadPhoto(uri: Uri) {
        viewModelScope.launch {
            val appContext = getApplication<Application>()
            val bmp = withContext(Dispatchers.IO) {
                BitmapProcessor.decodeSampledBitmap(appContext, uri, maxDim = 1400)
            }
            if (bmp != null) {
                _state.update {
                    it.copy(
                        sourceBitmap = bmp,
                        enhanceState = AiEnhanceUiState.Idle
                    )
                }
            } else {
                _state.update {
                    it.copy(enhanceState = AiEnhanceUiState.Error("Could not decode the selected image."))
                }
            }
        }
    }

    fun selectMode(mode: AiEnhancementMode) {
        _state.update { it.copy(selectedMode = mode) }
    }

    fun selectBgTone(tone: BackgroundTone) {
        _state.update { it.copy(selectedBgTone = tone) }
    }

    fun enhancePhoto() {
        val current = _state.value
        val source = current.sourceBitmap ?: return

        viewModelScope.launch {
            _state.update { it.copy(enhanceState = AiEnhanceUiState.Loading) }
            val result = aiService.enhanceImage(
                inputBitmap = source,
                mode = current.selectedMode,
                targetBackground = current.selectedBgTone
            )
            result.onSuccess { enhancedBitmap ->
                _state.update {
                    it.copy(enhanceState = AiEnhanceUiState.Success(source, enhancedBitmap))
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        enhanceState = AiEnhanceUiState.Error(
                            err.localizedMessage ?: "AI enhancement failed."
                        )
                    )
                }
            }
        }
    }

    fun saveEnhancedToGallery(onSaved: (String) -> Unit, onError: (String) -> Unit) {
        val success = _state.value.enhanceState as? AiEnhanceUiState.Success ?: return
        viewModelScope.launch {
            val appContext = getApplication<Application>()
            val res = withContext(Dispatchers.IO) {
                BitmapProcessor.saveBitmapToGallery(
                    context = appContext,
                    bitmap = success.enhanced,
                    prefix = "StudioSync_AI_Enhanced"
                )
            }
            res.onSuccess { fileName -> onSaved(fileName) }
                .onFailure { err -> onError(err.localizedMessage ?: "Save failed.") }
        }
    }
}
