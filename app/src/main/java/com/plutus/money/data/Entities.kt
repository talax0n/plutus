package com.plutus.money.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.plutus.money.domain.Direction
import com.plutus.money.domain.Period

enum class Source { NOTIFICATION, MANUAL }
enum class CategoryKind { EXPENSE, INCOME }
/** UNCLASSIFIED: a BCA notification that isn't a payment, kept (codes redacted) so new formats can be seen. */
enum class CaptureStatus { LINKED, NEEDS_REVIEW, IGNORED, UNCLASSIFIED }

@Entity(tableName = "transactions", indices = [Index("occurredAt"), Index("categoryId")])
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val direction: Direction,
    val occurredAt: Long,
    val categoryId: Long? = null,
    val bankCategory: String? = null,
    val note: String? = null,
    val source: Source,
    val sourceApp: String? = null,
    val rawText: String? = null,
    val possibleDuplicate: Boolean = false,
    /** Money lent out that the owner expects back; cleared when it is repaid. */
    @ColumnInfo(defaultValue = "0") val owedBack: Boolean = false,
    /** False for a captured payment the owner hasn't looked at yet (no category picked, not kept as is). */
    @ColumnInfo(defaultValue = "1") val checked: Boolean = true,
)

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val icon: String,
    val kind: CategoryKind,
    val excludeFromSpending: Boolean = false,
)

@Entity(tableName = "budgets", indices = [Index(value = ["period", "categoryId"], unique = true)])
data class Budget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val period: Period,
    val categoryId: Long? = null,
    val limit: Long,
)

@Entity(tableName = "bank_category_rules")
data class BankCategoryRule(
    @PrimaryKey val bankCategory: String,
    val categoryId: Long,
)

@Entity(tableName = "captured_notifications", indices = [Index("packageName", "key"), Index("postedAt"), Index("transactionId")])
data class CapturedNotification(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val key: String,
    val postedAt: Long,
    val rawText: String,
    val transactionId: Long? = null,
    val status: CaptureStatus,
)

/** The bank balance the user typed in at [setAt]; the live balance adds bank-captured money moved since. */
@Entity(tableName = "balance_anchor")
data class BalanceAnchor(
    @PrimaryKey val id: Int = 1,
    val amount: Long,
    val setAt: Long,
)

/** A recurring monthly payment. [color] is ARGB, shown as the bill's card color. */
@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Long,
    val dueDay: Int,
    val categoryId: Long? = null,
    val color: Long,
)

/** One bill marked paid for one month ("2026-12"); [transactionId] is the BCA payment that settled it, null when marked by hand. */
@Entity(
    tableName = "bill_payments",
    primaryKeys = ["billId", "month"],
    foreignKeys = [ForeignKey(entity = Bill::class, parentColumns = ["id"], childColumns = ["billId"], onDelete = ForeignKey.CASCADE)],
)
data class BillPayment(val billId: Long, val month: String, val paidAt: Long, val transactionId: Long? = null)

/** A friend's share of a payment the owner made; open until [settledAt] is set. */
@Entity(
    tableName = "split_shares",
    indices = [Index("transactionId")],
    foreignKeys = [ForeignKey(entity = Transaction::class, parentColumns = ["id"], childColumns = ["transactionId"], onDelete = ForeignKey.CASCADE)],
)
data class SplitShare(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val transactionId: Long,
    val friend: String,
    val amount: Long,
    val settledAt: Long? = null,
    /** The incoming transaction that repaid this share, when Plutus matched it; deleting that transaction reopens the share. */
    val settledBy: Long? = null,
)

/** An open share with the payment it belongs to, for the "To be paid back" list. */
data class OpenShare(val id: Long, val transactionId: Long, val friend: String, val amount: Long, val occurredAt: Long, val note: String?, val categoryName: String?)

data class BankFlow(val moneyIn: Long, val moneyOut: Long) {
    val net get() = moneyIn - moneyOut
}

/** A transaction joined with its category, for lists. */
data class TxnRow(
    val id: Long,
    val amount: Long,
    val direction: Direction,
    val occurredAt: Long,
    val categoryId: Long?,
    val categoryName: String?,
    val categoryIcon: String?,
    val bankCategory: String?,
    val note: String?,
    val source: Source,
    val possibleDuplicate: Boolean,
    val matched: Boolean,
    val owedBack: Boolean = false,
)

data class CategorySpend(val categoryId: Long?, val name: String?, val icon: String?, val total: Long)
