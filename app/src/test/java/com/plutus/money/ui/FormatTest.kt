package com.plutus.money.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun amount_hasNoCurrencySymbol() {
        assertEquals("38.000", formatAmount(38000))
        assertEquals("0", formatAmount(0))
        assertEquals("1.500.000", formatAmount(1_500_000))
        assertEquals("-12.500", formatAmount(-12_500))
    }

    @Test fun compact() {
        assertEquals("6,2jt", formatCompact(6_200_000))
        assertEquals("850rb", formatCompact(850_000))
        assertEquals("900", formatCompact(900))
    }
}
