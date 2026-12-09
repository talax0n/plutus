package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BillsTest {
    private val dec = YearMonth.of(2026, 12)
    private val today = LocalDate.of(2026, 12, 9)

    @Test fun paid_winsOverDate() = assertEquals(BillStatus.Paid, billStatus(1, dec, today, paid = true))
    @Test fun pastDueUnpaid_isOverdue() = assertEquals(BillStatus.Overdue(4), billStatus(5, dec, today, paid = false))
    @Test fun dueToday() = assertEquals(BillStatus.DueToday, billStatus(9, dec, today, paid = false))
    @Test fun dueTomorrow() = assertEquals(BillStatus.DueTomorrow, billStatus(10, dec, today, paid = false))
    @Test fun later_countsDaysLeft() = assertEquals(BillStatus.DaysLeft(6), billStatus(15, dec, today, paid = false))
    @Test fun dueDay31_clampsToShortMonth() = assertEquals(LocalDate.of(2027, 2, 28), dueDate(31, YearMonth.of(2027, 2)))

    @Test fun savingsRate_isShareOfIncomeKept() = assertEquals(25, savingsRate(income = 4_000_000, spent = 3_000_000))
    @Test fun savingsRate_negativeWhenOverspending() = assertEquals(-50, savingsRate(income = 2_000_000, spent = 3_000_000))
    @Test fun savingsRate_unknownWithoutIncome() = assertNull(savingsRate(income = 0, spent = 100))

    private val netflix = BillRef(1, amount = 186_000, dueDay = 5)
    private val spotify = BillRef(2, amount = 86_900, dueDay = 20)

    @Test fun match_sameAmountNearDueDate() =
        assertEquals(BillMatch(1, dec), matchBill(listOf(netflix, spotify), emptySet(), 186_000, LocalDate.of(2026, 12, 4)))

    @Test fun match_ignoresDifferentAmount() =
        assertNull(matchBill(listOf(netflix), emptySet(), 186_001, LocalDate.of(2026, 12, 5)))

    @Test fun match_ignoresPaymentFarFromDueDate() =
        assertNull(matchBill(listOf(netflix), emptySet(), 186_000, LocalDate.of(2026, 12, 20)))

    @Test fun match_skipsMonthAlreadyPaid() =
        assertNull(matchBill(listOf(netflix), setOf(1L to dec), 186_000, LocalDate.of(2026, 12, 6)))

    @Test fun match_latePaymentCountsForPreviousMonth() =
        assertEquals(BillMatch(3, dec), matchBill(listOf(BillRef(3, 50_000, dueDay = 31)), emptySet(), 50_000, LocalDate.of(2027, 1, 2)))

    @Test fun match_prefersClosestDueDate() {
        val a = BillRef(4, 100_000, dueDay = 1)
        val b = BillRef(5, 100_000, dueDay = 8)
        assertEquals(BillMatch(5, dec), matchBill(listOf(a, b), emptySet(), 100_000, LocalDate.of(2026, 12, 7)))
    }
}
