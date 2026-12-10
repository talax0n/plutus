package com.plutus.money.ui.budgets

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.data.CategoryKind
import com.plutus.money.domain.Pace
import com.plutus.money.domain.Period
import com.plutus.money.domain.dailyAllowance
import com.plutus.money.domain.pace
import com.plutus.money.domain.periodRange
import com.plutus.money.ui.BudgetBar
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.MonthPicker
import com.plutus.money.ui.Pill
import com.plutus.money.ui.SectionTitle
import com.plutus.money.ui.formatAmount
import com.plutus.money.ui.home.CategoryRow
import com.plutus.money.ui.rememberNow
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.launch
import java.time.YearMonth

private data class Editing(val period: Period, val categoryId: Long?, val title: String, val current: Long?, val required: Boolean)

@Composable
fun BudgetsScreen(padding: PaddingValues) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val now = rememberNow()
    val today = now.toLocalDate()
    val latest = YearMonth.from(today)
    var picked by remember { mutableStateOf(latest) }
    val month = minOf(picked, latest)
    val isCurrent = month == latest

    val range = remember(month, now.zone) {
        month.atDay(1).atStartOfDay(now.zone).toInstant().toEpochMilli() to
            month.plusMonths(1).atDay(1).atStartOfDay(now.zone).toInstant().toEpochMilli()
    }
    val weekRange = remember(today, now.zone) { periodRange(Period.WEEKLY, now).let { it.first.toEpochMilli() to it.second.toEpochMilli() } }
    val dayRange = remember(today, now.zone) { periodRange(Period.DAILY, now).let { it.first.toEpochMilli() to it.second.toEpochMilli() } }

    val budgets by remember { dao.budgets() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { dao.categories() }.collectAsStateWithLifecycle(emptyList())
    val byCategory by remember(range) { dao.spendByCategory(range.first, range.second) }.collectAsStateWithLifecycle(emptyList())
    val spentMonth by remember(range) { dao.spentBetween(range.first, range.second) }.collectAsStateWithLifecycle(0L)
    val spentWeek by remember(weekRange) { dao.spentBetween(weekRange.first, weekRange.second) }.collectAsStateWithLifecycle(0L)
    val spentDay by remember(dayRange) { dao.spentBetween(dayRange.first, dayRange.second) }.collectAsStateWithLifecycle(0L)
    var editing by remember { mutableStateOf<Editing?>(null) }

    fun limitOf(p: Period, c: Long?) = budgets.firstOrNull { it.period == p && it.categoryId == c }?.limit
    val monthly = limitOf(Period.MONTHLY, null)

    val rows = categories.filter { it.kind == CategoryKind.EXPENSE && !it.excludeFromSpending }
        .map { c -> Triple(c, byCategory.firstOrNull { it.categoryId == c.id }?.total ?: 0L, limitOf(Period.MONTHLY, c.id)) }
        .sortedWith(
            compareBy<Triple<com.plutus.money.data.Category, Long, Long?>> { it.third == null }
                .thenByDescending { (_, spent, limit) -> if (limit != null && limit > 0) spent.toDouble() / limit else spent.toDouble() },
        )

    Box(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 80.dp)) {
            item {
                Box(Modifier.fillMaxWidth().padding(bottom = 12.dp), contentAlignment = Alignment.Center) {
                    MonthPicker(month, latest) { picked = minOf(it, latest) }
                }
            }
            item { SummaryCard(monthly, spentMonth, month, today, isCurrent) { editing = Editing(Period.MONTHLY, null, "Monthly budget", monthly, required = true) } }
            if (isCurrent) {
                item { SectionTitle("Other limits") }
                item {
                    InsetGroup {
                        val weekly = limitOf(Period.WEEKLY, null)
                        val daily = limitOf(Period.DAILY, null)
                        LimitRow("Weekly", if (weekly == null) "Not set" else null, spentWeek, weekly) { editing = Editing(Period.WEEKLY, null, "Weekly budget", weekly, required = false) }
                        GroupDivider()
                        LimitRow("Daily", if (daily == null) "Auto \u00b7 what's left \u00f7 days left" else null, spentDay, daily) { editing = Editing(Period.DAILY, null, "Daily budget", daily, required = false) }
                    }
                }
            }
            item { SectionTitle("Categories") }
            item {
                InsetGroup {
                    rows.forEachIndexed { i, (c, spent, limit) ->
                        if (i > 0) GroupDivider(start = 68)
                        CategoryRow(c.name, c.icon, spent, limit) {
                            editing = Editing(Period.MONTHLY, c.id, "${c.name} monthly limit", limit, required = false)
                        }
                    }
                }
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = padding.calculateBottomPadding() + 8.dp)
                .shadow(6.dp, CircleShape).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable { editing = Editing(Period.MONTHLY, null, "Monthly budget", monthly, required = true) }
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(Icons.Outlined.Edit, null, Modifier.size(16.dp))
            Text("Set Budget", style = MaterialTheme.typography.labelLarge)
        }
    }

    editing?.let { e ->
        AmountDialog(
            title = e.title,
            initial = e.current,
            allowClear = !e.required,
            onDismiss = { editing = null },
            onSave = { value ->
                scope.launch { dao.setBudget(e.period, e.categoryId, value) }
                editing = null
            },
        )
    }
}

