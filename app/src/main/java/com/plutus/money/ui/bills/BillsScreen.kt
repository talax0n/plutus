package com.plutus.money.ui.bills

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.data.Bill
import com.plutus.money.data.BillPayment
import com.plutus.money.data.CategoryKind
import com.plutus.money.domain.BillStatus
import com.plutus.money.domain.billStatus
import com.plutus.money.domain.dueDate
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.MonthPicker
import com.plutus.money.ui.Pill
import com.plutus.money.ui.formatAmount
import com.plutus.money.ui.rememberNow
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

/** Card colors, close to the brand colors Worthful uses for common Indonesian bills. */
private val palette = listOf(0xFFE5323B, 0xFF10A37F, 0xFF1F9E4F, 0xFF2F6FDB, 0xFF1D2C8F, 0xFF8E44AD, 0xFFF29B1D, 0xFF3A3A3C)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillsScreen(padding: PaddingValues) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val today = rememberNow().toLocalDate()
    val current = YearMonth.from(today)
    var monthKey by rememberSaveable { mutableStateOf(current.toString()) }
    val month = YearMonth.parse(monthKey)
    val bills by remember { dao.bills() }.collectAsStateWithLifecycle(emptyList())
    val payments by remember(monthKey) { dao.billPayments(monthKey) }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { dao.categories() }.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Bill?>(null) }
    var acting by remember { mutableStateOf<Bill?>(null) }

    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("plutus", Context.MODE_PRIVATE) }
    var hidden by remember { mutableStateOf(prefs.getBoolean("hideBills", false)) }
    val prevMonth = month.minusMonths(1)
    val prevPayments by remember(prevMonth) { dao.billPayments(prevMonth.toString()) }.collectAsStateWithLifecycle(emptyList())
    val prevPaidIds = prevPayments.map { it.billId }.toSet()

    val paidIds = payments.map { it.billId }.toSet()
    val settledIds = payments.filter { it.transactionId != null }.map { it.billId }.toSet()
    val total = bills.sumOf { it.amount }
    val paid = bills.filter { it.id in paidIds }.sumOf { it.amount }
    val prevPaid = bills.filter { it.id in prevPaidIds }.sumOf { it.amount }
    val (done, upcoming) = bills.sortedBy { dueDate(it.dueDay, month) }.partition { it.id in paidIds }
    fun shown(amount: Long) = if (hidden) "\u2022\u2022\u2022\u2022" else formatAmount(amount)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Bills", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                MonthPicker(month, current) { monthKey = it.toString() }
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerLow).clickable { editing = Bill(name = "", amount = 0, dueDay = today.dayOfMonth, color = palette[bills.size % palette.size]) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Add, "Add bill") }
            }
        }
        item {
            InsetGroup {
                Box {
                    Column(Modifier.padding(18.dp)) {
                        Text("Left to pay", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(shown(total - paid), style = MaterialTheme.typography.displaySmall)
                            Spacer(Modifier.width(10.dp))
                            if (total > 0) Pill("${paid * 100 / total}% paid", Color(0xFF30D158))
                        }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Stat("Total", shown(total))
                        Stat("Paid", shown(paid))
                        if (prevPaid > 0) {
                            val change = (paid - prevPaid) * 100.0 / prevPaid
                            val up = change >= 0
                            Stat(
                                "vs ${prevMonth.month.getDisplayName(TextStyle.SHORT, Locale.US)}",
                                (if (up) "\u2191 " else "\u2193 ") + String.format(Locale.US, "%.1f%%", abs(change)),
                                if (up) MaterialTheme.colorScheme.error else Color(0xFF30D158),
                            )
                        }
                    }
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(10.dp).size(36.dp).clip(CircleShape).clickable {
                            hidden = !hidden
                            prefs.edit().putBoolean("hideBills", hidden).apply()
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (hidden) "Show amounts" else "Hide amounts", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        if (bills.isEmpty()) item {
            Text(
                "No bills yet. Tap + to add subscriptions, rent, insurance or anything you pay every month. Plutus tells you what's due and what's left to pay.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        listOf("Upcoming" to upcoming, "Paid" to done).filter { it.second.isNotEmpty() }.forEach { (label, list) ->
            item(key = "label-$label") {
                Text(label.uppercase(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
            }
            item(key = "stack-$label") {
                BillStack(list, categories, month, today, settledIds, paidIds, dimmed = label == "Paid") { acting = it }
            }
        }
    }

    acting?.let { b ->
        val isPaid = b.id in paidIds
        ModalBottomSheet(onDismissRequest = { acting = null }, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                Text(b.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 4.dp, bottom = 12.dp))
                InsetGroup(Modifier.padding(horizontal = 0.dp)) {
                    SheetAction(if (isPaid) "Mark as unpaid" else "Mark as paid for ${month.month.name.lowercase().replaceFirstChar { it.uppercase() }}") {
                        scope.launch { if (isPaid) dao.markBillUnpaid(b.id, monthKey) else dao.markBillPaid(BillPayment(b.id, monthKey, System.currentTimeMillis())) }
                        acting = null
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    SheetAction("Edit") { editing = b; acting = null }
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    SheetAction("Delete", MaterialTheme.colorScheme.error) { scope.launch { dao.deleteBill(b) }; acting = null }
                }
            }
        }
    }

    editing?.let { b ->
        BillDialog(b, categories.filter { it.kind == CategoryKind.EXPENSE }, onDismiss = { editing = null }) { saved ->
            scope.launch { dao.upsertBill(saved) }
            editing = null
        }
    }
}

private val cardHeight = 76.dp
private val cardOverlap = 14.dp

@Composable
private fun BillStack(
    list: List<Bill>, categories: List<com.plutus.money.data.Category>, month: YearMonth, today: java.time.LocalDate,
    settledIds: Set<Long>, paidIds: Set<Long>, dimmed: Boolean, onClick: (Bill) -> Unit,
) {
    val step = cardHeight - cardOverlap
    Box(Modifier.fillMaxWidth().height(step * list.size + cardOverlap).alpha(if (dimmed) 0.6f else 1f)) {
        list.forEachIndexed { i, b ->
            BillCard(
                b, categories.firstOrNull { it.id == b.categoryId }?.name, billStatus(b.dueDay, month, today, b.id in paidIds), b.id in settledIds,
                Modifier.offset(y = step * i),
            ) { onClick(b) }
        }
    }
}

@Composable
private fun BillCard(b: Bill, category: String?, status: BillStatus, autoSettled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val paid = status == BillStatus.Paid
    Row(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).height(cardHeight).clip(RoundedCornerShape(20.dp))
            .background(Color(b.color)).clickable(onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = 0.95f)), contentAlignment = Alignment.Center) {
            Text(b.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium, color = Color(b.color))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.name, style = MaterialTheme.typography.titleMedium, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (autoSettled) Icon(Icons.Filled.Bolt, "Paid automatically", Modifier.padding(start = 4.dp).size(14.dp), tint = Color.White)
            }
            Text(category ?: "Due on the ${ordinal(b.dueDay)}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.8f))
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(formatAmount(b.amount), style = MaterialTheme.typography.titleMedium.amount, color = Color.White)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.28f)).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                if (paid) Icon(Icons.Outlined.Check, null, Modifier.size(12.dp), tint = Color.White)
                Text(
                    when (status) {
                        BillStatus.Paid -> " Paid"
                        is BillStatus.Overdue -> "Overdue"
                        BillStatus.DueToday -> "Due today"
                        BillStatus.DueTomorrow -> "Tomorrow"
                        is BillStatus.DaysLeft -> "${status.days} days left"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White,
                )
            }
        }
    }
}

