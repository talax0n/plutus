package com.plutus.money.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

private const val ROW = """
    SELECT t.id, t.amount, t.direction, t.occurredAt, t.categoryId, c.name AS categoryName, c.icon AS categoryIcon,
           t.bankCategory, t.note, t.source, t.possibleDuplicate, t.owedBack,
           (t.source = 'MANUAL' AND EXISTS(SELECT 1 FROM captured_notifications n WHERE n.transactionId = t.id)) AS matched
    FROM transactions t LEFT JOIN categories c ON c.id = t.categoryId
"""

private const val INCOME = """
    t.direction = 'IN' AND (t.categoryId IS NULL OR t.categoryId NOT IN (SELECT id FROM categories WHERE excludeFromSpending = 1))
"""

private const val SPENDING = """
    t.direction = 'OUT' AND (t.categoryId IS NULL OR t.categoryId NOT IN (SELECT id FROM categories WHERE excludeFromSpending = 1))
"""

@Dao
interface PlutusDao {
    // Transactions
    @Query("$ROW WHERE t.occurredAt >= :from AND t.occurredAt < :to ORDER BY t.occurredAt DESC")
    fun rowsBetween(from: Long, to: Long): Flow<List<TxnRow>>

    /** Rows that count toward income or spending (own-account moves left out), both directions. */
    @Query("$ROW WHERE t.occurredAt >= :from AND t.occurredAt < :to AND (t.categoryId IS NULL OR t.categoryId NOT IN (SELECT id FROM categories WHERE excludeFromSpending = 1)) ORDER BY t.occurredAt DESC")
    fun countedRowsBetween(from: Long, to: Long): Flow<List<TxnRow>>

    @Query("$ROW WHERE t.owedBack = 1 ORDER BY t.occurredAt DESC")
    fun owedRows(): Flow<List<TxnRow>>

    /** Whole payments lent out plus friends' open shares of split bills. */
    @Query("SELECT (SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE owedBack = 1) + (SELECT COALESCE(SUM(amount), 0) FROM split_shares WHERE settledAt IS NULL)")
    fun owedTotal(): Flow<Long>

    // Split bills
    @Query("SELECT * FROM split_shares WHERE transactionId = :txnId ORDER BY id")
    suspend fun splitsFor(txnId: Long): List<SplitShare>

    @Query("SELECT * FROM split_shares WHERE transactionId = :txnId ORDER BY id")
    fun splitsForFlow(txnId: Long): Flow<List<SplitShare>>

    @Query("DELETE FROM split_shares WHERE transactionId = :txnId") suspend fun clearSplits(txnId: Long)
    @Insert suspend fun insertSplits(s: List<SplitShare>)

    @androidx.room.Transaction
    suspend fun replaceSplits(txnId: Long, shares: List<SplitShare>) { clearSplits(txnId); insertSplits(shares) }

    @Query("""
        SELECT s.id, s.transactionId, s.friend, s.amount, t.occurredAt, t.note, c.name AS categoryName
        FROM split_shares s JOIN transactions t ON t.id = s.transactionId LEFT JOIN categories c ON c.id = t.categoryId
        WHERE s.settledAt IS NULL ORDER BY t.occurredAt DESC
    """)
    fun openShares(): Flow<List<OpenShare>>

    @Query("UPDATE split_shares SET settledAt = :at WHERE id = :id") suspend fun settleShare(id: Long, at: Long)

    @Query("UPDATE split_shares SET settledAt = :at, settledBy = :by WHERE id IN (:ids) AND settledAt IS NULL")
    suspend fun settleShares(ids: List<Long>, at: Long, by: Long)

    @Query("SELECT * FROM split_shares WHERE settledBy = :txnId")
    suspend fun sharesSettledBy(txnId: Long): List<SplitShare>

    @Query("SELECT s.id, s.transactionId, s.friend, s.amount, t.occurredAt, t.note, NULL AS categoryName FROM split_shares s JOIN transactions t ON t.id = s.transactionId WHERE s.settledAt IS NULL")
    suspend fun openSharesOnce(): List<OpenShare>

