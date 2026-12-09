package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class TrendTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private fun at(day: Int, hour: Int) = LocalDate.of(2026, 12, day).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
    private val start = LocalDate.of(2026, 12, 1)

    @Test fun cumulative_addsEachDayToRunningTotal() {
        val points = listOf(SpendPoint(at(1, 9), 10), SpendPoint(at(1, 20), 5), SpendPoint(at(3, 23), 7))
        assertEquals(listOf(15L, 15L, 22L, 22L), cumulativeDaily(points, start, days = 4, zone))
    }

    @Test fun cumulative_ignoresPointsOutsideRange() {
        val points = listOf(SpendPoint(at(5, 9), 10))
        assertEquals(listOf(0L, 0L), cumulativeDaily(points, start, days = 2, zone))
    }

    @Test fun change_isPercentVsPrevious() = assertEquals(-25, percentChange(now = 75, before = 100))
    @Test fun change_unknownWithoutPrevious() = assertNull(percentChange(now = 75, before = 0))
}
