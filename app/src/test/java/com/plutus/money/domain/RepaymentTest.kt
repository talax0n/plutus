package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepaymentTest {
    private val t0 = 1_000L
    private val darren1 = OpenDebt(1, "Darren", 120_000, t0)
    private val darren2 = OpenDebt(2, "Darren", 30_000, t0)
    private val sheriska = OpenDebt(3, "Sheriska", 120_000, t0)

    @Test fun sender_indonesian() = assertEquals("DARREN OLIVER PUTRA", senderOf("Dana masuk Rp 120.000 dari DARREN OLIVER PUTRA ke rekening Anda"))
    @Test fun sender_english() = assertEquals("Darren Putra", senderOf("You received IDR 120,000.00 from Darren Putra."))
    @Test fun sender_absent() = assertNull(senderOf("Pemasukan sebesar IDR 120,000.00 di kategori Transfer."))

    @Test fun nameAndAmount_settlesThatShare() =
        assertEquals(Repayment.Settle("Darren", listOf(1L)), matchRepayment(120_000, "DARREN OLIVER PUTRA", 2_000, listOf(darren1, darren2, sheriska)))

    @Test fun nameAndFriendTotal_settlesAllTheirShares() =
        assertEquals(Repayment.Settle("Darren", listOf(1L, 2L)), matchRepayment(150_000, "Darren Putra", 2_000, listOf(darren1, darren2, sheriska)))

    @Test fun amountOnly_asksWithEveryFriendWhoFits() = assertEquals(
        Repayment.Ask(listOf(Candidate("Darren", listOf(1L), 120_000), Candidate("Sheriska", listOf(3L), 120_000))),
        matchRepayment(120_000, null, 2_000, listOf(darren1, darren2, sheriska)),
    )

    @Test fun unknownSenderButAmountFits_stillAsks() = assertEquals(
        Repayment.Ask(listOf(Candidate("Darren", listOf(1L), 120_000), Candidate("Sheriska", listOf(3L), 120_000))),
        matchRepayment(120_000, "Budi", 2_000, listOf(darren1, darren2, sheriska)),
    )

    @Test fun noAmountFits_isNone() = assertEquals(Repayment.None, matchRepayment(99_000, "Darren", 2_000, listOf(darren1, sheriska)))

    @Test fun moneyBeforeTheSplit_isNotARepayment() = assertEquals(Repayment.None, matchRepayment(120_000, "Darren", 500, listOf(darren1)))

    @Test fun redact_blanksCodesButKeepsAmounts() =
        assertEquals("Kode OTP •••• untuk IDR 120,000.00", redactCodes("Kode OTP 482913 untuk IDR 120,000.00"))

    @Test fun redact_codeFollowedByPunctuation() =
        assertEquals("Kode verifikasi ••••, jangan berikan. Kode ••••.", redactCodes("Kode verifikasi 482913, jangan berikan. Kode 1234."))

    @Test fun redact_keepsDottedAndCommaAmounts() =
        assertEquals("Dana masuk Rp 120.000 dan IDR 1,250,000.00", redactCodes("Dana masuk Rp 120.000 dan IDR 1,250,000.00"))

    private val kaka = OpenDebt(9, "Kaka Antonio", 75_000, t0)

    @Test fun maskedBankName_matchesFriend() =
        assertEquals(Repayment.Settle("Kaka Antonio", listOf(9L)), matchRepayment(75_000, "**KA ****NIO", 2_000, listOf(kaka, OpenDebt(10, "Sheriska", 75_000, t0))))

    @Test fun maskedBankName_matchesShortFriendName() =
        assertEquals(Repayment.Settle("Darren", listOf(1L)), matchRepayment(120_000, "***REN ****VER", 2_000, listOf(darren1, sheriska)))

    @Test fun maskedBankName_wrongLetters_asks() =
        assertEquals(Repayment.Ask(listOf(Candidate("Kaka Antonio", listOf(9L), 75_000))), matchRepayment(75_000, "**DI ****NTO", 2_000, listOf(kaka)))
}