private fun ordinal(n: Int) = "$n" + if (n in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }

@Composable
private fun Stat(label: String, value: String, color: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.amount.copy(fontWeight = FontWeight.SemiBold), color = color)
    }
}

@Composable
private fun SheetAction(label: String, color: Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    Text(label, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(16.dp))
}

@Composable
private fun BillDialog(initial: Bill, categories: List<com.plutus.money.data.Category>, onDismiss: () -> Unit, onSave: (Bill) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var amount by remember { mutableStateOf(if (initial.amount > 0) initial.amount.toString() else "") }
    var day by remember { mutableStateOf(initial.dueDay.toString()) }
    var color by remember { mutableStateOf(initial.color) }
    var categoryId by remember { mutableStateOf(initial.categoryId) }
    val value = amount.toLongOrNull()
    val dueDay = day.toIntOrNull()
    val valid = name.isNotBlank() && value != null && value > 0 && dueDay != null && dueDay in 1..31
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(if (initial.id == 0L) "New bill" else "Edit bill") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(
                    amount, { s -> amount = s.filter { it.isDigit() }.take(12) }, label = { Text("Amount") }, singleLine = true,
                    supportingText = { value?.let { Text(formatAmount(it)) } }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                OutlinedTextField(
                    day, { s -> day = s.filter { it.isDigit() }.take(2) }, label = { Text("Due day of month (1-31)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories, key = { it.id }) { c ->
                        val on = c.id == categoryId
                        Text(
                            c.name, style = MaterialTheme.typography.labelMedium,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.clip(CircleShape).background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                                .clickable { categoryId = if (on) null else c.id }.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    palette.forEach { p ->
                        Box(
                            Modifier.size(26.dp).clip(CircleShape).background(Color(p))
                                .then(if (p == color) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { color = p },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(initial.copy(name = name.trim(), amount = value!!, dueDay = dueDay!!, color = color, categoryId = categoryId)) }, enabled = valid) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
