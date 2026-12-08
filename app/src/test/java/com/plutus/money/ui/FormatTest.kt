package com.plutus.money.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun rupiah() {
        assertEquals("Rp38.000", formatRupiah(38000))
        assertEquals("Rp0", formatRupiah(0))
        assertEquals("Rp1.500.000", formatRupiah(1_500_000))
        assertEquals("-Rp12.500", formatRupiah(-12_500))
    }

    @Test fun compact() {
        assertEquals("6,2jt", formatCompact(6_200_000))
        assertEquals("850rb", formatCompact(850_000))
        assertEquals("900", formatCompact(900))
    }
}
