package com.openxpand.sdk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class OpenXpandConfigTest {

    @Test
    fun `authorization requests only Number Verification`() {
        assertEquals("dpv:FraudPreventionAndDetection#number-verification", config.authorizationUrl(config.authEndpoint, "challenge").queryParameter("scope"))
    }

    @Test
    fun `both endpoints encode built-in and custom scopes as one parameter`() {
        val custom = config.copy(scopes = setOf(
            OpenXpandScope.OPENID, OpenXpandScope.SIM_SWAP, OpenXpandScope.NUMBER_VERIFICATION, "custom:read"
        ))
        for (endpoint in listOf(custom.authEndpoint, custom.cellularAuthEndpoint)) {
            val url = custom.authorizationUrl(endpoint, "challenge")
            assertEquals(listOf("openid dpv:FraudPreventionAndDetection#sim-swap " +
                "dpv:FraudPreventionAndDetection#number-verification custom:read"), url.queryParameterValues("scope"))
            assertEquals(null, url.fragment)
        }
    }

    @Test
    fun `SIM Swap can be requested alone`() {
        val custom = config.copy(scopes = setOf(OpenXpandScope.SIM_SWAP))
        assertEquals(OpenXpandScope.SIM_SWAP, custom.scopeParameter)
    }

    @Test
    fun `rejects missing and malformed scope tokens`() {
        for (invalid in listOf(emptySet(), setOf(""), setOf("openid extra"), setOf("a\nb"))) {
            assertThrows(IllegalArgumentException::class.java) { config.copy(scopes = invalid) }
        }
    }

    private val config = OpenXpandConfig(
        clientId = "test-client",
        tenant = "acme",
        redirectUri = "https://app.example.com/callback"
    )

    @Test
    fun `authEndpoint uses fixed HTTPS base URL and tenant`() {
        assertEquals(
            "https://auth.openxpand.com/auth/realms/acme/protocol/openid-connect/auth",
            config.authEndpoint
        )
    }

    @Test
    fun `cellularAuthEndpoint uses fixed HTTP base URL and tenant`() {
        assertEquals(
            "http://opengw.openxpand.com/auth/realms/acme/protocol/openid-connect/auth",
            config.cellularAuthEndpoint
        )
    }

    @Test
    fun `tokenEndpoint uses default gateway URL and tenant`() {
        assertEquals(
            "https://opengw.openxpand.com/auth/realms/acme/protocol/openid-connect/token",
            config.tokenEndpoint
        )
    }

    @Test
    fun `tokenEndpoint strips trailing slash from baseGatewayUrl`() {
        val configWithSlash = config.copy(baseGatewayUrl = "https://opengw.openxpand.com/")
        assertEquals(
            "https://opengw.openxpand.com/auth/realms/acme/protocol/openid-connect/token",
            configWithSlash.tokenEndpoint
        )
    }

    @Test
    fun `tokenEndpoint uses custom gateway URL`() {
        val configCustomGw = config.copy(baseGatewayUrl = "https://my-gateway.example.com")
        assertEquals(
            "https://my-gateway.example.com/auth/realms/acme/protocol/openid-connect/token",
            configCustomGw.tokenEndpoint
        )
    }

    @Test
    fun `clientSecret defaults to empty string`() {
        assertEquals("", config.clientSecret)
    }

    @Test
    fun `simSwapEndpoint uses default CAMARA base URL`() {
        assertEquals(
            "https://api.openxpand.com/api/camara/sim-swap/v0/check",
            config.simSwapEndpoint
        )
    }

    @Test
    fun `numberVerificationEndpoint uses default CAMARA base URL`() {
        assertEquals(
            "https://api.openxpand.com/api/camara/number-verification/v0/verify",
            config.numberVerificationEndpoint
        )
    }

    @Test
    fun `simSwapEndpoint uses custom baseCamaraApiUrl`() {
        val custom = config.copy(baseCamaraApiUrl = "https://staging.api.openxpand.com")
        assertEquals(
            "https://staging.api.openxpand.com/api/camara/sim-swap/v0/check",
            custom.simSwapEndpoint
        )
    }

    @Test
    fun `numberVerificationEndpoint strips trailing slash from baseCamaraApiUrl`() {
        val custom = config.copy(baseCamaraApiUrl = "https://api.openxpand.com/")
        assertEquals(
            "https://api.openxpand.com/api/camara/number-verification/v0/verify",
            custom.numberVerificationEndpoint
        )
    }

    @Test
    fun `endpoints reflect tenant change`() {
        val other = config.copy(tenant = "telecom")
        assertEquals(
            "https://auth.openxpand.com/auth/realms/telecom/protocol/openid-connect/auth",
            other.authEndpoint
        )
        assertEquals(
            "https://opengw.openxpand.com/auth/realms/telecom/protocol/openid-connect/token",
            other.tokenEndpoint
        )
    }
}
