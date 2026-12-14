package com.aura.director.ui

import android.app.Application
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.camera.core.ImageProxy
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aura.director.ai.AiCinematographerEngine
import com.aura.director.audio.AudioMeterMonitor
import com.aura.director.audio.VoiceCoach
import com.aura.director.camera.CameraController
import com.aura.director.camera.FrameAnalyzer
import com.aura.director.data.AnamorphicRatio
import com.aura.director.data.AntibandingMode
import com.aura.director.data.AspectGuide
import com.aura.director.data.CameraMode
import com.aura.director.data.CameraUiState
import com.aura.director.data.CinemaSlate
import com.aura.director.data.CoachFocusMode
import com.aura.director.data.ColorGradeState
import com.aura.director.data.FlashOption
import com.aura.director.data.FocusPeakingColor
import com.aura.director.data.LiveExposureTelemetry
import com.aura.director.data.LutProfile
import com.aura.director.data.SecureKeyStore
import com.aura.director.data.ShutterUnit
import com.aura.director.data.StabilizationMode
import com.aura.director.data.VideoBitrateOption
import com.aura.director.data.VideoCodecProfile
import com.aura.director.data.VideoResolution
import com.aura.director.data.WbPreset
import com.aura.director.sensor.HorizonSensor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToInt

class CameraViewModel(application: Application) : AndroidViewModel(application) {
    val cameraController = CameraController(application)
    val horizonSensor = HorizonSensor(application)
    private val voiceCoach = VoiceCoach(application)
    private val audioMonitor = AudioMeterMonitor()
    private val aiEngine = AiCinematographerEngine(application)
    private val keyStore = SecureKeyStore(application)

    private val _uiState = MutableStateFlow(
        CameraUiState(
            aiEngineLabel = aiEngine.detectEngineLabel(keyStore.getModelId()),
            hasApiKey = keyStore.getApiKey().isNotBlank()
        )
    )
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val lastAiAnalysisMs = AtomicLong(0L)
    private val lastAssistFrameMs = AtomicLong(0L)
    private val manualScanRequested = AtomicBoolean(false)
    private val aiInFlight = AtomicBoolean(false)

    @Volatile private var lastAnalyzedSignature: IntArray? = null
    @Volatile private var lastAnalyzedRollDeg: Float = 0f
    @Volatile private var lastAnalyzedCoachMode: CoachFocusMode = CoachFocusMode.FULL

    private var activeAiJob: Job? = null
    private var recordTimerJob: Job? = null
    private var rackFocusJob: Job? = null
    private var telemetryLoopJob: Job? = null
    private var focusReticleJob: Job? = null
    private var recordingStartMs: Long = 0L

    init {
        refreshMediaClips()
        startSystemTelemetryLoop()
    }

    private fun startSystemTelemetryLoop() {
        telemetryLoopJob?.cancel()
        telemetryLoopJob = viewModelScope.launch {
            var tick = 0
            while (true) {
                val s = _uiState.value
                val fps = s.targetFps.coerceAtLeast(24)
                val tc = if (s.isRecording) {
                    val elapsedMs = (System.currentTimeMillis() - recordingStartMs).coerceAtLeast(0L)
                    val totalSec = elapsedMs / 1000L
                    val hrs = totalSec / 3600L
                    val mins = (totalSec % 3600L) / 60L
                    val secs = totalSec % 60L
                    val frames = ((elapsedMs % 1000L) * fps / 1000L).toInt().coerceIn(0, fps - 1)
                    String.format(Locale.US, "%02d:%02d:%02d:%02d", hrs, mins, secs, frames)
                } else {
                    val cal = Calendar.getInstance()
                    val frames = (cal.get(Calendar.MILLISECOND) * fps / 1000).coerceIn(0, fps - 1)
                    String.format(
                        Locale.US,
                        "%02d:%02d:%02d:%02d",
                        cal.get(Calendar.HOUR_OF_DAY),
                        cal.get(Calendar.MINUTE),
                        cal.get(Calendar.SECOND),
                        frames
                    )
                }

                if (tick % 20 == 0) {
                    val battery = readBatteryPercent()
                    val freeGb = readFreeStorageGb()
                    _uiState.update { it.copy(timecodeText = tc, batteryPercent = battery, freeStorageGb = freeGb) }
                } else {
                    _uiState.update { it.copy(timecodeText = tc) }
                }
                tick++
                delay(120L)
            }
        }
    }

