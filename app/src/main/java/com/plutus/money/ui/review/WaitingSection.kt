package com.plutus.money.ui.review

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.plutus.money.data.Category
import com.plutus.money.data.CategoryKind
import com.plutus.money.data.TxnRow
import com.plutus.money.domain.Direction
import com.plutus.money.ui.CategoryBadge
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.Pill
import com.plutus.money.ui.SectionTitle
import com.plutus.money.ui.dayLabel
import com.plutus.money.ui.formatAmount
import com.plutus.money.ui.formatTime
import com.plutus.money.ui.signedAmount
import java.time.Instant
import java.time.ZoneId

/**
 * Payments captured from BCA that nobody tagged yet: dismissed pop-ups, or ones that came while the phone was away.
 * [picks] is the category chosen on screen per transaction (pre-filled from a learned rule); a pick makes it "ready".
 */
fun LazyListScope.waitingSection(
    rows: List<TxnRow>,
    categories: List<Category>,
    picks: Map<Long, Long?>,
    onPick: (Long, Long) -> Unit,
    onSave: (TxnRow, Long) -> Unit,
    onKeep: (TxnRow) -> Unit,
    onSaveReady: () -> Unit,
) {
    if (rows.isEmpty()) return
    val ready = rows.count { picks[it.id] != null }
    val net = rows.sumOf { if (it.direction == Direction.IN) it.amount else -it.amount }
    item(key = "waiting-head") {
        InsetGroup(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
            Column(Modifier.padding(16.dp)) {
                Text("Waiting", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (if (net > 0) "+" else "") + formatAmount(net),
                        style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(10.dp))
                    Pill("$ready of ${rows.size} ready", MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (ready >= 2) TextButton(onClick = onSaveReady, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) { Text("Save $ready ready") }
                Text(
                    "Payments Plutus caught but nobody tagged yet. Pick a category and save, or keep one as it is.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
    val zone = ZoneId.systemDefault()
    rows.groupBy { Instant.ofEpochMilli(it.occurredAt).atZone(zone).toLocalDate() }.forEach { (day, dayRows) ->
        item(key = "waiting-day-$day") {
            SectionTitle(dayLabel(day)) {
                val dayNet = dayRows.sumOf { if (it.direction == Direction.IN) it.amount else -it.amount }
                Text((if (dayNet > 0) "+" else "") + formatAmount(dayNet), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(dayRows, key = { "waiting-${it.id}" }) { row ->
            val kind = if (row.direction == Direction.OUT) CategoryKind.EXPENSE else CategoryKind.INCOME
            WaitingCard(
                row, categories.filter { it.kind == kind }, picks[row.id],
                onPick = { onPick(row.id, it) }, onSave = { picks[row.id]?.let { c -> onSave(row, c) } }, onKeep = { onKeep(row) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun WaitingCard(
    row: TxnRow,
    categories: List<Category>,
    picked: Long?,
    onPick: (Long) -> Unit,
    onSave: () -> Unit,
    onKeep: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val chosen = categories.firstOrNull { it.id == picked }
    InsetGroup(modifier.padding(vertical = 6.dp).animateContentSize()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            if (chosen != null) CategoryBadge(chosen.icon, size = 44)
            else Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.NotificationsActive, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(row.note ?: row.bankCategory ?: "Bank notification", style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    // With the sender as the title, BCA's own category is the more useful second line.
                    "${row.bankCategory?.takeIf { row.note != null } ?: "Bank notification"} · ${formatTime(row.occurredAt)}",
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1,
                )
            }
            Text(
                signedAmount(row), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                color = if (row.direction == Direction.IN) scheme.primary else scheme.error,
            )
        }
        GroupDivider()
        var open by remember { mutableStateOf(false) }
        Box {
            Row(
                Modifier.fillMaxWidth().clickable { open = true }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Category", style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(chosen?.name ?: "Pick one", style = MaterialTheme.typography.bodyLarge, color = if (chosen != null) scheme.onSurface else scheme.onSurfaceVariant)
                Icon(Icons.Outlined.UnfoldMore, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
            DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.align(Alignment.TopEnd)) {
                categories.forEach { c ->
                    DropdownMenuItem(
                        text = { Text(c.name) },
                        leadingIcon = { CategoryBadge(c.icon, size = 28) },
                        trailingIcon = { if (c.id == picked) Icon(Icons.Outlined.Check, null) },
                        onClick = { onPick(c.id); open = false },
                    )
                }
            }
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = onKeep, modifier = Modifier.size(52.dp)) { Icon(Icons.Outlined.Close, "Keep as is") }
            Button(
                onClick = onSave, enabled = chosen != null, shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = scheme.onSurface, contentColor = scheme.surface),
                modifier = Modifier.weight(1f).height(52.dp),
            ) {
                Icon(Icons.Outlined.Check, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save", style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}
