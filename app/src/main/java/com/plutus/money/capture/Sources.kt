package com.plutus.money.capture

/** Package names verified on the owner's phone (2026-12-09). */
val BCA_PACKAGES = setOf("com.bca", "com.bca.mybca.omni.android")

/** Debug builds also accept `adb shell cmd notification post`, which posts as com.android.shell. */
fun isCaptureSource(pkg: String, debug: Boolean): Boolean =
    pkg in BCA_PACKAGES || (debug && pkg == "com.android.shell")
