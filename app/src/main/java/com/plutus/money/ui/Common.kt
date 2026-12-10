package com.plutus.money.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.plutus.money.data.Source
import com.plutus.money.data.TxnRow
import com.plutus.money.domain.Direction
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.delay
import java.time.ZonedDateTime

fun categoryIcon(key: String?): ImageVector = when (key) {
    "food" -> Icons.Outlined.Restaurant
    "transport" -> Icons.Outlined.DirectionsCar
    "shopping" -> Icons.Outlined.ShoppingBag
    "bills" -> Icons.AutoMirrored.Outlined.ReceiptLong
    "entertainment" -> Icons.Outlined.Movie
    "health" -> Icons.Outlined.LocalHospital
    "transfer" -> Icons.Outlined.ArrowOutward
    "own" -> Icons.Outlined.SwapHoriz
    "salary" -> Icons.Outlined.Payments
    "transfer_in" -> Icons.Outlined.SouthWest
    "bank" -> Icons.Outlined.AccountBalance
    "heart" -> Icons.Outlined.Favorite
    else -> Icons.Outlined.MoreHoriz
}

val pickableIcons = listOf("food", "transport", "shopping", "bills", "entertainment", "health", "transfer", "own", "salary", "transfer_in", "bank", "heart", "other")

/** Current time, refreshed every minute and whenever the screen resumes (periods roll over at midnight). */
@Composable
fun rememberNow(): ZonedDateTime {
    var tick by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val now by produceState(ZonedDateTime.now(), tick) {
        value = ZonedDateTime.now()
        while (true) { delay(60_000); value = ZonedDateTime.now() }
    }
    return now
}

/** Increments every time the screen resumes; use as a key to re-read system state. */
@Composable
fun rememberResumeCount(): Int {
    var n by remember { mutableStateOf(0) }
    LifecycleResumeEffect(Unit) { n++; onPauseOrDispose { } }
    return n
}

/** iOS system colors, one per category icon, so a category reads the same everywhere. */
fun categoryColor(key: String?): Color = when (key) {
    "food" -> Color(0xFFFF9F0A)
    "transport" -> Color(0xFF0A84FF)
    "shopping" -> Color(0xFFFF375F)
    "bills" -> Color(0xFFFFD60A)
    "entertainment" -> Color(0xFFBF5AF2)
    "health" -> Color(0xFFFF453A)
    "transfer" -> Color(0xFF64D2FF)
    "salary" -> Color(0xFF30D158)
    "transfer_in" -> Color(0xFF66D4CF)
    "bank" -> Color(0xFF5E5CE6)
    "heart" -> Color(0xFFFF2D55)
    else -> Color(0xFF8E8E93)
}

@Composable
fun CategoryBadge(icon: String?, modifier: Modifier = Modifier, size: Int = 36) {
    val c = categoryColor(icon)
    Box(modifier.size(size.dp).clip(CircleShape).background(c.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        Icon(categoryIcon(icon), null, Modifier.size((size * 0.52).dp), tint = c)
    }
}

/** Ring that fills as [spent] approaches [limit]; red once over. Wraps the category glyph like Apple Fitness rings. */
@Composable
fun ProgressRing(spent: Long, limit: Long?, icon: String?, size: Int = 40, stroke: Float = 3.5f) {
    val color = if (limit != null && spent > limit) MaterialTheme.colorScheme.error else categoryColor(icon)
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val frac = if (limit == null || limit <= 0) 0f else (spent.toFloat() / limit).coerceIn(0f, 1f)
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = stroke.dp.toPx()
            val inset = w / 2
            val arc = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
            if (frac > 0f) drawArc(color, -90f, 360f * frac, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        Icon(categoryIcon(icon), null, Modifier.size((size * 0.45).dp), tint = categoryColor(icon))
    }
}

/** iOS inset-grouped section: rounded card on the grouped background. */
@Composable
fun InsetGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow),
        content = content,
    )
}

