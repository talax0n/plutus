package com.plutus.money.data

import androidx.room.withTransaction
import com.plutus.money.domain.Capture
import com.plutus.money.domain.Decision
import com.plutus.money.domain.ParseResult
import com.plutus.money.domain.PriorCapture
import com.plutus.money.domain.ManualCandidate
import com.plutus.money.domain.decide
import com.plutus.money.domain.parseBca
import java.time.Duration
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import com.plutus.money.domain.BillRef
import com.plutus.money.domain.Direction
import com.plutus.money.domain.matchBill
import com.plutus.money.domain.Candidate
import com.plutus.money.domain.OpenDebt
import com.plutus.money.domain.Repayment
import com.plutus.money.domain.matchRepayment
import com.plutus.money.domain.redactCodes
import com.plutus.money.domain.senderOf

class Ingestor(private val db: PlutusDb) {
    private val dao = db.dao()

    /** Returns the id of a transaction this notification newly created, or null if it was a repost, a pair, a manual match or not a payment. */
    suspend fun ingest(pkg: String, key: String, title: String?, text: String?, postedAt: Instant): Long? = db.withTransaction {
        val raw = listOfNotNull(title, text).joinToString("\n")
        when (val parsed = parseBca(title, text)) {
            ParseResult.NotTransaction -> {
                val kept = redactCodes(raw)
                if (kept.isNotBlank() && dao.captureCount(pkg, key, kept, postedAt.toEpochMilli()) == 0) {
                    dao.insertCapture(CapturedNotification(packageName = pkg, key = key, postedAt = postedAt.toEpochMilli(), rawText = kept, status = CaptureStatus.UNCLASSIFIED))
                    dao.pruneUnclassified(keep = 50)
                }
                null
            }
            ParseResult.Unrecognized -> {
                if (dao.captureCount(pkg, key, raw, postedAt.toEpochMilli()) == 0) {
                    dao.insertCapture(CapturedNotification(packageName = pkg, key = key, postedAt = postedAt.toEpochMilli(), rawText = raw, status = CaptureStatus.NEEDS_REVIEW))
                }
                null
            }
            is ParseResult.Txn -> ingestTxn(pkg, key, raw, postedAt, parsed)
        }
    }

    private suspend fun ingestTxn(pkg: String, key: String, raw: String, postedAt: Instant, p: ParseResult.Txn): Long? {
        dao.resolveReview(pkg, key, raw)
        val at = postedAt.toEpochMilli()
        val window = Duration.ofHours(2).toMillis()
        val priors = dao.priorCaptures(pkg, key, at - window, at + window).mapNotNull { n ->
            val parsed = parseBca(null, n.rawText.substringAfter('\n')) as? ParseResult.Txn ?: return@mapNotNull null
            val txnId = n.transactionId ?: return@mapNotNull null
            PriorCapture(
                n.packageName, n.key, n.rawText, Instant.ofEpochMilli(n.postedAt), parsed.direction, parsed.amount, txnId,
                dao.capturePkgs(txnId).toSet(), canonicalBankCategory(parsed.bankCategory), live = n.status == CaptureStatus.LINKED,
            )
        }
        val manuals = dao.unmatchedManualBetween(at - window, at + window)
            .map { ManualCandidate(it.id, Instant.ofEpochMilli(it.occurredAt), it.amount, it.direction) }
        val capture = Capture(pkg, key, raw, postedAt, p.direction, p.amount, canonicalBankCategory(p.bankCategory))

        fun linked(txnId: Long) = CapturedNotification(packageName = pkg, key = key, postedAt = at, rawText = raw, transactionId = txnId, status = CaptureStatus.LINKED)

        return when (val d = decide(capture, priors, manuals)) {
            Decision.Ignore -> null
            is Decision.LinkTo -> { dao.insertCapture(linked(d.transactionId)); null }
            is Decision.LinkManual -> {
                dao.transaction(d.transactionId)?.let { dao.update(it.copy(bankCategory = p.bankCategory, sourceApp = pkg, rawText = raw)) }
                dao.insertCapture(linked(d.transactionId))
                settleBill(d.transactionId)
                null
            }
            is Decision.Create -> {
                val categoryId = p.bankCategory?.let { dao.ruleFor(normalizeBankCategory(it), kindOf(p.direction)) }
                val id = dao.insert(Transaction(
                    amount = p.amount, direction = p.direction, occurredAt = at, categoryId = categoryId,
                    bankCategory = p.bankCategory, note = p.counterparty, source = Source.NOTIFICATION, sourceApp = pkg, rawText = raw,
                    possibleDuplicate = d.possibleDuplicate, checked = false,
                ))
                dao.insertCapture(linked(id))
                settleBill(id)
                if (p.direction == Direction.IN) settleRepayment(id, p.counterparty ?: senderOf(raw))
                id
            }
        }
    }

