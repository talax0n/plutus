package com.plutus.money.domain

import java.time.Instant
import java.time.LocalDate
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
