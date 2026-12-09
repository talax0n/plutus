package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class PaceTest {
    @Test fun underExpectedSoFar_isOnPace() = assertEquals(Pace.ON_PACE, pace(spent = 400, limit = 1000, elapsed = 0.5))
    @Test fun aheadOfExpected_isTooFast() = assertEquals(Pace.TOO_FAST, pace(spent = 600, limit = 1000, elapsed = 0.5))
    @Test fun pastLimit_isOver() = assertEquals(Pace.OVER, pace(spent = 1001, limit = 1000, elapsed = 0.9))

    private val now = Instant.parse("2026-12-09T08:00:00Z")
    @Test fun freshNotification_prompts() = assertTrue(shouldPrompt(now.minusSeconds(30), now))
    @Test fun backfilledOldNotification_doesNotPrompt() = assertFalse(shouldPrompt(now.minus(Duration.ofMinutes(10)), now))
}
