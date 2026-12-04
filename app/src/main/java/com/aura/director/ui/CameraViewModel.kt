package com.aura.director.ui

import android.app.Application
import android.net.Uri
import androidx.camera.core.ImageProxy
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.aura.director.ai.AiCinematographerEngine
import com.aura.director.audio.VoiceCoach
import com.aura.director.camera.CameraController
import com.aura.director.data.CameraMode
import com.aura.director.data.CameraUiState
import com.aura.director.data.FlashOption
import com.aura.director.data.SecureKeyStore
import com.aura.director.sensor.HorizonSensor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

class CameraViewModel(application: Application) : AndroidViewModel(application) {
    val cameraController = CameraController(application)
    val horizonSensor = HorizonSensor(application)
    private val voiceCoach = VoiceCoach(application)
    private val aiEngine = AiCinematographerEngine(application)
    private val keyStore = SecureKeyStore(application)

    private val _uiState = MutableStateFlow(
        CameraUiState(
            aiEngineLabel = aiEngine.detectEngineLabel(),
            hasApiKey = keyStore.getApiKey().isNotBlank()
        )
    )
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val lastAnalysisTimeMs = AtomicLong(0L)
    private val manualScanRequested = AtomicBoolean(false)
    private val analysisInFlight = AtomicBoolean(false)
    private var timerJob: Job? = null

    init {
        refreshLatestMedia()
    }

    fun onFrameAvailable(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        val isManual = manualScanRequested.compareAndSet(true, false)
        val isAutoDue = _uiState.value.isAutoCoachEnabled && (now - lastAnalysisTimeMs.get() >= 2000L)

        if ((!isManual && !isAutoDue) || !analysisInFlight.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        lastAnalysisTimeMs.set(now)
        val jpegBytes = runCatching { aiEngine.imageProxyToJpegBytes(imageProxy, 768) }
            .also { imageProxy.close() }
            .getOrElse {
                analysisInFlight.set(false)
                return
            }

        val currentMode = _uiState.value.mode
        val isLandscape = horizonSensor.state.value.isLandscape

        viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true, errorMessage = null) }
            val result = aiEngine.analyzeFrame(
                jpegBytes = jpegBytes,
                apiKey = keyStore.getApiKey(),
                mode = currentMode,
                isLandscape = isLandscape
            )
            result.onSuccess { cue ->
                _uiState.update {
                    it.copy(
                        directorCue = cue,
                        isAnalyzing = false,
                        errorMessage = null
                    )
                }
                if (_uiState.value.isVoiceCoachEnabled) {
                    val spoken = buildString {
                        append(cue.angleAction)
                        if (currentMode == CameraMode.VIDEO && cue.recommendedSettings.videoMotion.isNotBlank()) {
                            append(". ")
                            append(cue.recommendedSettings.videoMotion)
                        }
                    }
                    voiceCoach.speakCue(spoken, force = isManual)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isAnalyzing = false,
                        errorMessage = err.message ?: "Analysis failed"
                    )
                }
            }
            analysisInFlight.set(false)
        }
    }

    fun requestManualScan() {
        manualScanRequested.set(true)
    }

    fun setMode(mode: CameraMode) {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(mode = mode) }
    }

    fun toggleCameraFacing() {
        if (_uiState.value.isRecording) return
        _uiState.update { it.copy(isFrontCamera = !it.isFrontCamera) }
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

    fun toggleGrid() = _uiState.update { it.copy(showGrid = !it.showGrid) }
    fun toggleHorizon() = _uiState.update { it.copy(showHorizon = !it.showHorizon) }
    fun toggleAutoCoach() = _uiState.update { it.copy(isAutoCoachEnabled = !it.isAutoCoachEnabled) }

    fun toggleVoiceCoach() {
        _uiState.update { state ->
            val next = !state.isVoiceCoachEnabled
            if (!next) voiceCoach.stop()
            state.copy(isVoiceCoachEnabled = next)
        }
    }

    fun toggleProTray() = _uiState.update { it.copy(isProTrayExpanded = !it.isProTrayExpanded) }

    fun updateManualEv(ev: Float) {
        _uiState.update { it.copy(manualEv = ev, isManualExposure = false) }
        pushManualControls()
    }

    fun updateManualIso(iso: Int) {
        _uiState.update { it.copy(manualIso = iso, isManualExposure = true) }
        pushManualControls()
    }

    fun updateManualShutter(denom: Int) {
        _uiState.update { it.copy(manualShutterDenom = denom, isManualExposure = true) }
        pushManualControls()
    }

    fun updateManualFocus(normalized: Float) {
        _uiState.update { it.copy(manualFocusNormalized = normalized) }
        pushManualControls()
    }

    fun resetManualControls() {
        _uiState.update {
            it.copy(
                isManualExposure = false,
                manualEv = 0f,
                manualIso = 200,
                manualShutterDenom = 125,
                manualFocusNormalized = 0f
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
            focusNormalized = s.manualFocusNormalized
        )
    }

    fun applyAiRecommendedSettings() {
        val settings = _uiState.value.directorCue?.recommendedSettings ?: return
        val status = cameraController.applyAiSettings(settings)
        _uiState.update { it.copy(settingsAppliedBanner = status) }
        viewModelScope.launch {
            delay(2800L)
            _uiState.update { it.copy(settingsAppliedBanner = null) }
        }
    }

    fun onShutterClicked() {
        if (_uiState.value.mode == CameraMode.PHOTO) {
            cameraController.takePhoto(
                onSaved = { uri -> _uiState.update { it.copy(latestMediaUri = uri) } },
                onError = { msg -> _uiState.update { it.copy(errorMessage = msg) } }
            )
        } else {
            cameraController.toggleVideoRecording(
                onStarted = {
                    _uiState.update { it.copy(isRecording = true, recordingSeconds = 0L) }
                    timerJob?.cancel()
                    timerJob = viewModelScope.launch {
                        while (true) {
                            delay(1000L)
                            _uiState.update { it.copy(recordingSeconds = it.recordingSeconds + 1L) }
                        }
                    }
                },
                onFinalized = { uri ->
                    timerJob?.cancel()
                    _uiState.update {
                        it.copy(
                            isRecording = false,
                            recordingSeconds = 0L,
                            latestMediaUri = uri ?: it.latestMediaUri
                        )
                    }
                },
                onError = { msg ->
                    timerJob?.cancel()
                    _uiState.update { it.copy(isRecording = false, recordingSeconds = 0L, errorMessage = msg) }
                }
            )
        }
    }

    fun saveApiKey(key: String) {
        keyStore.saveApiKey(key)
        _uiState.update { it.copy(hasApiKey = key.isNotBlank(), errorMessage = null) }
    }

    fun currentApiKey(): String = keyStore.getApiKey()

    fun refreshLatestMedia() {
        val uri: Uri? = cameraController.queryLatestMediaUri()
        _uiState.update { it.copy(latestMediaUri = uri) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceCoach.shutdown()
        horizonSensor.stop()
        cameraController.release()
    }
}
