package com.plutus.money.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

sealed interface BillStatus {
    data object Paid : BillStatus
    data class Overdue(val days: Int) : BillStatus
    data object DueToday : BillStatus
    data object DueTomorrow : BillStatus
    data class DaysLeft(val days: Int) : BillStatus
}

/** A bill due on the 31st falls on the last day of shorter months. */
fun dueDate(dueDay: Int, month: YearMonth): LocalDate = month.atDay(dueDay.coerceIn(1, month.lengthOfMonth()))

fun billStatus(dueDay: Int, month: YearMonth, today: LocalDate, paid: Boolean): BillStatus {
    if (paid) return BillStatus.Paid
    val days = ChronoUnit.DAYS.between(today, dueDate(dueDay, month)).toInt()
    return when {
        days < 0 -> BillStatus.Overdue(-days)
        days == 0 -> BillStatus.DueToday
        days == 1 -> BillStatus.DueTomorrow
        else -> BillStatus.DaysLeft(days)
    }
}

/** Whole-percent share of income not spent; null when there was no income to save from. */
fun savingsRate(income: Long, spent: Long): Int? = if (income <= 0) null else ((income - spent) * 100 / income).toInt()
