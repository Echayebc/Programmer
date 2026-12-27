package com.programmer.assistant

import com.programmer.assistant.data.ApiSettings
import com.programmer.assistant.network.GitHubClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64

class GitHubClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: GitHubClient

    @Before
    fun setup() {
        server = MockWebServer().apply { start() }
        client = GitHubClient(baseUrl = server.url("").toString().trimEnd('/'))
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun parseRepoAcceptsOwnerRepoAndUrl() {
        assertEquals("ali" to "my-app", ApiSettings.parseRepo("ali/my-app"))
        assertEquals("ali" to "my-app", ApiSettings.parseRepo("https://github.com/ali/my-app.git"))
        assertEquals(null, ApiSettings.parseRepo("invalid-repo"))
    }

    @Test
    fun listContentsSortsDirectoriesFirst() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """
                [
                  {"name":"README.md","path":"README.md","type":"file","size":120},
                  {"name":"app","path":"app","type":"dir","size":0}
                ]
                """.trimIndent()
            )
        )
        val result = client.listContents("ghp_test", "ali/my-app").getOrThrow()
        assertEquals(2, result.size)
        assertTrue(result[0].isDirectory)
        assertEquals("app", result[0].name)
        assertFalse(result[1].isDirectory)

        val req = server.takeRequest()
        assertEquals("Bearer ghp_test", req.getHeader("Authorization"))
    }

    @Test
    fun getFileContentDecodesUtf8AndHandles404AsNewFile() = runTest {
        val arabicText = "println(\"مرحبا\")"
        val encoded = Base64.getEncoder().encodeToString(arabicText.toByteArray(Charsets.UTF_8))
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"name":"Main.kt","path":"src/Main.kt","type":"file","sha":"abc123","content":"$encoded"}"""
            )
        )
        val file = client.getFileContent("ghp_test", "ali/my-app", "src/Main.kt").getOrThrow()
        assertTrue(file.exists)
        assertEquals("abc123", file.sha)
        assertEquals(arabicText, file.content)

        server.enqueue(MockResponse().setResponseCode(404))
        val newFile = client.getFileContent("ghp_test", "ali/my-app", "src/New.kt").getOrThrow()
        assertFalse(newFile.exists)
        assertEquals("", newFile.content)
    }

    @Test
    fun uploadFileSendsPutWithCommitMessageAndSha() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"commit":{"sha":"1234567890abcdef"}}"""
            )
        )
        val res = client.uploadFile(
            token = "ghp_test",
            rawRepo = "ali/my-app",
            filePath = "src/Main.kt",
            content = "fun main() {}",
            commitMessage = "تحديث Main.kt",
            existingSha = "oldsha",
            branch = "main"
        )
        assertTrue(res.isSuccess)
        assertTrue(res.getOrThrow().contains("1234567"))

        val req = server.takeRequest()
        assertEquals("PUT", req.method)
        assertEquals("Bearer ghp_test", req.getHeader("Authorization"))
        val json = JSONObject(req.body.readUtf8())
        assertEquals("تحديث Main.kt", json.getString("message"))
        assertEquals("oldsha", json.getString("sha"))
        assertEquals("main", json.getString("branch"))
        val decoded = String(Base64.getDecoder().decode(json.getString("content")), Charsets.UTF_8)
        assertEquals("fun main() {}", decoded)
    }

    @Test
    fun uploadConflictReturnsArabicMessage() = runTest {
        server.enqueue(MockResponse().setResponseCode(409))
        val res = client.uploadFile("ghp_test", "ali/my-app", "src/Main.kt", "code", "msg", "sha")
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()!!.message!!.contains("تعارض"))
    }
}
