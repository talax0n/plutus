package com.plutus.money.ui.spending

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.plutus.money.AppGraph
import com.plutus.money.data.TxnRow
import com.plutus.money.domain.Direction
import com.plutus.money.domain.dayLevel
import com.plutus.money.domain.daysCounted
import com.plutus.money.domain.monthColumns
import com.plutus.money.domain.percentChange
import com.plutus.money.ui.CategoryBadge
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.LargeTitle
import com.plutus.money.ui.TxnItem
import com.plutus.money.ui.categoryColor
import com.plutus.money.ui.dayLabel
import com.plutus.money.ui.formatAmount
import com.plutus.money.ui.formatCompact
import com.plutus.money.ui.rememberNow
import com.plutus.money.ui.theme.amount
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private val Blue = Color(0xFF0A84FF)
private val Amber = Color(0xFFFF9F0A)
private val Green = Color(0xFF30D158)
private val Red = Color(0xFFFF453A)
private val monthFmt = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)
private val shortFmt = DateTimeFormatter.ofPattern("MMM", Locale.US)

private data class Slice(val name: String, val icon: String?, val amount: Long)

@Composable
fun SpendingScreen(padding: PaddingValues, onOpenTransaction: (Long) -> Unit, onOwed: () -> Unit) {
    val dao = AppGraph.dao
    val now = rememberNow()
    val zone = now.zone
    val today = now.toLocalDate()
    val latest = YearMonth.from(today)
    var month by remember { mutableStateOf(latest) }
    var expense by remember { mutableStateOf(true) }
    var donut by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<LocalDate?>(null) }

    val owedTotal by remember { dao.owedTotal() }.collectAsStateWithLifecycle(0L)
    val rows by remember(month, zone) {
        dao.countedRowsBetween(
            month.minusMonths(2).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
            month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli(),
        )
    }.collectAsStateWithLifecycle(emptyList())

    val dir = if (expense) Direction.OUT else Direction.IN
    val typed = remember(rows, dir) { rows.filter { it.direction == dir } }
    fun TxnRow.date(): LocalDate = Instant.ofEpochMilli(occurredAt).atZone(zone).toLocalDate()
    val totals = remember(typed, zone) { typed.groupBy { it.date() }.mapValues { (_, v) -> v.sumOf { it.amount } } }
    val monthRows = remember(typed, month, zone) { typed.filter { YearMonth.from(it.date()) == month } }
    val total = monthRows.sumOf { it.amount }
    val noun = if (expense) "expenses" else "income"

    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp)) {
        item {
            LargeTitle("Spending") {
                HeaderPill(month, latest, expense, donut, { month = it; selected = null }, { expense = it; selected = null }, { donut = !donut })
            }
        }
        if (owedTotal > 0) item {
            InsetGroup(Modifier.padding(bottom = 16.dp)) {
                Row(Modifier.fillMaxWidth().clickable(onClick = onOwed).padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Amber.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.Replay, null, Modifier.size(19.dp), tint = Amber)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("To be paid back", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Text(formatAmount(owedTotal), style = MaterialTheme.typography.bodyLarge.amount)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (!donut) {
            item {
                Heatmap(month, today, totals, selected) { selected = if (selected == it) null else it }
                selected?.let { d ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(dayLabel(d, today), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(formatAmount(totals[d] ?: 0L), style = MaterialTheme.typography.bodyMedium.amount)
                    }
                }
            }
            item {
                InsetGroup(Modifier.padding(top = 12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Σ", Modifier.width(28.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Total $noun", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Text(formatAmount(total), style = MaterialTheme.typography.bodyLarge.amount)
                    }
                }
            }
        } else {
            val slices = monthRows.groupBy { it.categoryId }.map { (_, v) ->
                Slice(v.first().categoryName ?: "Uncategorized", v.first().categoryIcon, v.sumOf { it.amount })
            }.sortedByDescending { it.amount }
            item { Donut(slices, total) }
            if (slices.isNotEmpty()) item {
                InsetGroup(Modifier.padding(top = 8.dp)) {
                    slices.forEachIndexed { i, s ->
                        if (i > 0) GroupDivider(64)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            CategoryBadge(s.icon)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val pct = s.amount * 100.0 / total
                                Text(
                                    (if (pct < 1) "<1" else pct.toInt().toString()) + "% of $noun",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(formatAmount(s.amount), style = MaterialTheme.typography.bodyLarge.amount)
                        }
                    }
                }
            }
        }
        item { Stats(month, today, expense, totals, monthRows.count { it.date() == today }, total) }
        if (monthRows.isEmpty()) item {
            Text("No $noun in ${month.format(monthFmt)}.", Modifier.padding(horizontal = 20.dp, vertical = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val days = monthRows.groupBy { it.date() }.toList()
            items(days, key = { it.first.toEpochDay() }) { (d, list) ->
                Row(Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 20.dp, bottom = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(dayLabel(d, today), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatAmount(list.sumOf { it.amount }), style = MaterialTheme.typography.labelMedium.amount, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                InsetGroup {
                    list.forEachIndexed { i, r ->
                        if (i > 0) GroupDivider(64)
                        TxnItem(r) { onOpenTransaction(r.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderPill(
    month: YearMonth, latest: YearMonth, expense: Boolean, donut: Boolean,
    onMonth: (YearMonth) -> Unit, onType: (Boolean) -> Unit, onMode: () -> Unit,
) {
    var monthOpen by remember { mutableStateOf(false) }
    var typeOpen by remember { mutableStateOf(false) }
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerLow).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.padding(start = 16.dp, end = 12.dp), verticalArrangement = Arrangement.Center) {
            Box {
                Text(month.format(monthFmt), Modifier.clickable { monthOpen = true }, style = MaterialTheme.typography.labelLarge)
                DropdownMenu(monthOpen, { monthOpen = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    (0L until 12L).map { latest.minusMonths(it) }.forEach { m ->
                        DropdownMenuItem(text = { Text(m.format(monthFmt)) }, onClick = { monthOpen = false; onMonth(m) })
                    }
                }
            }
            Box {
                Row(Modifier.clickable { typeOpen = true }, verticalAlignment = Alignment.CenterVertically) {
                    Text(if (expense) "Expense" else "Income", style = MaterialTheme.typography.labelSmall, color = sub)
                    Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(12.dp), tint = sub)
                }
                DropdownMenu(typeOpen, { typeOpen = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                    listOf(true to "Expense", false to "Income").forEach { (v, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = { typeOpen = false; onType(v) })
                    }
                }
            }
        }
        VerticalDivider(Modifier.height(26.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
        IconButton(onMode) {
            Icon(if (donut) Icons.Outlined.GridView else Icons.Outlined.PieChart, if (donut) "Show heatmap" else "Show donut")
        }
    }
}

@Composable
private fun Heatmap(month: YearMonth, today: LocalDate, totals: Map<LocalDate, Long>, selected: LocalDate?, onSelect: (LocalDate) -> Unit) {
    val months = listOf(month.minusMonths(2), month.minusMonths(1), month)
    val grids = remember(month) { months.map { monthColumns(it) } }
    // Scale to the 90th-percentile day, not the single biggest, so one rent-sized day doesn't flatten every other square.
    val busiest = months.flatMap { m -> (1..m.lengthOfMonth()).mapNotNull { totals[m.atDay(it)]?.takeIf { v -> v > 0 } } }
        .sorted().let { v -> if (v.isEmpty()) 0L else v[((v.size - 1) * 0.9).toInt()] }
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val outline = MaterialTheme.colorScheme.outlineVariant
    val ink = MaterialTheme.colorScheme.onSurface
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val gap = 3.dp
    val monthGap = 14.dp
    val labelW = 28.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        val cols = grids.sumOf { it.size }
        val cell = ((maxWidth - labelW - monthGap * 2 - gap * (cols - 3)) / cols).coerceAtMost(24.dp)
        Row {
            months.forEachIndexed { i, m ->
                if (i > 0) Spacer(Modifier.width(monthGap))
                Column {
                    Box(Modifier.height(16.dp)) {
                        Text(m.format(shortFmt).uppercase(), style = MaterialTheme.typography.labelSmall, color = if (m == month) ink else dim)
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        grids[i].forEach { col ->
                            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                                col.forEach { d ->
                                    if (d == null) { Spacer(Modifier.size(cell)); return@forEach }
                                    val future = d > today
                                    val level = if (future) 0 else dayLevel(totals[d] ?: 0L, 0, busiest)
                                    val fill = when (level) {
                                        0 -> if (future) Color.Transparent else track
                                        1 -> Blue.copy(alpha = 0.35f)
                                        2 -> Blue.copy(alpha = 0.6f)
                                        else -> Blue.copy(alpha = 0.9f)
                                    }
                                    val border = when {
                                        d == selected -> BorderStroke(1.5.dp, ink)
                                        future -> BorderStroke(0.5.dp, outline)
                                        else -> null
                                    }
                                    val shape = RoundedCornerShape(cell * 0.28f)
                                    Box(
                                        Modifier.size(cell).clip(shape).background(fill)
                                            .then(if (border != null) Modifier.border(border, shape) else Modifier)
                                            .then(if (future) Modifier else Modifier.clickable { onSelect(d) }),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (d == today) Box(Modifier.size(4.dp).clip(CircleShape).background(Color.White))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Column(Modifier.padding(start = 6.dp).width(labelW - 6.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
                Spacer(Modifier.height(20.dp - gap))
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                    Box(Modifier.height(cell), contentAlignment = Alignment.CenterStart) {
                        Text(it, fontSize = 9.sp, color = dim, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Donut(slices: List<Slice>, total: Long) {
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Box(Modifier.fillMaxWidth().height(290.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(220.dp)) {
            val w = 22.dp.toPx()
            val topLeft = Offset(w / 2, w / 2)
            val arc = Size(size.width - w, size.height - w)
            val radius = arc.width / 2
            if (slices.isEmpty() || total <= 0) {
                drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(w))
                return@Canvas
            }
            if (slices.size == 1) {
                drawArc(categoryColor(slices[0].icon), 0f, 360f, false, topLeft, arc, style = Stroke(w))
                return@Canvas
            }
            val capDeg = Math.toDegrees((w / 2 / radius).toDouble()).toFloat()
            // Slices too thin to hold their rounded caps would draw as overlapping dots; the ring folds them into one gray tail, or leaves them off the ring when even that is too thin (the list below still shows them).
            val minDeg = 2 * capDeg + 6f
            val (big, small) = slices.partition { it.amount.toFloat() / total * 360f >= minDeg }
            val tail = small.sumOf { it.amount }
            val ring = if (small.isEmpty() || tail.toFloat() / total * 360f < minDeg) big else big + small.first().copy(icon = null, amount = tail)
            var cursor = -90f
            ring.forEach { s ->
                val full = s.amount.toFloat() / total * 360f
                val sweep = (full - 2 * capDeg - 3f).coerceAtLeast(0.1f)
                drawArc(categoryColor(s.icon), cursor + capDeg + 1.5f, sweep, false, topLeft, arc, style = Stroke(w, cap = StrokeCap.Round))
                cursor += full
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Total", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatAmount(total), style = MaterialTheme.typography.titleLarge.amount, textAlign = TextAlign.Center)
        }
        var cursor = -90.0
        slices.forEach { s ->
            val frac = s.amount.toDouble() / total
            val mid = Math.toRadians(cursor + frac * 180)
            cursor += frac * 360
            if (frac < 0.04) return@forEach
            val c = categoryColor(s.icon)
            Text(
                s.name, style = MaterialTheme.typography.labelSmall, color = c, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.offset((126 * cos(mid)).dp, (126 * sin(mid)).dp).widthIn(max = 84.dp)
                    .clip(CircleShape).background(c.copy(alpha = 0.16f)).padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun Stats(month: YearMonth, today: LocalDate, expense: Boolean, totals: Map<LocalDate, Long>, todayCount: Int, total: Long) {
    val n = daysCounted(month, today)
    val isCurrent = month == YearMonth.from(today)
    val prev = month.minusMonths(1)
    val prevN = min(n, prev.lengthOfMonth())
    fun firstDays(m: YearMonth, k: Int) = (1..k).sumOf { totals[m.atDay(it)] ?: 0L }
    val change = if (n > 0) percentChange(firstDays(month, n), firstDays(prev, prevN)) else null
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    InsetGroup(Modifier.padding(top = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(vertical = 14.dp)) {
            StatCell("Today", if (isCurrent) formatCompact(totals[today] ?: 0L) else "—", if (isCurrent) "$todayCount transactions" else "", Modifier.weight(1f))
            VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            StatCell("Daily average", formatCompact(if (n > 0) total / n else 0L), "over $n days", Modifier.weight(1f))
            VerticalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("vs ${prev.format(shortFmt)}", style = MaterialTheme.typography.labelMedium, color = muted)
                Spacer(Modifier.height(4.dp))
                if (change == null) Text("—", style = MaterialTheme.typography.titleMedium.amount, modifier = Modifier.padding(vertical = 3.dp))
                else {
                    val good = if (expense) change <= 0 else change >= 0
                    com.plutus.money.ui.Pill((if (change < 0) "↓ " else "↑ ") + abs(change) + "%", if (good) Green else Red)
                }
                Spacer(Modifier.height(4.dp))
                Text("same $prevN days", style = MaterialTheme.typography.bodySmall, color = muted, maxLines = 1)
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, caption: String, modifier: Modifier) {
    Column(modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium.amount, modifier = Modifier.padding(vertical = 3.dp), maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}
