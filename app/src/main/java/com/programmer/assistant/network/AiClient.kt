package com.programmer.assistant.network

import com.programmer.assistant.data.AiProvider
import com.programmer.assistant.data.AiResponse
import com.programmer.assistant.data.ApiSettings
import com.programmer.assistant.data.KeyTestResult
import com.programmer.assistant.data.ProviderAttempt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiEndpoints(
    val geminiBaseUrl: String = "https://generativelanguage.googleapis.com",
    val groqBaseUrl: String = "https://api.groq.com",
    val openRouterBaseUrl: String = "https://openrouter.ai"
)

/**
 * Handles requests to Gemini, Groq, and OpenRouter.
 * Each API key is sent strictly to its own service host and never logged or shared elsewhere.
 */
class AiClient(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val endpoints: AiEndpoints = AiEndpoints()
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun askWithFallback(
        prompt: String,
        settings: ApiSettings,
        extraContext: String? = null
    ): AiResponse = withContext(Dispatchers.IO) {
        val orderedProviders = listOf(AiProvider.GEMINI, AiProvider.GROQ, AiProvider.OPENROUTER)
        val attempts = mutableListOf<ProviderAttempt>()

        val fullPrompt = if (!extraContext.isNullOrBlank()) {
            "$prompt\n\nالسياق/الملف المرفق:\n$extraContext"
        } else {
            prompt
        }

        if (!settings.hasAnyAiKey()) {
            return@withContext AiResponse.Failure(
                message = "يرجى إضافة مفتاح API واحد على الأقل (Gemini أو Groq أو OpenRouter) من شاشة الإعدادات.",
                attempts = emptyList()
            )
        }

        for (provider in orderedProviders) {
            val apiKey = settings.keyFor(provider)
            if (apiKey.isBlank()) {
                attempts.add(
                    ProviderAttempt(
                        provider = provider,
                        succeeded = false,
                        errorMessage = "لا يوجد مفتاح محفوظ لـ ${provider.displayName}"
                    )
                )
                continue
            }

            val model = settings.modelFor(provider)
            val result = try {
                when (provider) {
                    AiProvider.GEMINI -> callGemini(apiKey, model, fullPrompt)
                    AiProvider.GROQ -> callOpenAiCompatible(
                        provider = AiProvider.GROQ,
                        url = "${endpoints.groqBaseUrl}/openai/v1/chat/completions",
                        apiKey = apiKey,
                        model = model,
                        prompt = fullPrompt
                    )
                    AiProvider.OPENROUTER -> callOpenAiCompatible(
                        provider = AiProvider.OPENROUTER,
                        url = "${endpoints.openRouterBaseUrl}/api/v1/chat/completions",
                        apiKey = apiKey,
                        model = model,
                        prompt = fullPrompt
                    )
                }
            } catch (t: Throwable) {
                Result.failure(Exception(ErrorTranslator.fromException(t, provider.displayName)))
            }

            if (result.isSuccess) {
                val text = result.getOrThrow()
                attempts.add(ProviderAttempt(provider = provider, succeeded = true))
                return@withContext AiResponse.Success(
                    provider = provider,
                    model = model,
                    text = text,
                    attempts = attempts
                )
            } else {
                val error = result.exceptionOrNull()?.message
                    ?: "تعذر الحصول على رد من ${provider.displayName}."
                attempts.add(
                    ProviderAttempt(
                        provider = provider,
                        succeeded = false,
                        errorMessage = error
                    )
                )
            }
        }

        val details = attempts.joinToString("\n") { "• ${it.provider.displayName}: ${it.errorMessage}" }
        AiResponse.Failure(
            message = "فشلت جميع الخدمات المتاحة:\n$details",
            attempts = attempts
        )
    }

    suspend fun testKey(provider: AiProvider, rawKey: String, model: String): KeyTestResult =
        withContext(Dispatchers.IO) {
            val apiKey = rawKey.trim()
            if (apiKey.isBlank()) {
                return@withContext KeyTestResult(
                    provider = provider,
                    isSuccess = false,
                    message = "يرجى إدخال مفتاح ${provider.displayName} أولاً."
                )
            }

            val request = when (provider) {
                AiProvider.GEMINI -> Request.Builder()
                    .url("${endpoints.geminiBaseUrl}/v1beta/models?pageSize=1")
                    .header("x-goog-api-key", apiKey)
                    .get()
                    .build()

                AiProvider.GROQ -> Request.Builder()
                    .url("${endpoints.groqBaseUrl}/openai/v1/models")
                    .header("Authorization", "Bearer $apiKey")
                    .get()
                    .build()

                AiProvider.OPENROUTER -> Request.Builder()
                    .url("${endpoints.openRouterBaseUrl}/api/v1/auth/key")
                    .header("Authorization", "Bearer $apiKey")
                    .get()
                    .build()
            }

            try {
                httpClient.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val modelNote = if (model.isNotBlank()) " (النموذج: $model)" else ""
                        KeyTestResult(
                            provider = provider,
                            isSuccess = true,
                            message = "مفتاح ${provider.displayName} يعمل بنجاح$modelNote"
                        )
                    } else {
                        KeyTestResult(
                            provider = provider,
                            isSuccess = false,
                            message = ErrorTranslator.fromHttpStatus(response.code, body, provider.displayName)
                        )
                    }
                }
            } catch (t: Throwable) {
                KeyTestResult(
                    provider = provider,
                    isSuccess = false,
                    message = ErrorTranslator.fromException(t, provider.displayName)
                )
            }
        }

    private fun callGemini(apiKey: String, model: String, prompt: String): Result<String> {
        val url = "${endpoints.geminiBaseUrl}/v1beta/models/$model:generateContent"
        val payload = JSONObject()
            .put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", SYSTEM_PROMPT))
                )
            )
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                )
            )

        val request = Request.Builder()
            .url(url)
            .header("x-goog-api-key", apiKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        return httpClient.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@use Result.failure(
                    Exception(ErrorTranslator.fromHttpStatus(response.code, body, AiProvider.GEMINI.displayName))
                )
            }
            val parsed = parseGeminiText(body)
            if (parsed.isNullOrBlank()) {
                Result.failure(Exception("عاد رد فارغ من Gemini."))
            } else {
                Result.success(parsed)
            }
        }
    }

    private fun callOpenAiCompatible(
        provider: AiProvider,
        url: String,
        apiKey: String,
        model: String,
        prompt: String
    ): Result<String> {
        val messages = JSONArray()
            .put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
            .put(JSONObject().put("role", "user").put("content", prompt))
        val payload = JSONObject()
            .put("model", model)
            .put("messages", messages)

        val requestBuilder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))

        if (provider == AiProvider.OPENROUTER) {
            requestBuilder.header("X-Title", "Programmer Android App")
        }

        return httpClient.newCall(requestBuilder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                return@use Result.failure(
                    Exception(ErrorTranslator.fromHttpStatus(response.code, body, provider.displayName))
                )
            }
            val parsed = parseOpenAiText(body)
            if (parsed.isNullOrBlank()) {
                Result.failure(Exception("عاد رد فارغ من ${provider.displayName}."))
            } else {
                Result.success(parsed)
            }
        }
    }

    internal fun parseGeminiText(jsonBody: String): String? {
        return try {
            val root = JSONObject(jsonBody)
            val candidates = root.optJSONArray("candidates") ?: return null
            if (candidates.length() == 0) return null
            val parts = candidates.getJSONObject(0)
                .optJSONObject("content")
                ?.optJSONArray("parts") ?: return null
            buildString {
                for (i in 0 until parts.length()) {
                    val text = parts.getJSONObject(i).optString("text")
                    if (text.isNotEmpty()) append(text)
                }
            }.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseOpenAiText(jsonBody: String): String? {
        return try {
            val root = JSONObject(jsonBody)
            val choices = root.optJSONArray("choices") ?: return null
            if (choices.length() == 0) return null
            val content = choices.getJSONObject(0)
                .optJSONObject("message")
                ?.optString("content")
            content?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val SYSTEM_PROMPT = """أنت مساعد برمجة ذكي اسمك Programmer. أجب دائماً باللغة العربية الواضحة والمختصرة.
عند كتابة كود لملف معين، اكتب مسار الملف مباشرة بعد لغة البرمجة في سطر الكود مثل:
```kotlin:app/src/main/java/Example.kt
// الكود الكامل للملف
```
وافصل الشرح عن الكود بوضوح."""

        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}
