package com.plutus.money

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Text
import com.plutus.money.capture.ListenerHealth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { Text("Plutus") }
    }

    override fun onResume() {
        super.onResume()
        ListenerHealth.requestRebind(this)
    }
}
