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
import androidx.compose.material.icons.automirrored.filled.Logout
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
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PreferencesStore
import com.example.data.ai.configureAppCheck
import com.example.data.firebase.authStateFlow
import com.example.data.firebase.signOutUser
import com.example.localization.AppLanguage
import com.example.localization.stringsFor
import com.example.processing.BitmapProcessor
import com.example.ui.screens.AiEnhancerScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BatchStudioScreen
import com.example.ui.screens.PrintSheetScreen
import com.example.ui.screens.StudioHubScreen
import com.example.ui.theme.StudioSyncTheme
import com.example.ui.viewmodel.AiEnhancerViewModel
import com.example.ui.viewmodel.BatchStudioViewModel
import com.example.ui.viewmodel.MainStudioViewModel
import com.example.ui.viewmodel.PresetsUiState
import com.example.ui.viewmodel.PrintSheetViewModel
import com.example.ui.viewmodel.StudioTab
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must configure App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            StudioSyncTheme {
                AppNavigationRoot()
            }
        }
    }
}

@Composable
fun AppNavigationRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferencesStore = remember(context) { PreferencesStore(context.applicationContext) }
    val language by preferencesStore.languageFlow.collectAsStateWithLifecycle(
        initialValue = AppLanguage.BENGALI
    )
    val strings = remember(language) { stringsFor(language) }
    val firebaseReady = remember(context) {
        FirebaseApp.getApps(context.applicationContext).isNotEmpty()
    }

    if (!firebaseReady) {
        var offlineEntered by remember { mutableStateOf(false) }
        if (!offlineEntered) {
            AuthScreen(
                language = language,
                strings = strings,
                firebaseReady = false,
                onToggleLanguage = {
                    val next = if (language == AppLanguage.BENGALI) AppLanguage.ENGLISH else AppLanguage.BENGALI
                    scope.launch { preferencesStore.setLanguage(next) }
                },
                onAuthSuccess = {},
                onContinueOffline = { offlineEntered = true }
            )
        } else {
            val offlineUid = "offline_local"
            key(offlineUid) {
                val mainVm: MainStudioViewModel = viewModel(
                    key = offlineUid,
                    factory = MainStudioViewModel.provideFactory(
                        currentUserId = offlineUid,
                        userDisplayName = "Studio Owner"
                    )
                )
                val batchVm: BatchStudioViewModel = viewModel(key = "batch_$offlineUid")
                val aiVm: AiEnhancerViewModel = viewModel(key = "ai_$offlineUid")
                val printVm: PrintSheetViewModel = viewModel(key = "print_$offlineUid")

                StudioSyncApp(
                    mainVm = mainVm,
                    batchVm = batchVm,
                    aiVm = aiVm,
                    printVm = printVm,
                    onSignOut = { offlineEntered = false }
                )
            }
        }
        return
    }

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(
            language = language,
            strings = strings,
            firebaseReady = true,
            onToggleLanguage = {
                val next = if (language == AppLanguage.BENGALI) AppLanguage.ENGLISH else AppLanguage.BENGALI
                scope.launch { preferencesStore.setLanguage(next) }
            },
            onAuthSuccess = { /* authStateFlow updates automatically */ }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName ?: user.email ?: "Studio Owner"
        val credentialManager = remember(context) { CredentialManager.create(context) }

        key(uid) {
            val mainVm: MainStudioViewModel = viewModel(
                key = uid,
                factory = MainStudioViewModel.provideFactory(
                    currentUserId = uid,
                    userDisplayName = displayName
                )
            )
            val batchVm: BatchStudioViewModel = viewModel(key = "batch_$uid")
            val aiVm: AiEnhancerViewModel = viewModel(key = "ai_$uid")
            val printVm: PrintSheetViewModel = viewModel(key = "print_$uid")

            StudioSyncApp(
                mainVm = mainVm,
                batchVm = batchVm,
                aiVm = aiVm,
                printVm = printVm,
                onSignOut = {
                    signOutUser(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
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
    mainVm: MainStudioViewModel,
    batchVm: BatchStudioViewModel,
    aiVm: AiEnhancerViewModel,
    printVm: PrintSheetViewModel,
    onSignOut: () -> Unit
) {
    val language by mainVm.language.collectAsStateWithLifecycle()
    val activeTab by mainVm.activeTab.collectAsStateWithLifecycle()
    val presetsState by mainVm.presetsState.collectAsStateWithLifecycle()
    val pendingPreset by mainVm.pendingPresetForBatch.collectAsStateWithLifecycle()
    val sharedPrintBitmaps by mainVm.sharedPrintBitmaps.collectAsStateWithLifecycle()

    val batchState by batchVm.uiState.collectAsStateWithLifecycle()
    val aiState by aiVm.state.collectAsStateWithLifecycle()
    val printState by printVm.state.collectAsStateWithLifecycle()

    val strings = remember(language) { stringsFor(language) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val presetsList = (presetsState as? PresetsUiState.Success)?.presets.orEmpty()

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
                                .padding(end = 4.dp)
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
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = strings.signOutLabel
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
                            presetsState = presetsState,
                            onNavigateTab = { mainVm.selectTab(it) },
                            onApplyPreset = { mainVm.applyPresetAndOpenBatch(it) },
                            onDeletePreset = { presetId ->
                                mainVm.deletePreset(presetId) { res ->
                                    res.onFailure { err ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(
                                                err.localizedMessage ?: strings.errorGeneric
                                            )
                                        }
                                    }
                                }
                            }
                        )

                        StudioTab.BATCH -> BatchStudioScreen(
                            state = batchState,
                            strings = strings,
                            presets = presetsList,
                            onAddPhotos = { batchVm.addPhotos(it) },
                            onSelectPhoto = { batchVm.selectActivePhoto(it) },
                            onRemovePhoto = { batchVm.removePhoto(it) },
                            onToggleFaceGuide = { batchVm.toggleFaceGuide() },
                            onUpdateAdjustments = { batchVm.updateMasterAdjustments(it) },
                            onApplyPreset = { batchVm.applyAdjustmentsFromPreset(it.toAdjustments()) },
                            onSavePreset = { name, adj ->
                                mainVm.savePreset(name, adj) { res ->
                                    scope.launch {
                                        val msg = if (res.isSuccess) {
                                            strings.presetSavedMsg
                                        } else {
                                            res.exceptionOrNull()?.localizedMessage ?: strings.errorGeneric
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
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
