package com.plutus.money.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import android.content.Context
import com.plutus.money.data.BalanceAnchor
import com.plutus.money.ui.budgets.AmountDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.capture.ListenerHealth
import com.plutus.money.domain.Period
import com.plutus.money.domain.dailyAllowance
import com.plutus.money.domain.periodRange
import com.plutus.money.ui.BudgetBar
import com.plutus.money.ui.SectionTitle
import com.plutus.money.ui.TxnItem
import com.plutus.money.ui.formatCompact
import com.plutus.money.ui.formatRupiah
import com.plutus.money.ui.rememberNow
import com.plutus.money.ui.rememberResumeCount
import com.plutus.money.ui.theme.amount
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HomeScreen(
    padding: PaddingValues,
    onOpenTransaction: (Long) -> Unit,
    onSeeAll: () -> Unit,
    onReview: () -> Unit,
    onFixCapture: () -> Unit,
    onBudgets: () -> Unit,
) {
    val dao = AppGraph.dao
    val ctx = LocalContext.current
    val now = rememberNow()
    val today = now.toLocalDate()
    val day = remember(today, now.zone) { periodRange(Period.DAILY, now).let { it.first.toEpochMilli() to it.second.toEpochMilli() } }
    val week = remember(today, now.zone) { periodRange(Period.WEEKLY, now).let { it.first.toEpochMilli() to it.second.toEpochMilli() } }
    val month = remember(today, now.zone) { periodRange(Period.MONTHLY, now).let { it.first.toEpochMilli() to it.second.toEpochMilli() } }

    val spentToday by remember(day) { dao.spentBetween(day.first, day.second) }.collectAsState(0L)
    val spentWeek by remember(week) { dao.spentBetween(week.first, week.second) }.collectAsState(0L)
    val spentMonth by remember(month) { dao.spentBetween(month.first, month.second) }.collectAsState(0L)
    val inMonth by remember(month) { dao.incomeBetween(month.first, month.second) }.collectAsState(0L)
    val budgets by remember { dao.budgets() }.collectAsState(emptyList())
    val recent by remember { dao.recent(8) }.collectAsState(emptyList())
    val reviewCount by remember { dao.reviewCount() }.collectAsState(0)
    val anchor by remember { dao.balanceAnchor() }.collectAsState(null)
    val bankNet by remember(anchor?.setAt) { dao.bankNetSince(anchor?.setAt ?: Long.MAX_VALUE) }.collectAsState(0L)
    val balance = anchor?.let { it.amount + bankNet }
    val prefs = remember { ctx.getSharedPreferences("plutus", Context.MODE_PRIVATE) }
    var hidden by remember { mutableStateOf(prefs.getBoolean("hideBalance", false)) }
    var editingBalance by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    if (editingBalance) AmountDialog("Current BCA balance", balance?.coerceAtLeast(0), allowClear = false, onDismiss = { editingBalance = false }) { v ->
        editingBalance = false
        if (v != null) scope.launch { dao.setBalanceAnchor(BalanceAnchor(amount = v, setAt = System.currentTimeMillis())) }
    }

    val overall = { p: Period -> budgets.firstOrNull { it.period == p && it.categoryId == null }?.limit }
    val monthly = overall(Period.MONTHLY) ?: 0L
    val dailyBudget = overall(Period.DAILY)
        ?: dailyAllowance(monthly, spentMonth - spentToday, today) // fixed at start of day, so spending today shows against it
    val leftToday = dailyBudget - spentToday
    val daysLeft = today.lengthOfMonth() - today.dayOfMonth + 1

    val resumes = rememberResumeCount()
    val captureState = remember(resumes) {
        when {
            !ListenerHealth.isGranted(ctx) -> "Auto-capture is off. Tap to turn it on."
            !ListenerHealth.isRunning(ctx) -> "Auto-capture was stopped by the system. Tap to fix."
            else -> null
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 88.dp)) {
        item {
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.US)),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 20.dp, top = 16.dp),
            )
            Text("Plutus", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, bottom = 12.dp))
        }
        captureState?.let { msg -> item { Banner(Icons.Outlined.NotificationsOff, msg, onFixCapture) } }
        if (reviewCount > 0) item { Banner(Icons.Outlined.ReportProblem, "$reviewCount item${if (reviewCount > 1) "s" else ""} need${if (reviewCount == 1) "s" else ""} review", onReview) }

        item {
            BalanceCard(balance, hidden, onToggleHidden = { hidden = !hidden; prefs.edit().putBoolean("hideBalance", hidden).apply() }, onEdit = { editingBalance = true })
        }

        item {
            Card(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).clickable(onClick = onBudgets),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
            ) {
                Column(Modifier.padding(20.dp)) {
                    Text(if (leftToday >= 0) "Left to spend today" else "Over today's budget", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        formatRupiah(kotlin.math.abs(leftToday)),
                        style = MaterialTheme.typography.displayMedium,
                        color = if (leftToday < 0) MaterialTheme.colorScheme.error else Color.Unspecified,
                    )
                    Spacer(Modifier.height(14.dp))
                    BudgetBar(spentToday, dailyBudget)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Spent ${formatRupiah(spentToday)} of ${formatRupiah(dailyBudget)}", style = MaterialTheme.typography.bodySmall.amount)
                        Text("$daysLeft day${if (daysLeft > 1) "s" else ""} left", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item {
            Card(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).clickable(onClick = onBudgets),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    PeriodRow("This week", spentWeek, overall(Period.WEEKLY))
                    PeriodRow("This month", spentMonth, monthly)
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowCard("Money in · month", inMonth, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                FlowCard("Money out · month", spentMonth, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
        }

        item {
            SectionTitle("Recent") {
                TextButton(onClick = onSeeAll) { Text("See all"); Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.padding(start = 4.dp)) }
            }
        }
        if (recent.isEmpty()) item {
            Text(
                "No transactions yet. Pay with myBCA or BCA mobile and they'll appear here, or tap + to add cash spending.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        items(recent, key = { it.id }) { TxnItem(it) { onOpenTransaction(it.id) } }
    }
}

@Composable
private fun BalanceCard(balance: Long?, hidden: Boolean, onToggleHidden: () -> Unit, onEdit: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clickable(onClick = onEdit),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("BCA balance", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                if (balance != null) IconButton(onClick = onToggleHidden) {
                    Icon(if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (hidden) "Show balance" else "Hide balance")
                }
            }
            if (balance == null) {
                Text("Set your balance", style = MaterialTheme.typography.headlineSmall)
                Text("Type what myBCA shows once. Plutus keeps it up to date from your BCA payments.", style = MaterialTheme.typography.bodySmall)
            } else {
                Text(if (hidden) "Rp ••••••" else formatRupiah(balance), style = MaterialTheme.typography.displaySmall.amount)
                Text("Tap to correct it", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PeriodRow(label: String, spent: Long, limit: Long?) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (limit != null) "${formatRupiah(spent)} / ${formatCompact(limit)}" else formatRupiah(spent),
                style = MaterialTheme.typography.bodyLarge.amount,
            )
        }
        if (limit != null) {
            Spacer(Modifier.height(8.dp))
            BudgetBar(spent, limit)
            val left = limit - spent
            Spacer(Modifier.height(4.dp))
            Text(
                if (left >= 0) "${formatRupiah(left)} left" else "${formatRupiah(-left)} over",
                style = MaterialTheme.typography.bodySmall,
                color = if (left < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FlowCard(label: String, amount: Long, color: Color, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(formatRupiah(amount), style = MaterialTheme.typography.titleMedium.amount, color = color)
        }
    }
}

@Composable
private fun Banner(icon: ImageVector, text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null)
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null)
        }
    }
}
