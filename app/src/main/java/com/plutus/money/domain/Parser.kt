package com.plutus.money.domain

enum class Direction { IN, OUT }

sealed interface ParseResult {
    data class Txn(val direction: Direction, val amount: Long, val bankCategory: String?, val counterparty: String? = null) : ParseResult
    data object NotTransaction : ParseResult
    data object Unrecognized : ParseResult
}

private const val AMT = """(?:IDR|Rp)\.?\s*([\d.,]+)"""

/** Group 1 is the amount; [category] and [counterparty] name the groups holding those, 0 when absent. */
private class Pattern(val re: Regex, val direction: Direction, val category: Int, val counterparty: Int = 0)

private val patterns = listOf(
    Pattern(Regex("""You spent $AMT at (.+?)\.?$"""), Direction.OUT, category = 2),
    Pattern(Regex("""Pengeluaran sebesar $AMT di kategori (.+?)\.?$"""), Direction.OUT, category = 2),
    // Incoming, observed 9 Dec 2026. BCA masks the sender's name ("**KA ****NIO").
    Pattern(Regex("""You received $AMT from (.+?) at (.+?) category\.?$"""), Direction.IN, category = 3, counterparty = 2),
    Pattern(Regex("""Pemasukan sebesar $AMT dari (.+?) di kategori (.+?)\.?$"""), Direction.IN, category = 3, counterparty = 2),
    // Older guesses kept for variants without a sender.
    Pattern(Regex("""You received $AMT at (.+?)(?: category)?\.?$"""), Direction.IN, category = 2),
    Pattern(Regex("""Pemasukan sebesar $AMT di kategori (.+?)\.?$"""), Direction.IN, category = 2),
)

/** Wording that only appears when money arrives in the account; "cashback masuk" style promos don't match. */
private val incomingHint = Regex("""(?i)\b(?:dana|transfer|uang|kiriman) masuk\b|\bpemasukan\b|\bmenerima\b|\bditerima\b|\breceived\b|\bcredited\b""")

private val financialHint = Regex("""Financial Diary|IDR|\bRp""")

fun parseBca(title: String?, text: String?): ParseResult {
    val body = text?.trim().orEmpty()
    for (p in patterns) {
        val m = p.re.find(body) ?: continue
        val amount = parseAmount(m.groupValues[1]) ?: return ParseResult.Unrecognized
        return ParseResult.Txn(p.direction, amount, m.groupValues[p.category].trim(), p.counterparty.takeIf { it > 0 }?.let { m.groupValues[it].trim() })
    }
    if (incomingHint.containsMatchIn(body)) Regex(AMT).find(body)?.let { m -> parseAmount(m.groupValues[1])?.let { return ParseResult.Txn(Direction.IN, it, null) } }
    return if (financialHint.containsMatchIn("${title.orEmpty()} $body")) ParseResult.Unrecognized
    else ParseResult.NotTransaction
}

/** "38,000.00" -> 38000. A trailing 2-digit group is cents and is dropped; rupiah has no subunit in practice. */
fun parseAmount(s: String): Long? {
    val t = s.trim().trimEnd('.', ',')
    if (t.isEmpty() || !t.all { it.isDigit() || it == '.' || it == ',' }) return null
    val whole = Regex("""[.,]\d{2}$""").let { if (it.containsMatchIn(t)) t.dropLast(3) else t }
    return whole.filter { it.isDigit() }.toLongOrNull()
}
