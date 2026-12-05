package com.aura.director.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aura.director.ui.components.AspectRatioFrameGuideOverlay
import com.aura.director.ui.components.AssistPixelOverlay
import com.aura.director.ui.components.BottomControlDeck
import com.aura.director.ui.components.CinemaScreenGuidesOverlay
import com.aura.director.ui.components.CinemaSettingsSheet
import com.aura.director.ui.components.CinemaSlateSheet
import com.aura.director.ui.components.CinemaStatusTopBar
import com.aura.director.ui.components.FalseColorLegendBar
import com.aura.director.ui.components.GyroHorizonOverlay
import com.aura.director.ui.components.LiveAudioVuMeter
import com.aura.director.ui.components.LiveDirectorHudCard
import com.aura.director.ui.components.LiveHistogramWidget
import com.aura.director.ui.components.MediaClipsSheet
import com.aura.director.ui.components.MonitoringToolsSheet
import com.aura.director.ui.components.PermissionsOnboardingCard
import com.aura.director.ui.components.QuickActionPillBar
import com.aura.director.ui.components.TapFocusReticleOverlay
import com.aura.director.ui.theme.AuraTokens

@Composable
fun AuraCameraScreen(vm: CameraViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by vm.uiState.collectAsStateWithLifecycle()
    val horizonState by vm.horizonSensor.state.collectAsStateWithLifecycle()

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showGuidesSheet by remember { mutableStateOf(false) }
    var showSlateSheet by remember { mutableStateOf(false) }
    var showMediaSheet by remember { mutableStateOf(false) }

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
        if (permissionsGranted) {
            vm.refreshMediaClips()
            vm.startStandbyAudioMeter()
        }
    }

    DisposableEffect(permissionsGranted) {
        if (permissionsGranted) {
            vm.horizonSensor.start()
            vm.startStandbyAudioMeter()
        }
        onDispose {
            vm.horizonSensor.stop()
            vm.stopStandbyAudioMeter()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(AuraTokens.Obsidian)) {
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

        LaunchedEffect(
            uiState.mode,
            uiState.isFrontCamera,
            uiState.resolution,
            uiState.targetFps,
            uiState.stabilization,
            uiState.antibanding
        ) {
            vm.cameraController.bind(
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                mode = uiState.mode,
                isFrontCamera = uiState.isFrontCamera,
                flashOption = uiState.flashOption,
                resolution = uiState.resolution,
                targetFps = uiState.targetFps,
                stabilization = uiState.stabilization,
                antibanding = uiState.antibanding,
                onZoomRangeReady = vm::onZoomRangeReady,
                onTelemetry = vm::onTelemetryUpdate,
                onBindWarning = vm::onBindWarning,
                onFrame = vm::onFrameAvailable
            )
        }

        // Full-bleed CameraX Viewfinder with Pinch-to-Zoom, Tap-to-Focus, Swipe HUD Hide, & Anamorphic De-Squeeze
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = uiState.anamorphicRatio.scaleX }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) vm.onPinchZoom(zoom)
                    }
                }
                .pointerInput(uiState.isAeAfLocked) {
                    detectTapGestures(
                        onTap = { offset ->
                            vm.showTapFocusReticle(offset.x, offset.y)
                            vm.cameraController.tapToFocus(previewView, offset.x, offset.y, uiState.isAeAfLocked)
                        },
                        onDoubleTap = {
                            if (uiState.isRecording) vm.toggleScreenDim()
                            else vm.setHudHidden(!uiState.isHudHidden)
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, dragAmount ->
                        if (dragAmount > 28f) vm.setHudHidden(true)
                        else if (dragAmount < -28f) vm.setHudHidden(false)
                    }
                }
        )

        // Real-time Pixel Assist Overlays (Zebras / Focus Peaking / False Color)
        AssistPixelOverlay(bitmap = uiState.assistOverlayBitmap)

        // Aspect Ratio Frame Guide Matte (2.39:1, 16:9, etc.)
        AspectRatioFrameGuideOverlay(guide = uiState.aspectGuide, opacity = uiState.guideOpacity)

        // Screen Guides + Horizon + Tap Focus Reticle
        CinemaScreenGuidesOverlay(
            showGrid = uiState.showGrid,
            showCrosshair = uiState.showCenterCrosshair,
            showSafeArea = uiState.showSafeArea
        )
        GyroHorizonOverlay(visible = uiState.showHorizon, horizon = horizonState)
        TapFocusReticleOverlay(point = uiState.tapFocusPoint, isLocked = uiState.isAeAfLocked)

        // Top HUD (Blackmagic Status Strip + Quick Controls + Histogram/VU + AI Director Card)
        AnimatedVisibility(
            visible = !uiState.isHudHidden,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                CinemaStatusTopBar(
                    state = uiState,
                    onTapFps = { showSettingsSheet = true },
                    onTapShutterLock = vm::lockCinema180Shutter,
                    onTapPro = vm::toggleProTray,
                    onOpenSlate = { showSlateSheet = true }
                )

                QuickActionPillBar(
                    state = uiState,
                    onToggleAutoCoach = vm::toggleAutoCoach,
                    onToggleVoiceCoach = vm::toggleVoiceCoach,
                    onToggleAeAfLock = vm::toggleAeAfLock,
                    onOpenGuidesSheet = { showGuidesSheet = true },
                    onCycleFlash = vm::cycleFlash,
                    onFlipCamera = vm::toggleCameraFacing,
                    onOpenSettings = { showSettingsSheet = true }
                )

                // Live Histogram + Audio VU Meter side-by-side
                if (uiState.showHistogram || uiState.showAudioMeter) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (uiState.showHistogram) {
                            LiveHistogramWidget(
                                data = uiState.histogram,
                                expanded = uiState.isHistogramExpanded,
                                onToggleExpand = vm::toggleHistogramExpanded
                            )
                        } else {
                            Spacer(Modifier.height(1.dp))
                        }

                        if (uiState.showAudioMeter) {
                            LiveAudioVuMeter(levelDb = uiState.audioLevelDb)
                        }
                    }
                }

                if (uiState.showFalseColor) {
                    FalseColorLegendBar()
                }

                LiveDirectorHudCard(
                    cue = uiState.directorCue,
                    isAnalyzing = uiState.isAnalyzing,
                    errorMessage = uiState.errorMessage,
                    engineLabel = uiState.aiEngineLabel
                )
            }
        }

        // Fixed-Bottom Control Deck (Pinned cleanly — never shifts off-screen!)
        AnimatedVisibility(
            visible = !uiState.isHudHidden,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 14.dp)
        ) {
            BottomControlDeck(
                state = uiState,
                onApplyAiSettings = vm::applyAiRecommendedSettings,
                onLock180Shutter = vm::lockCinema180Shutter,
                onUndoAiSettings = vm::resetManualControls,
                onToggleProTray = vm::toggleProTray,
                onManualEvChange = vm::updateManualEv,
                onManualIsoChange = vm::updateManualIso,
                onManualShutterChange = vm::updateManualShutter,
                onShutterAngleChange = vm::setShutterAngle,
                onWbPresetSelect = vm::setWbPreset,
                onManualKelvinChange = vm::updateManualKelvin,
                onManualTintChange = vm::updateManualTint,
                onManualFocusChange = vm::updateManualFocus,
                onSaveRackPreset = vm::saveRackFocusPreset,
                onPullRackPreset = vm::pullRackFocusTo,
                onResetManual = vm::resetManualControls,
                onSelectZoom = vm::setZoom,
                onToggleZoomSlider = vm::toggleZoomSlider,
                onSelectMode = vm::setMode,
                onShutter = vm::onShutterClicked,
                onScanScene = vm::requestManualScan,
                onOpenGallery = {
                    vm.refreshMediaClips()
                    showMediaSheet = true
                }
            )
        }

        // Battery-Saver Dim Overlay while Recording (double-tap while recording to activate)
        if (uiState.isScreenDimmed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { vm.dismissScreenDim() },
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "● REC ${uiState.timecodeText}",
                        color = AuraTokens.RecordCrimson,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text("Tap anywhere to wake screen", color = AuraTokens.MutedInk, fontSize = 12.sp)
                }
            }
        }

        // Bottom Sheets
        if (showGuidesSheet) {
            MonitoringToolsSheet(
                state = uiState,
                onToggleZebras = vm::toggleZebras,
                onZebraThreshold = vm::setZebraThreshold,
                onTogglePeaking = vm::toggleFocusPeaking,
                onPeakingColor = vm::setFocusPeakingColor,
                onToggleFalseColor = vm::toggleFalseColor,
                onToggleHistogram = vm::toggleHistogram,
                onToggleAudioMeter = vm::toggleAudioMeter,
                onToggleGrid = vm::toggleGrid,
                onToggleCrosshair = vm::toggleCrosshair,
                onToggleSafeArea = vm::toggleSafeArea,
                onToggleHorizon = vm::toggleHorizon,
                onAspectGuide = vm::setAspectGuide,
                onGuideOpacity = vm::setGuideOpacity,
                onAnamorphic = vm::setAnamorphic,
                onDismiss = { showGuidesSheet = false }
            )
        }

        if (showSettingsSheet) {
            CinemaSettingsSheet(
                state = uiState,
                initialKey = vm.currentApiKey(),
                initialModel = vm.currentModelId(),
                onSelectResolution = vm::setResolution,
                onSelectFps = vm::setTargetFps,
                onSelectShutterUnit = vm::setShutterUnit,
                onSelectStabilization = vm::setStabilization,
                onSelectAntibanding = vm::setAntibanding,
                onRackDuration = vm::setRackFocusDuration,
                onToggleLockWb = vm::toggleLockWbOnRecord,
                onToggleAudio = vm::toggleRecordAudio,
                onToggleVolumeTrigger = vm::toggleVolumeTriggersRecord,
                onSaveApi = vm::saveApiConfig,
                onDismiss = { showSettingsSheet = false }
            )
        }

        if (showSlateSheet) {
            CinemaSlateSheet(
                slate = uiState.slate,
                onUpdate = vm::updateSlate,
                onDismiss = { showSlateSheet = false }
            )
        }

        if (showMediaSheet) {
            MediaClipsSheet(
                clips = uiState.recentClips,
                onOpenClip = { clip ->
                    val mime = if (clip.isVideo) "video/*" else "image/*"
                    val intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(clip.uri, mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    runCatching { context.startActivity(intent) }
                },
                onDismiss = { showMediaSheet = false }
            )
        }
    }
}
