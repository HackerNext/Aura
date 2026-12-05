package com.aura.director.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.aura.director.BuildConfig

class SecureKeyStore(context: Context) {
    private val prefs = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "aura_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrElse {
        context.getSharedPreferences("aura_fallback_prefs", Context.MODE_PRIVATE)
    }

    fun getApiKey(): String {
        val stored = prefs.getString(KEY_GEMINI_API, "")?.trim().orEmpty()
        return stored.ifEmpty { BuildConfig.GEMINI_API_KEY.trim() }
    }

    fun saveApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API, apiKey.trim()).apply()
    }

    fun getModelId(): String {
        return prefs.getString(KEY_MODEL_ID, DEFAULT_MODEL)?.trim().orEmpty().ifEmpty { DEFAULT_MODEL }
    }

    fun saveModelId(modelId: String) {
        prefs.edit().putString(KEY_MODEL_ID, modelId.trim().ifEmpty { DEFAULT_MODEL }).apply()
    }

    companion object {
        private const val KEY_GEMINI_API = "gemini_api_key"
        private const val KEY_MODEL_ID = "gemini_model_id"
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
    }
}
