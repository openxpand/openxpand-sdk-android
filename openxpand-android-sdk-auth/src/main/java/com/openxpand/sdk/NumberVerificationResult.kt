package com.openxpand.sdk

sealed class NumberVerificationResult {
    data class Success(val verified: Boolean) : NumberVerificationResult()

    /** Only returned by verifyNumberAndSimSwap when the SIM was recently swapped. */
    object SimSwapped : NumberVerificationResult()

    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : NumberVerificationResult()
}