    fun startStandbyAudioMeter() {
        if (!_uiState.value.isRecording && _uiState.value.showAudioMeter) {
            audioMonitor.start(viewModelScope) { db ->
                if (!_uiState.value.isRecording) {
                    _uiState.update { it.copy(audioLevelDb = db) }
                }
            }
        }
    }

    fun stopStandbyAudioMeter() {
        audioMonitor.stop()
    }

    fun onTelemetryUpdate(telemetry: LiveExposureTelemetry) {
        _uiState.update { state ->
            state.copy(
                telemetry = telemetry,
                manualIso = if (!state.isManualExposure) telemetry.liveIso else state.manualIso
            )
        }
    }

    fun onZoomRangeReady(minZ: Float, maxZ: Float, currentZ: Float) {
        _uiState.update {
            it.copy(
                minZoomRatio = minZ,
                maxZoomRatio = maxZ.coerceAtMost(20f),
                zoomRatio = currentZ
            )
        }
    }

    fun onBindWarning(msg: String?) {
        if (msg != null) _uiState.update { it.copy(errorMessage = msg) }
    }

    fun setZoom(ratio: Float) {
        val applied = cameraController.setZoomRatio(ratio)
        _uiState.update { it.copy(zoomRatio = applied) }
    }

    fun onPinchZoom(zoomFactor: Float) {
        setZoom(_uiState.value.zoomRatio * zoomFactor)
    }

    fun toggleZoomSlider() = _uiState.update { it.copy(showZoomSlider = !it.showZoomSlider) }

    fun showTapFocusReticle(x: Float, y: Float) {
        _uiState.update { it.copy(tapFocusPoint = x to y) }
        focusReticleJob?.cancel()
        focusReticleJob = viewModelScope.launch {
            delay(1600L)
            _uiState.update { it.copy(tapFocusPoint = null) }
        }
    }

