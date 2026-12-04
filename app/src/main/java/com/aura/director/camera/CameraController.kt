package com.aura.director.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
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
import com.aura.director.data.CameraMode
import com.aura.director.data.FlashOption
import com.aura.director.data.RecommendedSettings
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.roundToInt

class CameraController(private val context: Context) {
    private val analysisExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private var cameraProvider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var activeRecording: Recording? = null

    fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        isFrontCamera: Boolean,
        flashOption: FlashOption,
        onFrame: (ImageProxy) -> Unit
    ) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            val provider = future.get()
            cameraProvider = provider
            provider.unbindAll()

            val selector = if (isFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setResolutionSelector(
                    ResolutionSelector.Builder()
                        .setResolutionStrategy(
                            ResolutionStrategy(
                                Size(960, 720),
                                ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                            )
                        ).build()
                )
                .build()
                .also { it.setAnalyzer(analysisExecutor, onFrame) }

            if (mode == CameraMode.PHOTO) {
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(flashOption.toCameraX())
                    .build()
                imageCapture = capture
                videoCapture = null
                camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis, capture)
            } else {
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.FHD))
                    .build()
                val vCapture = VideoCapture.withOutput(recorder)
                videoCapture = vCapture
                imageCapture = null
                camera = provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis, vCapture)
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun updateFlash(flashOption: FlashOption) {
        imageCapture?.flashMode = flashOption.toCameraX()
        camera?.cameraControl?.enableTorch(flashOption == FlashOption.ON && videoCapture != null)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        val point = previewView.meteringPointFactory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point).build()
        camera?.cameraControl?.startFocusAndMetering(action)
    }

    fun takePhoto(onSaved: (Uri) -> Unit, onError: (String) -> Unit) {
        val capture = imageCapture ?: return
        val name = "AURA_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}"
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
    }

    @SuppressLint("MissingPermission")
    fun toggleVideoRecording(
        onStarted: () -> Unit,
        onFinalized: (Uri?) -> Unit,
        onError: (String) -> Unit
    ) {
        if (activeRecording != null) {
            activeRecording?.stop()
            activeRecording = null
            return
        }

        val vCapture = videoCapture ?: return
        val name = "AURA_VID_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(System.currentTimeMillis())}"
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

        activeRecording = vCapture.output
            .prepareRecording(context, outputOptions)
            .withAudioEnabled()
            .start(ContextCompat.getMainExecutor(context)) { event ->
                when (event) {
                    is VideoRecordEvent.Start -> onStarted()
                    is VideoRecordEvent.Finalize -> {
                        activeRecording = null
                        if (event.hasError()) {
                            onError("Video error code ${event.error}")
                        } else {
                            onFinalized(event.outputResults.outputUri)
                        }
                    }
                }
            }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyAiSettings(settings: RecommendedSettings): String {
        val cam = camera ?: return "Camera not ready"
        val appliedParts = mutableListOf<String>()

        val evValue = settings.ev.replace("+", "").toFloatOrNull()
        val exposureState = cam.cameraInfo.exposureState
        if (evValue != null && exposureState.isExposureCompensationSupported) {
            val step = exposureState.exposureCompensationStep.toFloat().takeIf { it > 0f } ?: 0.33f
            val targetIndex = (evValue / step).roundToInt()
                .coerceIn(exposureState.exposureCompensationRange.lower, exposureState.exposureCompensationRange.upper)
            cam.cameraControl.setExposureCompensationIndex(targetIndex)
            appliedParts += "EV ${settings.ev}"
        }

        val optionsBuilder = CaptureRequestOptions.Builder()

        val awbMode = when (settings.wb.uppercase(Locale.US)) {
            "DAYLIGHT" -> CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT
            "CLOUDY" -> CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT
            "SHADE" -> CaptureRequest.CONTROL_AWB_MODE_SHADE
            "TUNGSTEN" -> CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT
            "FLUORESCENT" -> CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT
            else -> CaptureRequest.CONTROL_AWB_MODE_AUTO
        }
        optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, awbMode)
        appliedParts += "WB ${settings.wb.uppercase(Locale.US)}"

        val parsedIso = settings.iso.filter { it.isDigit() }.toIntOrNull()
        val parsedShutterNs = parseShutterToNanos(settings.shutter)
        if (parsedIso != null && parsedShutterNs != null) {
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, parsedIso.coerceIn(50, 3200))
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, parsedShutterNs)
            appliedParts += "ISO $parsedIso • ${settings.shutter}s"
        } else {
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
        }

        Camera2CameraControl.from(cam.cameraControl)
            .setCaptureRequestOptions(optionsBuilder.build())

        return "Applied: ${appliedParts.joinToString(" • ")}"
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyManualProControls(
        useManualExposure: Boolean,
        ev: Float,
        iso: Int,
        shutterDenom: Int,
        focusNormalized: Float
    ) {
        val cam = camera ?: return
        val optionsBuilder = CaptureRequestOptions.Builder()

        if (useManualExposure) {
            val shutterNs = (1_000_000_000L / shutterDenom.coerceIn(15, 4000)).coerceIn(250_000L, 500_000_000L)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, iso.coerceIn(50, 3200))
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

        if (focusNormalized > 0.01f) {
            val minFocusDist = Camera2CameraInfo.from(cam.cameraInfo)
                .getCameraCharacteristic(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 10f
            val targetDiopters = (focusNormalized.coerceIn(0f, 1f) * minFocusDist)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            optionsBuilder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, targetDiopters)
        } else {
            optionsBuilder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
        }

        Camera2CameraControl.from(cam.cameraControl)
            .setCaptureRequestOptions(optionsBuilder.build())
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun resetToAuto() {
        val cam = camera ?: return
        cam.cameraControl.setExposureCompensationIndex(0)
        val options = CaptureRequestOptions.Builder()
            .setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
            .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
            .build()
        Camera2CameraControl.from(cam.cameraControl).setCaptureRequestOptions(options)
    }

    fun queryLatestMediaUri(): Uri? {
        val projection = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.MEDIA_TYPE)
        val selection = "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
        val args = arrayOf(
            MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
            MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
        )
        val sort = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
        return runCatching {
            context.contentResolver.query(
                MediaStore.Files.getContentUri("external"),
                projection,
                selection,
                args,
                sort
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    val type = cursor.getInt(1)
                    val base = if (type == MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO) {
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                    } else {
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    }
                    Uri.withAppendedPath(base, id.toString())
                } else null
            }
        }.getOrNull()
    }

    fun release() {
        activeRecording?.stop()
        analysisExecutor.shutdown()
    }

    private fun parseShutterToNanos(shutter: String): Long? {
        val cleaned = shutter.lowercase(Locale.US).replace("s", "").trim()
        if (cleaned.contains("/")) {
            val parts = cleaned.split("/")
            val num = parts.getOrNull(0)?.toDoubleOrNull() ?: return null
            val den = parts.getOrNull(1)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return null
            return ((num / den) * 1_000_000_000.0).toLong().coerceIn(100_000L, 500_000_000L)
        }
        return cleaned.toDoubleOrNull()?.let { (it * 1_000_000_000.0).toLong().coerceIn(100_000L, 500_000_000L) }
    }

    private fun FlashOption.toCameraX(): Int = when (this) {
        FlashOption.OFF -> ImageCapture.FLASH_MODE_OFF
        FlashOption.ON -> ImageCapture.FLASH_MODE_ON
        FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
    }
}
