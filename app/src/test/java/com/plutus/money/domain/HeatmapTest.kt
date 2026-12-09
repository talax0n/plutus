package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HeatmapTest {
    @Test fun columns_areMondayFirstWeeksPaddedWithNull() {
        val cols = monthColumns(YearMonth.of(2026, 12)) // Dec 1 2026 is a Tuesday
        assertEquals(5, cols.size)
        assertNull(cols[0][0])
        assertEquals(LocalDate.of(2026, 12, 1), cols[0][1])
        assertEquals(LocalDate.of(2026, 12, 31), cols[4][3])
        assertNull(cols[4][4])
        assertEquals(true, cols.all { it.size == 7 })
    }

    @Test fun daysCounted_currentMonthStopsAtToday() = assertEquals(9, daysCounted(YearMonth.of(2026, 12), LocalDate.of(2026, 12, 9)))
    @Test fun daysCounted_pastMonthIsWholeMonth() = assertEquals(30, daysCounted(YearMonth.of(2026, 11), LocalDate.of(2026, 12, 9)))
    @Test fun daysCounted_futureMonthIsZero() = assertEquals(0, daysCounted(YearMonth.of(2027, 1), LocalDate.of(2026, 12, 9)))
}
