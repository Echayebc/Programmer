package com.programmer.assistant

import com.programmer.assistant.data.BuildStatus
import com.programmer.assistant.data.WorkflowInfo
import com.programmer.assistant.network.GitHubActionsClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class GitHubActionsClientTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var apiServer: MockWebServer
    private lateinit var blobServer: MockWebServer
    private lateinit var client: GitHubActionsClient

    @Before
    fun setup() {
        apiServer = MockWebServer().apply { start() }
        blobServer = MockWebServer().apply { start() }
        client = GitHubActionsClient(baseUrl = apiServer.url("").toString().trimEnd('/'))
    }

    @After
    fun tearDown() {
        apiServer.shutdown()
        blobServer.shutdown()
    }

    @Test
    fun picksBestBuildWorkflowAndTriggersDispatch() = runTest {
        val list = listOf(
            WorkflowInfo(1, "Docs", ".github/workflows/docs.yml", "active"),
            WorkflowInfo(2, "Build Android APK", ".github/workflows/build.yml", "active")
        )
        val picked = client.pickBuildWorkflow(list)
        assertEquals(2L, picked?.id)

        apiServer.enqueue(MockResponse().setResponseCode(204))
        val ok = client.triggerWorkflow("ghp_secret", "ali/app", 2L, "main")
        assertTrue(ok.isSuccess)
        val req = apiServer.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("Bearer ghp_secret", req.getHeader("Authorization"))

        apiServer.enqueue(MockResponse().setResponseCode(422))
        val err = client.triggerWorkflow("ghp_secret", "ali/app", 2L, "main")
        assertTrue(err.isFailure)
        assertTrue(err.exceptionOrNull()!!.message!!.contains("workflow_dispatch"))
    }

    @Test
    fun failedRunFetchesLogViaRedirectWithoutLeakingToken() = runTest {
        // 1. /actions/runs
        apiServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "workflow_runs": [
                    {
                      "id": 99,
                      "run_number": 7,
                      "name": "Build Android APK",
                      "status": "completed",
                      "conclusion": "failure",
                      "html_url": "https://github.com/ali/app/actions/runs/99",
                      "created_at": "2026-12-27T15:00:00Z"
                    }
                  ]
                }
                """.trimIndent()
            )
        )
        // 2. /runs/99/jobs
        apiServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                {
                  "jobs": [
                    {
                      "id": 555,
                      "name": "build",
                      "conclusion": "failure",
                      "steps": [
                        {"name": "Checkout", "conclusion": "success"},
                        {"name": "Build APK", "conclusion": "failure"}
                      ]
                    }
                  ]
                }
                """.trimIndent()
            )
        )
        // 3. /jobs/555/logs redirects to blobServer
        val logRedirectUrl = blobServer.url("/logs/job-555.txt").toString()
        apiServer.enqueue(
            MockResponse().setResponseCode(302).setHeader("Location", logRedirectUrl)
        )
        blobServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                2026-12-27T15:01:00.000Z Compiling Kotlin...
                2026-12-27T15:01:05.000Z e: file:///src/Main.kt:12:5 Unresolved reference: foo
                2026-12-27T15:01:06.000Z FAILURE: Build failed with an exception.
                """.trimIndent()
            )
        )

        val run = client.fetchLatestRun("ghp_secret", "ali/app").getOrThrow()
        assertNotNull(run)
        assertEquals(BuildStatus.FAILED, run!!.status)
        assertEquals("build", run.failedJobName)
        assertEquals("Build APK", run.failedStepName)
        assertTrue(run.failureReason!!.contains("Unresolved reference: foo"))

        // Critical security check: token was NOT sent to blobServer!
        val blobReq = blobServer.takeRequest()
        assertNull(blobReq.getHeader("Authorization"))
    }

    @Test
    fun downloadAndExtractApkStripsTokenOnRedirect() = runTest {
        val fakeApkBytes = "FAKE-APK-CONTENT".toByteArray(Charsets.UTF_8)
        val zipBytes = createZipWithSingleEntry("app-debug.apk", fakeApkBytes)

        val artifactRedirectUrl = blobServer.url("/artifact/app.zip").toString()
        apiServer.enqueue(
            MockResponse().setResponseCode(302).setHeader("Location", artifactRedirectUrl)
        )
        blobServer.enqueue(
            MockResponse().setResponseCode(200).setBody(Buffer().write(zipBytes))
        )

        val outDir = tempFolder.newFolder("apks")
        val apkFile = client.downloadAndExtractApk(
            token = "ghp_secret",
            rawRepo = "ali/app",
            artifactId = 42L,
            targetDir = outDir
        ).getOrThrow()

        assertTrue(apkFile.exists())
        assertEquals("app-debug.apk", apkFile.name)
        assertEquals("FAKE-APK-CONTENT", apkFile.readText(Charsets.UTF_8))

        // Token must stay strictly on apiServer, never forwarded to blobServer
        assertEquals("Bearer ghp_secret", apiServer.takeRequest().getHeader("Authorization"))
        assertNull(blobServer.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun mapsRunStatusesAccurately() {
        assertEquals(BuildStatus.QUEUED, client.mapRunStatus("queued", null))
        assertEquals(BuildStatus.IN_PROGRESS, client.mapRunStatus("in_progress", null))
        assertEquals(BuildStatus.SUCCESS, client.mapRunStatus("completed", "success"))
        assertEquals(BuildStatus.FAILED, client.mapRunStatus("completed", "failure"))
        assertEquals(BuildStatus.CANCELLED, client.mapRunStatus("completed", "cancelled"))
    }

    private fun createZipWithSingleEntry(entryName: String, content: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            zos.putNextEntry(ZipEntry(entryName))
            zos.write(content)
            zos.closeEntry()
        }
        return baos.toByteArray()
    }
}
