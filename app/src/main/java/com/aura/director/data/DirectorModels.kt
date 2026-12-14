package com.aura.director.data

import android.graphics.Bitmap
import android.net.Uri
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class CameraMode { PHOTO, VIDEO }
enum class FlashOption { OFF, ON, AUTO }
enum class VideoResolution(val label: String) { UHD_4K("4K"), FHD_1080("1080p"), HD_720("720p") }
enum class StabilizationMode(val label: String) { OFF("OFF"), STANDARD("EIS"), OPTICAL("OIS") }
enum class AntibandingMode(val label: String) { HZ_50("50Hz"), HZ_60("60Hz"), AUTO("AUTO") }
enum class ShutterUnit(val label: String) { ANGLE("ANGLE °"), SPEED("SPEED 1/s") }
enum class FocusPeakingColor(val label: String) { RED("RED"), GREEN("GREEN"), CYAN("CYAN"), WHITE("WHITE") }

enum class CoachFocusMode(val label: String, val badge: String, val directive: String) {
    FULL(
        "ALL",
        "FULL DIRECTOR",
        "Give balanced cinematography coaching covering framing angle, composition, lighting, and camera motion."
    ),
    LIGHTING(
        "LIGHTING",
        "LIGHTING COACH",
        "Focus 100% on lighting quality, key/fill direction, highlight clipping, shadows, backlight control, EV and white balance."
    ),
    FRAMING(
        "DIRECTION",
        "SHOT DIRECTION",
        "Focus 100% on shot composition, camera height, lens distance, rule of thirds, leading lines, headroom, and foreground depth."
    ),
    MOVEMENT(
        "MOVEMENT",
        "CAMERA MOTION",
        "Focus 100% on physical camera choreography: push-in, pull-back, parallax orbit, pan speed, tilt pacing, and hold timing."
    ),
    COLOR(
        "COLOR/LUT",
        "COLOR & LUT",
        "Focus 100% on scene color harmony, white balance warmth/coolness, and recommend which flagship LUT (ZEISS Natural, ZEISS Cine, Leica Authentic, Leica Vibrant, Hasselblad Film, Kodak 2383, Fuji Eterna, Leica Mono, or AURA Flat Log) matches this scene best."
    ),
    PORTRAIT(
        "PORTRAIT",
        "SUBJECT & DEPTH",
        "Focus 100% on subject framing, eye-line level, focal length/zoom compression, skin-tone exposure, and background separation."
    )
}

enum class VideoCodecProfile(val label: String, val shortLabel: String) {
    H264_SDR("H.264 / AVC (Universal SDR)", "H.264"),
    H265_HLG10("H.265 / HEVC (10-bit HLG HDR)", "HEVC 10b")
}

enum class VideoBitrateOption(val label: String, val bps: Int) {
    AUTO("Auto", 0),
    MBPS_15("15 Mbps", 15_000_000),
    MBPS_30("30 Mbps", 30_000_000),
    MBPS_50("50 Mbps", 50_000_000),
    MBPS_80("80 Mbps", 80_000_000),
    MBPS_100("100 Mbps", 100_000_000)
}

enum class LutProfile(val label: String, val brandTag: String) {
    NONE("Standard", "OFF"),
    ZEISS_NATURAL("ZEISS Natural", "ZEISS"),
    ZEISS_CINE("ZEISS Cine", "ZEISS"),
    LEICA_AUTHENTIC("Leica Authentic", "LEICA"),
    LEICA_VIBRANT("Leica Vibrant", "LEICA"),
    HASSELBLAD_XPAN("Hasselblad Film", "HASS"),
    KODAK_2383("Kodak 2383", "FILM"),
    FUJI_ETERNA("Fuji Eterna", "FILM"),
    LEICA_MONO("Leica Mono", "B&W"),
    AURA_LOG("AURA Flat Log", "LOG")
}

data class ColorGradeState(
    val lut: LutProfile = LutProfile.NONE,
    val intensity: Float = 0.85f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val fade: Float = 0f
) {
    val isActive: Boolean
        get() = lut != LutProfile.NONE ||
            contrast != 0f || saturation != 0f || warmth != 0f || fade != 0f
}

enum class AnamorphicRatio(val label: String, val scaleX: Float) {
    NONE("1.0x", 1.0f),
    X133("1.33x", 1.33f),
    X155("1.55x", 1.55f)
}

enum class AspectGuide(val label: String, val ratio: Float?) {
    OFF("OFF", null),
    SCOPE_239("2.39:1", 2.39f),
    SCOPE_235("2.35:1", 2.35f),
    FLAT_185("1.85:1", 1.85f),
    WIDE_16_9("16:9", 16f / 9f),
    CLASSIC_4_3("4:3", 4f / 3f),
    SOCIAL_4_5("4:5", 4f / 5f),
    SQUARE_1_1("1:1", 1f),
    VERTICAL_9_16("9:16", 9f / 16f)
}

enum class WbPreset(val label: String, val kelvin: Int) {
    AUTO("AUTO", 5600),
    DAYLIGHT("DAY", 5600),
    CLOUDY("CLD", 6500),
    SHADE("SHD", 7500),
    TUNGSTEN("TNG", 3200),
    FLUORESCENT("FLR", 4200),
    CUSTOM("KELVIN", 5200)
}

@Serializable
data class RecommendedSettings(
    val iso: String = "AUTO",
    val shutter: String = "AUTO",
    val ev: String = "0.0",
    val wb: String = "AUTO",
    @SerialName("video_motion") val videoMotion: String = "",
    @SerialName("recommended_lut") val recommendedLut: String = ""
)

