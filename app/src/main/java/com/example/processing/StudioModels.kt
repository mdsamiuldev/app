package com.example.processing

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.Color

enum class CropPreset(val aspectRatio: Float?) {
    ORIGINAL(null),
    PASSPORT_35X45(35f / 45f),
    PASSPORT_2X2(1f),
    VISA_35X35(1f),
    NID_CARD(85.6f / 54f)
}

enum class BackgroundTone(val previewColor: Color?, val hexLabel: String) {
    ORIGINAL(null, ""),
    STUDIO_WHITE(Color(0xFFFFFFFF), "#FFFFFF"),
    PASSPORT_BLUE(Color(0xFF1D4ED8), "#1D4ED8"),
    SOFT_GRAY(Color(0xFFE5E7EB), "#E5E7EB")
}

data class EditAdjustments(
    val brightness: Float = 0f,     // -0.45f .. +0.45f
    val contrast: Float = 1.0f,     // 0.6f .. 1.6f
    val saturation: Float = 1.0f,   // 0.2f .. 1.8f
    val warmth: Float = 0f,         // -0.35f .. +0.35f
    val sharpness: Float = 0.15f,   // 0.0f .. 1.0f
    val cropPreset: CropPreset = CropPreset.PASSPORT_35X45,
    val backgroundTone: BackgroundTone = BackgroundTone.ORIGINAL
) {
    val isDefault: Boolean
        get() = brightness == 0f &&
            contrast == 1.0f &&
            saturation == 1.0f &&
            warmth == 0f &&
            sharpness == 0f &&
            cropPreset == CropPreset.ORIGINAL &&
            backgroundTone == BackgroundTone.ORIGINAL
}

enum class BatchSyncStatus {
    MASTER,
    PENDING,
    SYNCED,
    AI_PROCESSING,
    EXPORTED
}

data class BatchPhotoItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val sourceBitmap: Bitmap,
    val workingBaseBitmap: Bitmap,
    val previewBitmap: Bitmap,
    val status: BatchSyncStatus = BatchSyncStatus.PENDING,
    val aiBackgroundAppliedTone: BackgroundTone = BackgroundTone.ORIGINAL
)

enum class AiEnhancementMode {
    NID_DEBLUR,
    PORTRAIT_RESTORE,
    PASSPORT_BG_CLEAN
}

enum class A4LayoutMode {
    PASSPORT_GRID,
    STAMP_GRID,
    NID_FRONT_BACK
}
