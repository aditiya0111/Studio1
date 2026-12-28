package com.example.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.R
import com.example.data.ai.AffiliateAiService
import com.example.data.model.AppUpdateUiState
import com.example.data.model.StreamState
import com.example.data.model.StudioTab
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.signOutGoogle
import com.example.data.security.UserApiKeyStore
import com.example.ui.components.AppUpdateBanner
import com.example.ui.components.HookLensIcons
import com.example.ui.components.HookLensTopBar
import com.example.ui.components.MandatoryUpdateDialog
import com.example.ui.components.PersonalApiKeyDialog
import com.example.ui.components.QuotaAccountBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DemoPreviewScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.ElectricLime
import com.example.ui.viewmodel.HookLensViewModel
import com.example.update.AppUpdateController
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun HookLensApp(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedHookLensShell(user = user)
        }
    }
}

@Composable
private fun AuthenticatedHookLensShell(user: FirebaseUser) {
    val uid = user.uid
    val displayName = user.displayName.orEmpty().ifBlank { "Kreator Affiliate" }
    val email = user.email.orEmpty().ifBlank { "user@hooklens.app" }
    val photoUrl = user.photoUrl?.toString()

    val viewModel: HookLensViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                HookLensViewModel(
                    repository = FirestoreRepository(db),
                    aiService = AffiliateAiService(),
                    apiKeyStore = UserApiKeyStore(app),
                    currentUserId = uid,
                    userDisplayName = displayName,
                    userEmail = email,
                    userPhotoUrl = photoUrl
                )
            }
        }
    )

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }
    val updateController = remember(context) { AppUpdateController(context.applicationContext) }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val apiKeyState by viewModel.apiKeyState.collectAsStateWithLifecycle()
    val analysesState by viewModel.analysesState.collectAsStateWithLifecycle()
    val remoteVersion by viewModel.appVersionConfig.collectAsStateWithLifecycle()
    val dismissedVersion by viewModel.dismissedUpdateVersion.collectAsStateWithLifecycle()
    val playSnapshot by updateController.snapshot.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val selectedPhotoUri by viewModel.selectedPhotoUri.collectAsStateWithLifecycle()
    val useSamplePhoto by viewModel.useSamplePhoto.collectAsStateWithLifecycle()
    val productHint by viewModel.productHint.collectAsStateWithLifecycle()
    val analysisRunState by viewModel.analysisRunState.collectAsStateWithLifecycle()
    val activeAnalysis by viewModel.activeAnalysis.collectAsStateWithLifecycle()
    val mp3State by viewModel.mp3State.collectAsStateWithLifecycle()
    val isPlayingMp3 by viewModel.isPlayingMp3.collectAsStateWithLifecycle()

    var showAccountSheet by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    var pendingSafFile by remember { mutableStateOf<File?>(null) }

    val playUpdateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            scope.launch {
                snackbarHostState.showSnackbar("Pembaruan ditunda. Anda dapat memperbarui kapan saja dari menu profil.")
            }
        }
    }

    val safMp3Launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/mpeg")
    ) { uri ->
        val file = pendingSafFile
        pendingSafFile = null
        if (uri != null && file != null) {
            viewModel.finishSafMp3Save(context, file, uri)
        }
    }

    // Automatically check Google Play In-App Updates on start and every ON_RESUME
    DisposableEffect(updateController, lifecycleOwner, playUpdateLauncher) {
        updateController.registerListener()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateController.checkPlayUpdate(
                    autoStartImmediate = true,
                    launcher = playUpdateLauncher
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            updateController.unregisterListener()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Compute combined AppUpdateUiState from Google Play In-App Updates + Firestore remote version config
    val installedCode = BuildConfig.VERSION_CODE.toLong()
    val remoteHasUpdate = remoteVersion != null && remoteVersion!!.latestVersionCode > installedCode
    val remoteMandatory = remoteVersion != null && remoteVersion!!.minSupportedVersionCode > installedCode

    val effectiveUpdateState: AppUpdateUiState = when {
        playSnapshot.isDownloaded -> AppUpdateUiState.DownloadedReadyToInstall
        playSnapshot.isDownloading -> AppUpdateUiState.Downloading
        playSnapshot.isChecking -> AppUpdateUiState.Checking
        playSnapshot.isAvailable -> {
            val vName = remoteVersion?.latestVersionName?.takeIf { it.isNotBlank() }
                ?: "Build ${playSnapshot.availableVersionCode}"
            AppUpdateUiState.Available(
                versionName = vName,
                releaseNotes = remoteVersion?.releaseNotes.orEmpty(),
                isMandatory = playSnapshot.isImmediateRequired || remoteMandatory,
                isPlayInAppUpdateReady = true,
                playStoreUrl = remoteVersion?.playStoreUrl
            )
        }
        remoteHasUpdate -> {
            AppUpdateUiState.Available(
                versionName = remoteVersion!!.latestVersionName.ifBlank { "Build ${remoteVersion!!.latestVersionCode}" },
                releaseNotes = remoteVersion!!.releaseNotes,
                isMandatory = remoteMandatory,
                isPlayInAppUpdateReady = false,
                playStoreUrl = remoteVersion!!.playStoreUrl
            )
        }
        else -> AppUpdateUiState.UpToDate
    }

    val performUpdateAction = {
        when (effectiveUpdateState) {
            is AppUpdateUiState.DownloadedReadyToInstall -> updateController.completeFlexibleUpdate()
            is AppUpdateUiState.Available -> {
                val started = effectiveUpdateState.isPlayInAppUpdateReady &&
                    updateController.launchUpdateFlow(
                        launcher = playUpdateLauncher,
                        forceImmediate = effectiveUpdateState.isMandatory
                    )
                if (!started) {
                    updateController.openPlayStoreListing(context, effectiveUpdateState.playStoreUrl)
                }
            }
            else -> updateController.checkPlayUpdate(
                autoStartImmediate = true,
                launcher = playUpdateLauncher
            )
        }
    }

    val showBanner = when (effectiveUpdateState) {
        is AppUpdateUiState.DownloadedReadyToInstall,
        is AppUpdateUiState.Downloading -> true
        is AppUpdateUiState.Available ->
            !effectiveUpdateState.isMandatory && dismissedVersion != effectiveUpdateState.versionName
        else -> false
    }

    if (effectiveUpdateState is AppUpdateUiState.Available && effectiveUpdateState.isMandatory) {
        MandatoryUpdateDialog(
            versionName = effectiveUpdateState.versionName,
            releaseNotes = effectiveUpdateState.releaseNotes,
            onUpdateClicked = performUpdateAction
        )
    }

    BackHandler(enabled = selectedTab != StudioTab.STUDIO) {
        viewModel.selectTab(StudioTab.STUDIO)
    }

    val currentProfile = (profileState as? StreamState.Success)?.data

    if (showApiKeyDialog) {
        PersonalApiKeyDialog(
            apiKeyState = apiKeyState,
            onDismiss = { showApiKeyDialog = false },
            onSaveAndVerify = { key ->
                viewModel.saveAndVerifyApiKey(key) {
                    showApiKeyDialog = false
                }
            },
            onClearKey = viewModel::clearApiKey
        )
    }

    if (showAccountSheet) {
        QuotaAccountBottomSheet(
            displayName = displayName,
            email = email,
            photoUrl = photoUrl,
            profile = currentProfile,
            apiKeyState = apiKeyState,
            updateState = effectiveUpdateState,
            onManageApiKey = {
                showAccountSheet = false
                showApiKeyDialog = true
            },
            onCheckForUpdate = {
                updateController.checkPlayUpdate(
                    autoStartImmediate = false,
                    launcher = playUpdateLauncher
                )
                scope.launch {
                    snackbarHostState.showSnackbar("Memeriksa pembaruan aplikasi...")
                }
            },
            onTriggerUpdate = {
                showAccountSheet = false
                performUpdateAction()
            },
            onDismiss = { showAccountSheet = false },
            onSignOut = {
                showAccountSheet = false
                viewModel.stopMp3Playback()
                signOutGoogle(credentialManager, scope)
            }
        )
    }

    val triggerDownloadMp3 = {
        viewModel.generateAndSaveMp3(context) { suggestedName, cachedFile ->
            pendingSafFile = cachedFile
            safMp3Launcher.launch(suggestedName)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricLime,
                                    selectedTextColor = ElectricLime,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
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
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricLime,
                                    selectedTextColor = ElectricLime,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    HookLensTopBar(
                        profile = currentProfile,
                        userPhotoUrl = photoUrl,
                        onOpenAccountSheet = { showAccountSheet = true }
                    )

                    if (showBanner) {
                        AppUpdateBanner(
                            updateState = effectiveUpdateState,
                            onStartUpdate = performUpdateAction,
                            onInstallDownloaded = { updateController.completeFlexibleUpdate() },
                            onDismiss = {
                                val v = (effectiveUpdateState as? AppUpdateUiState.Available)?.versionName
                                if (v != null) viewModel.dismissUpdateBanner(v)
                            }
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (selectedTab) {
                            StudioTab.STUDIO -> StudioScreen(
                                profile = currentProfile,
                                apiKeyState = apiKeyState,
                                selectedPhotoUri = selectedPhotoUri,
                                useSamplePhoto = useSamplePhoto,
                                productHint = productHint,
                                analysisRunState = analysisRunState,
                                activeAnalysis = activeAnalysis,
                                mp3State = mp3State,
                                isPlayingMp3 = isPlayingMp3,
                                onOpenApiKeyDialog = { showApiKeyDialog = true },
                                onPhotoSelected = { uri -> viewModel.onPhotoSelected(context, uri) },
                                onUseSamplePhoto = { viewModel.loadSampleProductPhoto(context) },
                                onClearPhoto = viewModel::clearSelectedPhoto,
                                onProductHintChanged = viewModel::updateProductHint,
                                onAnalyzeClicked = { viewModel.analyzeCurrentPhoto { showApiKeyDialog = true } },
                                onStartNewAnalysis = viewModel::startNewAnalysis,
                                onOpenDemoClicked = viewModel::openDemoForActive,
                                onPlayMp3Toggle = { viewModel.togglePreviewMp3Playback(context) },
                                onDownloadMp3 = triggerDownloadMp3,
                                onCopiedNotice = { msg ->
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )

                            StudioTab.DEMO -> DemoPreviewScreen(
                                activeAnalysis = activeAnalysis,
                                selectedPhotoUri = selectedPhotoUri,
                                useSamplePhoto = useSamplePhoto,
                                mp3State = mp3State,
                                isPlayingMp3 = isPlayingMp3,
                                onGoToStudio = { viewModel.selectTab(StudioTab.STUDIO) },
                                onPlayMp3Toggle = { viewModel.togglePreviewMp3Playback(context) },
                                onDownloadMp3 = triggerDownloadMp3
                            )

                            StudioTab.HISTORY -> HistoryScreen(
                                analysesState = analysesState,
                                onOpenAnalysis = viewModel::openAnalysisFromHistory,
                                onDeleteAnalysis = viewModel::deleteHistoryItem
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: StudioTab, selected: Boolean) = when (tab) {
    StudioTab.STUDIO -> if (selected) HookLensIcons.AutoAwesome else HookLensIcons.AutoAwesomeOutlined
    StudioTab.DEMO -> if (selected) HookLensIcons.PlayCircle else HookLensIcons.PlayCircleOutlined
    StudioTab.HISTORY -> HookLensIcons.History
}
