package com.plutus.money.domain

/** An open split share; [since] is when the shared payment happened. */
data class OpenDebt(val shareId: Long, val friend: String, val amount: Long, val since: Long)
data class Candidate(val friend: String, val shareIds: List<Long>, val amount: Long)

sealed interface Repayment {
    data object None : Repayment
    /** Sender's name and the amount both fit one friend: safe to settle without asking. */
    data class Settle(val friend: String, val shareIds: List<Long>) : Repayment
    /** The amount fits, but who sent it is unknown or ambiguous: ask the owner. */
    data class Ask(val candidates: List<Candidate>) : Repayment
}

private val SENDER = Regex("""(?i)\b(?:dari|from)\s+([A-Za-z][A-Za-z.'\- ]{1,40}?)(?=\s+(?:ke|to|sebesar|untuk|for|IDR|Rp)\b|[.,;]|$)""")

/** The sender's name in an incoming-money notification ("... dari DARREN ..." / "... from Darren ..."), if it names one. */
fun senderOf(text: String): String? = SENDER.find(text)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }

private fun tokens(s: String) = s.lowercase().split(Regex("[^a-z*]+")).filter { it.length >= 2 }.toSet()

/** "**ka" matches "kaka": each * is one hidden letter, and at least two letters must be visible to count. */
private fun maskMatches(masked: String, word: String) =
    masked.count { it != '*' } >= 2 && masked.length == word.length && masked.zip(word).all { (m, w) -> m == '*' || m == w }

/**
 * Bank names are often the full legal name ("DARREN OLIVER PUTRA") while the split says "Darren", and BCA masks most
 * letters ("***REN ****VER"). Any word of the sender that equals or mask-matches a word of the friend's name counts.
 */
private fun sameFriend(sender: String, friend: String): Boolean {
    val f = tokens(friend).filterNot { '*' in it }
    return tokens(sender).any { s -> f.any { w -> s == w || ('*' in s && maskMatches(s, w)) } }
}

/**
 * Which open shares an incoming [amount] received at [at] repays. A friend fits when one of their shares, or all of
 * their open shares together, equals the amount exactly. Shares from payments after [at] can't be repaid by it.
 */
fun matchRepayment(amount: Long, sender: String?, at: Long, open: List<OpenDebt>): Repayment {
    val fits = open.filter { it.since <= at }
        .groupBy { it.friend.trim().lowercase() }
        .mapNotNull { (_, debts) ->
            val name = debts.first().friend.trim()
            debts.firstOrNull { it.amount == amount }?.let { Candidate(name, listOf(it.shareId), amount) }
                ?: debts.takeIf { d -> d.size > 1 && d.sumOf { it.amount } == amount }?.let { d -> Candidate(name, d.map { it.shareId }, amount) }
        }
        .sortedBy { it.friend.lowercase() }
    if (fits.isEmpty()) return Repayment.None
    val named = sender?.let { s -> fits.filter { sameFriend(s, it.friend) } }.orEmpty()
    return if (named.size == 1) Repayment.Settle(named[0].friend, named[0].shareIds) else Repayment.Ask(fits)
}

private val CODE = Regex("""(?<!\d|\d[.,])\d{4,8}(?!\d|[.,]\d)""")

/** Blanks standalone 4–8 digit runs (OTPs, references) so stored notifications never keep codes; amounts with separators stay. */
fun redactCodes(text: String): String = CODE.replace(text, "••••")
