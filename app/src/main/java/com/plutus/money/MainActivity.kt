package com.plutus.money

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.plutus.money.capture.ListenerHealth
import com.plutus.money.ui.PlutusRoot
import com.plutus.money.update.Updates
import com.plutus.money.ui.PendingNav
import com.plutus.money.ui.theme.PlutusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (intent.getBooleanExtra(Updates.EXTRA_OPEN_UPDATE, false)) Updates.openRequested.value = true
        intent.getStringExtra(PendingNav.EXTRA)?.let { PendingNav.route.value = it }
        setContent { PlutusTheme { PlutusRoot() } }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(Updates.EXTRA_OPEN_UPDATE, false)) Updates.openRequested.value = true
        intent.getStringExtra(PendingNav.EXTRA)?.let { PendingNav.route.value = it }
    }

    override fun onResume() {
        super.onResume()
        ListenerHealth.requestRebind(this)
    }
}
