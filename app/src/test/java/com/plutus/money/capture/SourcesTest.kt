package com.plutus.money.capture

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SourcesTest {
    @Test fun acceptsBothBcaApps() {
        assertTrue(isCaptureSource("com.bca", debug = false))
        assertTrue(isCaptureSource("com.bca.mybca.omni.android", debug = false))
    }

    @Test fun rejectsOtherApps() {
        assertFalse(isCaptureSource("com.bcadigital.blu", debug = false))
        assertFalse(isCaptureSource("com.whatsapp", debug = false))
    }

    @Test fun shellOnlyInDebug() {
        assertTrue(isCaptureSource("com.android.shell", debug = true))
        assertFalse(isCaptureSource("com.android.shell", debug = false))
    }
}
