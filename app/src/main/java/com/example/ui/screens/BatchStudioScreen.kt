package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.FaceRetouchingNatural
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.StudioPresetEntity
import com.example.localization.StudioStrings
import com.example.processing.BackgroundTone
import com.example.processing.BatchPhotoItem
import com.example.processing.BatchSyncStatus
import com.example.processing.CropPreset
import com.example.processing.EditAdjustments
import com.example.ui.theme.DarkroomCanvas
import com.example.ui.theme.DarkroomCanvasBorder
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.BatchStudioUiState
import kotlin.math.roundToInt

@Composable
fun BatchStudioScreen(
    state: BatchStudioUiState,
    strings: StudioStrings,
    presets: List<StudioPresetEntity>,
    onAddPhotos: (List<android.net.Uri>) -> Unit,
    onSelectPhoto: (Int) -> Unit,
    onRemovePhoto: (Int) -> Unit,
    onToggleFaceGuide: () -> Unit,
    onUpdateAdjustments: ((EditAdjustments) -> EditAdjustments) -> Unit,
    onApplyPreset: (StudioPresetEntity) -> Unit,
    onSavePreset: (String, EditAdjustments) -> Unit,
    onResetEdits: () -> Unit,
    onSyncToAll: () -> Unit,
    onApplyAiBgCurrent: () -> Unit,
    onSyncAiBgToAll: () -> Unit,
    onSaveAllToGallery: () -> Unit,
    onSendToA4Print: (List<Bitmap>) -> Unit,
    modifier: Modifier = Modifier
) {
    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) onAddPhotos(uris)
    }

    var selectedControlTab by remember { mutableIntStateOf(0) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text(strings.saveAsPreset) },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    placeholder = { Text(strings.presetNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetNameInput.isNotBlank()) {
                            onSavePreset(presetNameInput, state.masterAdjustments)
                            presetNameInput = ""
                            showSavePresetDialog = false
                        }
                    }
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        if (state.items.isEmpty()) {
            BatchEmptyState(
                strings = strings,
                onPickPhotos = {
                    multiPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 760.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Filmstrip Header + Add More
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${state.items.size} / 10",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.items.size < 10) {
                            OutlinedButton(
                                onClick = {
                                    multiPicker.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("batch_add_more_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.addMorePhotos, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        IconButton(
                            onClick = onResetEdits,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = strings.resetEdits
                            )
                        }
                    }
                }

                // 10-Photo Filmstrip
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    itemsIndexed(state.items, key = { _, item -> item.id }) { index, item ->
                        FilmstripThumbnail(
                            item = item,
                            isSelected = index == state.activeIndex,
                            strings = strings,
                            onClick = { onSelectPhoto(index) },
                            onRemove = { onRemovePhoto(index) }
                        )
                    }
                }

                // Active Preview in Darkroom Canvas
                state.activeItem?.let { active ->
                    DarkroomPreviewCard(
                        bitmap = active.previewBitmap,
                        cropPreset = state.masterAdjustments.cropPreset,
                        showFaceGuide = state.showFaceGuide,
                        strings = strings,
                        onToggleFaceGuide = onToggleFaceGuide
                    )
                }

                // Error Banner if any
                state.errorMessage?.let { err ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Progress indicator while batch syncing or AI background running
                if (state.isBatchProcessing) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp
                                )
                                Text(
                                    text = "${strings.syncingProgress} ${state.processingProgressText.orEmpty()}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                }

                // Primary Sync CTA Row
                Button(
                    onClick = onSyncToAll,
                    enabled = !state.isBatchProcessing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("batch_sync_all_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${strings.syncEditToAll} (${state.items.size})",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                if (state.masterAdjustments.backgroundTone != BackgroundTone.ORIGINAL) {
                    Button(
                        onClick = onSyncAiBgToAll,
                        enabled = !state.isBatchProcessing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioAmber,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("batch_sync_ai_bg_all_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${strings.syncWithAiBgToAll} (${state.items.size})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Controls Panel
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        TabRow(selectedTabIndex = selectedControlTab) {
                            Tab(
                                selected = selectedControlTab == 0,
                                onClick = { selectedControlTab = 0 },
                                text = { Text(strings.tabLightColor, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            Tab(
                                selected = selectedControlTab == 1,
                                onClick = { selectedControlTab = 1 },
                                text = { Text(strings.tabCropSize, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(Icons.Filled.Crop, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            Tab(
                                selected = selectedControlTab == 2,
                                onClick = { selectedControlTab = 2 },
                                text = { Text(strings.tabBackground, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(Icons.Filled.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                            Tab(
                                selected = selectedControlTab == 3,
                                onClick = { selectedControlTab = 3 },
                                text = { Text(strings.tabPresets, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                icon = { Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            )
                        }

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            when (selectedControlTab) {
                                0 -> LightAndColorControls(
                                    adj = state.masterAdjustments,
                                    strings = strings,
                                    onUpdate = onUpdateAdjustments
                                )
                                1 -> CropSizeControls(
                                    selected = state.masterAdjustments.cropPreset,
                                    strings = strings,
                                    onSelect = { preset ->
                                        onUpdateAdjustments { it.copy(cropPreset = preset) }
                                    }
                                )
                                2 -> BackgroundControls(
                                    selected = state.masterAdjustments.backgroundTone,
                                    strings = strings,
                                    isProcessing = state.isBatchProcessing,
                                    onSelect = { tone ->
                                        onUpdateAdjustments { it.copy(backgroundTone = tone) }
                                    },
                                    onApplyCurrent = onApplyAiBgCurrent
                                )
                                3 -> PresetControls(
                                    presets = presets,
                                    strings = strings,
                                    onApply = onApplyPreset,
                                    onOpenSaveDialog = { showSavePresetDialog = true }
                                )
                            }
                        }
                    }
                }

                // Bottom Export Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSaveAllToGallery,
                        enabled = !state.isBatchProcessing,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("batch_save_all_btn")
                    ) {
                        Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.saveAllToGallery, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Button(
                        onClick = { onSendToA4Print(state.items.map { it.previewBitmap }) },
                        enabled = !state.isBatchProcessing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("batch_send_a4_btn")
                    ) {
                        Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.sendBatchToA4, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun BatchEmptyState(
    strings: StudioStrings,
    onPickPhotos: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.AddPhotoAlternate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(42.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = strings.batchEmptyTitle,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.batchEmptyDesc,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(max = 380.dp)
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onPickPhotos,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .height(52.dp)
                .testTag("batch_pick_photos_btn")
        ) {
            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.pickTenPhotos, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun FilmstripThumbnail(
    item: BatchPhotoItem,
    isSelected: Boolean,
    strings: StudioStrings,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .size(width = 76.dp, height = 96.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(width = if (isSelected) 2.5.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Image(
            bitmap = item.previewBitmap.asImageBitmap(),
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        // Status chip
        val badgeText = when (item.status) {
            BatchSyncStatus.MASTER -> strings.masterBadge
            BatchSyncStatus.SYNCED, BatchSyncStatus.EXPORTED -> strings.syncedBadge
            else -> null
        }
        if (badgeText != null) {
            val badgeBg = if (item.status == BatchSyncStatus.MASTER) {
                MaterialTheme.colorScheme.primary
            } else {
                SuccessGreen
            }
            Surface(
                color = badgeBg,
                shape = RoundedCornerShape(bottomEnd = 8.dp),
                modifier = Modifier.align(Alignment.TopStart)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }
        }

        // Remove button
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(3.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove",
                tint = Color.White,
                modifier = Modifier.size(14.dp)
            )
        }

        if (item.status == BatchSyncStatus.SYNCED || item.status == BatchSyncStatus.EXPORTED) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = SuccessGreen,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(4.dp)
                    .size(16.dp)
            )
        }
    }
}

@Composable
private fun DarkroomPreviewCard(
    bitmap: Bitmap,
    cropPreset: CropPreset,
    showFaceGuide: Boolean,
    strings: StudioStrings,
    onToggleFaceGuide: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = DarkroomCanvas),
        border = BorderStroke(1.dp, DarkroomCanvasBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(
                        (bitmap.width.toFloat() / bitmap.height.toFloat()).coerceIn(0.55f, 1.8f)
                    )
                    .clip(RoundedCornerShape(8.dp))
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Master Preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                if (showFaceGuide && (cropPreset == CropPreset.PASSPORT_35X45 ||
                        cropPreset == CropPreset.PASSPORT_2X2 ||
                        cropPreset == CropPreset.VISA_35X35)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                        val ovalW = size.width * 0.46f
                        val ovalH = size.height * 0.50f
                        val ovalLeft = (size.width - ovalW) / 2f
                        val ovalTop = size.height * 0.14f
                        drawOval(
                            color = Color.White.copy(alpha = 0.65f),
                            topLeft = Offset(ovalLeft, ovalTop),
                            size = Size(ovalW, ovalH),
                            style = Stroke(width = 2.5f, pathEffect = dash)
                        )
                        // Eye level horizontal line
                        val eyeY = ovalTop + ovalH * 0.46f
                        drawLine(
                            color = Color(0xFF2DD4BF).copy(alpha = 0.7f),
                            start = Offset(size.width * 0.12f, eyeY),
                            end = Offset(size.width * 0.88f, eyeY),
                            strokeWidth = 2f,
                            pathEffect = dash
                        )
                    }
                }
            }

            Surface(
                color = Color.Black.copy(alpha = 0.55f),
                shape = RoundedCornerShape(50.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .clip(RoundedCornerShape(50.dp))
                    .clickable(onClick = onToggleFaceGuide)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FaceRetouchingNatural,
                        contentDescription = null,
                        tint = if (showFaceGuide) Color(0xFF2DD4BF) else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = strings.showFaceGuide,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun LightAndColorControls(
    adj: EditAdjustments,
    strings: StudioStrings,
    onUpdate: ((EditAdjustments) -> EditAdjustments) -> Unit
) {
    AdjustmentSlider(
        label = strings.brightness,
        value = adj.brightness,
        valueRange = -0.35f..0.35f,
        displayValue = "${(adj.brightness * 100).roundToInt()}",
        onValueChange = { v -> onUpdate { it.copy(brightness = v) } }
    )
    AdjustmentSlider(
        label = strings.contrast,
        value = adj.contrast,
        valueRange = 0.65f..1.55f,
        displayValue = "${((adj.contrast - 1f) * 100).roundToInt()}",
        onValueChange = { v -> onUpdate { it.copy(contrast = v) } }
    )
    AdjustmentSlider(
        label = strings.saturation,
        value = adj.saturation,
        valueRange = 0.3f..1.7f,
        displayValue = "${((adj.saturation - 1f) * 100).roundToInt()}",
        onValueChange = { v -> onUpdate { it.copy(saturation = v) } }
    )
    AdjustmentSlider(
        label = strings.warmth,
        value = adj.warmth,
        valueRange = -0.30f..0.30f,
        displayValue = "${(adj.warmth * 100).roundToInt()}",
        onValueChange = { v -> onUpdate { it.copy(warmth = v) } }
    )
    AdjustmentSlider(
        label = strings.sharpness,
        value = adj.sharpness,
        valueRange = 0f..1f,
        displayValue = "${(adj.sharpness * 100).roundToInt()}%",
        onValueChange = { v -> onUpdate { it.copy(sharpness = v) } }
    )
}

@Composable
private fun AdjustmentSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                displayValue,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange
        )
    }
}

@Composable
private fun CropSizeControls(
    selected: CropPreset,
    strings: StudioStrings,
    onSelect: (CropPreset) -> Unit
) {
    val options = listOf(
        CropPreset.PASSPORT_35X45 to strings.cropPassport35x45,
        CropPreset.PASSPORT_2X2 to strings.cropPassport2x2,
        CropPreset.VISA_35X35 to strings.cropVisa35x35,
        CropPreset.NID_CARD to strings.cropNidCard,
        CropPreset.ORIGINAL to strings.cropOriginal
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(options) { (preset, label) ->
            FilterChip(
                selected = selected == preset,
                onClick = { onSelect(preset) },
                label = { Text(label) }
            )
        }
    }
}

@Composable
private fun BackgroundControls(
    selected: BackgroundTone,
    strings: StudioStrings,
    isProcessing: Boolean,
    onSelect: (BackgroundTone) -> Unit,
    onApplyCurrent: () -> Unit
) {
    val options = listOf(
        BackgroundTone.ORIGINAL to strings.bgOriginal,
        BackgroundTone.PASSPORT_BLUE to strings.bgPassportBlue,
        BackgroundTone.STUDIO_WHITE to strings.bgStudioWhite,
        BackgroundTone.SOFT_GRAY to strings.bgSoftGray
    )
    Text(
        text = strings.aiBgHint,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(options) { (tone, label) ->
            val isSel = selected == tone
            OutlinedButton(
                onClick = { onSelect(tone) },
                border = BorderStroke(
                    width = if (isSel) 2.dp else 1.dp,
                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(tone.previewColor ?: MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    if (selected != BackgroundTone.ORIGINAL) {
        OutlinedButton(
            onClick = onApplyCurrent,
            enabled = !isProcessing,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("batch_apply_ai_bg_current_btn")
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.applyAiBgCurrent)
        }
    }
}

@Composable
private fun PresetControls(
    presets: List<StudioPresetEntity>,
    strings: StudioStrings,
    onApply: (StudioPresetEntity) -> Unit,
    onOpenSaveDialog: () -> Unit
) {
    Button(
        onClick = onOpenSaveDialog,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .testTag("batch_save_preset_btn")
    ) {
        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(strings.saveAsPreset)
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(presets, key = { it.id }) { preset ->
            FilterChip(
                selected = false,
                onClick = { onApply(preset) },
                label = { Text(preset.name) }
            )
        }
    }
}
