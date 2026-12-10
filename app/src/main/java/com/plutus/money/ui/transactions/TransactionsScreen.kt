package com.plutus.money.ui.transactions

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.plutus.money.ui.Segmented
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.LargeTitle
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.plutus.money.ui.formatAmount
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
    val rows by remember(from, to) { dao.rowsBetween(from.toEpochMilli(), to.toEpochMilli()) }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { dao.categories() }.collectAsStateWithLifecycle(emptyList())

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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp)) {
        item {
            LargeTitle("Transactions")
            Segmented(
                listOf(Period.DAILY to "Day", Period.WEEKLY to "Week", Period.MONTHLY to "Month"), period,
                { period = it; offset = 0 },
                Modifier.padding(horizontal = 16.dp),
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { offset++ }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous") }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                IconButton(onClick = { offset-- }, enabled = offset > 0) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next") }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Out ${formatAmount(out)}", style = MaterialTheme.typography.bodyMedium.amount)
                Text("In ${formatAmount(inn)}", style = MaterialTheme.typography.bodyMedium.amount, color = MaterialTheme.colorScheme.primary)
            }
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterPill("All", categoryFilter == null) { categoryFilter = null } }
                items(categories, key = { it.id }) { c ->
                    FilterPill(c.name, categoryFilter == c.id) { categoryFilter = if (categoryFilter == c.id) null else c.id }
                }
            }
        }
        if (filtered.isEmpty()) item {
            Text("Nothing here.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
        }
        byDay.forEach { (day, list) ->
            item(key = "h$day") {
                Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 16.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(dayLabel(day).uppercase(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "-" + formatAmount(list.filter { it.direction == Direction.OUT }.sumOf { it.amount }),
                        style = MaterialTheme.typography.bodySmall.amount, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "g$day") {
                InsetGroup {
                    list.forEachIndexed { i, row ->
                        if (i > 0) GroupDivider(start = 64)
                        TxnItem(row) { onOpen(row.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Text(
        label, style = MaterialTheme.typography.labelLarge, color = if (selected) scheme.onPrimary else scheme.onSurface,
        modifier = Modifier.clip(CircleShape).background(if (selected) scheme.primary else scheme.surfaceContainerHigh).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
    )
}
