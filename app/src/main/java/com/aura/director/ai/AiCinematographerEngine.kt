package com.aura.director.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Base64
import com.aura.director.data.CameraMode
import com.aura.director.data.CoachFocusMode
import com.aura.director.data.DirectorCue
import com.aura.director.data.LiveExposureTelemetry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

class AiCinematographerEngine(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun detectEngineLabel(modelId: String): String {
        val hasAiCore = runCatching {
            context.packageManager.getPackageInfo("com.google.android.aicore", 0)
            true
        }.getOrDefault(false)
        val pretty = modelId.replace("-", " ").replaceFirstChar { it.uppercase() }
        return if (hasAiCore) "$pretty • AI Core" else pretty
    }

    fun bitmapToJpegBytes(rawBitmap: Bitmap, rotationDegrees: Int, maxWidth: Int = 720): ByteArray {
        val rotated = if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
        } else {
            rawBitmap
        }

        val scaled = if (rotated.width > maxWidth) {
            val ratio = maxWidth.toFloat() / rotated.width
            val targetH = (rotated.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rotated, maxWidth, targetH, true).also {
                if (rotated !== rawBitmap) rotated.recycle()
            }
        } else {
            rotated
        }

        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 74, stream)
        if (scaled !== rawBitmap) scaled.recycle()
        return stream.toByteArray()
    }

    suspend fun analyzeFrame(
        jpegBytes: ByteArray,
        apiKey: String,
        modelId: String,
        mode: CameraMode,
        coachMode: CoachFocusMode,
        isLandscape: Boolean,
        horizonRollDeg: Float,
        telemetry: LiveExposureTelemetry,
        targetFps: Int,
        previousCue: DirectorCue?
    ): Result<DirectorCue> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Add your Gemini API key in Settings (⚙) to enable AI Direction.")
            )
        }

        val orientationLabel = if (isLandscape) "Landscape" else "Portrait"
        val horizonStatus = if (abs(horizonRollDeg) < 2.5f) {
            "LEVEL (${String.format(Locale.US, "%.1f", horizonRollDeg)}° — DO NOT ask to level horizon)"
        } else {
            "Tilted ${String.format(Locale.US, "%.1f", horizonRollDeg)}°"
        }

        val liveShutterDenom = if (telemetry.liveShutterNs > 0L) {
            (1_000_000_000.0 / telemetry.liveShutterNs).roundToInt().coerceAtLeast(1)
        } else 60

        val prevContext = if (previousCue != null) {
            "PREVIOUS ADVICE GIVEN FOR THIS SHOT: Action='${previousCue.angleAction}', " +
                "Composition='${previousCue.compositionNote}', Lighting='${previousCue.lightingNote}'. " +
                "CONSISTENCY RULE: Stay consistent! Do NOT contradict yourself or randomly invent opposite instructions if the scene is essentially the same. " +
                "If the shot already looks good, tell the shooter to hold steady and record."
        } else ""

        val motionSpec = if (mode == CameraMode.VIDEO) "Concrete camera motion cue" else ""

        val prompt = """
            You are AURA, a calm, consistent, decisive cinema director coaching a smartphone shooter.
            ACTIVE COACH MODE: ${coachMode.badge}
            MODE FOCUS: ${coachMode.directive}

            LIVE CAMERA TELEMETRY:
            - Capture Mode: ${mode.name} (${targetFps}fps)
            - Orientation: $orientationLabel
            - Gyroscope Horizon: $horizonStatus
            - Actual Sensor Exposure: ISO ${telemetry.liveIso}, Shutter 1/${liveShutterDenom}s
            $prevContext

            EXPOSURE RULES:
            - Keep EV subtle between "-0.7" and "+0.7", or "0.0" if well exposed.
            - NEVER suggest ISO 100 when live sensor ISO > 400 (indoor scenes will turn black). Use "AUTO" unless fine-tuning near ${telemetry.liveIso}.
            - For recommended_lut, pick ONE best match from: "ZEISS Natural", "ZEISS Cine", "Leica Authentic", "Leica Vibrant", "Hasselblad Film", "Kodak 2383", "Fuji Eterna", "Leica Mono", "AURA Flat Log".

            Return STRICT JSON only:
            {
              "angle_action": "Primary actionable cue for ${coachMode.badge} (max 12 words)",
              "composition_note": "Specific supporting visual reason (max 16 words)",
              "lighting_note": "Lighting/exposure or color adjustment (max 14 words)",
              "recommended_settings": {
                "iso": "AUTO or near ${telemetry.liveIso}",
                "shutter": "AUTO or 1/${targetFps * 2}",
                "ev": "-0.7 to +0.7",
                "wb": "AUTO | DAYLIGHT | CLOUDY | SHADE | TUNGSTEN | FLUORESCENT",
                "video_motion": "$motionSpec",
                "recommended_lut": "One LUT name from list above"
              }
            }
        """.trimIndent()

        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)
        val requestPayload = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", prompt) })
                        add(buildJsonObject {
                            put("inline_data", buildJsonObject {
                                put("mime_type", "image/jpeg")
                                put("data", base64Image)
                            })
                        })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("temperature", 0.12)
                put("responseMimeType", "application/json")
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(requestPayload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Gemini API (${response.code}): ${rawBody.take(150)}")
                }
                val root = json.parseToJsonElement(rawBody).jsonObject
                val text = root["candidates"]?.jsonArray
                    ?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray
                    ?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content
                    ?: error("Empty AI response")

                val cleaned = text.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                json.decodeFromString<DirectorCue>(cleaned)
            }
        }
    }
}