    /** Settles split shares this incoming money repays, when the sender's name and the amount both point to one friend. */
    private suspend fun settleRepayment(txnId: Long, sender: String?) {
        val t = dao.transaction(txnId) ?: return
        val open = dao.openSharesOnce().map { OpenDebt(it.id, it.friend, it.amount, it.occurredAt) }
        val m = matchRepayment(t.amount, sender, t.occurredAt, open) as? Repayment.Settle ?: return
        dao.settleShares(m.shareIds, t.occurredAt, txnId)
    }

    /** Shares this incoming transaction could repay, for asking the owner when the match isn't certain. */
    suspend fun repaymentCandidates(txnId: Long): List<Candidate> {
        val t = dao.transaction(txnId)?.takeIf { it.direction == Direction.IN } ?: return emptyList()
        val open = dao.openSharesOnce().map { OpenDebt(it.id, it.friend, it.amount, it.occurredAt) }
        return (matchRepayment(t.amount, null, t.occurredAt, open) as? Repayment.Ask)?.candidates.orEmpty()
    }

    suspend fun settleRepaymentManually(txnId: Long, shareIds: List<Long>) {
        val t = dao.transaction(txnId) ?: return
        dao.settleShares(shareIds, t.occurredAt, txnId)
    }

    /** Marks the bill this bank payment most likely paid, and gives the payment the bill's category if it has none. */
    private suspend fun settleBill(txnId: Long) {
        val t = dao.transaction(txnId)?.takeIf { it.direction == Direction.OUT } ?: return
        val bills = dao.allBills().takeIf { it.isNotEmpty() } ?: return
        val paid = dao.allBillPayments().map { it.billId to YearMonth.parse(it.month) }.toSet()
        val paidOn = Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val m = matchBill(bills.map { BillRef(it.id, it.amount, it.dueDay) }, paid, t.amount, paidOn) ?: return
        dao.markBillPaid(BillPayment(m.billId, m.month.toString(), t.occurredAt, txnId))
        val billCategory = bills.first { it.id == m.billId }.categoryId
        if (t.categoryId == null && billCategory != null) dao.update(t.copy(categoryId = billCategory))
    }

    /** Undo a manual/capture match: the captures become their own transaction again. */
    suspend fun unmatch(manualId: Long) = db.withTransaction {
        val manual = dao.transaction(manualId) ?: return@withTransaction
        val caps = dao.capturesFor(manualId)
        val first = caps.minByOrNull { it.postedAt } ?: return@withTransaction
        val bank = parseBca(null, first.rawText.substringAfter('\n')) as? ParseResult.Txn ?: return@withTransaction
        val categoryId = bank.bankCategory?.let { dao.ruleFor(normalizeBankCategory(it), kindOf(bank.direction)) }
        val newId = dao.insert(Transaction(
            amount = bank.amount, direction = bank.direction, occurredAt = first.postedAt, categoryId = categoryId,
            bankCategory = bank.bankCategory, source = Source.NOTIFICATION, sourceApp = first.packageName, rawText = first.rawText,
        ))
        caps.forEach { dao.setCapture(it.id, newId, CaptureStatus.LINKED) }
        dao.update(manual.copy(bankCategory = null, sourceApp = null, rawText = null))
    }

    /** Recategorize; for captured transactions, remember the bank category -> category mapping. */
    suspend fun setCategory(txnId: Long, categoryId: Long?) = db.withTransaction {
        val t = dao.transaction(txnId) ?: return@withTransaction
        dao.update(t.copy(categoryId = categoryId, checked = true))
        // Rules are keyed by BCA's category alone, so only payments teach them; money in uses the same BCA names.
        if (categoryId != null && t.bankCategory != null && t.direction == Direction.OUT) dao.upsertRule(BankCategoryRule(normalizeBankCategory(t.bankCategory), categoryId))
    }
}

private fun kindOf(d: Direction) = if (d == Direction.OUT) CategoryKind.EXPENSE else CategoryKind.INCOME
