package com.aura.director.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.RggbChannelVector
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import android.util.Size
import android.view.Surface
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.DynamicRange
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.AudioStats
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.aura.director.data.AntibandingMode
import com.aura.director.data.CameraMode
import com.aura.director.data.CinemaSlate
import com.aura.director.data.ColorGradeState
import com.aura.director.data.FlashOption
import com.aura.director.data.LiveExposureTelemetry
import com.aura.director.data.MediaClipItem
import com.aura.director.data.RecommendedSettings
import com.aura.director.data.StabilizationMode
import com.aura.director.data.VideoBitrateOption
import com.aura.director.data.VideoCodecProfile
import com.aura.director.data.VideoResolution
import com.aura.director.data.WbPreset
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

class CameraController(private val context: Context) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val ioExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    @Volatile
    var latestTelemetry = LiveExposureTelemetry()
        private set

    private var onTelemetryUpdated: ((LiveExposureTelemetry) -> Unit)? = null
    private var lastTelemetryDispatchMs = 0L

    @OptIn(ExperimentalCamera2Interop::class)
    fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        isFrontCamera: Boolean,
        isLandscape: Boolean,
        flashOption: FlashOption,
        resolution: VideoResolution,
        targetFps: Int,
        codecProfile: VideoCodecProfile,
        bitrateOption: VideoBitrateOption,
        stabilization: StabilizationMode,
        antibanding: AntibandingMode,
        onZoomRangeReady: (minZoom: Float, maxZoom: Float, currentZoom: Float) -> Unit,
        onTelemetry: (LiveExposureTelemetry) -> Unit,
        onBindWarning: (String?) -> Unit,
        onFrame: (ImageProxy) -> Unit
    ) {
        onTelemetryUpdated = onTelemetry
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = runCatching { future.get() }.getOrElse {
                onBindWarning("Camera init failed: ${it.message}")
                return@addListener
            }
            cameraProvider = provider
            provider.unbindAll()

            val selector = if (isFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            val targetRotation = if (isLandscape) Surface.ROTATION_90 else Surface.ROTATION_0

            val previewBuilder = Preview.Builder().setTargetRotation(targetRotation)
            Camera2Interop.Extender(previewBuilder).setSessionCaptureCallback(
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        session: CameraCaptureSession,
                        request: CaptureRequest,
                        result: TotalCaptureResult
                    ) {
                        val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                        val expNs = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                        val now = System.currentTimeMillis()
                        if (iso != null && expNs != null && now - lastTelemetryDispatchMs > 250L) {
                            lastTelemetryDispatchMs = now
                            val updated = latestTelemetry.copy(liveIso = iso, liveShutterNs = expNs)
                            latestTelemetry = updated
                            onTelemetryUpdated?.invoke(updated)
                        }
                    }
                }
            )
            val preview = previewBuilder.build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            val analysis = ImageAnalysis.Builder()
                .setTargetRotation(targetRotation)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(640, 480),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        ).build()
                )
                .build()
                .also { it.setAnalyzer(analysisExecutor, onFrame) }

            val boundCamera: Camera? = if (mode == CameraMode.PHOTO) {
                val capture = ImageCapture.Builder()
                    .setTargetRotation(targetRotation)
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(flashOption.toCameraX())
                    .build()
                imageCapture = capture
                videoCapture = null
                runCatching {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis, capture)
                }.getOrElse {
                    provider.unbindAll()
                    runCatching { provider.bindToLifecycle(lifecycleOwner, selector, preview, capture) }.getOrNull()
                }
            } else {
                val desiredQuality = when (resolution) {
                    VideoResolution.UHD_4K -> Quality.UHD
                    VideoResolution.FHD_1080 -> Quality.FHD
                    VideoResolution.HD_720 -> Quality.HD
                }
                val qualitySelector = QualitySelector.from(
                    desiredQuality,
                    FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)
                )
                val recorderBuilder = Recorder.Builder()
                    .setQualitySelector(qualitySelector)
                if (bitrateOption.bps > 0) {
                    recorderBuilder.setTargetVideoEncodingBitRate(bitrateOption.bps)
                }
                val recorder = recorderBuilder.build()

                val vBuilder = VideoCapture.Builder(recorder)
                    .setTargetRotation(targetRotation)
                    .setVideoStabilizationEnabled(stabilization == StabilizationMode.STANDARD)
                if (codecProfile == VideoCodecProfile.H265_HLG10) {
                    runCatching { vBuilder.setDynamicRange(DynamicRange.HLG_10_BIT) }
                } else {
                    runCatching { vBuilder.setDynamicRange(DynamicRange.SDR) }
                }
                runCatching { vBuilder.setTargetFrameRate(Range(targetFps, targetFps)) }

                val vCapture = vBuilder.build()
                videoCapture = vCapture
                imageCapture = null

                val primaryBind = runCatching {
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis, vCapture)
                }
                if (primaryBind.isSuccess) {
                    onBindWarning(null)
                    primaryBind.getOrNull()
                } else {
                    provider.unbindAll()
                    val fallbackRecBuilder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.from(Quality.FHD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
                        )
                    if (bitrateOption.bps > 0) {
                        fallbackRecBuilder.setTargetVideoEncodingBitRate(bitrateOption.bps)
                    }
                    val fallbackVideo = VideoCapture.Builder(fallbackRecBuilder.build())
                        .setTargetRotation(targetRotation)
                        .build()
                    videoCapture = fallbackVideo
                    onBindWarning("Switched to SDR 1080p stream for device compatibility")
                    runCatching {
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis, fallbackVideo)
                    }.getOrElse {
                        provider.unbindAll()
                        runCatching { provider.bindToLifecycle(lifecycleOwner, selector, preview, fallbackVideo) }.getOrNull()
                    }
                }
            }

            camera = boundCamera
            boundCamera?.let { cam ->
                readHardwareRanges(cam)
                applyCinemaHardwareOptions(cam, targetFps, stabilization, antibanding)
                val zState = cam.cameraInfo.zoomState.value
                onZoomRangeReady(
                    zState?.minZoomRatio ?: 1.0f,
                    zState?.maxZoomRatio ?: 8.0f,
                    zState?.zoomRatio ?: 1.0f
                )
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun readHardwareRanges(cam: Camera) {
        runCatching {
            val c2Info = Camera2CameraInfo.from(cam.cameraInfo)
            val isoRange = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
            val expRange = c2Info.getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
            val minFocus = c2Info.getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE)
            latestTelemetry = latestTelemetry.copy(
                minIso = isoRange?.lower ?: 50,
                maxIso = isoRange?.upper ?: 3200,
                minShutterNs = expRange?.lower ?: 250_000L,
                maxShutterNs = expRange?.upper ?: 250_000_000L,
                minFocusDiopter = minFocus ?: 10f
            )
            onTelemetryUpdated?.invoke(latestTelemetry)
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyCinemaHardwareOptions(
        cam: Camera,
        targetFps: Int,
        stabilization: StabilizationMode,
        antibanding: AntibandingMode
    ) {
        val builder = CaptureRequestOptions.Builder()
        val abMode = when (antibanding) {
            AntibandingMode.HZ_50 -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_50HZ
            AntibandingMode.HZ_60 -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_60HZ
            AntibandingMode.AUTO -> CaptureRequest.CONTROL_AE_ANTIBANDING_MODE_AUTO
        }
        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_ANTIBANDING_MODE, abMode)

        when (stabilization) {
            StabilizationMode.OFF -> {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF)
                builder.setCaptureRequestOption(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_OFF)
            }
            StabilizationMode.STANDARD -> {
                builder.setCaptureRequestOption(CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE, CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON)
            }
            StabilizationMode.OPTICAL -> {
                builder.setCaptureRequestOption(CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE, CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON)
            }
        }

        if (videoCapture != null) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(targetFps, targetFps))
        }
        Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(builder.build())
    }

    fun setZoomRatio(ratio: Float): Float {
        val cam = camera ?: return ratio
        val z = cam.cameraInfo.zoomState.value
        val clamped = ratio.coerceIn(z?.minZoomRatio ?: 1.0f, z?.maxZoomRatio ?: 8.0f)
        cam.cameraControl.setZoomRatio(clamped)
        return clamped
    }

    fun updateFlash(flashOption: FlashOption) {
        imageCapture?.flashMode = flashOption.toCameraX()
        camera?.cameraControl?.enableTorch(flashOption == FlashOption.ON && videoCapture != null)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float, lockAeAf: Boolean) {
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val builder = FocusMeteringAction.Builder(point)
        if (lockAeAf) {
            builder.disableAutoCancel()
        } else {
            builder.setAutoCancelDuration(4, TimeUnit.SECONDS)
        }
        camera?.cameraControl?.startFocusAndMetering(builder.build())
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun setAeAfLock(locked: Boolean) {
        val cam = camera ?: return
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, locked)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, locked)
            .build()
        Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(options)
    }

    fun takePhoto(
        slate: CinemaSlate,
        colorGrade: ColorGradeState,
        onSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val capture = imageCapture ?: run {
            onError("Camera still initializing — try again")
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        val name = "${slate.filePrefix()}_$stamp"

        if (!colorGrade.isActive) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/AURA")
                }
            }
            val outputOptions = ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ).build()

            capture.takePicture(
                outputOptions,
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                        output.savedUri?.let(onSaved)
                    }
                    override fun onError(exc: ImageCaptureException) {
                        onError(exc.message ?: "Photo capture failed")
                    }
                }
            )
            return
        }

        capture.takePicture(
            ioExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rotation = image.imageInfo.rotationDegrees
                    val savedUri = runCatching {
                        val buffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        image.close()

                        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        val rotated = if (rotation != 0) {
                            val m = Matrix().apply { postRotate(rotation.toFloat()) }
                            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, m, true)
                                .also { decoded.recycle() }
                        } else decoded

                        val graded = Bitmap.createBitmap(rotated.width, rotated.height, Bitmap.Config.ARGB_8888)
                        val paint = Paint().apply {
                            colorFilter = ColorMatrixColorFilter(LutColorEngine.buildColorMatrix(colorGrade))
                        }
                        Canvas(graded).drawBitmap(rotated, 0f, 0f, paint)
                        rotated.recycle()

                        val values = ContentValues().apply {
                            put(MediaStore.MediaColumns.DISPLAY_NAME, "${name}_${colorGrade.lut.brandTag}")
                            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/AURA")
                            }
                        }
                        val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                            ?: error("MediaStore insert failed")
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            graded.compress(Bitmap.CompressFormat.JPEG, 95, out)
                        }
                        graded.recycle()
                        uri
                    }
                    ContextCompat.getMainExecutor(context).execute {
                        savedUri.onSuccess(onSaved).onFailure { onError(it.message ?: "LUT save failed") }
                    }
                }

                override fun onError(exc: ImageCaptureException) {
                    ContextCompat.getMainExecutor(context).execute {
                        onError(exc.message ?: "Photo capture failed")
                    }
                }
            }
        )
    }

    @SuppressLint("MissingPermission")
    @OptIn(ExperimentalCamera2Interop::class)
    fun toggleVideoRecording(
        slate: CinemaSlate,
        withAudio: Boolean,
        lockWbOnRecord: Boolean,
        onStarted: () -> Unit,
        onAudioDb: (Float) -> Unit,
        onFinalized: (Uri?) -> Unit,
        onError: (String) -> Unit
    ) {
        if (activeRecording != null) {
            runCatching { activeRecording?.stop() }
            activeRecording = null
            if (lockWbOnRecord) {
                camera?.let { cam ->
                    Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(
                        CaptureRequestOptions.Builder()
                            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, false)
                            .build()
                    )
                }
            }
            return
        }

        val vCapture = videoCapture ?: run {
            onError("Video pipeline initializing — tap Record again")
            return
        }

        if (lockWbOnRecord) {
            camera?.let { cam ->
                Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(
                    CaptureRequestOptions.Builder()
                        .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, true)
                        .build()
                )
            }
        }

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())
        val name = "${slate.filePrefix()}_$stamp"
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "DCIM/AURA")
            }
        }

        val outputOptions = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()

        runCatching {
            var pending = vCapture.output.prepareRecording(context, outputOptions)
            if (withAudio) {
                pending = pending.withAudioEnabled()
            }
            activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> onStarted()
                    is VideoRecordEvent.Status -> {
                        val amp = event.recordingStats.audioStats.audioAmplitude
                        if (amp != AudioStats.AUDIO_AMPLITUDE_NONE && amp > 0.0) {
                            val db = (20.0 * kotlin.math.log10(amp)).toFloat().coerceIn(-48f, 0f)
                            onAudioDb(db)
                        }
                    }
                    is VideoRecordEvent.Finalize -> {
                        activeRecording = null
                        if (event.hasError() && event.error != VideoRecordEvent.Finalize.ERROR_SOURCE_INACTIVE) {
                            onError("Video error (${event.error}): ${event.cause?.message ?: "Check audio/storage"}")
                        } else {
                            onFinalized(event.outputResults.outputUri)
                        }
                    }
                }
            }
        }.onFailure { err ->
            activeRecording = null
            onError("Record failed to start: ${err.message}")
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyAiSettingsSafe(settings: RecommendedSettings): String {
        val cam = camera ?: return "Camera not ready"
        val appliedParts = mutableListOf<String>()

        val optionsBuilder = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)

        val rawEv = settings.ev.replace("+", "").toFloatOrNull() ?: 0f
        val safeEv = rawEv.coerceIn(-0.8f, 0.8f)
        val exposureState = cam.cameraInfo.exposureState
        if (exposureState.isExposureCompensationSupported) {
            val step = exposureState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 0.33f
            val targetIndex = (safeEv / step).roundToInt()
                .coerceIn(exposureState.exposureCompensationRange.lower, exposureState.exposureCompensationRange.upper)
            cam.cameraControl.setExposureCompensationIndex(targetIndex)
            appliedParts += "EV ${String.format(Locale.US, "%+.1f", safeEv)}"
        }

        val awbMode = when (settings.wb.uppercase(Locale.US)) {
            "DAYLIGHT" -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
            "CLOUDY" -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
            "SHADE" -> CaptureRequest.CONTROL_AWB_MODE_SHADE
            "TUNGSTEN" -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
            "FLUORESCENT" -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
            else -> CaptureRequest.CONTROL_AWB_MODE_AUTO
        }
        optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode)
        optionsBuilder.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_MODE, CaptureRequest.COLOR_CORRECTION_MODE_FAST)
        appliedParts += "WB ${settings.wb.uppercase(Locale.US)}"

        Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(optionsBuilder.build())
        return "Applied: ${appliedParts.joinToString(" • ")}"
    }

    fun computeMatchedIsoForShutter(targetShutterDenom: Int, evOffset: Float): Int {
        val t = latestTelemetry
        val targetNs = 1_000_000_000.0 / targetShutterDenom.coerceIn(15, 4000)
        val evMult = 2.0.pow(evOffset.toDouble())
        val matched = (t.liveIso.toDouble() * (t.liveShutterNs.toDouble() / targetNs) * evMult).roundToInt()
        return matched.coerceIn(t.minIso, t.maxIso)
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyManualProControls(
        useManualExposure: Boolean,
        ev: Float,
        iso: Int,
        shutterDenom: Int,
        wbPreset: WbPreset,
        kelvin: Int,
        tint: Int,
        focusNormalized: Float
    ) {
        val cam = camera ?: return
        val t = latestTelemetry
        val optionsBuilder = CaptureRequestOptions.Builder()

        if (useManualExposure) {
            val shutterNs = (1_000_000_000L / shutterDenom.coerceIn(15, 4000))
                .coerceIn(t.minShutterNs, t.maxShutterNs)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso.coerceIn(t.minIso, t.maxIso))
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, shutterNs)
        } else {
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            val exposureState = cam.cameraInfo.exposureState
            if (exposureState.isExposureCompensationSupported) {
                val step = exposureState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 0.33f
                val targetIndex = (ev / step).roundToInt()
                    .coerceIn(exposureState.exposureCompensationRange.lower, exposureState.exposureCompensationRange.upper)
                cam.cameraControl.setExposureCompensationIndex(targetIndex)
            }
        }

        if (wbPreset == WbPreset.CUSTOM) {
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_OFF)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_MODE, CaptureRequest.COLOR_CORRECTION_MODE_TRANSFORM_MATRIX)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_GAINS, kelvinTintToRggb(kelvin, tint))
        } else {
            val awb = when (wbPreset) {
                WbPreset.DAYLIGHT -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
                WbPreset.CLOUDY -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
                WbPreset.SHADE -> CaptureRequest.CONTROL_AWB_MODE_SHADE
                WbPreset.TUNGSTEN -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
                WbPreset.FLUORESCENT -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
                else -> CaptureRequest.CONTROL_AWB_MODE_AUTO
            }
            optionsBuilder.setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_MODE, CaptureRequest.COLOR_CORRECTION_MODE_FAST)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awb)
        }

        if (focusNormalized > 0.01f) {
            val targetDiopters = focusNormalized.coerceIn(0f, 1f) * t.minFocusDiopter
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, targetDiopters)
        } else {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
            )
        }

        Camera2CameraControl.from(cam.cameraControl).addCaptureRequestOptions(optionsBuilder.build())
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun resetToAuto() {
        val cam = camera ?: return
        cam.cameraControl.setExposureCompensationIndex(0)
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_LOCK, false)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_LOCK, false)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
            .setCaptureRequestOption(CaptureRequest.COLOR_CORRECTION_MODE, CaptureRequest.COLOR_CORRECTION_MODE_FAST)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO)
            .build()
        Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(options)
    }

    private fun kelvinTintToRggb(kelvin: Int, tint: Int): RggbChannelVector {
        val temp = (kelvin.coerceIn(2500, 10000) / 100.0)
        val red = if (temp <= 66.0) 255.0 else (329.698727446 * (temp - 60.0).pow(-0.1332047592)).coerceIn(10.0, 255.0)
        val green = if (temp <= 66.0) {
            (99.4708025861 * ln(temp) - 161.1195681661).coerceIn(10.0, 255.0)
        } else {
            (288.1221695283 * (temp - 60.0).pow(-0.0755148492)).coerceIn(10.0, 255.0)
        }
        val blue = when {
            temp >= 66.0 -> 255.0
            temp <= 19.0 -> 10.0
            else -> (138.5177312231 * ln(temp - 10.0) - 305.0447927307).coerceIn(10.0, 255.0)
        }
        val tintScale = (1.0f - (tint.coerceIn(-50, 50) / 150f)).coerceIn(0.65f, 1.35f)
        val rGain = (255.0 / red).toFloat().coerceIn(0.8f, 3.2f)
        val gGain = ((255.0 / green).toFloat() * tintScale).coerceIn(0.8f, 2.5f)
        val bGain = (255.0 / blue).toFloat().coerceIn(0.8f, 3.5f)
        return RggbChannelVector(rGain, gGain, gGain, bGain)
    }

    fun queryRecentClips(limit: Int = 24): List<MediaClipItem> {
        val results = mutableListOf<MediaClipItem>()
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MEDIA_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Video.VideoColumns.DURATION
        )
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        val args = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )
        val sort = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
        runCatching {
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                projection,
                selection,
                args,
                sort
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < limit) {
                    val id = cursor.getLong(0)
                    val name = cursor.getString(1) ?: "Clip"
                    val type = cursor.getInt(2)
                    val size = cursor.getLong(3)
                    val dur = cursor.getLong(4)
                    val isVideo = type == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
                    val base = if (isVideo) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    results += MediaClipItem(
                        uri = Uri.withAppendedPath(base, id.toString()),
                        name = name,
                        isVideo = isVideo,
                        durationMs = dur,
                        sizeBytes = size
                    )
                }
            }
        }
        return results
    }

    fun release() {
        runCatching { activeRecording?.stop() }
        analysisExecutor.shutdown()
        ioExecutor.shutdown()
    }

    private fun FlashOption.toCameraX(): Int = when (this) {
        FlashOption.OFF -> ImageCapture.FLASH_MODE_OFF
        FlashOption.ON -> ImageCapture.FLASH_MODE_ON
        FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
    }
}
