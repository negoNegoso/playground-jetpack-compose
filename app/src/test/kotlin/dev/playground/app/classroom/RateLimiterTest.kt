package dev.playground.app.classroom

import kotlin.test.Test
import kotlin.test.assertEquals

class RateLimiterTest {
    @Test
    fun `aceita ate o limite na janela e libera depois`() {
        var now = 0L
        val limiter = RateLimiter(maxEvents = 3, windowMillis = 60_000) { now }

        assertEquals(listOf(true, true, true, false), List(4) { limiter.tryAcquire() })
        now = 59_999
        assertEquals(false, limiter.tryAcquire())
        now = 60_000
        assertEquals(true, limiter.tryAcquire())
    }
}