@Serializable
data class DirectorCue(
    @SerialName("angle_action") val angleAction: String = "",
    @SerialName("composition_note") val compositionNote: String = "",
    @SerialName("lighting_note") val lightingNote: String = "",
    @SerialName("recommended_settings") val recommendedSettings: RecommendedSettings = RecommendedSettings()
)

data class LiveExposureTelemetry(
    val liveIso: Int = 200,
    val liveShutterNs: Long = 16_666_666L,
    val minIso: Int = 50,
    val maxIso: Int = 3200,
    val minShutterNs: Long = 250_000L,
    val maxShutterNs: Long = 250_000_000L,
    val minFocusDiopter: Float = 10f
)

data class HistogramData(
    val red: FloatArray = FloatArray(32),
    val green: FloatArray = FloatArray(32),
    val blue: FloatArray = FloatArray(32),
    val luma: FloatArray = FloatArray(32),
    val isHighlightClipped: Boolean = false,
    val isShadowClipped: Boolean = false
)

data class CinemaSlate(
    val production: String = "AURA_PROD",
    val reel: Int = 1,
    val scene: String = "01A",
    val take: Int = 1,
    val interior: Boolean = true,
    val dayTime: Boolean = true,
    val director: String = "",
    val operator: String = "",
    val goodTake: Boolean = false
) {
    fun filePrefix(): String {
        val ie = if (interior) "INT" else "EXT"
        val dn = if (dayTime) "DAY" else "NGT"
        return "AURA_R%02d_S%s_T%02d_%s_%s".format(reel, scene.ifBlank { "01" }, take, ie, dn)
    }
}

data class MediaClipItem(
    val uri: Uri,
    val name: String,
    val isVideo: Boolean,
    val durationMs: Long,
    val sizeBytes: Long
)

data class CameraUiState(
    val mode: CameraMode = CameraMode.VIDEO,
    val isFrontCamera: Boolean = false,
    val isLandscapeLocked: Boolean = false,
    val flashOption: FlashOption = FlashOption.OFF,

    val resolution: VideoResolution = VideoResolution.FHD_1080,
    val targetFps: Int = 30,
    val codecProfile: VideoCodecProfile = VideoCodecProfile.H264_SDR,
    val bitrateOption: VideoBitrateOption = VideoBitrateOption.MBPS_30,
    val shutterUnit: ShutterUnit = ShutterUnit.ANGLE,
    val shutterAngleDeg: Float = 180f,
    val stabilization: StabilizationMode = StabilizationMode.STANDARD,
    val antibanding: AntibandingMode = AntibandingMode.HZ_50,
    val lockWbOnRecord: Boolean = true,
    val recordAudioEnabled: Boolean = true,
    val volumeTriggersRecord: Boolean = true,
    val anamorphicRatio: AnamorphicRatio = AnamorphicRatio.NONE,

    val colorGrade: ColorGradeState = ColorGradeState(),
    val isColorTrayExpanded: Boolean = false,

    val zoomRatio: Float = 1.0f,
    val minZoomRatio: Float = 1.0f,
    val maxZoomRatio: Float = 8.0f,
    val showZoomSlider: Boolean = false,

    val telemetry: LiveExposureTelemetry = LiveExposureTelemetry(),
    val isProTrayExpanded: Boolean = false,
    val isManualExposure: Boolean = false,
    val isAeAfLocked: Boolean = false,
    val manualEv: Float = 0f,
    val manualIso: Int = 200,
    val manualShutterDenom: Int = 60,
    val wbPreset: WbPreset = WbPreset.AUTO,
    val manualKelvin: Int = 5600,
    val manualTint: Int = 0,
    val manualFocusNormalized: Float = 0f,
    val rackFocusA: Float? = null,
    val rackFocusB: Float? = null,
    val rackFocusC: Float? = null,
    val rackFocusDurationMs: Long = 1500L,

    val isTopDrawerExpanded: Boolean = false,
    val isDirectorCardCollapsed: Boolean = false,
    val showGrid: Boolean = true,
    val showCenterCrosshair: Boolean = false,
    val showSafeArea: Boolean = false,
    val showHorizon: Boolean = true,
    val aspectGuide: AspectGuide = AspectGuide.OFF,
    val guideOpacity: Float = 0.55f,
    val showHistogram: Boolean = true,
    val isHistogramExpanded: Boolean = false,
    val showAudioMeter: Boolean = true,
    val showZebras: Boolean = false,
    val zebraThreshold: Int = 90,
    val showFocusPeaking: Boolean = false,
    val focusPeakingColor: FocusPeakingColor = FocusPeakingColor.CYAN,
    val showFalseColor: Boolean = false,
    val isHudHidden: Boolean = false,
    val isScreenDimmed: Boolean = false,

    val histogram: HistogramData = HistogramData(),
    val assistOverlayBitmap: Bitmap? = null,
    val audioLevelDb: Float = -48f,
    val batteryPercent: Int = 100,
    val freeStorageGb: Float = 0f,
    val timecodeText: String = "00:00:00:00",
    val tapFocusPoint: Pair<Float, Float>? = null,

    val isRecording: Boolean = false,
    val recordingSeconds: Long = 0L,
    val latestMediaUri: Uri? = null,
    val recentClips: List<MediaClipItem> = emptyList(),
    val slate: CinemaSlate = CinemaSlate(),

    val coachMode: CoachFocusMode = CoachFocusMode.FULL,
    val isAutoCoachEnabled: Boolean = false,
    val isSceneStableLock: Boolean = false,
    val isVoiceCoachEnabled: Boolean = false,
    val isAnalyzing: Boolean = false,
    val directorCue: DirectorCue? = null,
    val settingsAppliedBanner: String? = null,
    val canUndoAiSettings: Boolean = false,
    val errorMessage: String? = null,
    val aiEngineLabel: String = "Gemini 3.5 Flash-Lite",
    val hasApiKey: Boolean = false
)
