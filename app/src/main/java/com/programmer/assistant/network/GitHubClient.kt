package com.programmer.assistant.network

import com.programmer.assistant.data.ApiSettings
import com.programmer.assistant.data.GitHubFileContent
import com.programmer.assistant.data.GitHubItem
import com.programmer.assistant.data.GitHubRepoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Base64
import java.util.concurrent.TimeUnit

/**
 * GitHub REST API client.
 * Sends the GitHub token strictly to api.github.com (never follows redirects with credentials).
 */
class GitHubClient(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val baseUrl: String = "https://api.github.com"
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun getRepoInfo(token: String, rawRepo: String): Result<GitHubRepoInfo> =
        withContext(Dispatchers.IO) {
            val (owner, repo) = ApiSettings.parseRepo(rawRepo)
                ?: return@withContext Result.failure(
                    Exception("اسم المستودع غير صحيح. اكتبه بالصيغة: owner/repo")
                )
            if (token.isBlank()) {
                return@withContext Result.failure(Exception("يرجى حفظ رمز GitHub في الإعدادات أولاً."))
            }

            val req = baseRequest("$baseUrl/repos/$owner/$repo", token).get().build()
            try {
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            Exception(ErrorTranslator.fromHttpStatus(resp.code, body, "GitHub"))
                        )
                    }
                    val obj = JSONObject(body)
                    Result.success(
                        GitHubRepoInfo(
                            fullName = obj.optString("full_name", "$owner/$repo"),
                            defaultBranch = obj.optString("default_branch", "main"),
                            isPrivate = obj.optBoolean("private", false)
                        )
                    )
                }
            } catch (t: Throwable) {
                Result.failure(Exception(ErrorTranslator.fromException(t, "GitHub")))
            }
        }

    suspend fun listContents(
        token: String,
        rawRepo: String,
        path: String = "",
        branch: String? = null
    ): Result<List<GitHubItem>> = withContext(Dispatchers.IO) {
        val (owner, repo) = ApiSettings.parseRepo(rawRepo)
            ?: return@withContext Result.failure(
                Exception("اسم المستودع غير صحيح. اكتبه بالصيغة: owner/repo")
            )
        if (token.isBlank()) {
            return@withContext Result.failure(Exception("يرجى حفظ رمز GitHub في الإعدادات أولاً."))
        }

        val cleanPath = path.trim('/')
        val encodedPath = encodePathSegments(cleanPath)
        val refQuery = if (!branch.isNullOrBlank()) "?ref=${URLEncoder.encode(branch.trim(), "UTF-8")}" else ""
        val url = if (encodedPath.isEmpty()) {
            "$baseUrl/repos/$owner/$repo/contents$refQuery"
        } else {
            "$baseUrl/repos/$owner/$repo/contents/$encodedPath$refQuery"
        }

        val req = baseRequest(url, token).get().build()
        try {
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(ErrorTranslator.fromHttpStatus(resp.code, body, "GitHub"))
                    )
                }
                val trimmed = body.trim()
                val items = if (trimmed.startsWith("[")) {
                    val arr = JSONArray(trimmed)
                    buildList(arr.length()) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            add(
                                GitHubItem(
                                    name = obj.optString("name"),
                                    path = obj.optString("path"),
                                    type = obj.optString("type", "file"),
                                    size = obj.optLong("size", 0L),
                                    sha = obj.optString("sha")
                                )
                            )
                        }
                    }
                } else {
                    val obj = JSONObject(trimmed)
                    listOf(
                        GitHubItem(
                            name = obj.optString("name"),
                            path = obj.optString("path"),
                            type = obj.optString("type", "file"),
                            size = obj.optLong("size", 0L),
                            sha = obj.optString("sha")
                        )
                    )
                }
                // Folders first, then files alphabetically
                val sorted = items.sortedWith(
                    compareByDescending<GitHubItem> { it.isDirectory }.thenBy { it.name.lowercase() }
                )
                Result.success(sorted)
            }
        } catch (t: Throwable) {
            Result.failure(Exception(ErrorTranslator.fromException(t, "GitHub")))
        }
    }

    suspend fun getFileContent(
        token: String,
        rawRepo: String,
        filePath: String,
        branch: String? = null
    ): Result<GitHubFileContent> = withContext(Dispatchers.IO) {
        val (owner, repo) = ApiSettings.parseRepo(rawRepo)
            ?: return@withContext Result.failure(
                Exception("اسم المستودع غير صحيح. اكتبه بالصيغة: owner/repo")
            )
        if (token.isBlank()) {
            return@withContext Result.failure(Exception("يرجى حفظ رمز GitHub في الإعدادات أولاً."))
        }

        val cleanPath = filePath.trim().replace('\\', '/').trim('/')
        if (cleanPath.isBlank()) {
            return@withContext Result.failure(Exception("مسار الملف فارغ."))
        }
        val encodedPath = encodePathSegments(cleanPath)
        val refQuery = if (!branch.isNullOrBlank()) "?ref=${URLEncoder.encode(branch.trim(), "UTF-8")}" else ""
        val req = baseRequest("$baseUrl/repos/$owner/$repo/contents/$encodedPath$refQuery", token).get().build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 404) {
                    return@withContext Result.success(
                        GitHubFileContent(
                            path = cleanPath,
                            name = cleanPath.substringAfterLast('/'),
                            content = "",
                            sha = "",
                            exists = false
                        )
                    )
                }
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(ErrorTranslator.fromHttpStatus(resp.code, body, "GitHub"))
                    )
                }
                val obj = JSONObject(body)
                if (obj.optString("type") == "dir") {
                    return@withContext Result.failure(Exception("هذا المسار مجلد وليس ملفاً."))
                }
                val rawBase64 = obj.optString("content", "")
                    .replace("\n", "")
                    .replace("\r", "")
                    .trim()
                val decoded = if (rawBase64.isEmpty()) {
                    ""
                } else {
                    String(Base64.getDecoder().decode(rawBase64), Charsets.UTF_8)
                }
                Result.success(
                    GitHubFileContent(
                        path = obj.optString("path", cleanPath),
                        name = obj.optString("name", cleanPath.substringAfterLast('/')),
                        content = decoded,
                        sha = obj.optString("sha", ""),
                        exists = true
                    )
                )
            }
        } catch (t: Throwable) {
            Result.failure(Exception(ErrorTranslator.fromException(t, "GitHub")))
        }
    }

    suspend fun uploadFile(
        token: String,
        rawRepo: String,
        filePath: String,
        content: String,
        commitMessage: String,
        existingSha: String? = null,
        branch: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        val (owner, repo) = ApiSettings.parseRepo(rawRepo)
            ?: return@withContext Result.failure(
                Exception("اسم المستودع غير صحيح. اكتبه بالصيغة: owner/repo")
            )
        if (token.isBlank()) {
            return@withContext Result.failure(Exception("يرجى حفظ رمز GitHub في الإعدادات أولاً."))
        }
        val cleanPath = filePath.trim().replace('\\', '/').trim('/')
        if (cleanPath.isBlank() || cleanPath.contains("..")) {
            return@withContext Result.failure(Exception("مسار الملف غير صالح."))
        }
        val finalMessage = commitMessage.trim().ifBlank { "تحديث $cleanPath عبر Programmer" }
        val encodedContent = Base64.getEncoder().encodeToString(content.toByteArray(Charsets.UTF_8))

        val payload = JSONObject()
            .put("message", finalMessage)
            .put("content", encodedContent)
        if (!existingSha.isNullOrBlank()) {
            payload.put("sha", existingSha)
        }
        if (!branch.isNullOrBlank()) {
            payload.put("branch", branch.trim())
        }

        val encodedPath = encodePathSegments(cleanPath)
        val req = baseRequest("$baseUrl/repos/$owner/$repo/contents/$encodedPath", token)
            .put(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = if (resp.code == 409) {
                        "تعارض في نسخة الملف على GitHub (تم تعديله مسبقاً). أعد المحاولة."
                    } else {
                        ErrorTranslator.fromHttpStatus(resp.code, body, "GitHub")
                    }
                    return@withContext Result.failure(Exception(msg))
                }
                val commitSha = try {
                    JSONObject(body).optJSONObject("commit")?.optString("sha", "").orEmpty().take(7)
                } catch (_: Exception) {
                    ""
                }
                val suffix = if (commitSha.isNotBlank()) " (commit: $commitSha)" else ""
                Result.success("تم رفع الملف $cleanPath إلى GitHub بنجاح$suffix")
            }
        } catch (t: Throwable) {
            Result.failure(Exception(ErrorTranslator.fromException(t, "GitHub")))
        }
    }

    internal fun baseRequest(url: String, token: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${token.trim()}")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Programmer-Android-App")

    internal fun encodePathSegments(path: String): String {
        if (path.isBlank()) return ""
        return path.split('/')
            .filter { it.isNotBlank() }
            .joinToString("/") { segment ->
                URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
    }

    companion object {
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()
    }
}
