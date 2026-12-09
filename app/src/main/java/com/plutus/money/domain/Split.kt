package com.plutus.money.domain

data class EqualSplit(val friendShare: Long, val myShare: Long)

/** Each friend pays the same whole-rupiah share; the payer keeps the leftover rupiah so the shares add up exactly. */
fun splitEqually(total: Long, friends: Int): EqualSplit {
    if (friends <= 0) return EqualSplit(0, total)
    val each = total / (friends + 1)
    return EqualSplit(each, total - each * friends)
}

fun remainingForMe(total: Long, friendShares: List<Long>): Long = total - friendShares.sum()

data class Share(val friend: String, val amount: Long, val settled: Boolean)
data class FriendDebt(val friend: String, val amount: Long, val count: Int)

/** Unsettled shares per friend, biggest first. Names match ignoring case and surrounding spaces; the first spelling wins. */
fun owedByFriend(shares: List<Share>): List<FriendDebt> =
    shares.filterNot { it.settled }
        .groupBy { it.friend.trim().lowercase() }
        .map { (_, v) -> FriendDebt(v.first().friend.trim(), v.sumOf { it.amount }, v.size) }
        .sortedByDescending { it.amount }

fun shareMessage(friend: String, what: String, day: String, amount: String): String =
    "Hi $friend! Your share of $what on $day is $amount. Thanks!"

/** [items] are (what, day, amount) already formatted. */
fun reminderMessage(friend: String, items: List<Triple<String, String, String>>, total: String): String =
    if (items.size == 1) items[0].let { (what, day, amount) -> shareMessage(friend, what, day, amount) }
    else "Hi $friend! You owe me $total for:\n" + items.joinToString("\n") { (what, day, amount) -> "- $what, $day: $amount" } + "\nThanks!"
