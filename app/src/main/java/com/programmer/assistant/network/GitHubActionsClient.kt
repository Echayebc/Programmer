package com.programmer.assistant.network

import com.programmer.assistant.data.ApiSettings
import com.programmer.assistant.data.BuildArtifact
import com.programmer.assistant.data.BuildStatus
import com.programmer.assistant.data.WorkflowInfo
import com.programmer.assistant.data.WorkflowRunState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Handles GitHub Actions workflows, polling status, extracting failure reasons from logs,
 * and downloading/unzipping APK artifacts safely.
 *
 * Security: API client disables redirects so the GitHub token is sent strictly to api.github.com.
 * Signed redirect URLs for logs and artifacts are downloaded with a separate credential-free client.
 */
class GitHubActionsClient(
    private val apiClient: OkHttpClient = defaultApiClient(),
    private val downloadClient: OkHttpClient = defaultDownloadClient(),
    private val baseUrl: String = "https://api.github.com"
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun listWorkflows(token: String, rawRepo: String): Result<List<WorkflowInfo>> =
        withContext(Dispatchers.IO) {
            val (owner, repo) = ApiSettings.parseRepo(rawRepo)
                ?: return@withContext Result.failure(Exception("اسم المستودع غير صحيح. اكتبه بالصيغة: owner/repo"))
            if (token.isBlank()) {
                return@withContext Result.failure(Exception("يرجى حفظ رمز GitHub في الإعدادات أولاً."))
            }

            val req = baseRequest("$baseUrl/repos/$owner/$repo/actions/workflows", token).get().build()
            try {
                apiClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(
                            Exception(ErrorTranslator.fromHttpStatus(resp.code, body, "GitHub Actions"))
                        )
                    }
                    val arr = JSONObject(body).optJSONArray("workflows")
                        ?: return@withContext Result.success(emptyList())
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            if (obj.optString("state") == "active") {
                                add(
                                    WorkflowInfo(
                                        id = obj.getLong("id"),
                                        name = obj.optString("name"),
                                        path = obj.optString("path"),
                                        state = obj.optString("state")
                                    )
                                )
                            }
                        }
                    }
                    Result.success(list)
                }
            } catch (t: Throwable) {
                Result.failure(Exception(ErrorTranslator.fromException(t, "GitHub Actions")))
            }
        }

    fun pickBuildWorkflow(workflows: List<WorkflowInfo>): WorkflowInfo? {
        if (workflows.isEmpty()) return null
        val keywords = listOf("apk", "android", "build", "ci")
        return workflows.firstOrNull { wf ->
            val hay = "${wf.name} ${wf.path}".lowercase()
            keywords.any { it in hay }
        } ?: workflows.first()
    }

    suspend fun triggerWorkflow(
        token: String,
        rawRepo: String,
        workflowId: Long,
        branch: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val (owner, repo) = ApiSettings.parseRepo(rawRepo)
            ?: return@withContext Result.failure(Exception("اسم المستودع غير صحيح. اكتبه بالصيغة: owner/repo"))
        if (token.isBlank()) {
            return@withContext Result.failure(Exception("يرجى حفظ رمز GitHub في الإعدادات أولاً."))
        }

        val payload = JSONObject().put("ref", branch.trim().ifBlank { "main" })
        val req = baseRequest("$baseUrl/repos/$owner/$repo/actions/workflows/$workflowId/dispatches", token)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        try {
            apiClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (resp.code == 204 || resp.isSuccessful) {
                    Result.success(Unit)
                } else if (resp.code == 422) {
                    Result.failure(
                        Exception(
                            "ملف سير العمل في المستودع لا يدعم التشغيل اليدوي (أضف workflow_dispatch تحت on: في ملف .github/workflows)."
                        )
                    )
                } else if (resp.code == 403) {
                    Result.failure(
                        Exception("رمز GitHub لا يملك صلاحية تشغيل Actions (فعّل صلاحية actions:write أو repo).")
                    )
                } else {
                    Result.failure(Exception(ErrorTranslator.fromHttpStatus(resp.code, body, "GitHub Actions")))
                }
            }
        } catch (t: Throwable) {
            Result.failure(Exception(ErrorTranslator.fromException(t, "GitHub Actions")))
        }
    }

    suspend fun fetchLatestRun(
        token: String,
        rawRepo: String,
        workflowId: Long? = null,
        afterIsoTime: String? = null
    ): Result<WorkflowRunState?> = withContext(Dispatchers.IO) {
        val (owner, repo) = ApiSettings.parseRepo(rawRepo)
            ?: return@withContext Result.failure(Exception("اسم المستودع غير صحيح. اكتبه بالصيغة: owner/repo"))

        val url = if (workflowId != null) {
            "$baseUrl/repos/$owner/$repo/actions/workflows/$workflowId/runs?per_page=5"
        } else {
            "$baseUrl/repos/$owner/$repo/actions/runs?per_page=5"
        }

        val req = baseRequest(url, token).get().build()
        try {
            apiClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        Exception(ErrorTranslator.fromHttpStatus(resp.code, body, "GitHub Actions"))
                    )
                }
                val runs = JSONObject(body).optJSONArray("workflow_runs")
                    ?: return@withContext Result.success(null)
                if (runs.length() == 0) return@withContext Result.success(null)

                var chosen: JSONObject? = null
                for (i in 0 until runs.length()) {
                    val obj = runs.getJSONObject(i)
                    val created = obj.optString("created_at")
                    if (afterIsoTime == null || created >= afterIsoTime) {
                        chosen = obj
                        break
                    }
                }
                val runObj = chosen ?: return@withContext Result.success(null)

                val runId = runObj.getLong("id")
                val status = mapRunStatus(
                    runStatus = runObj.optString("status"),
                    conclusion = if (runObj.isNull("conclusion")) null else runObj.optString("conclusion")
                )

                var state = WorkflowRunState(
                    runId = runId,
                    runNumber = runObj.optInt("run_number", 0),
                    workflowName = runObj.optString("name", "Build"),
                    status = status,
                    htmlUrl = runObj.optString("html_url"),
                    createdAt = runObj.optString("created_at")
                )

                if (status == BuildStatus.FAILED) {
                    val failureDetails = fetchFailureReason(token, owner, repo, runId)
                    state = state.copy(
                        failedJobName = failureDetails.first,
                        failedStepName = failureDetails.second,
                        failureReason = failureDetails.third
                    )
                } else if (status == BuildStatus.SUCCESS) {
                    val artifact = fetchBestApkArtifact(token, owner, repo, runId)
                    state = state.copy(apkArtifact = artifact)
                }

                Result.success(state)
            }
        } catch (t: Throwable) {
            Result.failure(Exception(ErrorTranslator.fromException(t, "GitHub Actions")))
        }
    }

    suspend fun downloadAndExtractApk(
        token: String,
        rawRepo: String,
        artifactId: Long,
        targetDir: File,
        onProgress: (percent: Int) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        val (owner, repo) = ApiSettings.parseRepo(rawRepo)
            ?: return@withContext Result.failure(Exception("اسم المستودع غير صحيح."))

        val apiUrl = "$baseUrl/repos/$owner/$repo/actions/artifacts/$artifactId/zip"
        val req = baseRequest(apiUrl, token).get().build()

        val tempZip = File(targetDir, "artifact_$artifactId.zip")
        try {
            targetDir.mkdirs()

            // Step 1: Request GitHub API without following redirects so token stays on api.github.com
            val downloadUrl = apiClient.newCall(req).execute().use { resp ->
                if (resp.code in 301..308) {
                    resp.header("Location")
                        ?: return@withContext Result.failure(Exception("لم يُعد GitHub رابط تحميل للملف."))
                } else if (resp.isSuccessful) {
                    // Direct response (e.g. in unit tests with MockWebServer)
                    val total = resp.body?.contentLength() ?: -1L
                    resp.body?.byteStream()?.use { input ->
                        writeStreamToFile(input, tempZip, total, onProgress)
                    } ?: return@withContext Result.failure(Exception("ملف التحميل فارغ."))
                    null
                } else {
                    val body = resp.body?.string().orEmpty()
                    return@withContext Result.failure(
                        Exception(ErrorTranslator.fromHttpStatus(resp.code, body, "GitHub Artifact"))
                    )
                }
            }

            // Step 2: Download ZIP from signed redirect URL with NO Authorization header
            if (downloadUrl != null) {
                val dlReq = Request.Builder().url(downloadUrl).get().build()
                downloadClient.newCall(dlReq).execute().use { dlResp ->
                    if (!dlResp.isSuccessful) {
                        return@withContext Result.failure(
                            Exception(ErrorTranslator.fromHttpStatus(dlResp.code, "", "تحميل APK"))
                        )
                    }
                    val total = dlResp.body?.contentLength() ?: -1L
                    dlResp.body?.byteStream()?.use { input ->
                        writeStreamToFile(input, tempZip, total, onProgress)
                    } ?: return@withContext Result.failure(Exception("ملف التحميل فارغ."))
                }
            }

            // Step 3: Safely extract the .apk file from the ZIP
            val apkFile = extractApkFromZip(tempZip, targetDir)
                ?: return@withContext Result.failure(
                    Exception("لم يتم العثور على ملف APK داخل الحزمة الناتجة من البناء.")
                )
            tempZip.delete()
            onProgress(100)
            Result.success(apkFile)
        } catch (t: Throwable) {
            tempZip.delete()
            Result.failure(Exception(ErrorTranslator.fromException(t, "تحميل APK")))
        }
    }

    private fun fetchFailureReason(
        token: String,
        owner: String,
        repo: String,
        runId: Long
    ): Triple<String?, String?, String> {
        return try {
            val jobsReq = baseRequest("$baseUrl/repos/$owner/$repo/actions/runs/$runId/jobs", token).get().build()
            var failedJobId: Long? = null
            var failedJobName: String? = null
            var failedStepName: String? = null

            apiClient.newCall(jobsReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return Triple(null, null, "تعذر جلب تفاصيل المهمة الفاشلة (رمز ${resp.code}).")
                }
                val jobs = JSONObject(resp.body?.string().orEmpty()).optJSONArray("jobs")
                if (jobs != null) {
                    for (i in 0 until jobs.length()) {
                        val job = jobs.getJSONObject(i)
                        if (job.optString("conclusion") == "failure" || job.optString("conclusion") == "timed_out") {
                            failedJobId = job.optLong("id")
                            failedJobName = job.optString("name")
                            val steps = job.optJSONArray("steps")
                            if (steps != null) {
                                for (s in 0 until steps.length()) {
                                    val step = steps.getJSONObject(s)
                                    if (step.optString("conclusion") == "failure") {
                                        failedStepName = step.optString("name")
                                        break
                                    }
                                }
                            }
                            break
                        }
                    }
                }
            }

            val jobId = failedJobId ?: return Triple(failedJobName, failedStepName, "فشل البناء بدون سجل خطأ واضح.")

            // Fetch job logs safely (strip Authorization on redirect!)
            val logApiReq = baseRequest("$baseUrl/repos/$owner/$repo/actions/jobs/$jobId/logs", token).get().build()
            val logText = apiClient.newCall(logApiReq).execute().use { resp ->
                if (resp.code in 301..308) {
                    val redirectUrl = resp.header("Location") ?: return@use ""
                    val cleanReq = Request.Builder().url(redirectUrl).get().build()
                    downloadClient.newCall(cleanReq).execute().use { r2 ->
                        if (r2.isSuccessful) r2.body?.string().orEmpty() else ""
                    }
                } else if (resp.isSuccessful) {
                    resp.body?.string().orEmpty()
                } else {
                    ""
                }
            }

            val reason = extractFailureReason(logText, failedStepName)
            Triple(failedJobName, failedStepName, reason)
        } catch (t: Throwable) {
            Triple(null, null, ErrorTranslator.fromException(t, "سجل البناء"))
        }
    }

    private fun fetchBestApkArtifact(
        token: String,
        owner: String,
        repo: String,
        runId: Long
    ): BuildArtifact? {
        return try {
            val req = baseRequest("$baseUrl/repos/$owner/$repo/actions/runs/$runId/artifacts", token).get().build()
            apiClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("artifacts") ?: return null
                val valid = buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val expired = obj.optBoolean("expired", false)
                        if (!expired) {
                            add(
                                BuildArtifact(
                                    id = obj.getLong("id"),
                                    name = obj.optString("name"),
                                    sizeBytes = obj.optLong("size_in_bytes", 0L),
                                    expired = false
                                )
                            )
                        }
                    }
                }
                valid.firstOrNull { "apk" in it.name.lowercase() }
                    ?: valid.firstOrNull { "debug" in it.name.lowercase() || "app" in it.name.lowercase() || "release" in it.name.lowercase() }
                    ?: valid.firstOrNull()
            }
        } catch (_: Exception) {
            null
        }
    }

    internal fun mapRunStatus(runStatus: String, conclusion: String?): BuildStatus {
        return when (runStatus.lowercase()) {
            "queued", "waiting", "pending", "requested" -> BuildStatus.QUEUED
            "in_progress" -> BuildStatus.IN_PROGRESS
            "completed" -> when (conclusion?.lowercase()) {
                "success" -> BuildStatus.SUCCESS
                "cancelled" -> BuildStatus.CANCELLED
                else -> BuildStatus.FAILED
            }
            else -> BuildStatus.IN_PROGRESS
        }
    }

    internal fun extractFailureReason(logText: String, failedStepName: String? = null): String {
        val rawLines = logText.replace("\r\n", "\n")
            .split("\n")
            .map { stripTimestampPrefix(it).trimEnd() }
            .filter { it.isNotBlank() }

        if (rawLines.isEmpty()) {
            return if (!failedStepName.isNullOrBlank()) {
                "فشلت الخطوة: $failedStepName (لا يتوفر سجل نصي إضافي)."
            } else {
                "فشل البناء ولم يتوفر سجل خطأ نصي."
            }
        }

        val errorPatterns = listOf(
            "FAILURE:",
            "What went wrong:",
            "##[error]",
            "BUILD FAILED",
            "Exception",
            "e: file://",
            "e: ",
            "error:",
            "Execution failed for task",
            "Task :app:",
            "FAILED"
        )

        val matchedIndices = mutableListOf<Int>()
        rawLines.forEachIndexed { idx, line ->
            if (errorPatterns.any { pat -> line.contains(pat, ignoreCase = true) }) {
                matchedIndices.add(idx)
            }
        }

        val snippetLines = if (matchedIndices.isNotEmpty()) {
            val selected = linkedSetOf<String>()
            // Grab key error lines plus 1 line of context after each (limit total to 25 lines)
            for (idx in matchedIndices.takeLast(14)) {
                selected.add(rawLines[idx])
                if (idx + 1 < rawLines.size && selected.size < 25) {
                    selected.add(rawLines[idx + 1])
                }
                if (selected.size >= 25) break
            }
            selected.toList()
        } else {
            rawLines.takeLast(20)
        }

        return snippetLines.joinToString("\n").take(3000)
    }

    private fun stripTimestampPrefix(line: String): String {
        // GitHub Actions log lines often start with "2026-12-27T15:00:00.1234567Z "
        return line.replace(Regex("""^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d+Z\s*"""), "")
    }

    private fun writeStreamToFile(
        input: java.io.InputStream,
        dest: File,
        totalBytes: Long,
        onProgress: (Int) -> Unit
    ) {
        val buffer = ByteArray(16 * 1024)
        var downloaded = 0L
        var lastPct = -1
        FileOutputStream(dest).use { out ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
                downloaded += read
                if (totalBytes > 0) {
                    val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 99)
                    if (pct != lastPct) {
                        lastPct = pct
                        onProgress(pct)
                    }
                }
            }
        }
    }

    internal fun extractApkFromZip(zipFile: File, targetDir: File): File? {
        val canonicalTarget = targetDir.canonicalPath + File.separator
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.lowercase().endsWith(".apk")) {
                    val safeName = File(entry.name).name.ifBlank { "app.apk" }
                    val outFile = File(targetDir, safeName)
                    if (!outFile.canonicalPath.startsWith(canonicalTarget)) {
                        throw SecurityException("مسار غير آمن داخل الحزمة المضغوطة")
                    }
                    FileOutputStream(outFile).use { fos ->
                        zis.copyTo(fos)
                    }
                    return outFile
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return null
    }

    private fun baseRequest(url: String, token: String): Request.Builder =
        Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${token.trim()}")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .header("User-Agent", "Programmer-Android-App")

    companion object {
        fun defaultApiClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

        fun defaultDownloadClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
