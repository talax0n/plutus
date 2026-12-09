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

data class BillRef(val id: Long, val amount: Long, val dueDay: Int)
data class BillMatch(val billId: Long, val month: YearMonth)

/**
 * The unpaid bill a payment most likely settles: exact amount, paid within [toleranceDays] of a due date.
 * Checks the neighbouring months too, so a bill due on the 31st paid on the 2nd still counts for its own month.
 */
fun matchBill(bills: List<BillRef>, paid: Set<Pair<Long, YearMonth>>, amount: Long, paidOn: LocalDate, toleranceDays: Int = 10): BillMatch? {
    val here = YearMonth.from(paidOn)
    return bills.asSequence()
        .filter { it.amount == amount }
        .flatMap { b -> listOf(here.minusMonths(1), here, here.plusMonths(1)).map { m -> b to m } }
        .filter { (b, m) -> (b.id to m) !in paid }
        .map { (b, m) -> Triple(b, m, kotlin.math.abs(ChronoUnit.DAYS.between(paidOn, dueDate(b.dueDay, m)))) }
        .filter { it.third <= toleranceDays }
        .minByOrNull { it.third }
        ?.let { (b, m, _) -> BillMatch(b.id, m) }
}
