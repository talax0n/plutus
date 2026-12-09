package com.plutus.money.ui

import kotlinx.coroutines.flow.MutableStateFlow

/** A route to open once the main screen is showing; set from the payment overlay, which lives outside the nav graph. */
object PendingNav {
    val route = MutableStateFlow<String?>(null)
    const val EXTRA = "route"
}
