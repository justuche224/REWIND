package com.zynkart.rewind.disguise

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntryTokenTest {
    @Test fun tokenWorksOnce() {
        val t = EntryToken.issue(0)
        assertTrue(EntryToken.consume(t, 1))
        assertFalse(EntryToken.consume(t, 2))
    }

    @Test fun tokenExpiresAfter30s() {
        val t = EntryToken.issue(0)
        assertFalse(EntryToken.consume(t, 30_001))
    }

    @Test fun tokenValidAtExactly30s() {
        val t = EntryToken.issue(0)
        assertTrue(EntryToken.consume(t, 30_000))
    }

    @Test fun newTokenInvalidatesOld() {
        val a = EntryToken.issue(0)
        EntryToken.issue(1)
        assertFalse(EntryToken.consume(a, 2))
    }

    @Test fun nullOrUnknownRejected() {
        EntryToken.issue(0)
        assertFalse(EntryToken.consume(null, 0))
        assertFalse(EntryToken.consume("x", 0))
    }
}
