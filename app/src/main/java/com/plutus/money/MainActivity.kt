package com.plutus.money

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.plutus.money.capture.ListenerHealth
import com.plutus.money.ui.PlutusRoot
import com.plutus.money.ui.theme.PlutusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { PlutusTheme { PlutusRoot() } }
    }

    override fun onResume() {
        super.onResume()
        ListenerHealth.requestRebind(this)
    }
}
