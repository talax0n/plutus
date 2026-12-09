package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarTest {
    private val zone = ZoneId.of("Asia/Jakarta")
    private fun at(d: Int, h: Int) = LocalDate.of(2026, 12, d).atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun totals_groupByLocalDay() {
        val t = dailyTotals(listOf(SpendPoint(at(1, 8), 10), SpendPoint(at(1, 23), 5), SpendPoint(at(31, 1), 7)), YearMonth.of(2026, 12), zone)
        assertEquals(31, t.size)
        assertEquals(15L, t[0]); assertEquals(0L, t[1]); assertEquals(7L, t[30])
    }

    @Test fun level_noSpendingIsZero() = assertEquals(0, dayLevel(0, dailyShare = 100))
    @Test fun level_underHalfTheShareIsLightest() = assertEquals(1, dayLevel(40, dailyShare = 100))
    @Test fun level_upToTheShareIsDarker() = assertEquals(3, dayLevel(100, dailyShare = 100))
    @Test fun level_overTheShareIsOver() = assertEquals(OVER, dayLevel(101, dailyShare = 100))
    @Test fun level_withoutBudgetScalesToBusiestDay() = assertEquals(3, dayLevel(500, dailyShare = 0, busiest = 500))
}
