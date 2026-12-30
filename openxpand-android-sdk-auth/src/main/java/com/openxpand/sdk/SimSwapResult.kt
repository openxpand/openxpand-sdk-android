package com.openxpand.sdk

sealed class SimSwapResult {
    data class Success(val swapped: Boolean) : SimSwapResult()
    data class Error(val message: String, val cause: Throwable? = null) : SimSwapResult()
}
