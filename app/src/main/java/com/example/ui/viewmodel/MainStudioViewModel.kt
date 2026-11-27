package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.PreferencesStore
import com.example.data.firebase.CloudStudioPreset
import com.example.data.firebase.FirestoreStudioRepository
import com.example.localization.AppLanguage
import com.example.processing.BackgroundTone
import com.example.processing.CropPreset
import com.example.processing.EditAdjustments
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StudioTab {
    HUB,
    BATCH,
    AI_LAB,
    PRINT
}

sealed interface PresetsUiState {
    data object Loading : PresetsUiState
    data class Success(val presets: List<CloudStudioPreset>) : PresetsUiState
    data class Error(val message: String) : PresetsUiState
}

class MainStudioViewModel(
    private val preferencesStore: PreferencesStore,
    private val firestoreRepo: FirestoreStudioRepository?,
    private val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    private val offlinePresets = MutableStateFlow(defaultOfflineStarterPresets())

    val language: StateFlow<AppLanguage> = preferencesStore.languageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AppLanguage.BENGALI
        )

    val presetsState: StateFlow<PresetsUiState> = (
        firestoreRepo?.observePresets(currentUserId)
            ?.map<List<CloudStudioPreset>, PresetsUiState> { PresetsUiState.Success(it) }
            ?.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud presets", rootError)
                emit(PresetsUiState.Error(rootError.localizedMessage ?: "Failed to load presets"))
            }
            ?: offlinePresets.map { PresetsUiState.Success(it) }
        )
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = if (firestoreRepo == null) {
                PresetsUiState.Success(offlinePresets.value)
            } else {
                PresetsUiState.Loading
            }
        )

    private val _activeTab = MutableStateFlow(StudioTab.HUB)
    val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

    private val _pendingPresetForBatch = MutableStateFlow<EditAdjustments?>(null)
    val pendingPresetForBatch: StateFlow<EditAdjustments?> = _pendingPresetForBatch.asStateFlow()

    private val _sharedPrintBitmaps = MutableStateFlow<List<Bitmap>>(emptyList())
    val sharedPrintBitmaps: StateFlow<List<Bitmap>> = _sharedPrintBitmaps.asStateFlow()

    init {
        if (firestoreRepo != null) {
            viewModelScope.launch {
                firestoreRepo.ensureUserProfileAndStarterPresets(
                    userId = currentUserId,
                    displayName = userDisplayName,
                    languageCode = language.value.code
                )
            }
        }
    }

    fun selectTab(tab: StudioTab) {
        _activeTab.value = tab
    }

    fun toggleLanguage() {
        val next = if (language.value == AppLanguage.BENGALI) {
            AppLanguage.ENGLISH
        } else {
            AppLanguage.BENGALI
        }
        viewModelScope.launch {
            preferencesStore.setLanguage(next)
            firestoreRepo?.updatePreferredLanguage(
                userId = currentUserId,
                displayName = userDisplayName,
                languageCode = next.code
            )
        }
    }

    fun applyPresetAndOpenBatch(preset: CloudStudioPreset) {
        _pendingPresetForBatch.value = preset.toAdjustments()
        _activeTab.value = StudioTab.BATCH
    }

    fun consumePendingPreset() {
        _pendingPresetForBatch.value = null
    }

    fun savePreset(
        name: String,
        adjustments: EditAdjustments,
        onResult: (Result<Unit>) -> Unit = {}
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return
        if (firestoreRepo == null) {
            val newPreset = CloudStudioPreset(
                id = "local_${System.currentTimeMillis()}",
                userId = currentUserId,
                name = cleanName.take(60),
                brightness = adjustments.brightness.toDouble(),
                contrast = adjustments.contrast.toDouble(),
                saturation = adjustments.saturation.toDouble(),
                warmth = adjustments.warmth.toDouble(),
                sharpness = adjustments.sharpness.toDouble(),
                cropPresetName = adjustments.cropPreset.name,
                backgroundToneName = adjustments.backgroundTone.name
            )
            offlinePresets.value = listOf(newPreset) + offlinePresets.value
            onResult(Result.success(Unit))
            return
        }
        viewModelScope.launch {
            val result = firestoreRepo.savePreset(currentUserId, cleanName, adjustments)
            onResult(result)
        }
    }

    fun deletePreset(presetId: String, onResult: (Result<Unit>) -> Unit = {}) {
        if (presetId.isBlank()) return
        if (firestoreRepo == null) {
            offlinePresets.value = offlinePresets.value.filterNot { it.id == presetId }
            onResult(Result.success(Unit))
            return
        }
        viewModelScope.launch {
            val result = firestoreRepo.deletePreset(currentUserId, presetId)
            onResult(result)
        }
    }

    fun sendToPrintSheet(bitmaps: List<Bitmap>) {
        if (bitmaps.isEmpty()) return
        _sharedPrintBitmaps.value = bitmaps
        _activeTab.value = StudioTab.PRINT
    }

    companion object {
        private const val TAG = "MainStudioVM"

        private fun defaultOfflineStarterPresets(): List<CloudStudioPreset> = listOf(
            CloudStudioPreset(
                id = "starter_passport_blue",
                name = "Passport Blue Studio",
                brightness = 0.08,
                contrast = 1.10,
                saturation = 1.05,
                warmth = 0.04,
                sharpness = 0.30,
                cropPresetName = CropPreset.PASSPORT_35X45.name,
                backgroundToneName = BackgroundTone.PASSPORT_BLUE.name
            ),
            CloudStudioPreset(
                id = "starter_bright_white",
                name = "Bright White Visa",
                brightness = 0.12,
                contrast = 1.08,
                saturation = 1.0,
                warmth = 0.02,
                sharpness = 0.25,
                cropPresetName = CropPreset.PASSPORT_2X2.name,
                backgroundToneName = BackgroundTone.STUDIO_WHITE.name
            ),
            CloudStudioPreset(
                id = "starter_nid_crisp",
                name = "NID Crisp Scan",
                brightness = 0.06,
                contrast = 1.28,
                saturation = 0.95,
                warmth = 0.0,
                sharpness = 0.65,
                cropPresetName = CropPreset.NID_CARD.name,
                backgroundToneName = BackgroundTone.ORIGINAL.name
            )
        )

        fun provideFactory(
            currentUserId: String,
            userDisplayName: String
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val repo = if (FirebaseApp.getApps(app).isNotEmpty()) {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    FirestoreStudioRepository(FirebaseFirestore.getInstance(databaseId))
                } else {
                    null
                }
                MainStudioViewModel(
                    preferencesStore = PreferencesStore(app),
                    firestoreRepo = repo,
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName
                )
            }
        }
    }
}
