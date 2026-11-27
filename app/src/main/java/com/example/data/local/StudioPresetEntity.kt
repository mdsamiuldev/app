package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.processing.BackgroundTone
import com.example.processing.CropPreset
import com.example.processing.EditAdjustments

@Entity(tableName = "studio_presets")
data class StudioPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val warmth: Float,
    val sharpness: Float,
    val cropPresetName: String,
    val backgroundToneName: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toAdjustments(): EditAdjustments = EditAdjustments(
        brightness = brightness,
        contrast = contrast,
        saturation = saturation,
        warmth = warmth,
        sharpness = sharpness,
        cropPreset = CropPreset.entries.firstOrNull { it.name == cropPresetName }
            ?: CropPreset.PASSPORT_35X45,
        backgroundTone = BackgroundTone.entries.firstOrNull { it.name == backgroundToneName }
            ?: BackgroundTone.ORIGINAL
    )
}
