package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesStore
import com.example.data.local.PresetRepository
import com.example.data.local.StudioDatabase
import com.example.data.local.StudioPresetEntity
import com.example.localization.AppLanguage
import com.example.processing.EditAdjustments
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class StudioTab {
    HUB,
    BATCH,
    AI_LAB,
    PRINT
}

class MainStudioViewModel(application: Application) : AndroidViewModel(application) {
    private val preferencesStore = PreferencesStore(application)
    private val presetRepo = PresetRepository(
        StudioDatabase.getInstance(application).studioPresetDao()
    )

    val language: StateFlow<AppLanguage> = preferencesStore.languageFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = AppLanguage.BENGALI
        )

    val presets: StateFlow<List<StudioPresetEntity>> = presetRepo.allPresets
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )

    private val _activeTab = MutableStateFlow(StudioTab.HUB)
    val activeTab: StateFlow<StudioTab> = _activeTab.asStateFlow()

    private val _pendingPresetForBatch = MutableStateFlow<EditAdjustments?>(null)
    val pendingPresetForBatch: StateFlow<EditAdjustments?> = _pendingPresetForBatch.asStateFlow()

    private val _sharedPrintBitmaps = MutableStateFlow<List<Bitmap>>(emptyList())
    val sharedPrintBitmaps: StateFlow<List<Bitmap>> = _sharedPrintBitmaps.asStateFlow()

    init {
        viewModelScope.launch {
            presetRepo.ensureStarterPresets()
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
        }
    }

    fun applyPresetAndOpenBatch(preset: StudioPresetEntity) {
        _pendingPresetForBatch.value = preset.toAdjustments()
        _activeTab.value = StudioTab.BATCH
    }

    fun consumePendingPreset() {
        _pendingPresetForBatch.value = null
    }

    fun savePreset(name: String, adjustments: EditAdjustments) {
        if (name.isBlank()) return
        viewModelScope.launch {
            presetRepo.savePreset(
                StudioPresetEntity(
                    name = name.trim(),
                    brightness = adjustments.brightness,
                    contrast = adjustments.contrast,
                    saturation = adjustments.saturation,
                    warmth = adjustments.warmth,
                    sharpness = adjustments.sharpness,
                    cropPresetName = adjustments.cropPreset.name,
                    backgroundToneName = adjustments.backgroundTone.name
                )
            )
        }
    }

    fun deletePreset(id: Int) {
        viewModelScope.launch {
            presetRepo.deletePreset(id)
        }
    }

    fun sendToPrintSheet(bitmaps: List<Bitmap>) {
        if (bitmaps.isEmpty()) return
        _sharedPrintBitmaps.value = bitmaps
        _activeTab.value = StudioTab.PRINT
    }
}
