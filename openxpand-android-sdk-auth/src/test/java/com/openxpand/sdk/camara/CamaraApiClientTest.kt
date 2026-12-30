package com.openxpand.sdk.camara

import com.openxpand.sdk.NumberVerificationResult
import com.openxpand.sdk.OpenXpandConfig
import com.openxpand.sdk.SimSwapResult
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class CamaraApiClientTest {

    private lateinit var mockServer: MockWebServer
    private lateinit var client: CamaraApiClient

    @Before
    fun setUp() {
        mockServer = MockWebServer()
        mockServer.start()
        val config = OpenXpandConfig(
            clientId = "test-client",
            tenant = "acme",
            redirectUri = "https://app.example.com/callback",
            baseCamaraApiUrl = mockServer.url("/").toString().trimEnd('/')
        )
        client = CamaraApiClient(config)
    }

    @After
    fun tearDown() {
        mockServer.shutdown()
    }

    @Test
    fun `verifyNumber returns true when number matches`() = runTest {
        mockServer.enqueue(MockResponse()
            .setResponseCode(200)
            .setBody("""{"devicePhoneNumberVerified":true}"""))

        assertTrue(client.verifyNumber("token", "+541198765432"))
        assertEquals(1, mockServer.requestCount)
        val request = mockServer.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/camara/number-verification/v0/verify", request.path)
    }

    @Test
    fun `verifyNumber returns false when number does not match`() = runTest {
        mockServer.enqueue(MockResponse()
            .setResponseCode(200)
            .setBody("""{"devicePhoneNumberVerified":false}"""))

        assertFalse(client.verifyNumber("token", "+541198765432"))
    }

    @Test
    fun `verifyNumber sends Bearer token in Authorization header`() = runTest {
        mockServer.enqueue(MockResponse()
            .setResponseCode(200)
            .setBody("""{"devicePhoneNumberVerified":true}"""))

        client.verifyNumber("my-token", "+541198765432")

        assertEquals("Bearer my-token", mockServer.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `verifyNumber sends phoneNumber in request body`() = runTest {
        mockServer.enqueue(MockResponse()
            .setResponseCode(200)
            .setBody("""{"devicePhoneNumberVerified":true}"""))

        client.verifyNumber("token", "+541198765432")

        assertTrue(mockServer.takeRequest().body.readUtf8().contains("+541198765432"))
    }

    @Test
    fun `verifyNumber throws CamaraApiException on HTTP error`() = runTest {
        mockServer.enqueue(MockResponse().setResponseCode(403).setBody("Forbidden"))

        try {
            client.verifyNumber("token", "+541198765432")
            fail("Expected CamaraApiException")
        } catch (e: CamaraApiException) {
            assertTrue(e.message!!.contains("403"))
        }
    }

    @Test
    fun `standalone SIM Swap posts only to check with the supplied credentials`() = runTest {
        mockServer.enqueue(MockResponse().setBody("""{"swapped":true}"""))
        val result = CamaraVerification(client).checkSimSwap("external", "+541198765432")
        assertEquals(SimSwapResult.Success(true), result)
        assertEquals(1, mockServer.requestCount)
        val request = mockServer.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/camara/sim-swap/v0/check", request.path)
        assertEquals("Bearer external", request.getHeader("Authorization"))
        assertTrue(request.body.readUtf8().contains("+541198765432"))
    }

    @Test
    fun `combined flow verifies only after negative SIM Swap and preserves mismatch`() = runTest {
        mockServer.enqueue(MockResponse().setBody("""{"swapped":false}"""))
        mockServer.enqueue(MockResponse().setBody("""{"devicePhoneNumberVerified":false}"""))
        val result = CamaraVerification(client).verifyNumberAndSimSwap("external", "+541198765432")
        assertEquals(NumberVerificationResult.Success(false), result)
        assertEquals(2, mockServer.requestCount)
        assertEquals("/api/camara/sim-swap/v0/check", mockServer.takeRequest().path)
        assertEquals("/api/camara/number-verification/v0/verify", mockServer.takeRequest().path)
    }

    @Test
    fun `combined flow stops on recent swap`() = runTest {
        mockServer.enqueue(MockResponse().setBody("""{"swapped":true}"""))
        val result = CamaraVerification(client).verifyNumberAndSimSwap("external", "+541198765432")
        assertEquals(NumberVerificationResult.SimSwapped, result)
        assertEquals(1, mockServer.requestCount)
    }

    @Test
    fun `combined flow stops on SIM Swap failure`() = runTest {
        mockServer.enqueue(MockResponse().setResponseCode(403))
        val result = CamaraVerification(client).verifyNumberAndSimSwap("external", "+541198765432")
        assertTrue(result is NumberVerificationResult.Error)
        assertEquals(1, mockServer.requestCount)
    }
}
