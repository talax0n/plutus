package com.plutus.money.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.plutus.money.ui.settings.rememberBackupImport
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.capture.ListenerHealth
import com.plutus.money.data.Budget
import com.plutus.money.domain.Period
import com.plutus.money.ui.formatRupiah
import com.plutus.money.ui.rememberResumeCount
import com.plutus.money.ui.settings.openAutostart
import com.plutus.money.ui.settings.openNotificationAccess
import kotlinx.coroutines.launch

/** Shown until an overall monthly budget exists. */
@Composable
fun OnboardingScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val resumes = rememberResumeCount()
    val granted = remember(resumes) { ListenerHealth.isGranted(ctx) }
    var autostartOpened by rememberSaveable { mutableStateOf(false) }
    var text by rememberSaveable { mutableStateOf("") }
    val budget = text.toLongOrNull() ?: 0L
    val restore = rememberBackupImport()

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(12.dp))
        Text("Welcome to Plutus", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Plutus records your BCA payments as they happen and shows how much you can still spend today, this week and this month. Three quick steps.",
            style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Step(1, "Let Plutus read BCA notifications", "Plutus only reads myBCA and BCA mobile notifications, and nothing leaves your phone.", done = granted) {
            FilledTonalButton(onClick = { openNotificationAccess(ctx) }) { Text(if (granted) "Granted" else "Open settings") }
        }
        Step(2, "Keep it running", "Xiaomi stops background apps. Turn on Autostart for Plutus, then in App info → Battery saver choose \"No restrictions\".", done = autostartOpened) {
            FilledTonalButton(onClick = { autostartOpened = true; openAutostart(ctx) }) { Text("Open autostart") }
        }
        Step(3, "Set your monthly budget", "How much do you want to spend in a month? You can change it any time.", done = budget > 0) {
            OutlinedTextField(
                value = text,
                onValueChange = { s -> text = s.filter { it.isDigit() }.take(12) },
                prefix = { Text("Rp") },
                supportingText = { if (budget > 0) Text(formatRupiah(budget)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Button(
            onClick = { scope.launch { AppGraph.dao.upsertBudget(Budget(period = Period.MONTHLY, categoryId = null, limit = budget)) } },
            enabled = budget > 0,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(16.dp),
        ) { Text("Start tracking") }
        TextButton(onClick = restore, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Restore from a backup instead") }
    }
}

@Composable
private fun Step(n: Int, title: String, body: String, done: Boolean, action: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.size(28.dp)) {
                    Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        if (done) Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary)
                        else Text("$n", style = MaterialTheme.typography.labelLarge)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 10.dp))
            action()
        }
    }
}
