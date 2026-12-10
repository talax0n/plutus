package com.plutus.money.ui

import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween

/** One motion curve for the whole app: ease in and out, short enough to never feel like waiting. */
object Motion {
    const val SHORT = 200
    const val MEDIUM = 300
    fun <T> ease(ms: Int = MEDIUM): FiniteAnimationSpec<T> = tween(ms, easing = EaseInOutCubic)
}
