package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.configureAppCheck
import com.example.localization.AppLanguage
import com.example.localization.stringsFor
import com.example.processing.BitmapProcessor
import com.example.ui.screens.AiEnhancerScreen
import com.example.ui.screens.BatchStudioScreen
import com.example.ui.screens.PrintSheetScreen
import com.example.ui.screens.StudioHubScreen
import com.example.ui.theme.StudioSyncTheme
import com.example.ui.viewmodel.AiEnhancerViewModel
import com.example.ui.viewmodel.BatchStudioViewModel
import com.example.ui.viewmodel.MainStudioViewModel
import com.example.ui.viewmodel.PrintSheetViewModel
import com.example.ui.viewmodel.StudioTab
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            StudioSyncTheme {
                StudioSyncApp()
            }
        }
    }
}

private data class NavDestination(
    val tab: StudioTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioSyncApp(
    mainVm: MainStudioViewModel = viewModel(),
    batchVm: BatchStudioViewModel = viewModel(),
    aiVm: AiEnhancerViewModel = viewModel(),
    printVm: PrintSheetViewModel = viewModel()
) {
    val language by mainVm.language.collectAsStateWithLifecycle()
    val activeTab by mainVm.activeTab.collectAsStateWithLifecycle()
    val presets by mainVm.presets.collectAsStateWithLifecycle()
    val pendingPreset by mainVm.pendingPresetForBatch.collectAsStateWithLifecycle()
    val sharedPrintBitmaps by mainVm.sharedPrintBitmaps.collectAsStateWithLifecycle()

    val batchState by batchVm.uiState.collectAsStateWithLifecycle()
    val aiState by aiVm.state.collectAsStateWithLifecycle()
    val printState by printVm.state.collectAsStateWithLifecycle()

    val strings = remember(language) { stringsFor(language) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(pendingPreset) {
        pendingPreset?.let { adj ->
            batchVm.applyAdjustmentsFromPreset(adj)
            mainVm.consumePendingPreset()
        }
    }

    LaunchedEffect(sharedPrintBitmaps) {
        if (sharedPrintBitmaps.isNotEmpty()) {
            printVm.setPhotosFromSharedQueue(sharedPrintBitmaps)
        }
    }

    BackHandler(enabled = activeTab != StudioTab.HUB) {
        mainVm.selectTab(StudioTab.HUB)
    }

    val destinations = remember(strings) {
        listOf(
            NavDestination(
                tab = StudioTab.HUB,
                label = strings.navHub,
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_hub"
            ),
            NavDestination(
                tab = StudioTab.BATCH,
                label = strings.navBatch,
                selectedIcon = Icons.Filled.Collections,
                unselectedIcon = Icons.Outlined.Collections,
                testTag = "nav_batch"
            ),
            NavDestination(
                tab = StudioTab.AI_LAB,
                label = strings.navAiLab,
                selectedIcon = Icons.Filled.AutoAwesome,
                unselectedIcon = Icons.Outlined.AutoAwesome,
                testTag = "nav_ai_lab"
            ),
            NavDestination(
                tab = StudioTab.PRINT,
                label = strings.navPrint,
                selectedIcon = Icons.Filled.GridView,
                unselectedIcon = Icons.Outlined.GridView,
                testTag = "nav_print"
            )
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = strings.appTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        val nextLangLabel = if (language == AppLanguage.BENGALI) "EN" else "বাংলা"
                        FilledTonalButton(
                            onClick = { mainVm.toggleLanguage() },
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("language_toggle_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Translate,
                                contentDescription = "Switch Language",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = nextLangLabel,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        destinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { mainVm.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        destinations.forEach { dest ->
                            val selected = activeTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { mainVm.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (activeTab) {
                        StudioTab.HUB -> StudioHubScreen(
                            strings = strings,
                            presets = presets,
                            onNavigateTab = { mainVm.selectTab(it) },
                            onApplyPreset = { mainVm.applyPresetAndOpenBatch(it) },
                            onDeletePreset = { mainVm.deletePreset(it) }
                        )

                        StudioTab.BATCH -> BatchStudioScreen(
                            state = batchState,
                            strings = strings,
                            presets = presets,
                            onAddPhotos = { batchVm.addPhotos(it) },
                            onSelectPhoto = { batchVm.selectActivePhoto(it) },
                            onRemovePhoto = { batchVm.removePhoto(it) },
                            onToggleFaceGuide = { batchVm.toggleFaceGuide() },
                            onUpdateAdjustments = { batchVm.updateMasterAdjustments(it) },
                            onApplyPreset = { batchVm.applyAdjustmentsFromPreset(it.toAdjustments()) },
                            onSavePreset = { name, adj ->
                                mainVm.savePreset(name, adj)
                                scope.launch { snackbarHostState.showSnackbar(strings.presetSavedMsg) }
                            },
                            onResetEdits = { batchVm.resetMasterAdjustments() },
                            onSyncToAll = {
                                batchVm.syncMasterEditToAll { count ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            strings.syncDoneFmt.format(count)
                                        )
                                    }
                                }
                            },
                            onApplyAiBgCurrent = { batchVm.applyAiBackgroundToCurrentPhoto() },
                            onSyncAiBgToAll = {
                                batchVm.syncAiBackgroundAndEditsToAll { count ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            strings.syncDoneFmt.format(count)
                                        )
                                    }
                                }
                            },
                            onSaveAllToGallery = {
                                batchVm.saveAllToGallery { count ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            strings.batchSavedSuccessFmt.format(count)
                                        )
                                    }
                                }
                            },
                            onSendToA4Print = { bitmaps ->
                                mainVm.sendToPrintSheet(bitmaps)
                            }
                        )

                        StudioTab.AI_LAB -> AiEnhancerScreen(
                            state = aiState,
                            strings = strings,
                            onPickPhoto = { aiVm.loadPhoto(it) },
                            onSelectMode = { aiVm.selectMode(it) },
                            onSelectBgTone = { aiVm.selectBgTone(it) },
                            onEnhanceClick = { aiVm.enhancePhoto() },
                            onSaveEnhanced = {
                                aiVm.saveEnhancedToGallery(
                                    onSaved = { file ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                strings.savedSuccessFmt.format(file)
                                            )
                                        }
                                    },
                                    onError = { err ->
                                        scope.launch { snackbarHostState.showSnackbar(err) }
                                    }
                                )
                            },
                            onSendToA4Print = { bmp ->
                                mainVm.sendToPrintSheet(listOf(bmp))
                            }
                        )

                        StudioTab.PRINT -> PrintSheetScreen(
                            state = printState,
                            strings = strings,
                            onPickPhotos = { printVm.pickPhotos(it) },
                            onPickNidFront = { printVm.pickNidFront(it) },
                            onPickNidBack = { printVm.pickNidBack(it) },
                            onSelectLayoutMode = { printVm.setLayoutMode(it) },
                            onSetCopies = { printVm.setCopiesPerPhoto(it) },
                            onToggleCutLines = { printVm.toggleCutGuides() },
                            onSaveA4ToGallery = {
                                printVm.saveHighResA4ToGallery(
                                    onSaved = { file ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                strings.savedSuccessFmt.format(file)
                                            )
                                        }
                                    },
                                    onError = { err ->
                                        scope.launch { snackbarHostState.showSnackbar(err) }
                                    }
                                )
                            },
                            onPrintOrPdf = {
                                printVm.exportForPrint { highResSheet ->
                                    BitmapProcessor.printA4Bitmap(context, highResSheet)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