/** Hairline between rows of an [InsetGroup], inset past the leading icon. */
@Composable
fun GroupDivider(start: Int = 16) = HorizontalDivider(Modifier.padding(start = start.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, style = MaterialTheme.typography.labelMedium, color = color,
        modifier = modifier.clip(CircleShape).background(color.copy(alpha = 0.16f)).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

@Composable
fun LargeTitle(title: String, subtitle: String? = null, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            subtitle?.let { Text(it.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(title, style = MaterialTheme.typography.headlineLarge)
        }
        trailing()
    }
}

/** Thin progress bar with an optional tick showing where an even spread would be by now. */
@Composable
fun BudgetBar(spent: Long, limit: Long, modifier: Modifier = Modifier, paceMark: Float? = null) {
    val over = limit in 1 until spent
    val color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val mark = MaterialTheme.colorScheme.onSurface
    val frac by animateFloatAsState(if (limit <= 0) 0f else (spent.toFloat() / limit).coerceIn(0f, 1f), Motion.ease(500), label = "budget")
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val h = 6.dp.toPx()
        val y = (size.height - h) / 2
        drawRoundRect(track, Offset(0f, y), Size(size.width, h), CornerRadius(h / 2))
        if (frac > 0f) drawRoundRect(color, Offset(0f, y), Size(size.width * frac, h), CornerRadius(h / 2))
        paceMark?.let { val x = size.width * it.coerceIn(0f, 1f); drawLine(mark, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx(), StrokeCap.Round) }
    }
}

@Composable
fun signedAmount(row: TxnRow): String =
    if (row.direction == Direction.IN) "+" + formatAmount(row.amount) else "-" + formatAmount(row.amount)

@Composable
fun TxnItem(row: TxnRow, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(row.categoryIcon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.note?.takeIf { it.isNotBlank() } ?: row.categoryName ?: row.bankCategory ?: "Uncategorized",
                style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val meta = buildList {
                add(formatTime(row.occurredAt))
                if (row.note?.isNotBlank() == true && row.categoryName != null) add(row.categoryName)
                if (row.categoryId == null) add("Tap to categorize")
                add(if (row.source == Source.NOTIFICATION || row.matched) "BCA" else "Manual")
                if (row.possibleDuplicate) add("Possible duplicate")
            }
            Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            signedAmount(row),
            style = MaterialTheme.typography.bodyLarge.amount,
            color = if (row.direction == Direction.IN) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 24.dp, bottom = 6.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = MaterialTheme.typography.titleLarge)
        trailing()
    }
}

/** iOS segmented control. */
@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, enabled: (T) -> Boolean = { true }) {
    Row(modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(2.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(7.dp))
                    .background(if (on) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
                    .clickable(enabled = enabled(value)) { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled(value)) 1f else 0.38f),
                )
            }
        }
    }
}

/** Worthful-style "‹ Dec 2026 ⌄ ›" pill; the label opens the last 12 months. Never goes past [latest]. */
@Composable
fun MonthPicker(month: java.time.YearMonth, latest: java.time.YearMonth, onChange: (java.time.YearMonth) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val fmt = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.US)
    Row(
        Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerLow).height(40.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.fillMaxHeight().clickable { onChange(month.minusMonths(1)) }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous month", Modifier.size(20.dp))
        }
        Box {
            Row(Modifier.clickable { open = true }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(month.format(fmt), style = MaterialTheme.typography.labelLarge)
                Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(16.dp))
            }
            DropdownMenu(open, { open = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                (0L until 12L).map { latest.minusMonths(it) }.forEach { m ->
                    DropdownMenuItem(text = { Text(m.format(fmt)) }, onClick = { open = false; onChange(m) })
                }
            }
        }
        val canNext = month < latest
        Box(Modifier.fillMaxHeight().clickable(enabled = canNext) { onChange(month.plusMonths(1)) }.padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next month", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canNext) 1f else 0.3f))
        }
    }
}