    fun onFrameAvailable(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        val s = _uiState.value

        val needAssist = ((s.showHistogram && s.isTopDrawerExpanded) || s.showZebras || s.showFocusPeaking || s.showFalseColor) &&
            (now - lastAssistFrameMs.get() >= 150L)

        val isManualAi = manualScanRequested.compareAndSet(true, false)
        val isAutoCheckDue = s.isAutoCoachEnabled && !s.isRecording && (now - lastAiAnalysisMs.get() >= 3500L)

        if (!needAssist && !isManualAi && !isAutoCheckDue) {
            imageProxy.close()
            return
        }

        val rotation = imageProxy.imageInfo.rotationDegrees
        val bitmap = runCatching { imageProxy.toBitmap() }.also { imageProxy.close() }.getOrNull() ?: return

        if (needAssist) {
            lastAssistFrameMs.set(now)
            val assist = runCatching {
                FrameAnalyzer.analyze(
                    rawBitmap = bitmap,
                    rotationDegrees = rotation,
                    computeHistogram = s.showHistogram && s.isTopDrawerExpanded,
                    showFalseColor = s.showFalseColor,
                    showZebras = s.showZebras,
                    zebraThresholdPercent = s.zebraThreshold,
                    showFocusPeaking = s.showFocusPeaking,
                    peakingColor = s.focusPeakingColor
                )
            }.getOrNull()

            if (assist != null) {
                _uiState.update {
                    it.copy(
                        histogram = if (s.showHistogram) assist.histogram else it.histogram,
                        assistOverlayBitmap = assist.overlayBitmap
                    )
                }
            }
        }

        if (isManualAi || isAutoCheckDue) {
            val signature = FrameAnalyzer.computeSceneSignature(bitmap)
            val rollDeg = horizonSensor.state.value.rollDegrees
            val pixelDelta = FrameAnalyzer.meanSignatureDelta(lastAnalyzedSignature, signature)
            val rollDelta = abs(rollDeg - lastAnalyzedRollDeg)
            val modeChanged = s.coachMode != lastAnalyzedCoachMode

            if (!isManualAi && !modeChanged && s.directorCue != null && pixelDelta < 11.5f && rollDelta < 5.0f) {
                lastAiAnalysisMs.set(now)
                if (!s.isSceneStableLock) {
                    _uiState.update { it.copy(isSceneStableLock = true) }
                }
                bitmap.recycle()
                return
            }

            if (isManualAi && aiInFlight.get()) {
                activeAiJob?.cancel()
                aiInFlight.set(false)
            }

            if (aiInFlight.compareAndSet(false, true)) {
                lastAiAnalysisMs.set(now)
                lastAnalyzedSignature = signature
                lastAnalyzedRollDeg = rollDeg
                lastAnalyzedCoachMode = s.coachMode

                val jpegBytes = runCatching { aiEngine.bitmapToJpegBytes(bitmap, rotation, 720) }.getOrNull()
                bitmap.recycle()
                if (jpegBytes == null) {
                    aiInFlight.set(false)
                    return
                }

                val currentMode = s.mode
                val currentCoachMode = s.coachMode
                val isLand = s.isLandscapeLocked || horizonSensor.state.value.isLandscape
                val liveTelemetry = cameraController.latestTelemetry
                val prevCue = if (modeChanged) null else s.directorCue

                activeAiJob = viewModelScope.launch {
                    _uiState.update {
                        it.copy(
                            isAnalyzing = true,
                            isSceneStableLock = false,
                            isDirectorCardCollapsed = false,
                            errorMessage = null
                        )
                    }
                    val result = aiEngine.analyzeFrame(
                        jpegBytes = jpegBytes,
                        apiKey = keyStore.getApiKey(),
                        modelId = keyStore.getModelId(),
                        mode = currentMode,
                        coachMode = currentCoachMode,
                        isLandscape = isLand,
                        horizonRollDeg = rollDeg,
                        telemetry = liveTelemetry,
                        targetFps = s.targetFps,
                        previousCue = prevCue
                    )
                    result.onSuccess { cue ->
                        _uiState.update {
                            it.copy(
                                directorCue = cue,
                                isAnalyzing = false,
                                isSceneStableLock = false,
                                errorMessage = null
                            )
                        }
                        if (_uiState.value.isVoiceCoachEnabled && !_uiState.value.isRecording) {
                            val spoken = buildString {
                                append(cue.angleAction)
                                if (currentMode == CameraMode.VIDEO && cue.recommendedSettings.videoMotion.isNotBlank()) {
                                    append(". ")
                                    append(cue.recommendedSettings.videoMotion)
                                }
                            }
                            voiceCoach.speakCue(spoken, force = isManualAi)
                        }
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(isAnalyzing = false, errorMessage = err.message ?: "AI analysis failed")
                        }
                    }
                    aiInFlight.set(false)
                }
                return
            }
        }
        bitmap.recycle()
    }

    fun requestManualScan() {
        _uiState.update {
            it.copy(
                isAnalyzing = true,
                isDirectorCardCollapsed = false,
                isSceneStableLock = false,
                errorMessage = null
            )
        }
        manualScanRequested.set(true)
    }

    fun setCoachMode(mode: CoachFocusMode) {
        _uiState.update { it.copy(coachMode = mode, isSceneStableLock = false) }
        if (_uiState.value.isAutoCoachEnabled || _uiState.value.directorCue != null) {
            requestManualScan()
        }
    }

    fun toggleLandscapeLock() {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(isLandscapeLocked = !it.isLandscapeLocked) }
    }

    fun toggleTopDrawer() = _uiState.update { it.copy(isTopDrawerExpanded = !it.isTopDrawerExpanded) }
    fun toggleDirectorCardCollapsed() = _uiState.update { it.copy(isDirectorCardCollapsed = !it.isDirectorCardCollapsed) }
    fun dismissDirectorCue() = _uiState.update { it.copy(directorCue = null, errorMessage = null, isSceneStableLock = false) }

    fun toggleColorTray() = _uiState.update {
        it.copy(
            isColorTrayExpanded = !it.isColorTrayExpanded,
            isProTrayExpanded = if (!it.isColorTrayExpanded) false else it.isProTrayExpanded
        )
    }

    fun selectLut(lut: LutProfile) = _uiState.update { it.copy(colorGrade = it.colorGrade.copy(lut = lut)) }
    fun setLutIntensity(v: Float) = _uiState.update { it.copy(colorGrade = it.colorGrade.copy(intensity = v)) }
    fun setColorContrast(v: Float) = _uiState.update { it.copy(colorGrade = it.colorGrade.copy(contrast = v)) }
    fun setColorSaturation(v: Float) = _uiState.update { it.copy(colorGrade = it.colorGrade.copy(saturation = v)) }
    fun setColorWarmth(v: Float) = _uiState.update { it.copy(colorGrade = it.colorGrade.copy(warmth = v)) }
    fun setColorFade(v: Float) = _uiState.update { it.copy(colorGrade = it.colorGrade.copy(fade = v)) }
    fun resetColorGrade() = _uiState.update { it.copy(colorGrade = ColorGradeState()) }

    fun applyAiRecommendedSettings() {
        val settings = _uiState.value.directorCue?.recommendedSettings ?: return
        val status = cameraController.applyAiSettingsSafe(settings)

        val matchedLut = LutProfile.entries.firstOrNull {
            settings.recommendedLut.isNotBlank() &&
                (it.label.equals(settings.recommendedLut, ignoreCase = true) ||
                    settings.recommendedLut.contains(it.label, ignoreCase = true))
        }

        _uiState.update { state ->
            state.copy(
                isManualExposure = false,
                colorGrade = if (matchedLut != null && state.coachMode == CoachFocusMode.COLOR) {
                    state.colorGrade.copy(lut = matchedLut)
                } else state.colorGrade,
                settingsAppliedBanner = if (matchedLut != null && state.coachMode == CoachFocusMode.COLOR) {
                    "$status • LUT ${matchedLut.label}"
                } else status,
                canUndoAiSettings = true
            )
        }
        viewModelScope.launch {
            delay(4000L)
            _uiState.update { it.copy(settingsAppliedBanner = null) }
        }
    }

    fun lockCinema180Shutter() {
        val s = _uiState.value
        val denom = ((s.targetFps * 360f) / s.shutterAngleDeg.coerceIn(11f, 360f)).roundToInt().coerceIn(24, 2000)
        val matchedIso = cameraController.computeMatchedIsoForShutter(denom, s.manualEv)
        _uiState.update {
            it.copy(
                isManualExposure = true,
                manualShutterDenom = denom,
                manualIso = matchedIso,
                settingsAppliedBanner = "180° Lock: 1/${denom}s • ISO $matchedIso"
            )
        }
        pushManualControls()
        viewModelScope.launch {
            delay(3200L)
            _uiState.update { it.copy(settingsAppliedBanner = null) }
        }
    }

    fun setMode(mode: CameraMode) {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(mode = mode, errorMessage = null) }
    }

    fun toggleCameraFacing() {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera, zoomRatio = 1.0f) }
    }

    fun cycleFlash() {
        val next = when (_uiState.value.flashOption) {
            FlashOption.OFF -> FlashOption.AUTO
            FlashOption.AUTO -> FlashOption.ON
            FlashOption.ON -> FlashOption.OFF
        }
        _uiState.update { it.copy(flashOption = next) }
        cameraController.updateFlash(next)
    }

    fun toggleAeAfLock() {
        val next = !_uiState.value.isAeAfLocked
        _uiState.update { it.copy(isAeAfLocked = next) }
        cameraController.setAeAfLock(next)
    }

    fun setResolution(res: VideoResolution) {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(resolution = res) }
    }

    fun setTargetFps(fps: Int) {
        if (_uiState.value.isRecording) return
        val newShutter = ((fps * 360f) / _uiState.value.shutterAngleDeg).roundToInt().coerceIn(24, 2000)
        _uiState.update { it.copy(targetFps = fps, manualShutterDenom = newShutter) }
    }

    fun setCodecProfile(codec: VideoCodecProfile) {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(codecProfile = codec) }
    }

    fun setBitrateOption(bitrate: VideoBitrateOption) {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(bitrateOption = bitrate) }
    }

    fun setShutterUnit(unit: ShutterUnit) = _uiState.update { it.copy(shutterUnit = unit) }
    fun setShutterAngle(angle: Float) {
        val denom = ((_uiState.value.targetFps * 360f) / angle.coerceIn(11f, 360f)).roundToInt().coerceIn(24, 4000)
        val matchedIso = cameraController.computeMatchedIsoForShutter(denom, _uiState.value.manualEv)
        _uiState.update {
            it.copy(
                shutterAngleDeg = angle,
                manualShutterDenom = denom,
                manualIso = if (it.isManualExposure) it.manualIso else matchedIso,
                isManualExposure = true
            )
        }
        pushManualControls()
    }

    fun setStabilization(mode: StabilizationMode) {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(stabilization = mode) }
    }

    fun setAntibanding(mode: AntibandingMode) = _uiState.update { it.copy(antibanding = mode) }
    fun setAnamorphic(ratio: AnamorphicRatio) = _uiState.update { it.copy(anamorphicRatio = ratio) }
    fun toggleLockWbOnRecord() = _uiState.update { it.copy(lockWbOnRecord = !it.lockWbOnRecord) }
    fun toggleRecordAudio() = _uiState.update { it.copy(recordAudioEnabled = !it.recordAudioEnabled) }
    fun toggleVolumeTriggersRecord() = _uiState.update { it.copy(volumeTriggersRecord = !it.volumeTriggersRecord) }

    fun toggleGrid() = _uiState.update { it.copy(showGrid = !it.showGrid) }
    fun toggleCrosshair() = _uiState.update { it.copy(showCenterCrosshair = !it.showCenterCrosshair) }
    fun toggleSafeArea() = _uiState.update { it.copy(showSafeArea = !it.showSafeArea) }
    fun toggleHorizon() = _uiState.update { it.copy(showHorizon = !it.showHorizon) }
    fun setAspectGuide(guide: AspectGuide) = _uiState.update { it.copy(aspectGuide = guide) }
    fun setGuideOpacity(alpha: Float) = _uiState.update { it.copy(guideOpacity = alpha) }
    fun toggleHistogram() = _uiState.update { it.copy(showHistogram = !it.showHistogram) }
    fun toggleHistogramExpanded() = _uiState.update { it.copy(isHistogramExpanded = !it.isHistogramExpanded) }
    fun toggleAudioMeter() {
        _uiState.update { it.copy(showAudioMeter = !it.showAudioMeter) }
        if (_uiState.value.showAudioMeter) startStandbyAudioMeter() else stopStandbyAudioMeter()
    }
    fun toggleZebras() = _uiState.update { it.copy(showZebras = !it.showZebras) }
    fun setZebraThreshold(pct: Int) = _uiState.update { it.copy(zebraThreshold = pct) }
    fun toggleFocusPeaking() = _uiState.update { it.copy(showFocusPeaking = !it.showFocusPeaking) }
    fun setFocusPeakingColor(color: FocusPeakingColor) = _uiState.update { it.copy(focusPeakingColor = color) }
    fun toggleFalseColor() = _uiState.update { it.copy(showFalseColor = !it.showFalseColor) }
    fun setHudHidden(hidden: Boolean) = _uiState.update { it.copy(isHudHidden = hidden) }
    fun toggleScreenDim() = _uiState.update { it.copy(isScreenDimmed = !it.isScreenDimmed) }
    fun dismissScreenDim() = _uiState.update { it.copy(isScreenDimmed = false) }

    fun toggleAutoCoach() {
        val next = !_uiState.value.isAutoCoachEnabled
        lastAnalyzedSignature = null
        _uiState.update { it.copy(isAutoCoachEnabled = next, isSceneStableLock = false) }
        if (next) requestManualScan()
    }

    fun toggleVoiceCoach() {
        _uiState.update { state ->
            val next = !state.isVoiceCoachEnabled
            if (!next) voiceCoach.stop()
            state.copy(isVoiceCoachEnabled = next)
        }
    }

    fun toggleProTray() = _uiState.update {
        it.copy(
            isProTrayExpanded = !it.isProTrayExpanded,
            isColorTrayExpanded = if (!it.isProTrayExpanded) false else it.isColorTrayExpanded
        )
    }

    fun updateManualEv(ev: Float) {
        _uiState.update { it.copy(manualEv = ev, isManualExposure = false) }
        pushManualControls()
    }

    fun updateManualIso(iso: Int) {
        _uiState.update { it.copy(manualIso = iso, isManualExposure = true) }
        pushManualControls()
    }

    fun updateManualShutter(denom: Int) {
        val angle = ((_uiState.value.targetFps * 360f) / denom.coerceAtLeast(15)).coerceIn(1f, 360f)
        _uiState.update { it.copy(manualShutterDenom = denom, shutterAngleDeg = angle, isManualExposure = true) }
        pushManualControls()
    }

    fun setWbPreset(preset: WbPreset) {
        _uiState.update { it.copy(wbPreset = preset, manualKelvin = preset.kelvin) }
        pushManualControls()
    }

    fun updateManualKelvin(kelvin: Int) {
        _uiState.update { it.copy(wbPreset = WbPreset.CUSTOM, manualKelvin = kelvin) }
        pushManualControls()
    }

    fun updateManualTint(tint: Int) {
        _uiState.update { it.copy(wbPreset = WbPreset.CUSTOM, manualTint = tint) }
        pushManualControls()
    }

    fun updateManualFocus(normalized: Float) {
        rackFocusJob?.cancel()
        _uiState.update { it.copy(manualFocusNormalized = normalized) }
        pushManualControls()
    }

    fun saveRackFocusPreset(slot: Int) {
        val current = _uiState.value.manualFocusNormalized
        _uiState.update {
            when (slot) {
                1 -> it.copy(rackFocusA = current)
                2 -> it.copy(rackFocusB = current)
                else -> it.copy(rackFocusC = current)
            }
        }
    }

    fun pullRackFocusTo(slot: Int) {
        val target = when (slot) {
            1 -> _uiState.value.rackFocusA
            2 -> _uiState.value.rackFocusB
            else -> _uiState.value.rackFocusC
        } ?: return

        rackFocusJob?.cancel()
        rackFocusJob = viewModelScope.launch {
            val start = _uiState.value.manualFocusNormalized
            val duration = _uiState.value.rackFocusDurationMs.coerceIn(400L, 4000L)
            val steps = (duration / 25L).toInt().coerceAtLeast(10)
            for (i in 1..steps) {
                val t = i.toFloat() / steps
                val eased = if (t < 0.5f) 4 * t * t * t else 1 - (-2 * t + 2) * (-2 * t + 2) * (-2 * t + 2) / 2
                val v = start + (target - start) * eased
                _uiState.update { it.copy(manualFocusNormalized = v) }
                pushManualControls()
                delay(25L)
            }
        }
    }

    fun setRackFocusDuration(ms: Long) = _uiState.update { it.copy(rackFocusDurationMs = ms) }

    fun resetManualControls() {
        rackFocusJob?.cancel()
        _uiState.update {
            it.copy(
                isManualExposure = false,
                isAeAfLocked = false,
                manualEv = 0f,
                wbPreset = WbPreset.AUTO,
                manualKelvin = 5600,
                manualTint = 0,
                manualFocusNormalized = 0f,
                canUndoAiSettings = false
            )
        }
        cameraController.resetToAuto()
    }

    private fun pushManualControls() {
        val s = _uiState.value
        cameraController.applyManualProControls(
            useManualExposure = s.isManualExposure,
            ev = s.manualEv,
            iso = s.manualIso,
            shutterDenom = s.manualShutterDenom,
            wbPreset = s.wbPreset,
            kelvin = s.manualKelvin,
            tint = s.manualTint,
            focusNormalized = s.manualFocusNormalized
        )
    }

    fun updateSlate(slate: CinemaSlate) = _uiState.update { it.copy(slate = slate) }

    fun onShutterClicked() {
        val s = _uiState.value
        if (s.mode == CameraMode.PHOTO) {
            cameraController.takePhoto(
                slate = s.slate,
                colorGrade = s.colorGrade,
                onSaved = { uri ->
                    _uiState.update {
                        it.copy(
                            latestMediaUri = uri,
                            slate = it.slate.copy(take = it.slate.take + 1),
                            settingsAppliedBanner = if (s.colorGrade.isActive) {
                                "Saved Photo (${s.colorGrade.lut.label})"
                            } else "Saved Photo (${s.slate.filePrefix()})"
                        )
                    }
                    refreshMediaClips()
                    viewModelScope.launch {
                        delay(2000L)
                        _uiState.update { it.copy(settingsAppliedBanner = null) }
                    }
                },
                onError = { msg -> _uiState.update { it.copy(errorMessage = msg) } }
            )
        } else {
            if (!s.isRecording) {
                voiceCoach.stop()
                audioMonitor.stop()
            }
            cameraController.toggleVideoRecording(
                slate = s.slate,
                withAudio = s.recordAudioEnabled,
                lockWbOnRecord = s.lockWbOnRecord,
                onStarted = {
                    recordingStartMs = System.currentTimeMillis()
                    _uiState.update { it.copy(isRecording = true, recordingSeconds = 0L, errorMessage = null) }
                    recordTimerJob?.cancel()
                    recordTimerJob = viewModelScope.launch {
                        while (true) {
                            delay(1000L)
                            _uiState.update { it.copy(recordingSeconds = it.recordingSeconds + 1L) }
                        }
                    }
                },
                onAudioDb = { db -> _uiState.update { it.copy(audioLevelDb = db) } },
                onFinalized = { uri ->
                    recordTimerJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isRecording = false,
                            isScreenDimmed = false,
                            recordingSeconds = 0L,
                            latestMediaUri = uri ?: it.latestMediaUri,
                            slate = it.slate.copy(take = it.slate.take + 1),
                            settingsAppliedBanner = "Clip Saved • Take ${it.slate.take}"
                        )
                    }
                    refreshMediaClips()
                    startStandbyAudioMeter()
                    viewModelScope.launch {
                        delay(2400L)
                        _uiState.update { it.copy(settingsAppliedBanner = null) }
                    }
                },
                onError = { msg ->
                    recordTimerJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isRecording = false,
                            isScreenDimmed = false,
                            recordingSeconds = 0L,
                            errorMessage = msg
                        )
                    }
                    startStandbyAudioMeter()
                }
            )
        }
    }

    fun saveApiConfig(key: String, modelId: String) {
        keyStore.saveApiKey(key)
        keyStore.saveModelId(modelId)
        _uiState.update {
            it.copy(
                hasApiKey = key.isNotBlank(),
                aiEngineLabel = aiEngine.detectEngineLabel(keyStore.getModelId()),
                errorMessage = null
            )
        }
    }

    fun currentApiKey(): String = keyStore.getApiKey()
    fun currentModelId(): String = keyStore.getModelId()

    fun refreshMediaClips() {
        viewModelScope.launch {
            val clips = cameraController.queryRecentClips(24)
            _uiState.update {
                it.copy(
                    recentClips = clips,
                    latestMediaUri = clips.firstOrNull()?.uri ?: it.latestMediaUri
                )
            }
        }
    }

    private fun readBatteryPercent(): Int {
        val intent = getApplication<Application>().registerReceiver(null, IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) ((level * 100) / scale) else 100
    }

    private fun readFreeStorageGb(): Float {
        return runCatching {
            val stat = StatFs(Environment.getExternalStorageDirectory().path)
            val bytes = stat.availableBlocksLong * stat.blockSizeLong
            bytes / (1024f * 1024f * 1024f)
        }.getOrDefault(0f)
    }

    override fun onCleared() {
        super.onCleared()
        audioMonitor.stop()
        voiceCoach.shutdown()
        horizonSensor.stop()
        cameraController.release()
    }
}
