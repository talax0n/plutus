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
        putN("sourceApp", it.sourceApp); putN("rawText", it.rawText); put("possibleDuplicate", it.possibleDuplicate)
    })
    put("captures", d.captures.toJson {
        put("id", it.id); put("packageName", it.packageName); put("key", it.key); put("postedAt", it.postedAt)
        put("rawText", it.rawText); putN("transactionId", it.transactionId); put("status", it.status.name)
    })
}.toString()

fun decodeBackup(json: String): DecodeResult = try {
    val o = JSONObject(json)
    val v = o.getInt("schemaVersion")
    if (v > BACKUP_SCHEMA_VERSION) DecodeResult.Error("This backup is from a newer version of Plutus (v$v). Update the app first.")
    else DecodeResult.Ok(BackupData(
        categories = o.list("categories") { Category(getLong("id"), getString("name"), getString("icon"), CategoryKind.valueOf(getString("kind")), getBoolean("excludeFromSpending")) },
        budgets = o.list("budgets") { Budget(getLong("id"), Period.valueOf(getString("period")), long("categoryId"), getLong("limit")) },
        rules = o.list("rules") { BankCategoryRule(getString("bankCategory"), getLong("categoryId")) },
        transactions = o.list("transactions") {
            Transaction(getLong("id"), getLong("amount"), Direction.valueOf(getString("direction")), getLong("occurredAt"), long("categoryId"),
                str("bankCategory"), str("note"), Source.valueOf(getString("source")), str("sourceApp"), str("rawText"), getBoolean("possibleDuplicate"))
        },
        captures = o.list("captures") {
            CapturedNotification(getLong("id"), getString("packageName"), getString("key"), getLong("postedAt"), getString("rawText"), long("transactionId"), CaptureStatus.valueOf(getString("status")))
        },
    ))
} catch (e: Exception) {
    DecodeResult.Error("Not a valid Plutus backup (${e.message})")
}

suspend fun PlutusDb.snapshot(): BackupData = withTransaction {
    val d = dao()
    BackupData(d.allCategories(), d.allBudgets(), d.allRules(), d.allTransactions(), d.allCaptures())
}

/** Replaces all data with [b], atomically. */
suspend fun PlutusDb.replaceAll(b: BackupData) = withTransaction {
    val d = dao()
    d.clearCaptures(); d.clearTransactions(); d.clearRules(); d.clearBudgets(); d.clearCategories()
    d.insertCategories(b.categories); d.insertRules(b.rules); d.insertBudgets(b.budgets)
    d.insertTransactions(b.transactions); d.insertCaptures(b.captures)
}