    /** A notification once unreadable that a newer parser now understands no longer needs review. */
    @Query("UPDATE captured_notifications SET status = 'IGNORED' WHERE status = 'NEEDS_REVIEW' AND packageName = :pkg AND `key` = :key AND rawText = :raw")
    suspend fun resolveReview(pkg: String, key: String, raw: String)

    @Query("SELECT * FROM captured_notifications WHERE status = 'UNCLASSIFIED' ORDER BY postedAt DESC")
    fun unclassified(): Flow<List<CapturedNotification>>

    @Query("DELETE FROM captured_notifications WHERE status = 'UNCLASSIFIED' AND id NOT IN (SELECT id FROM captured_notifications WHERE status = 'UNCLASSIFIED' ORDER BY postedAt DESC LIMIT :keep)")
    suspend fun pruneUnclassified(keep: Int)

    @Query("UPDATE split_shares SET settledAt = :at WHERE settledAt IS NULL AND LOWER(TRIM(friend)) = LOWER(TRIM(:friend))")
    suspend fun settleFriend(friend: String, at: Long)

    /** Friends split with before, most recent first, for quick picking. */
    @Query("SELECT friend FROM split_shares s JOIN transactions t ON t.id = s.transactionId GROUP BY LOWER(TRIM(friend)) ORDER BY MAX(t.occurredAt) DESC LIMIT 12")
    fun recentFriends(): Flow<List<String>>

    @Query("SELECT * FROM split_shares") suspend fun allSplits(): List<SplitShare>
    @Query("DELETE FROM split_shares") suspend fun clearAllSplits()

    @Query("UPDATE transactions SET owedBack = :owed WHERE id = :id")
    suspend fun setOwedBack(id: Long, owed: Boolean)

