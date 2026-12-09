package com.plutus.money.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class SpendPoint(val occurredAt: Long, val amount: Long)

/** Running spending total at the end of each day from [start], [days] entries long. */
fun cumulativeDaily(points: List<SpendPoint>, start: LocalDate, days: Int, zone: ZoneId): List<Long> {
    val perDay = LongArray(days)
    points.forEach { p ->
        val day = ChronoUnit.DAYS.between(start, Instant.ofEpochMilli(p.occurredAt).atZone(zone).toLocalDate()).toInt()
        if (day in 0 until days) perDay[day] += p.amount
    }
    return perDay.runningReduce { a, b -> a + b }
}

/** Whole-percent change, or null when there is nothing to compare against. */
fun percentChange(now: Long, before: Long): Int? = if (before <= 0) null else ((now - before) * 100 / before).toInt()

/** Spending per day of [month], index 0 = the 1st. */
fun dailyTotals(points: List<SpendPoint>, month: YearMonth, zone: ZoneId): List<Long> {
    val days = LongArray(month.lengthOfMonth())
    points.forEach { p ->
        val d = Instant.ofEpochMilli(p.occurredAt).atZone(zone).toLocalDate()
        if (YearMonth.from(d) == month) days[d.dayOfMonth - 1] += p.amount
    }
    return days.toList()
}

const val OVER = 4

/**
 * Calendar shade for one day: 0 = nothing spent, 1..3 = up to the even daily share of the monthly budget, [OVER] = above it.
 * Without a budget ([dailyShare] = 0) the busiest day of the month sets the scale and nothing counts as over.
 */
fun dayLevel(amount: Long, dailyShare: Long, busiest: Long = 0): Int {
    if (amount <= 0) return 0
    val scale = if (dailyShare > 0) dailyShare else busiest.coerceAtLeast(1)
    if (dailyShare > 0 && amount > dailyShare) return OVER
    val r = amount.toDouble() / scale
    return when { r <= 0.5 -> 1; r < 1.0 -> 2; else -> 3 }
}
