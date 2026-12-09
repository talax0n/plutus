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
}
