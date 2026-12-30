package com.openxpand.sdk

import okhttp3.HttpUrl.Companion.toHttpUrl

object OpenXpandScope {
    const val OPENID = "openid"
    const val NUMBER_VERIFICATION = "dpv:FraudPreventionAndDetection#number-verification"
    const val SIM_SWAP = "dpv:FraudPreventionAndDetection#sim-swap"
}

/**
 * Fixed product URLs for GET /auth requests (IP+port HTTPS and cellular HTTP).
 * Not configurable by the integrating app; the gateway for POST /token is set via
 * [OpenXpandConfig.baseGatewayUrl].
 */
object OpenXpandDefaults {
    const val BASE_AUTH_HTTPS_URL = "https://auth.openxpand.com"
    const val BASE_CELLULAR_HTTP_URL = "http://opengw.openxpand.com"
    const val BASE_CAMARA_API_URL = "https://api.openxpand.com"
}

data class OpenXpandConfig @JvmOverloads constructor(
    val clientId: String,
    val tenant: String,
    val redirectUri: String,
    /**
     * Optional. Required by Keycloak for confidential clients when exchanging the code at the token endpoint.
     * Leave empty for public clients (PKCE-only).
     */
    val clientSecret: String = "",
    /**
     * Gateway base URL (e.g. for token exchange). Authorization GET requests use
     * the fixed URLs in [OpenXpandDefaults] (auth HTTPS and cellular HTTP).
     */
    val baseGatewayUrl: String = "https://opengw.openxpand.com",
    /**
     * Base URL for the CAMARA APIs.
     * Override for staging or testing environments.
     */
    val baseCamaraApiUrl: String = OpenXpandDefaults.BASE_CAMARA_API_URL,
    /**
     * Timeout in ms to wait for the cellular network to become available.
     * On some Android 10 devices (e.g. Samsung) the cellular radio can take
     * longer than 10 s to wake from idle when WiFi is active.
     * Increase to 20 000–30 000 on affected devices.
     */
    val cellularNetworkTimeoutMs: Int = 20_000,
    /** OAuth scope tokens for both authorization methods. Each entry is one unencoded scope. */
    val scopes: Set<String> = setOf(OpenXpandScope.NUMBER_VERIFICATION)
) {
    internal val scopeParameter = scopes.also { values ->
        require(values.isNotEmpty()) { "At least one OAuth scope is required" }
        require(values.all { scope ->
            scope.isNotEmpty() && scope.all { it in '!'..'~' && it != '"' && it != '\\' }
        }) { "Each entry must be a single OAuth scope token" }
    }.joinToString(" ")

    internal fun authorizationUrl(endpoint: String, codeChallenge: String) =
        endpoint.toHttpUrl().newBuilder()
            .addQueryParameter("response_type", "code")
            .addQueryParameter("client_id", clientId)
            .addQueryParameter("redirect_uri", redirectUri)
            .addQueryParameter("scope", scopeParameter)
            .addQueryParameter("code_challenge", codeChallenge)
            .addQueryParameter("code_challenge_method", "S256")
            .build()

    val authEndpoint: String
        get() =
            "${OpenXpandDefaults.BASE_AUTH_HTTPS_URL}/auth/realms/$tenant/protocol/openid-connect/auth"

    val cellularAuthEndpoint: String
        get() =
            "${OpenXpandDefaults.BASE_CELLULAR_HTTP_URL}/auth/realms/$tenant/protocol/openid-connect/auth"

    val tokenEndpoint: String
        get() = "${baseGatewayUrl.trimEnd('/')}/auth/realms/$tenant/protocol/openid-connect/token"

    val simSwapEndpoint: String
        get() = "${baseCamaraApiUrl.trimEnd('/')}/api/camara/sim-swap/v0/check"

    val numberVerificationEndpoint: String
        get() = "${baseCamaraApiUrl.trimEnd('/')}/api/camara/number-verification/v0/verify"
}
