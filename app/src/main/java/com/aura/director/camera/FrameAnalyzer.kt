package com.aura.director.camera

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import com.aura.director.data.FocusPeakingColor
import com.aura.director.data.HistogramData
import kotlin.math.abs

data class FrameAssistResult(
    val histogram: HistogramData,
    val overlayBitmap: Bitmap?
)

object FrameAnalyzer {

    fun computeSceneSignature(rawBitmap: Bitmap): IntArray {
        val tiny = Bitmap.createScaledBitmap(rawBitmap, 16, 16, false)
        val pixels = IntArray(256)
        tiny.getPixels(pixels, 0, 16, 0, 0, 16, 16)
        tiny.recycle()
        return IntArray(256) { i ->
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            (77 * r + 150 * g + 29 * b) shr 8
        }
    }

    fun meanSignatureDelta(a: IntArray?, b: IntArray): Float {
        if (a == null || a.size != b.size) return 999f
        var sum = 0
        for (i in a.indices) {
            sum += abs(a[i] - b[i])
        }
        return sum.toFloat() / a.size
    }

    fun analyze(
        rawBitmap: Bitmap,
        rotationDegrees: Int,
        computeHistogram: Boolean,
        showFalseColor: Boolean,
        showZebras: Boolean,
        zebraThresholdPercent: Int,
        showFocusPeaking: Boolean,
        peakingColor: FocusPeakingColor
    ): FrameAssistResult {
        val needOverlay = showFalseColor || showZebras || showFocusPeaking
        if (!computeHistogram && !needOverlay) {
            return FrameAssistResult(HistogramData(), null)
        }

        val targetW = 144
        val aspect = rawBitmap.height.toFloat() / rawBitmap.width.coerceAtLeast(1)
        val targetH = (targetW * aspect).toInt().coerceIn(80, 240)
        val small = Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, false)

        val oriented = if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            Bitmap.createBitmap(small, 0, 0, small.width, small.height, matrix, false)
                .also { if (it !== small) small.recycle() }
        } else {
            small
        }

        val w = oriented.width
        val h = oriented.height
        val pixels = IntArray(w * h)
        oriented.getPixels(pixels, 0, w, 0, 0, w, h)
        oriented.recycle()

        val rBins = IntArray(32)
        val gBins = IntArray(32)
        val bBins = IntArray(32)
        val lBins = IntArray(32)
        val lumaMap = IntArray(w * h)

        var clippedHigh = 0
        var clippedLow = 0

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            val y = ((77 * r + 150 * g + 29 * b) shr 8)
            lumaMap[i] = y

            if (computeHistogram) {
                rBins[r shr 3]++
                gBins[g shr 3]++
                bBins[b shr 3]++
                lBins[y shr 3]++
                if (y >= 248) clippedHigh++
                if (y <= 6) clippedLow++
            }
        }

        val histogram = if (computeHistogram) {
            var maxCount = 1
            for (i in 0 until 32) {
                if (rBins[i] > maxCount) maxCount = rBins[i]
                if (gBins[i] > maxCount) maxCount = gBins[i]
                if (bBins[i] > maxCount) maxCount = bBins[i]
                if (lBins[i] > maxCount) maxCount = lBins[i]
            }
            val total = pixels.size.coerceAtLeast(1)
            HistogramData(
                red = FloatArray(32) { rBins[it].toFloat() / maxCount },
                green = FloatArray(32) { gBins[it].toFloat() / maxCount },
                blue = FloatArray(32) { bBins[it].toFloat() / maxCount },
                luma = FloatArray(32) { lBins[it].toFloat() / maxCount },
                isHighlightClipped = clippedHigh.toFloat() / total > 0.015f,
                isShadowClipped = clippedLow.toFloat() / total > 0.04f
            )
        } else {
            HistogramData()
        }

        var overlay: Bitmap? = null
        if (needOverlay) {
            val outPixels = IntArray(w * h)
            val zebraCutoff = (zebraThresholdPercent * 255) / 100
            val peakArgb = when (peakingColor) {
                FocusPeakingColor.RED -> Color.argb(230, 255, 55, 65)
                FocusPeakingColor.GREEN -> Color.argb(230, 60, 245, 130)
                FocusPeakingColor.CYAN -> Color.argb(230, 95, 235, 255)
                FocusPeakingColor.WHITE -> Color.argb(230, 255, 255, 255)
            }

            if (showFalseColor) {
                for (i in lumaMap.indices) {
                    val ire = (lumaMap[i] * 100) / 255
                    outPixels[i] = when {
                        ire < 8 -> Color.argb(175, 118, 42, 188)
                        ire < 22 -> Color.argb(150, 38, 102, 235)
                        ire in 40..48 -> Color.argb(160, 48, 209, 88)
                        ire in 54..66 -> Color.argb(155, 255, 132, 186)
                        ire in 84..94 -> Color.argb(175, 255, 214, 10)
                        ire >= 95 -> Color.argb(215, 255, 45, 55)
                        else -> Color.argb(70, lumaMap[i], lumaMap[i], lumaMap[i])
                    }
                }
            }

            if (showZebras) {
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val idx = row + x
                        if (lumaMap[idx] >= zebraCutoff) {
                            val stripe = ((x + y) % 6) < 3
                            if (stripe) {
                                outPixels[idx] = Color.argb(215, 255, 62, 62)
                            }
                        }
                    }
                }
            }

            if (showFocusPeaking) {
                for (y in 1 until h - 1) {
                    val row = y * w
                    for (x in 1 until w - 1) {
                        val idx = row + x
                        val gx = -lumaMap[idx - w - 1] + lumaMap[idx - w + 1] -
                            2 * lumaMap[idx - 1] + 2 * lumaMap[idx + 1] -
                            lumaMap[idx + w - 1] + lumaMap[idx + w + 1]
                        val gy = -lumaMap[idx - w - 1] - 2 * lumaMap[idx - w] - lumaMap[idx - w + 1] +
                            lumaMap[idx + w - 1] + 2 * lumaMap[idx + w] + lumaMap[idx + w + 1]
                        val mag = abs(gx) + abs(gy)
                        if (mag > 145) {
                            outPixels[idx] = peakArgb
                        }
                    }
                }
            }

            overlay = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
                setPixels(outPixels, 0, w, 0, 0, w, h)
            }
        }

        return FrameAssistResult(histogram = histogram, overlayBitmap = overlay)
    }
}
