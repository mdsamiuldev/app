package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Portrait
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.localization.StudioStrings
import com.example.processing.AiEnhancementMode
import com.example.processing.BackgroundTone
import com.example.ui.theme.DarkroomCanvas
import com.example.ui.theme.StudioAmber
import com.example.ui.viewmodel.AiEnhanceUiState
import com.example.ui.viewmodel.AiLabScreenState
import kotlin.math.roundToInt

@Composable
fun AiEnhancerScreen(
    state: AiLabScreenState,
    strings: StudioStrings,
    onPickPhoto: (Uri) -> Unit,
    onSelectMode: (AiEnhancementMode) -> Unit,
    onSelectBgTone: (BackgroundTone) -> Unit,
    onEnhanceClick: () -> Unit,
    onSaveEnhanced: () -> Unit,
    onSendToA4Print: (Bitmap) -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let(onPickPhoto)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.aiLabTitle,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.aiLabSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Pick Photo Button
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("ai_pick_photo_btn")
            ) {
                Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.pickBlurryPhoto)
            }

            // Enhancement Mode Cards
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AiModeOptionCard(
                    title = strings.modeNidDeblur,
                    subtitle = strings.modeNidDeblurDesc,
                    icon = Icons.Filled.Badge,
                    selected = state.selectedMode == AiEnhancementMode.NID_DEBLUR,
                    onClick = { onSelectMode(AiEnhancementMode.NID_DEBLUR) }
                )
                AiModeOptionCard(
                    title = strings.modePortraitRestore,
                    subtitle = strings.modePortraitRestoreDesc,
                    icon = Icons.Filled.Face,
                    selected = state.selectedMode == AiEnhancementMode.PORTRAIT_RESTORE,
                    onClick = { onSelectMode(AiEnhancementMode.PORTRAIT_RESTORE) }
                )
                AiModeOptionCard(
                    title = strings.modePassportBg,
                    subtitle = strings.modePassportBgDesc,
                    icon = Icons.Filled.Portrait,
                    selected = state.selectedMode == AiEnhancementMode.PASSPORT_BG_CLEAN,
                    onClick = { onSelectMode(AiEnhancementMode.PASSPORT_BG_CLEAN) }
                )
            }

            if (state.selectedMode == AiEnhancementMode.PASSPORT_BG_CLEAN) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf(
                        BackgroundTone.PASSPORT_BLUE to strings.bgPassportBlue,
                        BackgroundTone.STUDIO_WHITE to strings.bgStudioWhite,
                        BackgroundTone.SOFT_GRAY to strings.bgSoftGray
                    ).forEach { (tone, label) ->
                        val isSel = state.selectedBgTone == tone
                        OutlinedButton(
                            onClick = { onSelectBgTone(tone) },
                            border = BorderStroke(
                                if (isSel) 2.dp else 1.dp,
                                if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(tone.previewColor ?: Color.White)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            // Preview / Comparison Stage
            val source = state.sourceBitmap
            if (source == null) {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = StudioAmber,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(strings.aiEmptyTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            strings.aiEmptyDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                when (val enhanceState = state.enhanceState) {
                    is AiEnhanceUiState.Idle -> {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = DarkroomCanvas),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                bitmap = source.asImageBitmap(),
                                contentDescription = "Selected Photo",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .padding(12.dp)
                            )
                        }
                    }

                    is AiEnhanceUiState.Loading -> {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = DarkroomCanvas),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = StudioAmber)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = strings.aiProcessingMsg,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }

                    is AiEnhanceUiState.Error -> {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = enhanceState.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedButton(
                                    onClick = onEnhanceClick,
                                    modifier = Modifier.testTag("ai_retry_btn")
                                ) {
                                    Text(strings.retryBtn)
                                }
                            }
                        }
                    }

                    is AiEnhanceUiState.Success -> {
                        BeforeAfterComparisonView(
                            before = enhanceState.original,
                            after = enhanceState.enhanced,
                            strings = strings
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSaveEnhanced,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_save_btn")
                            ) {
                                Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.saveEnhancedPhoto, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = { onSendToA4Print(enhanceState.enhanced) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.tertiary
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ai_send_a4_btn")
                            ) {
                                Icon(Icons.Filled.GridView, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.sendToA4Print, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // Primary Enhance Action
                Button(
                    onClick = onEnhanceClick,
                    enabled = state.enhanceState !is AiEnhanceUiState.Loading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StudioAmber,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("ai_enhance_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.enhanceNowBtn, style = MaterialTheme.typography.labelLarge)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AiModeOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) StudioAmber else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) StudioAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BeforeAfterComparisonView(
    before: Bitmap,
    after: Bitmap,
    strings: StudioStrings
) {
    var splitRatio by remember { mutableFloatStateOf(0.5f) }
    val density = LocalDensity.current

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = DarkroomCanvas),
            modifier = Modifier.fillMaxWidth()
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(
                        (after.width.toFloat() / after.height.toFloat()).coerceIn(0.6f, 1.7f)
                    )
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = dragAmount / size.width.toFloat()
                            splitRatio = (splitRatio + delta).coerceIn(0.05f, 0.95f)
                        }
                    }
            ) {
                val fullWidthPx = with(density) { maxWidth.toPx() }
                val dividerX = (fullWidthPx * splitRatio).roundToInt()

                // After image (full)
                Image(
                    bitmap = after.asImageBitmap(),
                    contentDescription = strings.afterLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                // Before image (clipped on the left side)
                val leftClipShape = remember(splitRatio) {
                    GenericShape { size, _ ->
                        moveTo(0f, 0f)
                        lineTo(size.width * splitRatio, 0f)
                        lineTo(size.width * splitRatio, size.height)
                        lineTo(0f, size.height)
                        close()
                    }
                }

                Image(
                    bitmap = before.asImageBitmap(),
                    contentDescription = strings.beforeLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(leftClipShape)
                )

                // Divider Line
                Box(
                    modifier = Modifier
                        .offset { IntOffset(dividerX - 1, 0) }
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(Color.White)
                )

                // Handle Circle
                Box(
                    modifier = Modifier
                        .offset { IntOffset(dividerX - 42, 0) }
                        .align(Alignment.CenterStart)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(StudioAmber)
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.CompareArrows,
                        contentDescription = strings.dragToCompare,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Labels
                Surface(
                    color = Color.Black.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        strings.beforeLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Surface(
                    color = StudioAmber,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Text(
                        strings.afterLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
        Text(
            text = strings.dragToCompare,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
    }
}
