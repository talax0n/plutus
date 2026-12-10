package com.plutus.money.data

import androidx.room.withTransaction
import com.plutus.money.domain.Direction
import com.plutus.money.domain.Period
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

const val BACKUP_SCHEMA_VERSION = 1

data class BackupData(
    val categories: List<Category>,
    val budgets: List<Budget>,
    val rules: List<BankCategoryRule>,
    val transactions: List<Transaction>,
    val captures: List<CapturedNotification>,
    val balance: BalanceAnchor? = null,
    val bills: List<Bill> = emptyList(),
    val billPayments: List<BillPayment> = emptyList(),
    val splits: List<SplitShare> = emptyList(),
)

sealed interface DecodeResult {
    data class Ok(val data: BackupData) : DecodeResult
    data class Error(val message: String) : DecodeResult
}

private fun <T> List<T>.toJson(f: JSONObject.(T) -> Unit) = JSONArray().also { a -> forEach { a.put(JSONObject().apply { f(it) }) } }
private fun <T> JSONObject.list(name: String, f: JSONObject.() -> T) = getJSONArray(name).let { a -> List(a.length()) { a.getJSONObject(it).f() } }
private fun JSONObject.str(k: String): String? = if (isNull(k)) null else getString(k)
private fun JSONObject.long(k: String): Long? = if (isNull(k)) null else getLong(k)
private fun JSONObject.putN(k: String, v: Any?) = put(k, v ?: JSONObject.NULL)

fun encodeBackup(d: BackupData, exportedAt: Instant): String = JSONObject().apply {
    put("schemaVersion", BACKUP_SCHEMA_VERSION)
    put("exportedAt", exportedAt.toString())
    put("categories", d.categories.toJson { put("id", it.id); put("name", it.name); put("icon", it.icon); put("kind", it.kind.name); put("excludeFromSpending", it.excludeFromSpending) })
    put("budgets", d.budgets.toJson { put("id", it.id); put("period", it.period.name); putN("categoryId", it.categoryId); put("limit", it.limit) })
    put("rules", d.rules.toJson { put("bankCategory", it.bankCategory); put("categoryId", it.categoryId) })
    put("transactions", d.transactions.toJson {
        put("id", it.id); put("amount", it.amount); put("direction", it.direction.name); put("occurredAt", it.occurredAt)
        putN("categoryId", it.categoryId); putN("bankCategory", it.bankCategory); putN("note", it.note); put("source", it.source.name)
        putN("sourceApp", it.sourceApp); putN("rawText", it.rawText); put("possibleDuplicate", it.possibleDuplicate); put("owedBack", it.owedBack); put("checked", it.checked)
    })
    put("captures", d.captures.toJson {
        put("id", it.id); put("packageName", it.packageName); put("key", it.key); put("postedAt", it.postedAt)
        put("rawText", it.rawText); putN("transactionId", it.transactionId); put("status", it.status.name)
    })
    put("bills", d.bills.toJson { put("id", it.id); put("name", it.name); put("amount", it.amount); put("dueDay", it.dueDay); putN("categoryId", it.categoryId); put("color", it.color) })
    put("billPayments", d.billPayments.toJson { put("billId", it.billId); put("month", it.month); put("paidAt", it.paidAt); putN("transactionId", it.transactionId) })
    put("splits", d.splits.toJson { put("id", it.id); put("transactionId", it.transactionId); put("friend", it.friend); put("amount", it.amount); putN("settledAt", it.settledAt); putN("settledBy", it.settledBy) })
    d.balance?.let { put("balance", JSONObject().put("amount", it.amount).put("setAt", it.setAt)) }
}.toString()

/** Problems that would corrupt the ledger if imported; empty when the backup is consistent. */
internal fun BackupData.problems(): List<String> = buildList {
    val catIds = categories.map { it.id }.toSet()
    val txnIds = transactions.map { it.id }.toSet()
    if (categories.map { it.id }.size != catIds.size) add("duplicate category ids")
    if (transactions.any { it.amount <= 0 }) add("non-positive amounts")
    if (transactions.any { it.categoryId != null && it.categoryId !in catIds }) add("transactions point to missing categories")
    if (rules.any { it.categoryId !in catIds }) add("rules point to missing categories")
    if (rules.map { it.bankCategory }.toSet().size != rules.size) add("conflicting bank category rules")
    if (budgets.any { it.limit <= 0 || (it.categoryId != null && it.categoryId !in catIds) }) add("invalid budgets")
    if (budgets.map { it.period to it.categoryId }.toSet().size != budgets.size) add("more than one budget for the same period")
    if (balance != null && balance.amount < 0) add("negative balance")
    val billIds = bills.map { it.id }.toSet()
    if (bills.any { it.amount <= 0 || it.dueDay !in 1..31 || (it.categoryId != null && it.categoryId !in catIds) }) add("invalid bills")
    if (billPayments.any { it.billId !in billIds }) add("bill payments point to missing bills")
    if (splits.any { it.amount <= 0 || it.transactionId !in txnIds || it.friend.isBlank() || (it.settledBy != null && it.settledBy !in txnIds) }) add("invalid split shares")
    if (splits.groupBy { it.transactionId }.any { (id, s) -> s.sumOf { it.amount } > (transactions.firstOrNull { it.id == id }?.amount ?: 0) }) add("split shares add up to more than their payment")
    if (billPayments.any { it.transactionId != null && it.transactionId !in txnIds }) add("bill payments point to missing transactions")
    if (captures.any { it.transactionId != null && it.transactionId !in txnIds && it.status == CaptureStatus.LINKED }) add("captures point to missing transactions")
}

