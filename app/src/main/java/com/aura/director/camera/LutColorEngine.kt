package com.aura.director.camera

import android.graphics.ColorMatrix
import com.aura.director.data.ColorGradeState
import com.aura.director.data.LutProfile

object LutColorEngine {

    private fun basePresetMatrix(lut: LutProfile): FloatArray = when (lut) {
        LutProfile.NONE -> identity()
        LutProfile.ZEISS_NATURAL -> floatArrayOf(
            1.02f, 0.00f, 0.00f, 0f, -2f,
            0.00f, 1.03f, 0.00f, 0f, -2f,
            0.00f, 0.01f, 1.04f, 0f, -1f,
            0f, 0f, 0f, 1f, 0f
        )
        LutProfile.ZEISS_CINE -> floatArrayOf(
            1.10f, 0.04f, -0.05f, 0f, -8f,
            0.01f, 1.05f, 0.02f, 0f, -5f,
            -0.04f, 0.06f, 1.12f, 0f, 2f,
            0f, 0f, 0f, 1f, 0f
        )
        LutProfile.LEICA_AUTHENTIC -> floatArrayOf(
            1.14f, 0.02f, -0.02f, 0f, -18f,
            0.00f, 1.12f, -0.01f, 0f, -17f,
            -0.02f, 0.00f, 1.08f, 0f, -14f,
            0f, 0f, 0f, 1f, 0f
        )
        LutProfile.LEICA_VIBRANT -> floatArrayOf(
            1.18f, -0.04f, -0.04f, 0f, -5f,
            -0.03f, 1.16f, -0.03f, 0f, -4f,
            -0.03f, -0.03f, 1.18f, 0f, -4f,
            0f, 0f, 0f, 1f, 0f
        )
        LutProfile.HASSELBLAD_XPAN -> floatArrayOf(
            1.08f, 0.04f, -0.02f, 0f, -6f,
            0.02f, 1.06f, 0.00f, 0f, -4f,
            0.00f, 0.03f, 0.96f, 0f, 6f,
            0f, 0f, 0f, 1f, 0f
        )
        LutProfile.KODAK_2383 -> floatArrayOf(
            1.16f, 0.06f, -0.06f, 0f, -12f,
            0.00f, 1.08f, 0.02f, 0f, -10f,
            -0.06f, 0.08f, 1.14f, 0f, -2f,
            0f, 0f, 0f, 1f, 0f
        )
        LutProfile.FUJI_ETERNA -> floatArrayOf(
            0.94f, 0.04f, 0.02f, 0f, 10f,
            0.03f, 0.97f, 0.03f, 0f, 8f,
            0.02f, 0.05f, 0.96f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f
        )
        LutProfile.LEICA_MONO -> floatArrayOf(
            0.36f, 0.66f, 0.14f, 0f, -20f,
            0.36f, 0.66f, 0.14f, 0f, -20f,
            0.36f, 0.66f, 0.14f, 0f, -20f,
            0f, 0f, 0f, 1f, 0f
        )
        LutProfile.AURA_LOG -> floatArrayOf(
            0.76f, 0.08f, 0.04f, 0f, 24f,
            0.04f, 0.78f, 0.06f, 0f, 24f,
            0.04f, 0.08f, 0.76f, 0f, 24f,
            0f, 0f, 0f, 1f, 0f
        )
    }

    fun buildColorMatrix(grade: ColorGradeState): ColorMatrix {
        val result = ColorMatrix()

        if (grade.lut != LutProfile.NONE) {
            val id = identity()
            val preset = basePresetMatrix(grade.lut)
            val t = grade.intensity.coerceIn(0f, 1f)
            val blended = FloatArray(20) { i -> id[i] + (preset[i] - id[i]) * t }
            result.postConcat(ColorMatrix(blended))
        }

        if (grade.saturation != 0f) {
            val satMatrix = ColorMatrix().apply {
                setSaturation((1f + grade.saturation).coerceIn(0f, 2f))
            }
            result.postConcat(satMatrix)
        }

        if (grade.contrast != 0f || grade.fade != 0f) {
            val c = (1f + grade.contrast).coerceIn(0.5f, 1.8f)
            val translate = (-0.5f * c + 0.5f) * 255f + (grade.fade.coerceIn(0f, 0.3f) * 90f)
            val cm = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            result.postConcat(cm)
        }

        if (grade.warmth != 0f) {
            val w = grade.warmth.coerceIn(-0.5f, 0.5f)
            val rScale = (1f + w * 0.25f)
            val bScale = (1f - w * 0.25f)
            val wm = ColorMatrix(
                floatArrayOf(
                    rScale, 0f, 0f, 0f, w * 12f,
                    0f, 1f, 0f, 0f, w * 3f,
                    0f, 0f, bScale, 0f, -w * 12f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            result.postConcat(wm)
        }

        return result
    }

    private fun identity() = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )
}
