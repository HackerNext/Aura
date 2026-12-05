package com.aura.director.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Base64
import androidx.camera.core.ImageProxy
import com.aura.director.data.CameraMode
import com.aura.director.data.DirectorCue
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
import java.util.concurrent.TimeUnit

class AiCinematographerEngine(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun detectEngineLabel(): String {
        val hasAiCore = runCatching {
            context.packageManager.getPackageInfo("com.google.android.aicore", 0)
            true
        }.getOrDefault(false)
        return if (hasAiCore) "Gemini Nano Ready • Cloud Vision" else "Gemini 3.5 Flash Lite Vision"
    }

    fun imageProxyToJpegBytes(imageProxy: ImageProxy, maxWidth: Int = 768): ByteArray {
        val rawBitmap = imageProxy.toBitmap()
        val rotation = imageProxy.imageInfo.rotationDegrees.toFloat()

        val rotated = if (rotation != 0f) {
            val matrix = Matrix().apply { postRotate(rotation) }
            Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                .also { rawBitmap.recycle() }
        } else {
            rawBitmap
        }

        val scaled = if (rotated.width > maxWidth) {
            val ratio = maxWidth.toFloat() / rotated.width
            val targetH = (rotated.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(rotated, maxWidth, targetH, true)
                .also { rotated.recycle() }
        } else {
            rotated
        }

        val stream = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 76, stream)
        scaled.recycle()
        return stream.toByteArray()
    }

    suspend fun analyzeFrame(
        jpegBytes: ByteArray,
        apiKey: String,
        mode: CameraMode,
        isLandscape: Boolean
    ): Result<DirectorCue> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Add a Gemini API key in Settings (⚙) to enable live direction.")
            )
        }

        val orientationLabel = if (isLandscape) "Landscape" else "Portrait"
        val videoDirective = if (mode == CameraMode.VIDEO) {
            "Mode is VIDEO: populate recommended_settings.video_motion with a concrete cinematic camera movement (e.g. 'Slow forward walk along road', '3s static hold then slow pan right', 'Lock AE/AF at 30fps')."
        } else {
            "Mode is PHOTO: leave recommended_settings.video_motion empty."
        }

        val prompt = """
            You are AURA, an elite real-time cinematographer coaching a smartphone shooter.
            Current orientation: $orientationLabel. Active mode: ${mode.name}.
            $videoDirective
            Inspect this live camera frame and return STRICT JSON only with keys:
            - angle_action: exact physical movement (e.g., "Step 2 paces left • Tilt up 5° • Rotate Landscape"). Max 12 words.
            - composition_note: why that framing works (leading lines, foreground depth, rule of thirds, headroom). Max 18 words.
            - lighting_note: lighting diagnosis and exact exposure fix. Max 16 words.
            - recommended_settings: object with:
              - iso: numeric string like "100", "200", "400", or "AUTO"
              - shutter: fraction string like "1/60", "1/250", "1/1000", or "AUTO"
              - ev: exposure compensation string like "-0.7", "0.0", "+0.3"
              - wb: one of "AUTO", "DAYLIGHT", "CLOUDY", "SHADE", "TUNGSTEN", "FLUORESCENT"
              - video_motion: string (empty in PHOTO mode)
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
                put("temperature", 0.25)
                put("responseMimeType", "application/json")
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(requestPayload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    error("Gemini API error (${response.code}): ${rawBody.take(140)}")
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
