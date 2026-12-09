package com.plutus.money.domain

import com.plutus.money.domain.ParseResult.NotTransaction
import com.plutus.money.domain.ParseResult.Txn
import com.plutus.money.domain.ParseResult.Unrecognized
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ParserTest {
    @Test fun parse_myBcaSpent() {
        assertEquals(Txn(Direction.OUT, 38000, "Account Transfer"),
            parseBca("Financial Diary", "You spent IDR 38,000.00 at Account Transfer."))
        assertEquals(Txn(Direction.OUT, 26000, "Food & Beverage"),
            parseBca("Financial Diary", "You spent IDR 26,000.00 at Food & Beverage."))
    }

    @Test fun parse_bcaMobileSpent() {
        assertEquals(Txn(Direction.OUT, 26000, "Makanan"),
            parseBca("BCA mobile", "Financial Diary: Pengeluaran sebesar IDR 26,000.00 di kategori Makanan."))
        assertEquals(Txn(Direction.OUT, 38000, "Transfer Rekening"),
            parseBca("BCA mobile", "Financial Diary: Pengeluaran sebesar IDR 38,000.00 di kategori Transfer Rekening."))
    }

    @Test fun parse_incomingGuess() {
        assertEquals(Txn(Direction.IN, 1500000, "Gaji"),
            parseBca("BCA mobile", "Financial Diary: Pemasukan sebesar IDR 1,500,000.00 di kategori Gaji."))
        // An invented pre-observation format; the real one is covered by incoming_myBcaReal. Still money in via the generic rule.
        assertEquals(Txn(Direction.IN, 200000, null),
            parseBca("Financial Diary", "You received IDR 200,000.00 from Account Transfer."))
    }

    @Test fun parse_amountVariants() {
        assertEquals(1250000L, parseAmount("1,250,000.00"))
        assertEquals(500L, parseAmount("500.00"))
        assertEquals(1250000L, parseAmount("1.250.000"))
        assertEquals(38000L, parseAmount("38,000"))
        assertNull(parseAmount("abc"))
    }

    @Test fun parse_unknownFinancial() {
        assertEquals(Unrecognized, parseBca("BCA mobile", "Financial Diary: something new IDR 5,000.00"))
    }

    @Test fun parse_promo() {
        assertEquals(NotTransaction, parseBca("BCA", "Login berhasil"))
        assertEquals(NotTransaction, parseBca(null, null))
    }

    @Test fun incoming_genericDanaMasuk() =
        assertEquals(ParseResult.Txn(Direction.IN, 120000, null), parseBca("myBCA", "Dana masuk Rp 120.000 dari DARREN OLIVER PUTRA ke rekening Anda"))

    @Test fun incoming_genericEnglishCredited() =
        assertEquals(ParseResult.Txn(Direction.IN, 50000, null), parseBca("BCA mobile", "Your account was credited IDR 50,000.00 from Sheriska Natali."))

    @Test fun incoming_promoCashbackIsNotIncome() =
        assertEquals(ParseResult.Unrecognized, parseBca("myBCA", "Cashback Rp10.000 masuk ke saldo kamu! Belanja sekarang."))

    // Observed on the owner's phone, 9 Dec 2026.
    @Test fun incoming_myBcaReal() = assertEquals(
        ParseResult.Txn(Direction.IN, 1, "Account Transfer", counterparty = "**KA ****NIO"),
        parseBca("Financial Diary", "You received IDR 1.00 from **KA ****NIO at Account Transfer category."),
    )

    @Test fun incoming_bcaMobileReal() = assertEquals(
        ParseResult.Txn(Direction.IN, 1, "Transfer Rekening", counterparty = "**KA ****NIO"),
        parseBca("BCA mobile", "Financial Diary: Pemasukan sebesar IDR 1.00 dari **KA ****NIO di kategori Transfer Rekening."),
    )
}
