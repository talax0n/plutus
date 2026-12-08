package com.plutus.money.ui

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
import androidx.compose.material3.LinearProgressIndicator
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

@Composable
fun CategoryBadge(icon: String?, modifier: Modifier = Modifier, size: Int = 40) {
    Box(
        modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center,
    ) {
        Icon(categoryIcon(icon), null, Modifier.size((size * 0.5).dp), tint = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun BudgetBar(spent: Long, limit: Long, modifier: Modifier = Modifier) {
    val over = limit in 1 until spent
    LinearProgressIndicator(
        progress = { if (limit <= 0) 0f else (spent.toFloat() / limit).coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        strokeCap = StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}

@Composable
fun signedAmount(row: TxnRow): String =
    if (row.direction == Direction.IN) "+" + formatRupiah(row.amount) else "-" + formatRupiah(row.amount)

@Composable
fun TxnItem(row: TxnRow, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(row.categoryIcon)
        Spacer(Modifier.width(14.dp))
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
    Row(modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 20.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = MaterialTheme.typography.titleMedium)
        trailing()
    }
}
