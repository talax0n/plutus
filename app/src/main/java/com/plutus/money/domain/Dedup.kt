package com.plutus.money.domain

import java.time.Duration
import java.time.Instant

data class Capture(val pkg: String, val key: String, val text: String, val postedAt: Instant, val direction: Direction, val amount: Long)

/** A capture already stored, with the set of packages already linked to its transaction. */
data class PriorCapture(
    val pkg: String, val key: String, val text: String, val postedAt: Instant,
    val direction: Direction, val amount: Long, val transactionId: Long, val transactionPkgs: Set<String>,
)

/** A manual transaction with no capture linked yet. */
data class ManualCandidate(val transactionId: Long, val occurredAt: Instant, val amount: Long, val direction: Direction)

sealed interface Decision {
    data object Ignore : Decision
    data class LinkTo(val transactionId: Long) : Decision
    data class LinkManual(val transactionId: Long) : Decision
    data class Create(val possibleDuplicate: Boolean) : Decision
}

private val PAIR_WINDOW = Duration.ofMinutes(3)
private val MANUAL_WINDOW = Duration.ofHours(2)

private fun within(a: Instant, b: Instant, w: Duration) = Duration.between(a, b).abs() <= w

fun decide(c: Capture, priors: List<PriorCapture>, manuals: List<ManualCandidate>): Decision {
    if (priors.any { it.pkg == c.pkg && it.key == c.key && it.text == c.text }) return Decision.Ignore

    val same = { p: PriorCapture -> p.direction == c.direction && p.amount == c.amount && within(p.postedAt, c.postedAt, PAIR_WINDOW) }

    priors.filter { it.pkg != c.pkg && c.pkg !in it.transactionPkgs && same(it) }
        .minByOrNull { Duration.between(it.postedAt, c.postedAt).abs() }
        ?.let { return Decision.LinkTo(it.transactionId) }

    manuals.filter { it.direction == c.direction && it.amount == c.amount && within(it.occurredAt, c.postedAt, MANUAL_WINDOW) }
        .minByOrNull { Duration.between(it.occurredAt, c.postedAt).abs() }
        ?.let { return Decision.LinkManual(it.transactionId) }

    return Decision.Create(possibleDuplicate = priors.any { it.pkg == c.pkg && same(it) })
}
