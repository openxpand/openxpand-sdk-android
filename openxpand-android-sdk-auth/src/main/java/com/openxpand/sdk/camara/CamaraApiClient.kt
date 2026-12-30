package com.openxpand.sdk.camara

import com.openxpand.sdk.OpenXpandConfig
import com.openxpand.sdk.internal.SdkHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

internal class CamaraApiClient(private val config: OpenXpandConfig) {

    private val client = SdkHttpClient.newBuilder().build()
    private val jsonMediaType = "application/json".toMediaType()

    suspend fun verifyNumber(accessToken: String, phoneNumber: String): Boolean =
        post(config.numberVerificationEndpoint, accessToken, phoneNumber, "Number verification")
            .getBoolean("devicePhoneNumberVerified")

    suspend fun checkSimSwap(accessToken: String, phoneNumber: String): Boolean =
        post(config.simSwapEndpoint, accessToken, phoneNumber, "SIM swap")
            .getBoolean("swapped")

    private suspend fun post(endpoint: String, accessToken: String, phoneNumber: String, operation: String) =
        withContext(Dispatchers.IO) {
            val body = JSONObject().put("phoneNumber", phoneNumber)
                .toString()
                .toRequestBody(jsonMediaType)

            val request = Request.Builder()
                .url(endpoint)
                .post(body)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: ""

            if (!response.isSuccessful) {
                throw CamaraApiException("$operation failed: HTTP ${response.code}. $responseBody")
            }

            JSONObject(responseBody)
        }
}

class CamaraApiException(message: String, cause: Throwable? = null) : Exception(message, cause)
