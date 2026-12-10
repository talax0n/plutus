package com.plutus.money.domain

import com.plutus.money.ui.formatAmount

/** A captured payment nobody has checked yet: no category picked and not kept as is. */
data class Waiting(val amount: Long, val direction: Direction, val label: String)

data class WaitingNote(val title: String, val text: String, val lines: List<String>)

/** Long enough for the pop-up after a payment to be answered before a reminder appears. */
const val WAIT_BEFORE_NOTIFY_MS = 90_000L

fun waitingDelay(newestAt: Long, now: Long): Long = (newestAt + WAIT_BEFORE_NOTIFY_MS - now).coerceAtLeast(0)

private fun signed(w: Waiting) = (if (w.direction == Direction.IN) "+" else "-") + formatAmount(w.amount)

fun waitingNote(items: List<Waiting>): WaitingNote? {
    if (items.isEmpty()) return null
    val lines = items.map { "${signed(it)} · ${it.label}" }
    if (items.size == 1) return WaitingNote("Waiting for your check", lines.single(), lines)
    val out = items.filter { it.direction == Direction.OUT }.sumOf { it.amount }
    val inn = items.filter { it.direction == Direction.IN }.sumOf { it.amount }
    val text = listOfNotNull(
        out.takeIf { it > 0 }?.let { "-${formatAmount(it)} out" },
        inn.takeIf { it > 0 }?.let { "+${formatAmount(it)} in" },
    ).joinToString(" · ")
    return WaitingNote("${items.size} payments waiting for your check", text, lines)
}
