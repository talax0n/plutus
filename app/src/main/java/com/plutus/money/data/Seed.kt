package com.plutus.money.data

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.plutus.money.data.CategoryKind.EXPENSE
import com.plutus.money.data.CategoryKind.INCOME

fun normalizeBankCategory(s: String): String = s.trim().lowercase()

internal val defaultCategories = listOf(
    Category(name = "Food", icon = "food", kind = EXPENSE),
    Category(name = "Transport", icon = "transport", kind = EXPENSE),
    Category(name = "Shopping", icon = "shopping", kind = EXPENSE),
    Category(name = "Bills", icon = "bills", kind = EXPENSE),
    Category(name = "Entertainment", icon = "entertainment", kind = EXPENSE),
    Category(name = "Health", icon = "health", kind = EXPENSE),
    Category(name = "Transfer out", icon = "transfer", kind = EXPENSE),
    Category(name = "Own accounts", icon = "own", kind = EXPENSE, excludeFromSpending = true),
    Category(name = "Other", icon = "other", kind = EXPENSE),
    Category(name = "Salary", icon = "salary", kind = INCOME),
    Category(name = "Transfer in", icon = "transfer_in", kind = INCOME),
)

/** BCA's category names (myBCA English, BCA mobile Indonesian) -> our category name. */
internal val defaultBankRules = mapOf(
    "Food & Beverage" to "Food", "Makanan" to "Food",
    "Account Transfer" to "Transfer out", "Transfer Rekening" to "Transfer out",
    "Transportation" to "Transport", "Transportasi" to "Transport",
    "Shopping" to "Shopping", "Belanja" to "Shopping",
    "Bills" to "Bills", "Tagihan" to "Bills",
    "Entertainment" to "Entertainment", "Hiburan" to "Entertainment",
    "Health" to "Health", "Kesehatan" to "Health",
    "Salary" to "Salary", "Gaji" to "Salary",
)

private val canonical by lazy { defaultBankRules.mapKeys { normalizeBankCategory(it.key) } }

/** Fixed bilingual equivalence used for dedup; independent of the user's learned rules. */
fun canonicalBankCategory(bank: String?): String? = bank?.let { canonical[normalizeBankCategory(it)] }

internal fun seed(db: SupportSQLiteDatabase) {
    val ids = defaultCategories.associate { c ->
        c.name to db.insert("categories", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
            put("name", c.name); put("icon", c.icon); put("kind", c.kind.name); put("excludeFromSpending", c.excludeFromSpending)
        })
    }
    defaultBankRules.forEach { (bank, ours) ->
        db.insert("bank_category_rules", SQLiteDatabase.CONFLICT_IGNORE, ContentValues().apply {
            put("bankCategory", normalizeBankCategory(bank)); put("categoryId", ids.getValue(ours))
        })
    }
}
