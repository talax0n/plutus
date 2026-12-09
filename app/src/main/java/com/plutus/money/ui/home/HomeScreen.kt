package com.plutus.money.ui.home

import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.capture.ListenerHealth
import com.plutus.money.data.BalanceAnchor
import com.plutus.money.data.CategoryKind
import com.plutus.money.domain.Pace
import com.plutus.money.domain.Period
import com.plutus.money.domain.dailyAllowance
import com.plutus.money.domain.pace
import com.plutus.money.domain.periodRange
import com.plutus.money.ui.BudgetBar
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.LargeTitle
import com.plutus.money.ui.Pill
import com.plutus.money.ui.ProgressRing
import com.plutus.money.ui.SectionTitle
import com.plutus.money.ui.Segmented
import com.plutus.money.ui.TxnItem
import com.plutus.money.ui.budgets.AmountDialog
import com.plutus.money.ui.formatRupiah
import com.plutus.money.ui.rememberNow
import com.plutus.money.ui.rememberResumeCount
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.launch
import java.time.Duration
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
    val ranges = remember(today, now.zone) { Period.entries.associateWith { p -> periodRange(p, now).let { it.first.toEpochMilli() to it.second.toEpochMilli() } } }
    val month = ranges.getValue(Period.MONTHLY)
    val spent = Period.entries.associateWith { p -> val r = ranges.getValue(p); remember(r) { dao.spentBetween(r.first, r.second) }.collectAsState(0L).value }
    val inMonth by remember(month) { dao.incomeBetween(month.first, month.second) }.collectAsState(0L)
    val budgets by remember { dao.budgets() }.collectAsState(emptyList())
    val categories by remember { dao.categories() }.collectAsState(emptyList())
    val byCategory by remember(month) { dao.spendByCategory(month.first, month.second) }.collectAsState(emptyList())
    val recent by remember { dao.recent(8) }.collectAsState(emptyList())
    val reviewCount by remember { dao.reviewCount() }.collectAsState(0)
    val anchor by remember { dao.balanceAnchor() }.collectAsState(null)
    val bankNet by remember(anchor?.setAt) { dao.bankNetSince(anchor?.setAt ?: Long.MAX_VALUE) }.collectAsState(0L)
    val balance = anchor?.let { it.amount + bankNet }
    val prefs = remember { ctx.getSharedPreferences("plutus", Context.MODE_PRIVATE) }
    var hidden by remember { mutableStateOf(prefs.getBoolean("hideBalance", false)) }
    var editingBalance by remember { mutableStateOf(false) }
    var period by rememberSaveable { mutableStateOf(Period.DAILY) }
    val scope = rememberCoroutineScope()

    fun limitOf(p: Period, c: Long? = null) = budgets.firstOrNull { it.period == p && it.categoryId == c }?.limit
    val monthly = limitOf(Period.MONTHLY) ?: 0L
    val spentToday = spent.getValue(Period.DAILY)
    // Fixed at the start of the day, so today's spending shows against it.
    val dailyBudget = limitOf(Period.DAILY) ?: dailyAllowance(monthly, spent.getValue(Period.MONTHLY) - spentToday, today)

    val resumes = rememberResumeCount()
    val captureState = remember(resumes) {
        when {
            !ListenerHealth.isGranted(ctx) -> "Auto-capture is off. Tap to turn it on."
            !ListenerHealth.isRunning(ctx) -> "Auto-capture was stopped by the system. Tap to fix."
            else -> null
        }
    }

    if (editingBalance) AmountDialog("Current BCA balance", balance?.coerceAtLeast(0), allowClear = false, onDismiss = { editingBalance = false }) { v ->
        editingBalance = false
        if (v != null) scope.launch { dao.setBalanceAnchor(BalanceAnchor(amount = v, setAt = System.currentTimeMillis())) }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 96.dp)) {
        item { LargeTitle("Plutus", now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.US))) }
        captureState?.let { msg -> item { Banner(Icons.Outlined.NotificationsOff, msg, onFixCapture) } }
        if (reviewCount > 0) item { Banner(Icons.Outlined.ReportProblem, "$reviewCount item${if (reviewCount > 1) "s" else ""} need${if (reviewCount == 1) "s" else ""} review", onReview) }

        item {
            BalanceCard(balance, hidden, onToggleHidden = { hidden = !hidden; prefs.edit().putBoolean("hideBalance", hidden).apply() }, onEdit = { editingBalance = true })
        }

        item {
            Segmented(
                listOf(Period.DAILY to "Today", Period.WEEKLY to "Week", Period.MONTHLY to "Month"), period, { period = it },
                Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 10.dp),
            )
            val r = ranges.getValue(period)
            val nowMs = now.toInstant().toEpochMilli()
            SpendCard(
                period = period,
                spent = spent.getValue(period),
                limit = if (period == Period.DAILY) dailyBudget else limitOf(period),
                elapsed = ((nowMs - r.first).toDouble() / (r.second - r.first)).coerceIn(0.0, 1.0),
                daysLeft = Duration.ofMillis(r.second - nowMs).toDays().toInt() + 1,
                onClick = onBudgets,
            )
        }

        val catRows = categories.filter { it.kind == CategoryKind.EXPENSE && !it.excludeFromSpending }
            .map { c -> Triple(c, byCategory.firstOrNull { it.categoryId == c.id }?.total ?: 0L, limitOf(Period.MONTHLY, c.id)) }
            .filter { (_, s, l) -> s > 0 || l != null }
            .sortedByDescending { (_, s, _) -> s }
        if (catRows.isNotEmpty()) {
            item { SectionTitle("Categories") }
            item {
                InsetGroup {
                    catRows.forEachIndexed { i, (c, s, l) ->
                        if (i > 0) GroupDivider(start = 68)
                        CategoryRow(c.name, c.icon, s, l, onBudgets)
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowTile("Money in", inMonth, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                FlowTile("Money out", spent.getValue(Period.MONTHLY), MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
            }
        }

        item {
            SectionTitle("Recent") { TextButton(onClick = onSeeAll) { Text("See all", style = MaterialTheme.typography.bodyLarge) } }
        }
        item {
            if (recent.isEmpty()) Text(
                "No transactions yet. Pay with myBCA or BCA mobile and they'll appear here, or tap Add for cash.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            ) else InsetGroup {
                recent.forEachIndexed { i, row ->
                    if (i > 0) GroupDivider(start = 64)
                    TxnItem(row) { onOpenTransaction(row.id) }
                }
            }
        }
    }
}

@Composable
private fun BalanceCard(balance: Long?, hidden: Boolean, onToggleHidden: () -> Unit, onEdit: () -> Unit) {
    InsetGroup(Modifier.clickable(onClick = onEdit)) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("BCA balance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (balance != null) IconButton(onClick = onToggleHidden) {
                    Icon(
                        if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        if (hidden) "Show balance" else "Hide balance",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (balance == null) {
                Text("Set your balance", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(2.dp))
                Text("Type what myBCA shows once. Plutus keeps it up to date from your BCA payments.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(if (hidden) "Rp ••••••" else formatRupiah(balance), style = MaterialTheme.typography.displaySmall)
                Text("Tap to correct it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SpendCard(period: Period, spent: Long, limit: Long?, elapsed: Double, daysLeft: Int, onClick: () -> Unit) {
    val label = when (period) { Period.DAILY -> "today"; Period.WEEKLY -> "this week"; Period.MONTHLY -> "this month" }
    InsetGroup(Modifier.clickable(onClick = onClick)) {
        Column(Modifier.padding(20.dp)) {
            if (limit == null) {
                Text("Spent $label", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatRupiah(spent), style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(6.dp))
                Text("No ${period.name.lowercase()} budget. Tap to set one.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                return@Column
            }
            val left = limit - spent
            Text(if (left >= 0) "Left to spend $label" else "Over budget $label", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatRupiah(kotlin.math.abs(left)), style = MaterialTheme.typography.displayMedium,
                    color = if (left < 0) MaterialTheme.colorScheme.error else Color.Unspecified,
                )
                Spacer(Modifier.width(10.dp))
                when (pace(spent, limit, elapsed)) {
                    Pace.ON_PACE -> Pill("On pace", MaterialTheme.colorScheme.primary)
                    Pace.TOO_FAST -> Pill("Too fast", MaterialTheme.colorScheme.tertiary)
                    Pace.OVER -> Pill("Over", MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(14.dp))
            BudgetBar(spent, limit, paceMark = elapsed.toFloat())
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${if (limit > 0) spent * 100 / limit else 0}% spent", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    if (period == Period.DAILY) "Resets at midnight" else "$daysLeft day${if (daysLeft != 1) "s" else ""} left",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(14.dp))
            StatRow("Budget", formatRupiah(limit))
            StatRow("Spent", formatRupiah(spent))
            if (period != Period.DAILY) StatRow("Safe to spend", "${formatRupiah((left / daysLeft.coerceAtLeast(1)).coerceAtLeast(0))} / day")
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.amount)
    }
}

@Composable
fun CategoryRow(name: String, icon: String, spent: Long, limit: Long?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        ProgressRing(spent, limit, icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (limit != null) "${formatRupiah(spent)} of ${formatRupiah(limit)}" else "${formatRupiah(spent)} · no limit",
                style = MaterialTheme.typography.bodySmall.amount, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (limit != null) Column(horizontalAlignment = Alignment.End) {
            val left = limit - spent
            Text(
                formatRupiah(kotlin.math.abs(left)), style = MaterialTheme.typography.bodyLarge.amount,
                color = if (left < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(if (left < 0) "over" else "left", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Outlined.ArrowForwardIos, null, Modifier.height(13.dp), tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun FlowTile(label: String, amount: Long, color: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp)) {
        Text("$label · month", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        Text(formatRupiah(amount), style = MaterialTheme.typography.titleMedium.amount, color = color)
    }
}

@Composable
private fun Banner(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.errorContainer).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onErrorContainer)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.ArrowForwardIos, null, Modifier.height(13.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
    }
}
