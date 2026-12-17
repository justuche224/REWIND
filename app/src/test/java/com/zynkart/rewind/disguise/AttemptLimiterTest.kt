package com.zynkart.rewind.disguise

import org.junit.Assert.assertEquals
import org.junit.Test

class AttemptLimiterTest {
    @Test fun lockoutSchedule() {
        assertEquals(0L, AttemptLimiter.lockoutMillis(0))
        assertEquals(0L, AttemptLimiter.lockoutMillis(4))
        assertEquals(30_000L, AttemptLimiter.lockoutMillis(5))
        assertEquals(60_000L, AttemptLimiter.lockoutMillis(6))
        assertEquals(480_000L, AttemptLimiter.lockoutMillis(9))
        assertEquals(900_000L, AttemptLimiter.lockoutMillis(10))
        assertEquals(900_000L, AttemptLimiter.lockoutMillis(50))
    }
}