@Composable
private fun SummaryCard(monthly: Long?, spent: Long, month: YearMonth, today: java.time.LocalDate, isCurrent: Boolean, onSet: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    InsetGroup {
        Column(Modifier.padding(18.dp)) {
            if (monthly == null) {
                Text("Left to spend", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Set a monthly budget", style = MaterialTheme.typography.titleLarge, color = scheme.primary,
                    modifier = Modifier.clickable(onClick = onSet),
                )
                Spacer(Modifier.height(4.dp))
                Text("${formatAmount(spent)} spent so far", style = MaterialTheme.typography.bodyMedium.amount, color = scheme.onSurfaceVariant)
                return@Column
            }
            val left = monthly - spent
            val length = month.lengthOfMonth()
            val elapsed = if (isCurrent) today.dayOfMonth.toDouble() / length else 1.0
            val daysLeft = length - today.dayOfMonth + 1
            val (pillText, pillColor) = when {
                !isCurrent -> if (left < 0) "Over" to scheme.error else "Under" to scheme.primary
                else -> when (pace(spent, monthly, elapsed)) {
                    Pace.ON_PACE -> "On pace" to scheme.primary
                    Pace.TOO_FAST -> "Too fast" to scheme.tertiary
                    Pace.OVER -> "Over budget" to scheme.error
                }
            }
            Text("Left to spend", style = MaterialTheme.typography.labelLarge, color = scheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    formatAmount(left), style = MaterialTheme.typography.displaySmall.amount,
                    color = if (left < 0) scheme.error else scheme.onSurface,
                )
                Pill(pillText, pillColor)
            }
            Spacer(Modifier.height(10.dp))
            BudgetBar(spent, monthly, paceMark = if (isCurrent) elapsed.toFloat() else null)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val pct = if (monthly > 0) (spent * 100 / monthly) else 0
                Text("$pct% spent", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Text(
                    if (isCurrent) "$daysLeft ${if (daysLeft == 1) "day" else "days"} left" else "Month ended",
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(14.dp))
            GroupDivider(start = 0)
            SummaryLine("Budget", formatAmount(monthly))
            SummaryLine("Spent", formatAmount(spent))
            if (isCurrent) SummaryLine("Safe to spend", "${formatAmount(dailyAllowance(monthly, spent, today))} / day")
        }
    }
}

@Composable
private fun SummaryLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium.amount)
    }
}

@Composable
private fun LimitRow(title: String, hint: String?, spent: Long, limit: Long?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            hint?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Text(
            if (limit != null) "${formatAmount(spent)} / ${formatAmount(limit)}" else "${formatAmount(spent)} spent",
            style = MaterialTheme.typography.bodyMedium.amount,
            color = if (limit != null && spent > limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun AmountDialog(title: String, initial: Long?, allowClear: Boolean, onDismiss: () -> Unit, onSave: (Long?) -> Unit) {
    var text by remember { mutableStateOf(initial?.toString().orEmpty()) }
    val value = text.toLongOrNull()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { s -> text = s.filter { it.isDigit() }.take(12) },
                supportingText = { value?.let { Text(formatAmount(it)) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
        },
        confirmButton = { TextButton(onClick = { onSave(value) }, enabled = value != null && value > 0) { Text("Save") } },
        dismissButton = {
            Row {
                if (allowClear && initial != null) TextButton(onClick = { onSave(null) }) { Text("Remove") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
