package com.plutus.money.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SplitTest {
    @Test fun equal_friendsPayFloorAndPayerAbsorbsRemainder() =
        assertEquals(EqualSplit(friendShare = 33_333, myShare = 33_334), splitEqually(100_000, friends = 2))

    @Test fun equal_evenAmount() = assertEquals(EqualSplit(75_000, 75_000), splitEqually(300_000, friends = 3))

    @Test fun equal_noFriendsMeansAllMine() = assertEquals(EqualSplit(0, 50_000), splitEqually(50_000, friends = 0))

    @Test fun remaining_isTotalMinusFriendShares() = assertEquals(40_000, remainingForMe(100_000, listOf(30_000, 30_000)))
    @Test fun remaining_negativeWhenFriendsExceedTotal() = assertEquals(-5_000, remainingForMe(100_000, listOf(60_000, 45_000)))

    @Test fun owed_groupsUnsettledByFriendIgnoringCaseAndSpaces() = assertEquals(
        listOf(FriendDebt("Sheriska", 80_000, 2), FriendDebt("Darren", 25_000, 1)),
        owedByFriend(listOf(Share("Sheriska", 50_000, settled = false), Share(" sheriska ", 30_000, settled = false), Share("Darren", 25_000, settled = false), Share("Darren", 10_000, settled = true))),
    )

    @Test fun message_listsWhatTheFriendOwes() = assertEquals(
        "Hi Darren! Your share of Rasela on 8 Dec is 75.000. Thanks!",
        shareMessage("Darren", "Rasela", "8 Dec", "75.000"),
    )

    @Test fun reminder_singleBillReadsLikeShareMessage() = assertEquals(
        "Hi Darren! Your share of Rasela on 8 Dec is 75.000. Thanks!",
        reminderMessage("Darren", listOf(Triple("Rasela", "8 Dec", "75.000")), "75.000"),
    )

    @Test fun reminder_severalBillsListsEachAndTheTotal() = assertEquals(
        "Hi Darren! You owe me 100.000 for:\n- Rasela, 8 Dec: 75.000\n- Kopi, 9 Dec: 25.000\nThanks!",
        reminderMessage("Darren", listOf(Triple("Rasela", "8 Dec", "75.000"), Triple("Kopi", "9 Dec", "25.000")), "100.000"),
    )
}
