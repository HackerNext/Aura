package com.aura.director.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceCoach(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady = false
    private var lastSpokenText = ""
    private var lastSpokenTimeMs = 0L

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setSpeechRate(1.05f)
            tts?.setPitch(1.0f)
            isReady = true
        }
    }

    fun speakCue(cueText: String, force: Boolean = false) {
        if (!isReady || cueText.isBlank()) return
        val normalized = cueText.replace("•", ",").trim()
        val now = System.currentTimeMillis()
        if (!force && normalized == lastSpokenText && (now - lastSpokenTimeMs) < 10000L) {
            return
        }
        lastSpokenText = normalized
        lastSpokenTimeMs = now
        tts?.speak(normalized, TextToSpeech.QUEUE_FLUSH, null, "aura_cue_$now")
    }

    fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