fun decodeBackup(json: String): DecodeResult = try {
    val o = JSONObject(json)
    val v = o.getInt("schemaVersion")
    if (v > BACKUP_SCHEMA_VERSION) DecodeResult.Error("This backup is from a newer version of Plutus (v$v). Update the app first.")
    else if (v < 1) DecodeResult.Error("Unsupported backup version $v.")
    else BackupData(
        categories = o.list("categories") { Category(getLong("id"), getString("name"), getString("icon"), CategoryKind.valueOf(getString("kind")), getBoolean("excludeFromSpending")) },
        budgets = o.list("budgets") { Budget(getLong("id"), Period.valueOf(getString("period")), long("categoryId"), getLong("limit")) },
        rules = o.list("rules") { BankCategoryRule(getString("bankCategory"), getLong("categoryId")) },
        transactions = o.list("transactions") {
            Transaction(getLong("id"), getLong("amount"), Direction.valueOf(getString("direction")), getLong("occurredAt"), long("categoryId"),
                str("bankCategory"), str("note"), Source.valueOf(getString("source")), str("sourceApp"), str("rawText"), getBoolean("possibleDuplicate"), optBoolean("owedBack", false), optBoolean("checked", true))
        },
        captures = o.list("captures") {
            CapturedNotification(getLong("id"), getString("packageName"), getString("key"), getLong("postedAt"), getString("rawText"), long("transactionId"), CaptureStatus.valueOf(getString("status")))
        },
        bills = if (o.has("bills")) o.list("bills") { Bill(getLong("id"), getString("name"), getLong("amount"), getInt("dueDay"), long("categoryId"), getLong("color")) } else emptyList(),
        billPayments = if (o.has("billPayments")) o.list("billPayments") { BillPayment(getLong("billId"), getString("month"), getLong("paidAt"), if (has("transactionId")) long("transactionId") else null) } else emptyList(),
        splits = if (o.has("splits")) o.list("splits") { SplitShare(getLong("id"), getLong("transactionId"), getString("friend"), getLong("amount"), long("settledAt"), if (has("settledBy")) long("settledBy") else null) } else emptyList(),
        balance = o.optJSONObject("balance")?.let { BalanceAnchor(amount = it.getLong("amount"), setAt = it.getLong("setAt")) },
    ).let { d -> d.problems().takeIf { it.isNotEmpty() }?.let { DecodeResult.Error("This backup is damaged: ${it.joinToString(", ")}.") } ?: DecodeResult.Ok(d) }
} catch (e: Exception) {
    DecodeResult.Error("Not a valid Plutus backup (${e.message})")
}

suspend fun PlutusDb.snapshot(): BackupData = withTransaction {
    val d = dao()
    BackupData(d.allCategories(), d.allBudgets(), d.allRules(), d.allTransactions(), d.allCaptures(), d.balanceAnchorOnce(), d.allBills(), d.allBillPayments(), d.allSplits())
}

/** Replaces all data with [b], atomically. */
suspend fun PlutusDb.replaceAll(b: BackupData) = withTransaction {
    val d = dao()
    d.clearAllSplits(); d.clearBillPayments(); d.clearBills(); d.clearBalanceAnchor(); d.clearCaptures(); d.clearTransactions(); d.clearRules(); d.clearBudgets(); d.clearCategories()
    d.insertCategories(b.categories); d.insertRulesStrict(b.rules); d.insertBudgets(b.budgets)
    d.insertTransactions(b.transactions); d.insertCaptures(b.captures)
    b.balance?.let { d.setBalanceAnchor(it) }
    d.insertBills(b.bills); d.insertBillPayments(b.billPayments); d.insertSplits(b.splits)
}
