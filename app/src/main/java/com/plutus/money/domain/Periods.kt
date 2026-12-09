package com.plutus.money.domain

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

enum class Period { DAILY, WEEKLY, MONTHLY }

/** Half-open [start, end) in the zone of [now]. Weeks start Monday. */
fun periodRange(p: Period, now: ZonedDateTime): Pair<Instant, Instant> {
    val today = now.toLocalDate()
    val (start, end) = when (p) {
        Period.DAILY -> today to today.plusDays(1)
        Period.WEEKLY -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it to it.plusWeeks(1) }
        Period.MONTHLY -> today.withDayOfMonth(1).let { it to it.plusMonths(1) }
    }
    return start.atStartOfDay(now.zone).toInstant() to end.atStartOfDay(now.zone).toInstant()
}

/** What can still be spent per day, today included, to stay within the month. */
fun dailyAllowance(monthlyLimit: Long, spentThisMonth: Long, today: LocalDate): Long {
    val daysLeft = today.lengthOfMonth() - today.dayOfMonth + 1
    return ((monthlyLimit - spentThisMonth) / daysLeft).coerceAtLeast(0)
}

enum class Pace { ON_PACE, TOO_FAST, OVER }

/** [elapsed] is the share of the period gone by (0..1); on pace means spending no faster than an even spread. */
fun pace(spent: Long, limit: Long, elapsed: Double): Pace = when {
    spent > limit -> Pace.OVER
    spent > limit * elapsed -> Pace.TOO_FAST
    else -> Pace.ON_PACE
}

/** Only ask about payments as they happen; notifications replayed after a listener restart stay quiet. */
fun shouldPrompt(postedAt: Instant, now: Instant): Boolean = Duration.between(postedAt, now) <= Duration.ofMinutes(2)
