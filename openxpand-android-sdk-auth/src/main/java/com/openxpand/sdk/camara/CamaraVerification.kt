package com.openxpand.sdk.camara

import com.openxpand.sdk.NumberVerificationResult
import com.openxpand.sdk.SimSwapResult
import kotlinx.coroutines.CancellationException

internal class CamaraVerification(private val client: CamaraApiClient) {
    suspend fun verifyNumber(accessToken: String, phoneNumber: String): NumberVerificationResult =
        try {
            NumberVerificationResult.Success(client.verifyNumber(accessToken, phoneNumber))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            NumberVerificationResult.Error("Number verification failed: ${e.message}", e)
        }

    suspend fun checkSimSwap(accessToken: String, phoneNumber: String): SimSwapResult =
        try {
            SimSwapResult.Success(client.checkSimSwap(accessToken, phoneNumber))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SimSwapResult.Error("SIM swap check failed: ${e.message}", e)
        }

    suspend fun verifyNumberAndSimSwap(accessToken: String, phoneNumber: String): NumberVerificationResult =
        when (val result = checkSimSwap(accessToken, phoneNumber)) {
            is SimSwapResult.Error -> NumberVerificationResult.Error(result.message, result.cause)
            is SimSwapResult.Success -> if (result.swapped) {
                NumberVerificationResult.SimSwapped
            } else {
                verifyNumber(accessToken, phoneNumber)
            }
        }
}
