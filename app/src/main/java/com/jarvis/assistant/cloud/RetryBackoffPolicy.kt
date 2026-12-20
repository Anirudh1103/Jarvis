package com.jarvis.assistant.cloud

import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/**
 * Exponential backoff policy for HTTP 429 rate limits and transient 502/503 responses.
 */
data class RetryBackoffPolicy(
    val maxRetries: Int = 2,
    val baseDelayMs: Long = 500L,
    val maxDelayMs: Long = 8_000L,
    val multiplier: Double = 2.0,
    val jitterRatio: Double = 0.0,
) {
    fun shouldRetryStatus(statusCode: Int, attemptIndex: Int): Boolean =
        attemptIndex < maxRetries && statusCode in RETRYABLE_STATUS_CODES

    fun computeDelayMs(
        attemptIndex: Int,
        retryAfterHeader: String? = null,
        random: Random = Random.Default,
    ): Long {
        val headerDelayMs = parseRetryAfterMs(retryAfterHeader)
        if (headerDelayMs != null) {
            return headerDelayMs.coerceIn(0L, maxDelayMs)
        }
        val exponential = (baseDelayMs * multiplier.pow(attemptIndex.toDouble())).toLong()
        val capped = min(exponential, maxDelayMs)
        if (jitterRatio <= 0.0) return capped
        val jitterRange = (capped * jitterRatio).toLong().coerceAtLeast(1L)
        return (capped + random.nextLong(-jitterRange, jitterRange + 1L)).coerceIn(0L, maxDelayMs)
    }

    companion object {
        val RETRYABLE_STATUS_CODES = setOf(429, 502, 503, 504)

        fun parseRetryAfterMs(headerValue: String?): Long? {
            val seconds = headerValue?.trim()?.toLongOrNull() ?: return null
            if (seconds < 0L) return null
            return seconds * 1_000L
        }
    }
}
