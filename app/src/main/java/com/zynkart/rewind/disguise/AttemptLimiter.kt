package com.zynkart.rewind.disguise

/** Wrong-code lockout schedule: free for 4 failures, then 30 s doubling, capped at 15 min. */
object AttemptLimiter {
    private const val FREE_ATTEMPTS = 4
    private const val BASE_MILLIS = 30_000L
    private const val MAX_MILLIS = 15 * 60_000L

    fun lockoutMillis(consecutiveFailures: Int): Long {
        if (consecutiveFailures <= FREE_ATTEMPTS) return 0L
        val exponent = (consecutiveFailures - FREE_ATTEMPTS - 1).coerceAtMost(20)
        return (BASE_MILLIS shl exponent).coerceAtMost(MAX_MILLIS)
    }
}
