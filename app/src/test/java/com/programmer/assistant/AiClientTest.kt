package com.programmer.assistant

import com.programmer.assistant.data.AiProvider
import com.programmer.assistant.data.AiResponse
import com.programmer.assistant.data.ApiSettings
import com.programmer.assistant.network.AiClient
import com.programmer.assistant.network.AiEndpoints
import com.programmer.assistant.network.ErrorTranslator
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class AiClientTest {

    private lateinit var geminiServer: MockWebServer
    private lateinit var groqServer: MockWebServer
    private lateinit var openRouterServer: MockWebServer
    private lateinit var client: AiClient

    @Before
    fun setup() {
        geminiServer = MockWebServer().apply { start() }
        groqServer = MockWebServer().apply { start() }
        openRouterServer = MockWebServer().apply { start() }
        client = AiClient(
            endpoints = AiEndpoints(
                geminiBaseUrl = geminiServer.url("").toString().trimEnd('/'),
                groqBaseUrl = groqServer.url("").toString().trimEnd('/'),
                openRouterBaseUrl = openRouterServer.url("").toString().trimEnd('/')
            )
        )
    }

    @After
    fun tearDown() {
        geminiServer.shutdown()
        groqServer.shutdown()
        openRouterServer.shutdown()
    }

    @Test
    fun fallsBackFromGeminiQuotaErrorToGroq() = runTest {
        geminiServer.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":"quota exceeded"}"""))
        groqServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"choices":[{"message":{"content":"رد من Groq"}}]}"""
            )
        )

        val settings = ApiSettings(
            geminiKey = "gem-secret",
            groqKey = "groq-secret",
            openRouterKey = "or-secret"
        )
        val result = client.askWithFallback("اكتب دالة", settings) as AiResponse.Success

        assertEquals(AiProvider.GROQ, result.provider)
        assertEquals("رد من Groq", result.text)
        assertEquals(2, result.attempts.size)
        assertFalse(result.attempts[0].succeeded)
        assertTrue(result.attempts[1].succeeded)

        // Strict key isolation: Gemini only got Gemini key; Groq only got Groq key
        val gemReq = geminiServer.takeRequest()
        assertEquals("gem-secret", gemReq.getHeader("x-goog-api-key"))
        assertNull(gemReq.getHeader("Authorization"))

        val groqReq = groqServer.takeRequest()
        assertEquals("Bearer groq-secret", groqReq.getHeader("Authorization"))
        assertNull(groqReq.getHeader("x-goog-api-key"))
        assertEquals(0, openRouterServer.requestCount)
    }

    @Test
    fun fallsBackThroughAllProvidersToOpenRouter() = runTest {
        geminiServer.enqueue(MockResponse().setResponseCode(500))
        groqServer.enqueue(MockResponse().setResponseCode(429))
        openRouterServer.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"choices":[{"message":{"content":"رد من OpenRouter"}}]}"""
            )
        )

        val settings = ApiSettings(
            geminiKey = "gem-secret",
            groqKey = "groq-secret",
            openRouterKey = "or-secret"
        )
        val result = client.askWithFallback("سؤال", settings) as AiResponse.Success
        assertEquals(AiProvider.OPENROUTER, result.provider)
        assertEquals("رد من OpenRouter", result.text)
        assertEquals(3, result.attempts.size)

        val orReq = openRouterServer.takeRequest()
        assertEquals("Bearer or-secret", orReq.getHeader("Authorization"))
    }

    @Test
    fun returnsArabicFailureWhenNoKeysConfigured() = runTest {
        val result = client.askWithFallback("سؤال", ApiSettings()) as AiResponse.Failure
        assertTrue(result.message.contains("مفتاح"))
    }

    @Test
    fun testKeyValidatesAgainstRespectiveEndpoint() = runTest {
        geminiServer.enqueue(MockResponse().setResponseCode(401))
        val badResult = client.testKey(AiProvider.GEMINI, "bad-key", "gemini-2.5-flash")
        assertFalse(badResult.isSuccess)
        assertTrue(badResult.message.contains("غير صحيح"))

        groqServer.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[]}"""))
        val okResult = client.testKey(AiProvider.GROQ, "good-key", "llama-3.3-70b-versatile")
        assertTrue(okResult.isSuccess)
        assertTrue(okResult.message.contains("بنجاح"))
    }

    @Test
    fun errorTranslatorProducesClearArabicMessages() {
        assertTrue(ErrorTranslator.fromHttpStatus(429, "", "Gemini").contains("الحد"))
        assertTrue(ErrorTranslator.fromHttpStatus(401, "", "Groq").contains("غير صحيح"))
        assertTrue(ErrorTranslator.fromException(UnknownHostException(), "Gemini").contains("الإنترنت"))
        assertTrue(ErrorTranslator.fromException(SocketTimeoutException(), "Groq").contains("مهلة"))
    }
}
