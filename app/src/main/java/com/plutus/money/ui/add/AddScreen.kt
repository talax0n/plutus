package com.plutus.money.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.room.withTransaction
import com.plutus.money.AppGraph
import com.plutus.money.data.CategoryKind
import com.plutus.money.data.Source
import com.plutus.money.data.Transaction
import com.plutus.money.domain.Direction
import com.plutus.money.ui.CategoryBadge
import com.plutus.money.ui.formatRupiah
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScreen(editId: Long?, fromCaptureId: Long? = null, onDone: () -> Unit) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val zone = ZoneId.systemDefault()

    var loaded by remember { mutableStateOf<Transaction?>(null) }
    var matched by remember { mutableStateOf(false) }
    var direction by rememberSaveable { mutableStateOf(Direction.OUT) }
    var digits by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toEpochDay()) }
    var showDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(editId) {
        val t = editId?.let { dao.transaction(it) } ?: return@LaunchedEffect
        loaded = t
        matched = t.source == Source.MANUAL && dao.capturesFor(t.id).isNotEmpty()
        direction = t.direction; digits = t.amount.toString(); categoryId = t.categoryId; note = t.note.orEmpty()
        date = Instant.ofEpochMilli(t.occurredAt).atZone(zone).toLocalDate().toEpochDay()
    }

    val categories by remember { dao.categories() }.collectAsState(emptyList())
    val kind = if (direction == Direction.OUT) CategoryKind.EXPENSE else CategoryKind.INCOME
    val shown = categories.filter { it.kind == kind || it.id == categoryId }
    val amount = digits.toLongOrNull() ?: 0L
    val captured = loaded?.source == Source.NOTIFICATION

    fun save() = scope.launch {
        val day = LocalDate.ofEpochDay(date)
        val old = loaded
        val occurredAt = when {
            old != null && Instant.ofEpochMilli(old.occurredAt).atZone(zone).toLocalDate() == day -> old.occurredAt
            day == LocalDate.now() -> System.currentTimeMillis()
            else -> day.atTime(LocalTime.NOON).atZone(zone).toInstant().toEpochMilli()
        }
        if (old == null) AppGraph.db.withTransaction {
            dao.insert(Transaction(amount = amount, direction = direction, occurredAt = occurredAt, categoryId = categoryId, note = note.ifBlank { null }, source = Source.MANUAL))
            fromCaptureId?.let { dao.dismissCapture(it) } // the unreadable alert is resolved only once its entry exists
        } else {
            dao.update(old.copy(amount = amount, direction = direction, occurredAt = occurredAt, note = note.ifBlank { null }))
            if (categoryId != old.categoryId) AppGraph.ingestor.setCategory(old.id, categoryId)
        }
        onDone()
    }

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        TopAppBar(
            title = { Text(if (editId == null) "Add transaction" else "Edit transaction") },
            navigationIcon = { IconButton(onClick = onDone) { Icon(Icons.Outlined.Close, "Close") } },
            actions = {
                if (editId != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.DeleteOutline, "Delete") }
            },
        )

        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            listOf(Direction.OUT to "Money out", Direction.IN to "Money in").forEachIndexed { i, (d, label) ->
                SegmentedButton(
                    selected = direction == d,
                    onClick = { if (!captured) { direction = d; categoryId = null } },
                    enabled = !captured || direction == d,
                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                ) { Text(label) }
            }
        }

        Text(
            formatRupiah(amount),
            style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp).amount,
            color = if (amount == 0L) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
        )

        if (captured || matched) {
            Text(
                if (matched) "Matched with a BCA notification" else "Captured from ${if (loaded?.sourceApp == "com.bca") "BCA mobile" else "myBCA"}" +
                    (loaded?.bankCategory?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            if (matched) TextButton(
                onClick = { scope.launch { AppGraph.ingestor.unmatch(editId!!); onDone() } },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            ) { Text("Not the same payment? Split them") }
        }

        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { c ->
                FilterChip(
                    selected = c.id == categoryId,
                    onClick = { categoryId = if (categoryId == c.id) null else c.id },
                    label = { Text(c.name) },
                    leadingIcon = { CategoryBadge(c.icon, size = 22) },
                )
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = note, onValueChange = { note = it.take(80) }, placeholder = { Text("Note (optional)") },
                singleLine = true, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp),
            )
            Spacer(Modifier.size(8.dp))
            AssistChip(
                onClick = { showDate = true },
                label = { Text(LocalDate.ofEpochDay(date).let { if (it == LocalDate.now()) "Today" else it.format(DateTimeFormatter.ofPattern("d MMM", Locale.US)) }) },
                leadingIcon = { Icon(Icons.Outlined.CalendarToday, null, Modifier.size(18.dp)) },
            )
        }

        Spacer(Modifier.weight(1f))
        Keypad(
            onDigit = { d -> if ((digits + d).trimStart('0').length <= 12) digits = (digits + d).trimStart('0') },
            onBackspace = { digits = digits.dropLast(1) },
        )
        Button(
            onClick = { save() },
            enabled = amount > 0,
            modifier = Modifier.fillMaxWidth().padding(16.dp).height(56.dp),
            shape = RoundedCornerShape(16.dp),
        ) { Text(if (editId == null) "Save" else "Save changes") }
    }

    if (showDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate() <= LocalDate.now()
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay() }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this transaction?") },
        text = { Text(if (captured) "It won't be captured again from the same notification." else "This can't be undone.") },
        confirmButton = { TextButton(onClick = { scope.launch { dao.deleteTransaction(editId!!); onDone() } }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

@Composable
private fun Keypad(onDigit: (String) -> Unit, onBackspace: () -> Unit) {
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("000", "0", "⌫"))
    Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    Surface(
                        onClick = { if (key == "⌫") onBackspace() else onDigit(key) },
                        modifier = Modifier.weight(1f).height(56.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (key == "⌫") Icon(Icons.AutoMirrored.Outlined.Backspace, "Delete digit")
                            else Text(key, style = MaterialTheme.typography.titleLarge.amount)
                        }
                    }
                }
            }
        }
    }
}
