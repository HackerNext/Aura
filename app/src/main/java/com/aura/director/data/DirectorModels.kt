package com.aura.director.data

import android.net.Uri
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class CameraMode { PHOTO, VIDEO }

enum class FlashOption { OFF, ON, AUTO }

@Serializable
data class RecommendedSettings(
    val iso: String = "AUTO",
    val shutter: String = "AUTO",
    val ev: String = "0.0",
    val wb: String = "AUTO",
    @SerialName("video_motion") val videoMotion: String = ""
)

@Serializable
data class DirectorCue(
    @SerialName("angle_action") val angleAction: String = "",
    @SerialName("composition_note") val compositionNote: String = "",
    @SerialName("lighting_note") val lightingNote: String = "",
    @SerialName("recommended_settings") val recommendedSettings: RecommendedSettings = RecommendedSettings()
)

data class CameraUiState(
    val mode: CameraMode = CameraMode.PHOTO,
    val isFrontCamera: Boolean = false,
    val flashOption: FlashOption = FlashOption.OFF,
    val showGrid: Boolean = true,
    val showHorizon: Boolean = true,
    val isAutoCoachEnabled: Boolean = false,
    val isVoiceCoachEnabled: Boolean = true,
    val isAnalyzing: Boolean = false,
    val isRecording: Boolean = false,
    val recordingSeconds: Long = 0L,
    val latestMediaUri: Uri? = null,
    val directorCue: DirectorCue? = null,
    val settingsAppliedBanner: String? = null,
    val errorMessage: String? = null,
    val aiEngineLabel: String = "Gemini 2.5 Flash",
    val hasApiKey: Boolean = false,
    // Collapsible Pro Manual Controls
    val isProTrayExpanded: Boolean = false,
    val isManualExposure: Boolean = false,
    val manualEv: Float = 0f,
    val manualIso: Int = 200,
    val manualShutterDenom: Int = 125,
    val manualFocusNormalized: Float = 0f
)
