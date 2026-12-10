package com.plutus.money.ui.home

import com.plutus.money.ui.Motion
import androidx.compose.animation.core.animateFloatAsState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.capture.ListenerHealth
import com.plutus.money.data.BalanceAnchor
import com.plutus.money.data.BankFlow
import com.plutus.money.data.CategorySpend
import com.plutus.money.domain.Pace
import com.plutus.money.domain.Period
import com.plutus.money.domain.cumulativeDaily
import com.plutus.money.domain.OVER
import com.plutus.money.domain.dailyTotals
import com.plutus.money.domain.dayLevel
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import com.plutus.money.domain.dailyAllowance
import com.plutus.money.domain.pace
import com.plutus.money.domain.percentChange
import com.plutus.money.domain.periodRange
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.ProgressRing
import com.plutus.money.ui.SectionTitle
import com.plutus.money.ui.TxnItem
import com.plutus.money.ui.budgets.AmountDialog
import com.plutus.money.ui.categoryColor
import com.plutus.money.ui.formatCompact
import com.plutus.money.ui.formatAmount
import com.plutus.money.ui.rememberNow
import com.plutus.money.ui.rememberResumeCount
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.launch
import java.time.Duration
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import com.plutus.money.BuildConfig
import com.plutus.money.update.Release
import com.plutus.money.update.Updates
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.plutus.money.update.InstallState
import com.plutus.money.update.Installer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import java.time.YearMonth
import com.plutus.money.domain.savingsRate
import com.plutus.money.ui.MonthPicker
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Pastel tile backgrounds from Worthful's overview, with muted dark-mode twins. */
private class Tiles(val pink: Color, val pinkInk: Color, val peach: Color, val peachInk: Color, val beige: Color, val blue: Color, val mint: Color, val lavender: Color, val hero: Color, val onHero: Color)

@Composable
private fun tiles() = if (isSystemInDarkTheme()) Tiles(
    pink = Color(0xFF33202A), pinkInk = Color(0xFFE58AAE), peach = Color(0xFF33251C), peachInk = Color(0xFFE0703C),
    beige = Color(0xFF2E2A1C), blue = Color(0xFF1B2533), mint = Color(0xFF1A2E22), lavender = Color(0xFF262036), hero = Color(0xFF1C1C1E), onHero = Color.White,
) else Tiles(
    pink = Color(0xFFF6DCE6), pinkInk = Color(0xFFB5577B), peach = Color(0xFFF6E3D7), peachInk = Color(0xFF9C4320),
    beige = Color(0xFFEEE8D5), blue = Color(0xFFDDE6F3), mint = Color(0xFFDCEFE3), lavender = Color(0xFFE7E1F5), hero = Color.Black, onHero = Color.White,
)

private val periodLabel = mapOf(Period.DAILY to "Today", Period.WEEKLY to "This week", Period.MONTHLY to "This month")

