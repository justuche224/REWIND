package com.zynkart.rewind.disguise

import android.os.SystemClock
import java.util.UUID

const val EXTRA_ENTRY_TOKEN = "com.zynkart.rewind.ENTRY_TOKEN"

/**
 * Single-use, in-memory proof that the user just entered the challenge code.
 * Valid once, for 30 s; issuing a new token invalidates the previous one.
 */
object EntryToken {
    private const val TTL_MS = 30_000L
    private val lock = Any()
    private var current: String? = null
    private var issuedAt = 0L

    fun issue(nowMs: Long = SystemClock.elapsedRealtime()): String = synchronized(lock) {
        val token = UUID.randomUUID().toString()
        current = token
        issuedAt = nowMs
        token
    }

    fun consume(token: String?, nowMs: Long = SystemClock.elapsedRealtime()): Boolean = synchronized(lock) {
        val expected = current
        if (token == null || expected == null || token != expected) return false
        current = null
        nowMs - issuedAt <= TTL_MS
    }
}
