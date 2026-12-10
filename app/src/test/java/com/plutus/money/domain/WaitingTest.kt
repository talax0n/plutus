package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WaitingTest {
    @Test fun nothingWaiting_noNotification() = assertNull(waitingNote(emptyList()))

    @Test fun onePayment_showsAmountAndWho() {
        val n = waitingNote(listOf(Waiting(5_000, Direction.OUT, "Fannia Aisa Humaera")))
        assertEquals(WaitingNote("Waiting for your check", "-5.000 · Fannia Aisa Humaera", listOf("-5.000 · Fannia Aisa Humaera")), n)
    }

    @Test fun several_countsAndTotalsEachWay() {
        val n = waitingNote(listOf(Waiting(5_000, Direction.OUT, "Kopi"), Waiting(20_000, Direction.IN, "Darren"), Waiting(32_000, Direction.OUT, "Makanan")))
        assertEquals("3 payments waiting for your check", n!!.title)
        assertEquals("-37.000 out · +20.000 in", n.text)
        assertEquals(listOf("-5.000 · Kopi", "+20.000 · Darren", "-32.000 · Makanan"), n.lines)
    }

    @Test fun several_onlyOut_leavesInOut() {
        assertEquals("-12.000 out", waitingNote(listOf(Waiting(5_000, Direction.OUT, "a"), Waiting(7_000, Direction.OUT, "b")))!!.text)
    }

    @Test fun notification_waitsUntilPopUpHadItsChance() {
        assertEquals(WAIT_BEFORE_NOTIFY_MS, waitingDelay(newestAt = 1_000, now = 1_000))
        assertEquals(0L, waitingDelay(newestAt = 1_000, now = 1_000 + WAIT_BEFORE_NOTIFY_MS + 5))
    }
}
