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

class Ingestor(private val db: PlutusDb) {
    private val dao = db.dao()

    /** Returns the id of a transaction this notification newly created, or null if it was a repost, a pair, a manual match or not a payment. */
    suspend fun ingest(pkg: String, key: String, title: String?, text: String?, postedAt: Instant): Long? = db.withTransaction {
        val raw = listOfNotNull(title, text).joinToString("\n")
        when (val parsed = parseBca(title, text)) {
            ParseResult.NotTransaction -> null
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
                null
            }
            is Decision.Create -> {
                val categoryId = p.bankCategory?.let { dao.ruleFor(normalizeBankCategory(it)) }
                val id = dao.insert(Transaction(
                    amount = p.amount, direction = p.direction, occurredAt = at, categoryId = categoryId,
                    bankCategory = p.bankCategory, source = Source.NOTIFICATION, sourceApp = pkg, rawText = raw,
                    possibleDuplicate = d.possibleDuplicate,
                ))
                dao.insertCapture(linked(id))
                id
            }
        }
    }

    /** Undo a manual/capture match: the captures become their own transaction again. */
    suspend fun unmatch(manualId: Long) = db.withTransaction {
        val manual = dao.transaction(manualId) ?: return@withTransaction
        val caps = dao.capturesFor(manualId)
        val first = caps.minByOrNull { it.postedAt } ?: return@withTransaction
        val bank = parseBca(null, first.rawText.substringAfter('\n')) as? ParseResult.Txn ?: return@withTransaction
        val categoryId = bank.bankCategory?.let { dao.ruleFor(normalizeBankCategory(it)) }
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
        dao.update(t.copy(categoryId = categoryId))
        if (categoryId != null && t.bankCategory != null) dao.upsertRule(BankCategoryRule(normalizeBankCategory(t.bankCategory), categoryId))
    }
}
