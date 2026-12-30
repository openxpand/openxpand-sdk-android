package com.openxpand.sdk

sealed class NumberVerificationResult {
    data class Success(val verified: Boolean) : NumberVerificationResult()

    @Deprecated("verifyNumber no longer checks SIM Swap and never returns this result.")
    object SimSwapped : NumberVerificationResult()

    data class Error(
        val message: String,
        val cause: Throwable? = null
    ) : NumberVerificationResult()
}
