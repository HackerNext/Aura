package com.aura.director.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aura.director.ui.components.ApiKeySettingsSheet
import com.aura.director.ui.components.BottomControlDeck
import com.aura.director.ui.components.GyroHorizonOverlay
import com.aura.director.ui.components.LiveDirectorHudCard
import com.aura.director.ui.components.PermissionsOnboardingCard
import com.aura.director.ui.components.RuleOfThirdsOverlay
import com.aura.director.ui.components.TopFloatingPillBar
import com.aura.director.ui.theme.AuraTokens

@Composable
fun AuraCameraScreen(vm: CameraViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val horizonState by vm.horizonSensor.state.collectAsStateWithLifecycle()
    var showSettingsSheet by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_IMAGES)
                add(Manifest.permission.READ_MEDIA_VIDEO)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.toTypedArray()
    }

    var permissionsGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results[Manifest.permission.CAMERA] == true &&
            results[Manifest.permission.RECORD_AUDIO] == true
        if (permissionsGranted) vm.refreshLatestMedia()
    }

    DisposableEffect(permissionsGranted) {
        if (permissionsGranted) vm.horizonSensor.start()
        onDispose { vm.horizonSensor.stop() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AuraTokens.Obsidian)
    ) {
        if (!permissionsGranted) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                PermissionsOnboardingCard(onGrantPermissions = { launcher.launch(requiredPermissions) })
            }
            return@Box
        }

        val previewView = remember {
            PreviewView(context).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        }

        LaunchedEffect(uiState.mode, uiState.isFrontCamera) {
            vm.cameraController.bind(
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                mode = uiState.mode,
                isFrontCamera = uiState.isFrontCamera,
                flashOption = uiState.flashOption,
                onFrame = vm::onFrameAvailable
            )
        }

        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        vm.cameraController.tapToFocus(previewView, offset.x, offset.y)
                    }
                }
        )

        RuleOfThirdsOverlay(visible = uiState.showGrid)
        GyroHorizonOverlay(visible = uiState.showHorizon, horizon = horizonState)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TopFloatingPillBar(
                state = uiState,
                onToggleGrid = vm::toggleGrid,
                onToggleHorizon = vm::toggleHorizon,
                onToggleAutoCoach = vm::toggleAutoCoach,
                onToggleVoiceCoach = vm::toggleVoiceCoach,
                onCycleFlash = vm::cycleFlash,
                onFlipCamera = vm::toggleCameraFacing,
                onOpenSettings = { showSettingsSheet = true }
            )
            Spacer(Modifier.height(10.dp))
            LiveDirectorHudCard(
                cue = uiState.directorCue,
                isAnalyzing = uiState.isAnalyzing,
                errorMessage = uiState.errorMessage,
                engineLabel = uiState.aiEngineLabel
            )
        }

        BottomControlDeck(
            state = uiState,
            onApplyAiSettings = vm::applyAiRecommendedSettings,
            onToggleProTray = vm::toggleProTray,
            onManualEvChange = vm::updateManualEv,
            onManualIsoChange = vm::updateManualIso,
            onManualShutterChange = vm::updateManualShutter,
            onManualFocusChange = vm::updateManualFocus,
            onResetManual = vm::resetManualControls,
            onSelectMode = vm::setMode,
            onShutter = vm::onShutterClicked,
            onScanScene = vm::requestManualScan,
            onOpenGallery = { uri: Uri? ->
                val intent = if (uri != null) {
                    Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    Intent(Intent.ACTION_VIEW, android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
                }
                runCatching { context.startActivity(intent) }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 18.dp)
        )

        if (showSettingsSheet) {
            ApiKeySettingsSheet(
                initialKey = vm.currentApiKey(),
                engineLabel = uiState.aiEngineLabel,
                onSave = vm::saveApiKey,
                onDismiss = { showSettingsSheet = false }
            )
        }
    }
}
