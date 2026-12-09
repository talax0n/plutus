package com.plutus.money.domain

enum class Direction { IN, OUT }

sealed interface ParseResult {
    data class Txn(val direction: Direction, val amount: Long, val bankCategory: String?) : ParseResult
    data object NotTransaction : ParseResult
    data object Unrecognized : ParseResult
}

private const val AMT = """(?:IDR|Rp)\.?\s*([\d.,]+)"""

private val patterns: List<Pair<Regex, Direction>> = listOf(
    Regex("""You spent $AMT at (.+?)\.?$""") to Direction.OUT,
    Regex("""Pengeluaran sebesar $AMT di kategori (.+?)\.?$""") to Direction.OUT,
    // Incoming formats not yet observed on the device; guesses. Unmatched ones land in review.
    Regex("""You received $AMT (?:from|at) (.+?)\.?$""") to Direction.IN,
    Regex("""Pemasukan sebesar $AMT di kategori (.+?)\.?$""") to Direction.IN,
)

/** Wording that only appears when money arrives in the account; "cashback masuk" style promos don't match. */
private val incomingHint = Regex("""(?i)\b(?:dana|transfer|uang|kiriman) masuk\b|\bpemasukan\b|\bmenerima\b|\bditerima\b|\breceived\b|\bcredited\b""")

private val financialHint = Regex("""Financial Diary|IDR|\bRp""")

fun parseBca(title: String?, text: String?): ParseResult {
    val body = text?.trim().orEmpty()
    for ((re, dir) in patterns) {
        val m = re.find(body) ?: continue
        val amount = parseAmount(m.groupValues[1]) ?: return ParseResult.Unrecognized
        return ParseResult.Txn(dir, amount, m.groupValues[2].trim())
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
