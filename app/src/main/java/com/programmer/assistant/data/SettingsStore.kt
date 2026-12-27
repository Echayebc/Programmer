package com.programmer.assistant.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/**
 * Stores API keys strictly on the local device using EncryptedSharedPreferences.
 * Falls back to private mode SharedPreferences only if the device keystore fails.
 */
class SettingsStore(context: Context) {

    private val prefs: SharedPreferences = createSecurePrefs(context.applicationContext)

    fun load(): ApiSettings = ApiSettings(
        geminiKey = prefs.getString(KEY_GEMINI, "").orEmpty(),
        groqKey = prefs.getString(KEY_GROQ, "").orEmpty(),
        openRouterKey = prefs.getString(KEY_OPENROUTER, "").orEmpty(),
        geminiModel = prefs.getString(KEY_GEMINI_MODEL, ApiSettings.DEFAULT_GEMINI_MODEL)
            .orEmpty().ifBlank { ApiSettings.DEFAULT_GEMINI_MODEL },
        groqModel = prefs.getString(KEY_GROQ_MODEL, ApiSettings.DEFAULT_GROQ_MODEL)
            .orEmpty().ifBlank { ApiSettings.DEFAULT_GROQ_MODEL },
        openRouterModel = prefs.getString(KEY_OPENROUTER_MODEL, ApiSettings.DEFAULT_OPENROUTER_MODEL)
            .orEmpty().ifBlank { ApiSettings.DEFAULT_OPENROUTER_MODEL },
        githubToken = prefs.getString(KEY_GITHUB_TOKEN, "").orEmpty(),
        githubRepo = prefs.getString(KEY_GITHUB_REPO, "").orEmpty(),
        githubBranch = prefs.getString(KEY_GITHUB_BRANCH, "").orEmpty()
    )

    fun save(settings: ApiSettings) {
        prefs.edit()
            .putString(KEY_GEMINI, settings.geminiKey.trim())
            .putString(KEY_GROQ, settings.groqKey.trim())
            .putString(KEY_OPENROUTER, settings.openRouterKey.trim())
            .putString(KEY_GEMINI_MODEL, settings.geminiModel.trim().ifBlank { ApiSettings.DEFAULT_GEMINI_MODEL })
            .putString(KEY_GROQ_MODEL, settings.groqModel.trim().ifBlank { ApiSettings.DEFAULT_GROQ_MODEL })
            .putString(KEY_OPENROUTER_MODEL, settings.openRouterModel.trim().ifBlank { ApiSettings.DEFAULT_OPENROUTER_MODEL })
            .putString(KEY_GITHUB_TOKEN, settings.githubToken.trim())
            .putString(KEY_GITHUB_REPO, settings.githubRepo.trim())
            .putString(KEY_GITHUB_BRANCH, settings.githubBranch.trim())
            .apply()
    }

    private fun createSecurePrefs(appContext: Context): SharedPreferences {
        return try {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            appContext.getSharedPreferences(FALLBACK_PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    companion object {
        private const val PREFS_NAME = "programmer_secure_settings"
        private const val FALLBACK_PREFS_NAME = "programmer_local_settings"
        private const val KEY_GEMINI = "gemini_api_key"
        private const val KEY_GROQ = "groq_api_key"
        private const val KEY_OPENROUTER = "openrouter_api_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_GROQ_MODEL = "groq_model"
        private const val KEY_OPENROUTER_MODEL = "openrouter_model"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val KEY_GITHUB_REPO = "github_repo"
        private const val KEY_GITHUB_BRANCH = "github_branch"
    }
}
