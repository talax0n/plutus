package com.plutus.money.data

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

internal suspend fun seed(dao: PlutusDao) {
    val ids = defaultCategories.map { it.name }.zip(dao.insertCategories(defaultCategories)).toMap()
    dao.insertRules(defaultBankRules.map { (bank, ours) -> BankCategoryRule(normalizeBankCategory(bank), ids.getValue(ours)) })
}