@Composable
fun HomeScreen(
    padding: PaddingValues,
    onOpenTransaction: (Long) -> Unit,
    onSeeAll: () -> Unit,
    onReview: () -> Unit,
    onFixCapture: () -> Unit,
    onBudgets: () -> Unit,
    onBills: () -> Unit,
) {
    val dao = AppGraph.dao
    val ctx = LocalContext.current
    val now = rememberNow()
    val today = now.toLocalDate()
    val ms = { d: java.time.LocalDate -> d.atStartOfDay(now.zone).toInstant().toEpochMilli() }
    val current = YearMonth.from(today)
    var monthKey by rememberSaveable { mutableStateOf(current.toString()) }
    val shown = YearMonth.parse(monthKey).let { if (it > current) current else it }
    val isCurrent = shown == current
    var chosenPeriod by rememberSaveable { mutableStateOf(Period.MONTHLY) }
    // Today and This week only make sense for the month you're in; past months always show the whole month.
    val period = if (isCurrent) chosenPeriod else Period.MONTHLY
    val ranges = remember(today, now.zone, shown) {
        Period.entries.associateWith { p ->
            if (p == Period.MONTHLY) ms(shown.atDay(1)) to ms(shown.plusMonths(1).atDay(1))
            else periodRange(p, now).let { it.first.toEpochMilli() to it.second.toEpochMilli() }
        }
    }
    val r = ranges.getValue(period)
    val month = remember(today, now.zone) { periodRange(Period.MONTHLY, now).let { it.first.toEpochMilli() to it.second.toEpochMilli() } }
    val shownMonth = ranges.getValue(Period.MONTHLY)
    val prevMonth = shown.minusMonths(1).let { ms(it.atDay(1)) to ms(shown.atDay(1)) }
    val incomeMonth by remember(shownMonth) { dao.incomeBetween(shownMonth.first, shownMonth.second) }.collectAsStateWithLifecycle(0L)
    val incomePrev by remember(prevMonth) { dao.incomeBetween(prevMonth.first, prevMonth.second) }.collectAsStateWithLifecycle(0L)
    val spentPrev by remember(prevMonth) { dao.spentBetween(prevMonth.first, prevMonth.second) }.collectAsStateWithLifecycle(0L)
    val bills by remember { dao.bills() }.collectAsStateWithLifecycle(emptyList())
    val monthPts by remember(shownMonth) { dao.spendPoints(shownMonth.first, shownMonth.second) }.collectAsStateWithLifecycle(emptyList())
    val billsPaid by remember(shown) { dao.billPayments(shown.toString()) }.collectAsStateWithLifecycle(emptyList())
    val spent = Period.entries.associateWith { p -> val x = ranges.getValue(p); remember(x) { dao.spentBetween(x.first, x.second) }.collectAsStateWithLifecycle(0L).value }
    val income by remember(r) { dao.incomeBetween(r.first, r.second) }.collectAsStateWithLifecycle(0L)
    val budgets by remember { dao.budgets() }.collectAsStateWithLifecycle(emptyList())
    val byCategory by remember(r) { dao.spendByCategory(r.first, r.second) }.collectAsStateWithLifecycle(emptyList())
    val recent by remember { dao.recent(6) }.collectAsStateWithLifecycle(emptyList())
    val reviewCount by remember { dao.reviewCount() }.collectAsStateWithLifecycle(0)

    // Trend compares this period day by day with the one before; "Today" has no daily shape, so it trends the month.
    val trendPeriod = if (period == Period.DAILY) Period.MONTHLY else period
    val trendStart = remember(trendPeriod, today, shown) { if (trendPeriod == Period.MONTHLY) shown.atDay(1) else today.with(java.time.DayOfWeek.MONDAY) }
    val prevStart = remember(trendStart, trendPeriod) { if (trendPeriod == Period.MONTHLY) trendStart.minusMonths(1) else trendStart.minusWeeks(1) }
    val trendDays = if (trendPeriod == Period.MONTHLY) trendStart.lengthOfMonth() else 7
    val prevDays = if (trendPeriod == Period.MONTHLY) prevStart.lengthOfMonth() else 7
    val curPts by remember(trendStart) { dao.spendPoints(ms(trendStart), ms(trendStart.plusDays(trendDays.toLong()))) }.collectAsStateWithLifecycle(emptyList())
    val prevPts by remember(prevStart) { dao.spendPoints(ms(prevStart), ms(prevStart.plusDays(prevDays.toLong()))) }.collectAsStateWithLifecycle(emptyList())
    val cur = cumulativeDaily(curPts, trendStart, trendDays, now.zone)
    val prev = cumulativeDaily(prevPts, prevStart, prevDays, now.zone)
    val dayIndex = if (isCurrent) java.time.temporal.ChronoUnit.DAYS.between(trendStart, today).toInt().coerceIn(0, trendDays - 1) else trendDays - 1

    val anchor by remember { dao.balanceAnchor() }.collectAsStateWithLifecycle(null)
    val sinceAnchor by remember(anchor?.setAt) { dao.bankFlowSince(anchor?.setAt ?: Long.MAX_VALUE) }.collectAsStateWithLifecycle(BankFlow(0, 0))
    val monthFrom = maxOf(month.first, anchor?.setAt ?: month.first)
    val thisMonth by remember(monthFrom) { dao.bankFlowSince(monthFrom) }.collectAsStateWithLifecycle(BankFlow(0, 0))
    val balance = anchor?.let { it.amount + sinceAnchor.net }
    val prefs = remember { ctx.getSharedPreferences("plutus", Context.MODE_PRIVATE) }
    var hidden by remember { mutableStateOf(prefs.getBoolean("hideBalance", false)) }
    var editingBalance by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun limitOf(p: Period, c: Long? = null) = budgets.firstOrNull { it.period == p && it.categoryId == c }?.limit
    val monthly = limitOf(Period.MONTHLY) ?: 0L
    val spentToday = spent.getValue(Period.DAILY)
    // Fixed at the start of the day, so today's spending shows against it.
    val dailyBudget = limitOf(Period.DAILY) ?: dailyAllowance(monthly, spent.getValue(Period.MONTHLY) - spentToday, today)
    val limit = if (period == Period.DAILY) dailyBudget else limitOf(period)
    val nowMs = now.toInstant().toEpochMilli()
    val elapsed = if (isCurrent) ((nowMs - r.first).toDouble() / (r.second - r.first)).coerceIn(0.0, 1.0) else 1.0
    val daysLeft = if (isCurrent) Duration.ofMillis(r.second - nowMs).toDays().toInt() + 1 else 0

    val resumes = rememberResumeCount()
    val captureState = remember(resumes) {
        when {
            !ListenerHealth.isGranted(ctx) -> "Auto-capture is off. Tap to turn it on."
            !ListenerHealth.isRunning(ctx) -> "Auto-capture was stopped by the system. Tap to fix."
            else -> null
        }
    }
    val t = tiles()
    var update by remember { mutableStateOf<Release?>(null) }
    var showUpdate by remember { mutableStateOf(false) }
    val install by Installer.state.collectAsStateWithLifecycle()
    val openRequested by Updates.openRequested.collectAsStateWithLifecycle()
    LaunchedEffect(openRequested) {
        update = Updates.available(ctx, BuildConfig.VERSION_NAME)
        if (openRequested) { showUpdate = update != null; Updates.openRequested.value = false }
    }
    // Background update notifications need this on Android 13+; ask once, from the screen the user opens most.
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        val prefs = ctx.getSharedPreferences("plutus", Context.MODE_PRIVATE)
        if (Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("askedNotifications", false) &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            prefs.edit().putBoolean("askedNotifications", true).apply()
            askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    update?.let { u ->
        if (showUpdate) AlertDialog(
            onDismissRequest = { showUpdate = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Plutus ${u.version}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(u.notes.ifBlank { "A new version is available." }, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()))
                    when (val s = install) {
                        is InstallState.Downloading -> {
                            val shown by animateFloatAsState(s.progress, Motion.ease(Motion.SHORT), label = "download")
                            LinearProgressIndicator(progress = { shown }, modifier = Modifier.fillMaxWidth())
                            Text("Downloading ${(s.progress * 100).toInt()}%", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        InstallState.Installing -> Text("Installing. Confirm on the next screen if Android asks.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        is InstallState.Failed -> Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        InstallState.Idle -> Unit
                    }
                }
            },
            confirmButton = {
                val busy = install is InstallState.Downloading || install == InstallState.Installing
                TextButton(onClick = { Installer.start(ctx, u) }, enabled = !busy) { Text(if (install is InstallState.Failed) "Try again" else "Update now") }
            },
            dismissButton = { TextButton(onClick = { Updates.skip(ctx, u.version); update = null; showUpdate = false }) { Text("Skip this version") } },
        )
    }
    val spentShownMonth = spent.getValue(Period.MONTHLY)

    if (editingBalance) AmountDialog("Current BCA balance", balance?.coerceAtLeast(0), allowClear = false, onDismiss = { editingBalance = false }) { v ->
        editingBalance = false
        if (v != null) scope.launch { dao.setBalanceAnchor(BalanceAnchor(amount = v, setAt = System.currentTimeMillis())) }
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Overview", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                MonthPicker(shown, current) { monthKey = it.toString() }
            }
        }
        update?.let { u -> item { Banner(Icons.Outlined.SystemUpdate, "Plutus ${u.version} is available. Tap to update.", { showUpdate = true }, warn = false) } }
        captureState?.let { msg -> item { Banner(Icons.Outlined.NotificationsOff, msg, onFixCapture) } }
        if (reviewCount > 0) item { Banner(Icons.Outlined.ReportProblem, "$reviewCount item${if (reviewCount > 1) "s" else ""} need${if (reviewCount == 1) "s" else ""} review", onReview) }

        item { Hero(t, period, spent.getValue(period), limit, daysLeft, ended = !isCurrent, onBudgets) }
        if (isCurrent) item { Box(Modifier.padding(start = 16.dp)) { PeriodPill(period) { chosenPeriod = it } } }

        item {
            Tile(t.pink, Modifier.padding(horizontal = 16.dp)) {
                val change = percentChange(cur[dayIndex], prev[dayIndex.coerceAtMost(prevDays - 1)])
                Row(verticalAlignment = Alignment.Top) {
                    Text("Trend", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    change?.let {
                        Text(
                            "${if (it <= 0) "↓" else "↑"} ${kotlin.math.abs(it)}% vs ${if (trendPeriod == Period.MONTHLY) prevStart.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US) else "last week"}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Text(formatCompact(cur[dayIndex]), style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(8.dp))
                TrendChart(cur.take(dayIndex + 1), prev, trendDays, t.pinkInk, Modifier.fillMaxWidth().height(90.dp))
            }
        }

        item {
            SpendingCalendar(
                shown, today, monthPts, now.zone,
                dailyShare = if (monthly > 0) monthly / shown.lengthOfMonth() else 0,
                tint = t.peachInk, background = t.beige,
            )
        }

        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(280.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tile(t.peach, Modifier.weight(1f).fillMaxHeight()) {
                    val total = byCategory.sumOf { it.total }
                    val top = byCategory.firstOrNull()
                    Text("Top Category", style = MaterialTheme.typography.titleSmall)
                    if (top == null || total == 0L) {
                        Text("Nothing spent yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(formatCompact(top.total), style = MaterialTheme.typography.headlineSmall.amount)
                        Text("${top.name ?: "Uncategorized"} · ${top.total * 100 / total}%", style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(10.dp))
                        Treemap(byCategory.take(4), total, t.peachInk, Modifier.fillMaxWidth().weight(1f))
                    }
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tile(t.beige, Modifier.fillMaxWidth().weight(1f).clickable(onClick = onBudgets)) {
                        Text("Budget", style = MaterialTheme.typography.titleSmall)
                        if (limit == null) {
                            Text("Not set", style = MaterialTheme.typography.headlineSmall)
                            Text("Tap to add one", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (!isCurrent) {
                            val s = spent.getValue(period)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text("${if (limit > 0) s * 100 / limit else 0}%", style = MaterialTheme.typography.headlineSmall.amount)
                                Text(" used", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 3.dp))
                            }
                            Text(
                                if (s <= limit) "Under by ${formatCompact(limit - s)}" else "Over by ${formatCompact(s - limit)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (s <= limit) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            )
                        } else {
                            val left = limit - spent.getValue(period)
                            val perDay = if (period == Period.DAILY) left else left / daysLeft.coerceAtLeast(1)
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(formatCompact(perDay.coerceAtLeast(0)), style = MaterialTheme.typography.headlineSmall.amount)
                                Text(" / day", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 3.dp))
                            }
                            val p = pace(spent.getValue(period), limit, elapsed)
                            Text(
                                when (p) { Pace.ON_PACE -> "On pace"; Pace.TOO_FAST -> "Too fast"; Pace.OVER -> "Over budget" },
                                style = MaterialTheme.typography.labelMedium,
                                color = when (p) { Pace.ON_PACE -> MaterialTheme.colorScheme.onSurfaceVariant; Pace.TOO_FAST -> MaterialTheme.colorScheme.tertiary; Pace.OVER -> MaterialTheme.colorScheme.error },
                            )
                            Spacer(Modifier.weight(1f))
                            PaceStrip(spent.getValue(period), limit, elapsed.toFloat())
                        }
                    }
                    Tile(t.blue, Modifier.fillMaxWidth().weight(1f)) {
                        Text("Money Flow", style = MaterialTheme.typography.titleSmall)
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(formatCompact(income), style = MaterialTheme.typography.headlineSmall.amount)
                            Text(" in", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 3.dp))
                        }
                        Text("${formatCompact(spent.getValue(period))} out", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (income == 0L) "No income yet" else "Net ${formatCompact(income - spent.getValue(period))}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(150.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val shortMonth = { m: YearMonth -> m.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US) }
                Tile(t.mint, Modifier.weight(1f).fillMaxHeight()) {
                    Text("Savings", style = MaterialTheme.typography.titleSmall)
                    val rate = savingsRate(incomeMonth, spentShownMonth)
                    val before = savingsRate(incomePrev, spentPrev)
                    Text(rate?.let { "$it%" } ?: "–", style = MaterialTheme.typography.headlineSmall.amount)
                    Spacer(Modifier.weight(1f))
                    Text(
                        when {
                            rate == null -> "No income yet"
                            before == null -> "Saved ${formatCompact(incomeMonth - spentShownMonth)}"
                            else -> "${if (rate >= before) "▲" else "▼"} ${kotlin.math.abs(rate - before)} pts vs ${shortMonth(shown.minusMonths(1))}"
                        },
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Tile(t.lavender, Modifier.weight(1f).fillMaxHeight().clickable(onClick = onBills)) {
                    Text("Bills", style = MaterialTheme.typography.titleSmall)
                    if (bills.isEmpty()) {
                        Text("None yet", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.weight(1f))
                        Text("Tap to add subscriptions and rent", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        val paidIds = billsPaid.map { it.billId }.toSet()
                        Text(formatCompact(bills.filter { it.id !in paidIds }.sumOf { it.amount }), style = MaterialTheme.typography.headlineSmall.amount)
                        Text("left to pay", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.weight(1f))
                        Text("${bills.count { it.id in paidIds }} of ${bills.size} paid", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        if (isCurrent) item {
            BalanceCard(
                balance, hidden, thisMonth, startLabel = if ((anchor?.setAt ?: Long.MAX_VALUE) <= month.first) "Start of month" else "When you set it",
                onToggleHidden = { hidden = !hidden; prefs.edit().putBoolean("hideBalance", hidden).apply() }, onEdit = { editingBalance = true },
            )
        }

        item { SectionTitle("Recent") { TextButton(onClick = onSeeAll) { Text("See all", style = MaterialTheme.typography.bodyLarge) } } }
        item {
            if (recent.isEmpty()) Text(
                "No transactions yet. Pay with myBCA or BCA mobile and they'll appear here, or tap + for cash.",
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
private fun PeriodPill(period: Period, onPick: (Period) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerLow).clickable { open = true }.padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(periodLabel.getValue(period), style = MaterialTheme.typography.labelLarge)
            Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(18.dp))
        }
        DropdownMenu(open, { open = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            periodLabel.forEach { (p, label) -> DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onPick(p) }) }
        }
    }
}

@Composable
private fun Hero(t: Tiles, period: Period, spent: Long, limit: Long?, daysLeft: Int, ended: Boolean, onClick: () -> Unit) {
    val dim = t.onHero.copy(alpha = 0.7f)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(22.dp)).background(t.hero).clickable(onClick = onClick).padding(20.dp)) {
        val tail = when {
            ended -> "month ended"
            period == Period.DAILY -> "resets at midnight"
            else -> "$daysLeft day${if (daysLeft != 1) "s" else ""} left"
        }
        if (limit == null) {
            Text("Spent · $tail", style = MaterialTheme.typography.bodyMedium, color = dim)
            Text(formatAmount(spent), style = MaterialTheme.typography.displayMedium, color = t.onHero)
            Text("No ${periodLabel.getValue(period).lowercase()} budget · tap to set one", style = MaterialTheme.typography.bodySmall, color = dim)
        } else {
            val left = limit - spent
            Text(if (left >= 0) "${if (ended) "Left over" else "Left to spend"} · $tail" else "Over budget · $tail", style = MaterialTheme.typography.bodyMedium, color = dim)
            Text(formatAmount(kotlin.math.abs(left)), style = MaterialTheme.typography.displayMedium, color = if (left < 0) MaterialTheme.colorScheme.error else t.onHero)
            Text("${formatCompact(spent)} spent · ${formatCompact(limit)} budget", style = MaterialTheme.typography.bodySmall, color = dim)
        }
    }
}

/** Worthful-style month grid: one square per day, shaded by spending against the even daily share of the budget. */
@Composable
private fun SpendingCalendar(
    month: YearMonth, today: java.time.LocalDate, points: List<com.plutus.money.domain.SpendPoint>, zone: java.time.ZoneId,
    dailyShare: Long, tint: Color, background: Color,
) {
    val totals = remember(points, month) { dailyTotals(points, month, zone) }
    val counts = remember(points, month) {
        IntArray(month.lengthOfMonth()).also { c -> points.forEach { p -> java.time.Instant.ofEpochMilli(p.occurredAt).atZone(zone).toLocalDate().takeIf { YearMonth.from(it) == month }?.let { c[it.dayOfMonth - 1]++ } } }
    }
    val busiest = totals.maxOrNull() ?: 0
    var selected by remember(month) { mutableStateOf(if (YearMonth.from(today) == month) today.dayOfMonth else null) }
    val over = MaterialTheme.colorScheme.error
    val empty = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    Tile(background, Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Spending calendar", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (dailyShare > 0) Text("${formatCompact(dailyShare)} / day share", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Spacer(Modifier.height(4.dp))
        val lead = month.atDay(1).dayOfWeek.value - 1
        val cells = lead + month.lengthOfMonth()
        (0 until (cells + 6) / 7).forEach { week ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (0 until 7).forEach { col ->
                    val day = week * 7 + col - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(1f)) {
                        if (day in 1..month.lengthOfMonth()) {
                            val date = month.atDay(day)
                            val future = date.isAfter(today)
                            val level = dayLevel(totals[day - 1], dailyShare, busiest)
                            val fill = when {
                                future -> Color.Transparent
                                level == 0 -> empty
                                level == OVER -> over.copy(alpha = 0.85f)
                                else -> tint.copy(alpha = 0.25f + 0.25f * level)
                            }
                            val strong = level >= 2
                            Box(
                                Modifier.fillMaxSize().clip(RoundedCornerShape(7.dp)).background(fill)
                                    .then(if (selected == day) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(7.dp)) else Modifier)
                                    .then(if (future) Modifier.border(1.dp, empty, RoundedCornerShape(7.dp)) else Modifier)
                                    .clickable(enabled = !future) { selected = day },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "$day", style = MaterialTheme.typography.labelSmall,
                                    color = when { future -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f); strong -> Color.White; else -> MaterialTheme.colorScheme.onSurface },
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        selected?.let { d ->
            val date = month.atDay(d)
            val label = date.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.US))
            val n = counts[d - 1]
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text(
                    if (n == 0) "Nothing spent" else "${formatAmount(totals[d - 1])} · $n payment${if (n > 1) "s" else ""}",
                    style = MaterialTheme.typography.labelLarge.amount,
                    color = if (dayLevel(totals[d - 1], dailyShare, busiest) == OVER) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun Tile(color: Color, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(color).padding(14.dp), content = content)
}

/** Cumulative spending so far (filled) over the previous period's full curve (dashed). */
@Composable
private fun TrendChart(current: List<Long>, previous: List<Long>, days: Int, ink: Color, modifier: Modifier) {
    val muted = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
    Canvas(modifier) {
        val max = maxOf(current.maxOrNull() ?: 0L, previous.maxOrNull() ?: 0L, 1L).toFloat()
        fun pt(i: Int, v: Long, n: Int) = Offset(size.width * i / (maxOf(n, days) - 1).coerceAtLeast(1), size.height * (1 - v / max))
        if (previous.size > 1) {
            val p = Path().apply { previous.forEachIndexed { i, v -> pt(i, v, previous.size).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            drawPath(p, muted, style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))))
        }
        if (current.isNotEmpty()) {
            val line = Path().apply { current.forEachIndexed { i, v -> pt(i, v, days).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
            val area = Path().apply { addPath(line); lineTo(pt(current.lastIndex, 0, days).x, size.height); lineTo(0f, size.height); close() }
            drawPath(area, ink.copy(alpha = 0.3f))
            drawPath(line, ink, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** Biggest category on the left, the next few stacked on the right, sized by share. */
@Composable
private fun Treemap(cats: List<CategorySpend>, total: Long, ink: Color, modifier: Modifier) {
    val first = cats.first()
    val rest = cats.drop(1)
    val share = (first.total.toFloat() / total).coerceIn(0.35f, if (rest.isEmpty()) 1f else 0.75f)
    Row(modifier.clip(RoundedCornerShape(10.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Box(Modifier.weight(share).fillMaxHeight().background(ink).padding(8.dp)) {
            Column {
                Text(first.name ?: "Other", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${first.total * 100 / total}%", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
            }
        }
        if (rest.isNotEmpty()) Column(Modifier.weight(1 - share).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val restTotal = rest.sumOf { it.total }.coerceAtLeast(1)
            rest.forEachIndexed { i, c ->
                Box(Modifier.fillMaxWidth().weight(maxOf(c.total.toFloat() / restTotal, 0.15f)).background(ink.copy(alpha = 0.55f - i * 0.12f)).padding(6.dp)) {
                    Text("${c.total * 100 / total}%", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
    }
}

/** Spent bar with a "Today" tick at where an even spread would be. */
@Composable
private fun PaceStrip(spent: Long, limit: Long, mark: Float) {
    val ink = MaterialTheme.colorScheme.onSurface
    val over = spent > limit
    val fill = if (over) MaterialTheme.colorScheme.error else ink.copy(alpha = 0.25f)
    Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val frac = if (limit <= 0) 0f else (spent.toFloat() / limit).coerceIn(0f, 1f)
        drawRect(fill, Offset(0f, 0f), androidx.compose.ui.geometry.Size(size.width * frac, size.height))
        val x = size.width * mark.coerceIn(0f, 1f)
        drawLine(ink, Offset(x, 0f), Offset(x, size.height), 2.dp.toPx())
    }
    Text("Today", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun BalanceCard(balance: Long?, hidden: Boolean, month: BankFlow, startLabel: String, onToggleHidden: () -> Unit, onEdit: () -> Unit) {
    InsetGroup(Modifier.clickable(onClick = onEdit)) {
        Column(Modifier.padding(start = 18.dp, end = 14.dp, top = 14.dp, bottom = 14.dp)) {
            Text(if (balance == null) "BCA balance" else "Remaining · BCA", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (balance == null) {
                Text("Set your balance", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Text("Type what myBCA shows once. Plutus keeps it up to date from your BCA payments.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                return@Column
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (hidden) "••••••••" else formatAmount(balance), style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onToggleHidden),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (hidden) "Show balance" else "Hide balance", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp), thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
            val start = balance - month.net
            fun mask(v: Long) = if (hidden) "••••" else formatAmount(v)
            StatRow(startLabel, mask(start))
            StatRow("Money in", mask(month.moneyIn))
            StatRow("Used", mask(month.moneyOut), if (start > 0 && !hidden) "${month.moneyOut * 100 / start}%" else null)
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, hint: String? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        hint?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(10.dp)) }
        Text(value, style = MaterialTheme.typography.bodyMedium.amount.copy(fontWeight = FontWeight.SemiBold))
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
                if (limit != null) "${formatAmount(spent)} of ${formatAmount(limit)}" else "${formatAmount(spent)} · no limit",
                style = MaterialTheme.typography.bodySmall.amount, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (limit != null) Column(horizontalAlignment = Alignment.End) {
            val left = limit - spent
            Text(
                formatAmount(kotlin.math.abs(left)), style = MaterialTheme.typography.bodyLarge.amount,
                color = if (left < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Text(if (left < 0) "over" else "left", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Outlined.ArrowForwardIos, null, Modifier.height(13.dp), tint = MaterialTheme.colorScheme.outline)
    }
}

@Composable
private fun Banner(icon: ImageVector, text: String, onClick: () -> Unit, warn: Boolean = true) {
    val bg = if (warn) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    val fg = if (warn) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))
            .background(bg).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = fg)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = fg, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.ArrowForwardIos, null, Modifier.height(13.dp), tint = fg)
    }
}
