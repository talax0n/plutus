package com.plutus.money.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private fun group(n: Long): String = n.toString().reversed().chunked(3).joinToString(".").reversed()

fun formatRupiah(amount: Long): String = (if (amount < 0) "-" else "") + "Rp" + group(abs(amount))

/** Short Indonesian style: 6,2jt / 850rb. */
fun formatCompact(amount: Long): String = when {
    abs(amount) >= 1_000_000 -> String.format(Locale.US, "%.1f", amount / 1_000_000.0).removeSuffix(".0").replace('.', ',') + "jt"
    abs(amount) >= 1_000 -> "${amount / 1_000}rb"
    else -> amount.toString()
}

private val timeFmt = DateTimeFormatter.ofPattern("HH:mm")
private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US)

fun formatTime(epochMillis: Long): String = timeFmt.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))

fun dayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String = when (date) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> dayFmt.format(date)
}
fun formatPlain(amount: Long): String = (if (amount < 0) "-" else "") + group(abs(amount))
