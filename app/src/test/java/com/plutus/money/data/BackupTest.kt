package com.plutus.money.data

import com.plutus.money.domain.Direction
import com.plutus.money.domain.Period
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test
import java.time.Instant

class BackupTest {
    private val data = BackupData(
        categories = listOf(Category(1, "Food", "food", CategoryKind.EXPENSE), Category(8, "Own accounts", "own", CategoryKind.EXPENSE, excludeFromSpending = true)),
        budgets = listOf(Budget(1, Period.MONTHLY, null, 3_000_000), Budget(2, Period.MONTHLY, 1, 800_000)),
        rules = listOf(BankCategoryRule("makanan", 1)),
        transactions = listOf(
            Transaction(1, 26000, Direction.OUT, 1_765_000_000_000, 1, "Makanan", null, Source.NOTIFICATION, "com.bca", "BCA mobile\nFinancial Diary: x", checked = false),
            Transaction(2, 15000, Direction.OUT, 1_765_000_100_000, null, null, "parkir \"cash\"", Source.MANUAL, possibleDuplicate = true, owedBack = true),
        ),
        captures = listOf(CapturedNotification(1, "com.bca", "0|com.bca|0|FCM|1", 1_765_000_000_000, "BCA mobile\nFinancial Diary: x", 1, CaptureStatus.LINKED)),
        balance = BalanceAnchor(amount = 4_250_000, setAt = 1_764_999_000_000),
        bills = listOf(Bill(1, "Netflix", 186_000, dueDay = 5, categoryId = 1, color = 0xFFE50914)),
        billPayments = listOf(BillPayment(1, "2026-12", 1_765_000_000_000, transactionId = 1)),
        splits = listOf(SplitShare(1, transactionId = 1, friend = "Darren", amount = 8_000, settledAt = null), SplitShare(2, transactionId = 1, friend = "Sheriska", amount = 8_000, settledAt = 1_765_100_000_000, settledBy = 2)),
    )

    @Test fun roundTrip() {
        val decoded = decodeBackup(encodeBackup(data, Instant.parse("2026-12-09T00:00:00Z")))
        assertEquals(DecodeResult.Ok(data), decoded)
    }

    @Test fun decode_olderBackupWithoutBalance_hasNoBalance() {
        val old = JSONObject(encodeBackup(data, Instant.EPOCH)).apply { remove("balance") }.toString()
        val r = decodeBackup(old)
        assertEquals(DecodeResult.Ok(data.copy(balance = null)), r)
    }

    @Test fun decode_olderBackupWithoutBills_hasNoBills() {
        val old = JSONObject(encodeBackup(data, Instant.EPOCH)).apply { remove("bills"); remove("billPayments") }.toString()
        assertEquals(DecodeResult.Ok(data.copy(bills = emptyList(), billPayments = emptyList())), decodeBackup(old))
    }

    @Test fun decode_rejectsBillWithImpossibleDueDay() {
        val bad = encodeBackup(data.copy(bills = data.bills.map { it.copy(dueDay = 32) }), Instant.EPOCH)
        assertTrue(decodeBackup(bad) is DecodeResult.Error)
    }

    @Test fun decode_rejectsPaymentForMissingBill() {
        val bad = encodeBackup(data.copy(billPayments = listOf(BillPayment(99, "2026-12", 0))), Instant.EPOCH)
        assertTrue(decodeBackup(bad) is DecodeResult.Error)
    }

    @Test fun decode_rejectsBillPaymentForMissingTransaction() {
        val bad = encodeBackup(data.copy(billPayments = listOf(BillPayment(1, "2026-12", 0, transactionId = 99))), Instant.EPOCH)
        assertTrue(decodeBackup(bad) is DecodeResult.Error)
    }

    @Test fun decode_olderBackupWithoutOwedBack_defaultsToFalse() {
        val o = JSONObject(encodeBackup(data, Instant.EPOCH))
        val txns = o.getJSONArray("transactions")
        for (i in 0 until txns.length()) txns.getJSONObject(i).remove("owedBack")
        val r = decodeBackup(o.toString()) as DecodeResult.Ok
        assertEquals(listOf(false, false), r.data.transactions.map { it.owedBack })
    }

    @Test fun decode_olderBackupWithoutChecked_treatsAllAsChecked() {
        val o = JSONObject(encodeBackup(data, Instant.EPOCH))
        val txns = o.getJSONArray("transactions")
        for (i in 0 until txns.length()) txns.getJSONObject(i).remove("checked")
        val r = decodeBackup(o.toString()) as DecodeResult.Ok
        assertEquals(listOf(true, true), r.data.transactions.map { it.checked })
    }

    @Test fun decode_olderBackupWithoutSplits_hasNone() {
        val old = JSONObject(encodeBackup(data, Instant.EPOCH)).apply { remove("splits") }.toString()
        assertEquals(DecodeResult.Ok(data.copy(splits = emptyList())), decodeBackup(old))
    }

    @Test fun decode_rejectsSplitsAddingUpToMoreThanThePayment() {
        val bad = encodeBackup(data.copy(splits = listOf(SplitShare(1, 1, "Darren", 26_001, null))), Instant.EPOCH)
        assertTrue(decodeBackup(bad) is DecodeResult.Error)
    }

    @Test fun decode_rejectsNegativeBalance() {
        val bad = encodeBackup(data.copy(balance = BalanceAnchor(amount = -1, setAt = 0)), Instant.EPOCH)
        assertTrue(decodeBackup(bad) is DecodeResult.Error)
    }

    @Test fun decode_rejectsFutureVersion() {
        val json = encodeBackup(data, Instant.EPOCH).replace("\"schemaVersion\":1", "\"schemaVersion\":2")
        val r = decodeBackup(json)
        assertTrue(r is DecodeResult.Error && r.message.contains("newer"))
    }

    @Test fun decode_rejectsNonPositiveAmount() {
        val bad = encodeBackup(data.copy(transactions = data.transactions.map { it.copy(amount = -5) }), Instant.EPOCH)
        assertTrue(decodeBackup(bad) is DecodeResult.Error)
    }

    @Test fun decode_rejectsMissingCategoryReference() {
        val bad = encodeBackup(data.copy(rules = listOf(BankCategoryRule("makanan", 99))), Instant.EPOCH)
        assertTrue(decodeBackup(bad) is DecodeResult.Error)
    }

    @Test fun decode_rejectsDuplicateOverallBudget() {
        val bad = encodeBackup(data.copy(budgets = data.budgets + Budget(3, com.plutus.money.domain.Period.MONTHLY, null, 1)), Instant.EPOCH)
        assertTrue(decodeBackup(bad) is DecodeResult.Error)
    }

    @Test fun decode_rejectsGarbage() {
        assertTrue(decodeBackup("hello") is DecodeResult.Error)
        assertTrue(decodeBackup("{\"schemaVersion\":1}") is DecodeResult.Error)
    }
}