    @Query("$ROW ORDER BY t.occurredAt DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<TxnRow>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun transaction(id: Long): Transaction?

    @Insert suspend fun insert(t: Transaction): Long
    @Update suspend fun update(t: Transaction)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionRow(id: Long)

    /** Captures keep their transactionId so a repost of the same notification stays ignored. */
    @Query("UPDATE captured_notifications SET status = 'IGNORED' WHERE transactionId = :id")
    suspend fun ignoreCapturesOf(id: Long)

    @androidx.room.Transaction
    suspend fun deleteTransaction(id: Long) { ignoreCapturesOf(id); unsettleBillsOf(id); reopenSharesSettledBy(id); deleteTransactionRow(id) }

    @Query("UPDATE split_shares SET settledAt = NULL, settledBy = NULL WHERE settledBy = :id")
    suspend fun reopenSharesSettledBy(id: Long)

    /** A bill auto-marked paid by a payment goes back to unpaid when that payment is deleted. */
    @Query("DELETE FROM bill_payments WHERE transactionId = :id")
    suspend fun unsettleBillsOf(id: Long)

    @Query("SELECT b.name FROM bills b JOIN bill_payments p ON p.billId = b.id WHERE p.transactionId = :id LIMIT 1")
    suspend fun billSettledBy(id: Long): String?

    @Query("UPDATE transactions SET possibleDuplicate = 0 WHERE id = :id")
    suspend fun clearDuplicateFlag(id: Long)

    @Query("UPDATE captured_notifications SET status = 'IGNORED' WHERE id = :id")
    suspend fun dismissCapture(id: Long)

    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM transactions t WHERE t.occurredAt >= :from AND t.occurredAt < :to AND $SPENDING")
    fun spentBetween(from: Long, to: Long): Flow<Long>

    /** Money in, minus moves between the owner's own accounts (categories excluded from spending). */
    @Query("SELECT COALESCE(SUM(t.amount), 0) FROM transactions t WHERE t.occurredAt >= :from AND t.occurredAt < :to AND $INCOME")
    fun incomeBetween(from: Long, to: Long): Flow<Long>

    @Query("""
        SELECT t.categoryId, c.name, c.icon, SUM(t.amount) AS total FROM transactions t LEFT JOIN categories c ON c.id = t.categoryId
        WHERE t.occurredAt >= :from AND t.occurredAt < :to AND $SPENDING GROUP BY t.categoryId ORDER BY total DESC
    """)
    fun spendByCategory(from: Long, to: Long): Flow<List<CategorySpend>>

    @Query("""
        SELECT * FROM transactions WHERE source = 'MANUAL' AND occurredAt >= :from AND occurredAt <= :to
        AND id NOT IN (SELECT transactionId FROM captured_notifications WHERE transactionId IS NOT NULL)
    """)
    suspend fun unmatchedManualBetween(from: Long, to: Long): List<Transaction>

    // Categories
    @Query("SELECT * FROM categories ORDER BY kind, id")
    fun categories(): Flow<List<Category>>

    @Insert suspend fun insertCategories(c: List<Category>): List<Long>
    @Upsert suspend fun upsertCategory(c: Category): Long

    @Query("SELECT COUNT(*) FROM transactions WHERE categoryId = :id")
    suspend fun countInCategory(id: Long): Int

    @Delete suspend fun deleteCategoryRow(c: Category)

    @Query("DELETE FROM bank_category_rules WHERE categoryId = :id") suspend fun deleteRulesFor(id: Long)
    @Query("DELETE FROM budgets WHERE categoryId = :id") suspend fun deleteBudgetsFor(id: Long)

    /** Returns false (and changes nothing) if any transaction still uses [c]. */
    @androidx.room.Transaction
    suspend fun deleteCategoryIfUnused(c: Category): Boolean {
        if (countInCategory(c.id) > 0) return false
        deleteRulesFor(c.id); deleteBudgetsFor(c.id); deleteCategoryRow(c)
        return true
    }

    // Budgets
    @Query("SELECT * FROM budgets")
    fun budgets(): Flow<List<Budget>>

    @Insert suspend fun insertBudget(b: Budget)

    @Query("DELETE FROM budgets WHERE period = :period AND categoryId IS :categoryId")
    suspend fun clearBudget(period: com.plutus.money.domain.Period, categoryId: Long?)

    /** SQLite's unique index treats NULL categories as distinct, so replace atomically instead of upserting. */
    @androidx.room.Transaction
    suspend fun setBudget(period: com.plutus.money.domain.Period, categoryId: Long?, limit: Long?) {
        clearBudget(period, categoryId)
        if (limit != null) insertBudget(Budget(period = period, categoryId = categoryId, limit = limit))
    }

    // Rules
    /** A learned mapping, only when its category is the right kind for the money's direction (no expense category on money in). */
    @Query("SELECT r.categoryId FROM bank_category_rules r JOIN categories c ON c.id = r.categoryId WHERE r.bankCategory = :normalized AND c.kind = :kind")
    suspend fun ruleFor(normalized: String, kind: CategoryKind): Long?


    @Upsert suspend fun upsertRule(r: BankCategoryRule)
    @Insert suspend fun insertRulesStrict(r: List<BankCategoryRule>)

    // Captures
    @Query("""
        SELECT * FROM captured_notifications WHERE transactionId IS NOT NULL
        AND ((packageName = :pkg AND `key` = :key) OR (postedAt >= :from AND postedAt <= :to))
    """)
    suspend fun priorCaptures(pkg: String, key: String, from: Long, to: Long): List<CapturedNotification>

    @Query("SELECT packageName FROM captured_notifications WHERE transactionId = :txnId")
    suspend fun capturePkgs(txnId: Long): List<String>

    @Query("SELECT COUNT(*) FROM captured_notifications WHERE packageName = :pkg AND `key` = :key AND rawText = :raw AND ABS(postedAt - :postedAt) < 1000")
    suspend fun captureCount(pkg: String, key: String, raw: String, postedAt: Long): Int

    @Insert suspend fun insertCapture(n: CapturedNotification): Long

    @Query("SELECT * FROM captured_notifications WHERE transactionId = :txnId")
    suspend fun capturesFor(txnId: Long): List<CapturedNotification>

    @Query("UPDATE captured_notifications SET transactionId = :txnId, status = :status WHERE id = :id")
    suspend fun setCapture(id: Long, txnId: Long?, status: CaptureStatus)

    @Query("SELECT * FROM captured_notifications WHERE status = 'NEEDS_REVIEW' ORDER BY postedAt DESC")
    fun needsReview(): Flow<List<CapturedNotification>>

    @Query("$ROW WHERE t.possibleDuplicate = 1 ORDER BY t.occurredAt DESC")
    fun possibleDuplicates(): Flow<List<TxnRow>>

    /** Captured payments the owner hasn't checked yet, newest first. */
    @Query("$ROW WHERE t.checked = 0 ORDER BY t.occurredAt DESC")
    fun waiting(): Flow<List<TxnRow>>

    @Query("UPDATE transactions SET checked = 1 WHERE id IN (:ids)")
    suspend fun markChecked(ids: List<Long>)

    @Query("SELECT (SELECT COUNT(*) FROM captured_notifications WHERE status = 'NEEDS_REVIEW') + (SELECT COUNT(*) FROM transactions WHERE possibleDuplicate = 1 OR checked = 0)")
    fun reviewCount(): Flow<Int>

    // Backup
    @Query("SELECT * FROM transactions") suspend fun allTransactions(): List<Transaction>
    @Query("SELECT * FROM categories") suspend fun allCategories(): List<Category>
    @Query("SELECT * FROM budgets") suspend fun allBudgets(): List<Budget>
    @Query("SELECT * FROM bank_category_rules") suspend fun allRules(): List<BankCategoryRule>
    @Insert suspend fun insertTransactions(t: List<Transaction>)
    @Insert suspend fun insertBudgets(b: List<Budget>)
    @Query("SELECT * FROM balance_anchor WHERE id = 1") fun balanceAnchor(): Flow<BalanceAnchor?>
    @Query("SELECT * FROM balance_anchor WHERE id = 1") suspend fun balanceAnchorOnce(): BalanceAnchor?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun setBalanceAnchor(a: BalanceAnchor)
    @Query("DELETE FROM balance_anchor") suspend fun clearBalanceAnchor()

    /** Money moved through BCA since [from]: only transactions a bank notification confirmed, so cash entries don't count. */
    @Query("""
        SELECT COALESCE(SUM(CASE WHEN direction = 'IN' THEN amount END), 0) AS moneyIn,
               COALESCE(SUM(CASE WHEN direction = 'OUT' THEN amount END), 0) AS moneyOut
        FROM transactions t
        WHERE t.occurredAt >= :from AND EXISTS (SELECT 1 FROM captured_notifications c WHERE c.transactionId = t.id AND c.status = 'LINKED')
    """)
    fun bankFlowSince(from: Long): Flow<BankFlow>

    @Query("SELECT t.occurredAt, t.amount FROM transactions t WHERE t.occurredAt >= :from AND t.occurredAt < :to AND $SPENDING")
    fun spendPoints(from: Long, to: Long): Flow<List<com.plutus.money.domain.SpendPoint>>

    // Bills
    @Query("SELECT * FROM bills ORDER BY dueDay, name") fun bills(): Flow<List<Bill>>
    @Upsert suspend fun upsertBill(b: Bill): Long
    @Delete suspend fun deleteBill(b: Bill)
    @Query("SELECT * FROM bill_payments WHERE month = :month") fun billPayments(month: String): Flow<List<BillPayment>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun markBillPaid(p: BillPayment)
    @Query("DELETE FROM bill_payments WHERE billId = :billId AND month = :month") suspend fun markBillUnpaid(billId: Long, month: String)
    @Query("SELECT * FROM bills") suspend fun allBills(): List<Bill>
    @Query("SELECT * FROM bill_payments") suspend fun allBillPayments(): List<BillPayment>
    @Insert suspend fun insertBills(b: List<Bill>)
    @Insert suspend fun insertBillPayments(p: List<BillPayment>)
    @Query("DELETE FROM bills") suspend fun clearBills()
    @Query("DELETE FROM bill_payments") suspend fun clearBillPayments()

    @Query("SELECT * FROM captured_notifications") suspend fun allCaptures(): List<CapturedNotification>
    @Insert suspend fun insertCaptures(c: List<CapturedNotification>)
    @Query("DELETE FROM captured_notifications") suspend fun clearCaptures()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM bank_category_rules") suspend fun clearRules()
    @Query("DELETE FROM budgets") suspend fun clearBudgets()
    @Query("DELETE FROM categories") suspend fun clearCategories()
}
