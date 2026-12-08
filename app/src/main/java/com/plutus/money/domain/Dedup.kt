package com.plutus.money.domain

import java.time.Duration
import java.time.Instant

/** [category] is the canonical (language-independent) BCA category, null when unknown. */
data class Capture(
    val pkg: String, val key: String, val text: String, val postedAt: Instant,
    val direction: Direction, val amount: Long, val category: String? = null,
)

/** A capture already stored, with the set of packages already linked to its transaction. */
data class PriorCapture(
    val pkg: String, val key: String, val text: String, val postedAt: Instant,
    val direction: Direction, val amount: Long, val transactionId: Long, val transactionPkgs: Set<String>,
    val category: String? = null,
    /** False when the user deleted its transaction: still blocks replays, never absorbs a new payment. */
    val live: Boolean = true,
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
    // Same notification instance re-delivered (repost or listener backfill keeps the original post time).
    // Apps may reuse keys, so a later post with the same key and text is a new payment.
    if (priors.any { it.pkg == c.pkg && it.key == c.key && it.text == c.text && Duration.between(it.postedAt, c.postedAt).abs() < Duration.ofSeconds(1) }) return Decision.Ignore

    val same = { p: PriorCapture -> p.direction == c.direction && p.amount == c.amount && within(p.postedAt, c.postedAt, PAIR_WINDOW) }

    val compatible = { p: PriorCapture -> p.category == null || c.category == null || p.category == c.category }
    priors.filter { it.live && it.pkg != c.pkg && c.pkg !in it.transactionPkgs && compatible(it) && same(it) }
        .minByOrNull { Duration.between(it.postedAt, c.postedAt).abs() }
        ?.let { return Decision.LinkTo(it.transactionId) }

    manuals.filter { it.direction == c.direction && it.amount == c.amount && within(it.occurredAt, c.postedAt, MANUAL_WINDOW) }
        .minByOrNull { Duration.between(it.occurredAt, c.postedAt).abs() }
        ?.let { return Decision.LinkManual(it.transactionId) }

    return Decision.Create(possibleDuplicate = priors.any { it.pkg == c.pkg && same(it) })
}
