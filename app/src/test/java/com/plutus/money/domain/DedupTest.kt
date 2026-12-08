package com.plutus.money.domain

import com.plutus.money.domain.Decision.Create
import com.plutus.money.domain.Decision.Ignore
import com.plutus.money.domain.Decision.LinkManual
import com.plutus.money.domain.Decision.LinkTo
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.Instant

class DedupTest {
    private val my = "com.bca.mybca.omni.android"
    private val mobile = "com.bca"
    private val t0 = Instant.parse("2026-12-09T07:30:00Z")

    private fun cap(pkg: String, key: String, at: Instant = t0, amount: Long = 38000, text: String = "t-$pkg") =
        Capture(pkg, key, text, at, Direction.OUT, amount)

    private fun prior(pkg: String, key: String, txn: Long, at: Instant = t0, amount: Long = 38000, text: String = "t-$pkg") =
        PriorCapture(pkg, key, text, at, Direction.OUT, amount, txn, setOf(pkg))

    @Test fun decide_repostIgnored() =
        assertEquals(Ignore, decide(cap(my, "k1"), listOf(prior(my, "k1", 1)), emptyList()))

    @Test fun decide_pairEitherOrder() {
        assertEquals(LinkTo(1), decide(cap(mobile, "m1", t0.plusSeconds(20)), listOf(prior(my, "k1", 1)), emptyList()))
        assertEquals(LinkTo(2), decide(cap(my, "k1", t0.plusSeconds(20)), listOf(prior(mobile, "m1", 2)), emptyList()))
    }

    @Test fun decide_pairTooFar() =
        assertEquals(Create(false), decide(cap(mobile, "m1", t0.plus(Duration.ofMinutes(4))), listOf(prior(my, "k1", 1)), emptyList()))

    @Test fun decide_pairDifferentAmount() =
        assertEquals(Create(false), decide(cap(mobile, "m1", amount = 26000), listOf(prior(my, "k1", 1)), emptyList()))

    @Test fun decide_secondPairDoesNotStealLinkedTxn() {
        // txn 1 already has captures from both apps; a new mobile capture of the same amount is a new payment
        val linked = prior(my, "k1", 1).copy(transactionPkgs = setOf(my, mobile))
        assertEquals(Create(false), decide(cap(mobile, "m2", t0.plusSeconds(30)), listOf(linked), emptyList()))
    }

    @Test fun decide_sameAppTwice() =
        assertEquals(Create(true), decide(cap(my, "k2", t0.plusSeconds(40)), listOf(prior(my, "k1", 1)), emptyList()))

    @Test fun decide_manualMatch() =
        assertEquals(LinkManual(9), decide(cap(my, "k1"), emptyList(),
            listOf(ManualCandidate(9, t0.minus(Duration.ofMinutes(50)), 38000, Direction.OUT))))

    @Test fun decide_manualTooOld() =
        assertEquals(Create(false), decide(cap(my, "k1"), emptyList(),
            listOf(ManualCandidate(9, t0.minus(Duration.ofHours(3)), 38000, Direction.OUT))))

    @Test fun decide_deletedTxnNotPaired() {
        // myBCA alert's transaction was deleted by the user; a separate BCA-mobile-only payment must not vanish into it
        val dead = prior(my, "k1", 1).copy(live = false)
        assertEquals(Create(false), decide(cap(mobile, "m1", t0.plusSeconds(60)), listOf(dead), emptyList()))
    }

    @Test fun decide_deletedTxnRepostStillIgnored() =
        assertEquals(Ignore, decide(cap(my, "k1"), listOf(prior(my, "k1", 1).copy(live = false)), emptyList()))

    @Test fun decide_reusedKeyLaterIsNew() =
        assertEquals(Create(false), decide(cap(my, "k1", t0.plus(Duration.ofDays(1))), listOf(prior(my, "k1", 1)), emptyList()))

    @Test fun decide_conflictingCategoryNotPaired() =
        assertEquals(Create(false), decide(cap(mobile, "m1", t0.plusSeconds(60)).copy(category = "Transfer out"), listOf(prior(my, "k1", 1).copy(category = "Food")), emptyList()))

    @Test fun decide_equivalentCategoryPaired() =
        assertEquals(LinkTo(1), decide(cap(mobile, "m1", t0.plusSeconds(60)).copy(category = "Food"), listOf(prior(my, "k1", 1).copy(category = "Food")), emptyList()))

    @Test fun decide_pairPreferredOverManual() =
        assertEquals(LinkTo(1), decide(cap(mobile, "m1"), listOf(prior(my, "k1", 1)),
            listOf(ManualCandidate(9, t0, 38000, Direction.OUT))))
}
