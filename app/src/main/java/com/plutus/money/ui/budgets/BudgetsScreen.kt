package com.plutus.money.ui.budgets

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.data.Budget
import com.plutus.money.data.CategoryKind
import com.plutus.money.domain.Period
import com.plutus.money.domain.periodRange
import com.plutus.money.ui.BudgetBar
import com.plutus.money.ui.CategoryBadge
import com.plutus.money.ui.SectionTitle
import com.plutus.money.ui.formatRupiah
import com.plutus.money.ui.rememberNow
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.launch

private data class Editing(val period: Period, val categoryId: Long?, val title: String, val current: Long?, val required: Boolean)

@Composable
fun BudgetsScreen(padding: PaddingValues) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val now = rememberNow()
    val today = now.toLocalDate()
    val ranges = remember(today) { Period.entries.associateWith { periodRange(it, now).let { r -> r.first.toEpochMilli() to r.second.toEpochMilli() } } }
    val month = ranges.getValue(Period.MONTHLY)

    val budgets by remember { dao.budgets() }.collectAsState(emptyList())
    val categories by remember { dao.categories() }.collectAsState(emptyList())
    val byCategory by remember(month) { dao.spendByCategory(month.first, month.second) }.collectAsState(emptyList())
    val spent = Period.entries.associateWith { p ->
        val r = ranges.getValue(p)
        remember(r) { dao.spentBetween(r.first, r.second) }.collectAsState(0L).value
    }
    var editing by remember { mutableStateOf<Editing?>(null) }

    fun limitOf(p: Period, c: Long?) = budgets.firstOrNull { it.period == p && it.categoryId == c }?.limit

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp)) {
        item { Text("Budgets", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 16.dp)) }
        item { SectionTitle("Overall") }
        listOf(Period.MONTHLY to "Monthly", Period.WEEKLY to "Weekly", Period.DAILY to "Daily").forEach { (p, label) ->
            item {
                val limit = limitOf(p, null)
                BudgetRow(
                    title = label,
                    subtitle = when {
                        limit != null -> null
                        p == Period.DAILY -> "Not set · Home uses what's left of the month ÷ days left"
                        p == Period.WEEKLY -> "Not set"
                        else -> "Required"
                    },
                    spent = spent.getValue(p), limit = limit, icon = null,
                ) { editing = Editing(p, null, "$label budget", limit, required = p == Period.MONTHLY) }
            }
        }
        item { SectionTitle("Categories · monthly") }
        items(categories.filter { it.kind == CategoryKind.EXPENSE && !it.excludeFromSpending }, key = { it.id }) { c ->
            val limit = limitOf(Period.MONTHLY, c.id)
            BudgetRow(c.name, if (limit == null) "No limit" else null, byCategory.firstOrNull { it.categoryId == c.id }?.total ?: 0L, limit, c.icon) {
                editing = Editing(Period.MONTHLY, c.id, "${c.name} monthly limit", limit, required = false)
            }
        }
    }

    editing?.let { e ->
        AmountDialog(
            title = e.title,
            initial = e.current,
            allowClear = !e.required,
            onDismiss = { editing = null },
            onSave = { value ->
                scope.launch {
                    val existing = budgets.firstOrNull { it.period == e.period && it.categoryId == e.categoryId }
                    when {
                        value == null -> existing?.let { dao.deleteBudget(it.id) }
                        else -> dao.upsertBudget(Budget(id = existing?.id ?: 0, period = e.period, categoryId = e.categoryId, limit = value))
                    }
                }
                editing = null
            },
        )
    }
}

@Composable
private fun BudgetRow(title: String, subtitle: String?, spent: Long, limit: Long?, icon: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) { CategoryBadge(icon, size = 32); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Text(
                if (limit != null) "${formatRupiah(spent)} / ${formatRupiah(limit)}" else formatRupiah(spent),
                style = MaterialTheme.typography.bodyMedium.amount,
                color = if (limit != null && spent > limit) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (limit != null) { Spacer(Modifier.height(8.dp)); BudgetBar(spent, limit) }
    }
}

@Composable
fun AmountDialog(title: String, initial: Long?, allowClear: Boolean, onDismiss: () -> Unit, onSave: (Long?) -> Unit) {
    var text by remember { mutableStateOf(initial?.toString().orEmpty()) }
    val value = text.toLongOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { s -> text = s.filter { it.isDigit() }.take(12) },
                prefix = { Text("Rp") },
                supportingText = { value?.let { Text(formatRupiah(it)) } },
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
