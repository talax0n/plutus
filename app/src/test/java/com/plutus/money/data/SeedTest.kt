package com.plutus.money.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SeedTest {
    @Test fun bilingualBankCategoriesShareCanonical() {
        assertEquals("Food", canonicalBankCategory("Makanan"))
        assertEquals("Food", canonicalBankCategory("Food & Beverage"))
        assertEquals("Transfer out", canonicalBankCategory(" Transfer Rekening "))
        assertNull(canonicalBankCategory("Something new"))
    }
}
