package com.plutus.money.ui.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.domain.Direction
import com.plutus.money.domain.Period
import com.plutus.money.domain.periodRange
import com.plutus.money.ui.TxnItem
import com.plutus.money.ui.dayLabel
import com.plutus.money.ui.formatRupiah
import com.plutus.money.ui.rememberNow
import com.plutus.money.ui.theme.amount
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun TransactionsScreen(padding: PaddingValues, onOpen: (Long) -> Unit) {
    val dao = AppGraph.dao
    val now = rememberNow()
    var period by rememberSaveable { mutableStateOf(Period.MONTHLY) }
    var offset by rememberSaveable { mutableStateOf(0L) }
    var categoryFilter by rememberSaveable { mutableStateOf<Long?>(null) }

    val anchor = when (period) {
        Period.DAILY -> now.minusDays(offset)
        Period.WEEKLY -> now.minusWeeks(offset)
        Period.MONTHLY -> now.minusMonths(offset)
    }
    val (from, to) = periodRange(period, anchor)
    val rows by remember(from, to) { dao.rowsBetween(from.toEpochMilli(), to.toEpochMilli()) }.collectAsState(emptyList())
    val categories by remember { dao.categories() }.collectAsState(emptyList())

    val filtered = rows.filter { categoryFilter == null || it.categoryId == categoryFilter }
    val zone = ZoneId.systemDefault()
    val byDay = filtered.groupBy { Instant.ofEpochMilli(it.occurredAt).atZone(zone).toLocalDate() }
    val out = filtered.filter { it.direction == Direction.OUT }.sumOf { it.amount }
    val inn = filtered.filter { it.direction == Direction.IN }.sumOf { it.amount }

    val title = when (period) {
        Period.DAILY -> dayLabel(anchor.toLocalDate())
        Period.WEEKLY -> "${from.atZone(zone).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))} – ${to.minusMillis(1).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))}"
        Period.MONTHLY -> anchor.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 88.dp)) {
        item {
            Text("Transactions", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 16.dp, bottom = 12.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                listOf(Period.DAILY to "Day", Period.WEEKLY to "Week", Period.MONTHLY to "Month").forEachIndexed { i, (p, label) ->
                    SegmentedButton(selected = period == p, onClick = { period = p; offset = 0 }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(label) }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset++ }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous") }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { offset-- }, enabled = offset > 0) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next") }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Out ${formatRupiah(out)}", style = MaterialTheme.typography.bodyMedium.amount)
                Text("In ${formatRupiah(inn)}", style = MaterialTheme.typography.bodyMedium.amount, color = MaterialTheme.colorScheme.primary)
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = categoryFilter == null, onClick = { categoryFilter = null }, label = { Text("All") }) }
                items(categories, key = { it.id }) { c ->
                    FilterChip(selected = categoryFilter == c.id, onClick = { categoryFilter = if (categoryFilter == c.id) null else c.id }, label = { Text(c.name) })
                }
            }
        }
        if (filtered.isEmpty()) item {
            Text("Nothing here.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
        }
        byDay.forEach { (day, list) ->
            item(key = "h$day") {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(dayLabel(day), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "-" + formatRupiah(list.filter { it.direction == Direction.OUT }.sumOf { it.amount }),
                        style = MaterialTheme.typography.labelLarge.amount, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(list, key = { it.id }) { TxnItem(it) { onOpen(it.id) } }
        }
    }
}
