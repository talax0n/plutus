package com.plutus.money.ui.review

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.ui.SectionTitle
import com.plutus.money.ui.TxnItem
import com.plutus.money.ui.dayLabel
import com.plutus.money.ui.formatTime
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReviewScreen(onBack: () -> Unit, onAddManually: (captureId: Long) -> Unit, onOpen: (Long) -> Unit) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val unparsed by remember { dao.needsReview() }.collectAsStateWithLifecycle(emptyList())
    val dups by remember { dao.possibleDuplicates() }.collectAsStateWithLifecycle(emptyList())
    val other by remember { dao.unclassified() }.collectAsStateWithLifecycle(emptyList())
    var showOther by remember { mutableStateOf(false) }
    val waiting by remember { dao.waiting() }.collectAsStateWithLifecycle(emptyList())
    val categories by remember { dao.categories() }.collectAsStateWithLifecycle(emptyList())
    val chosen = remember { mutableStateMapOf<Long, Long>() }
    // A learned bank-category rule already filled some in; those start out ready.
    val picks = waiting.associate { it.id to (chosen[it.id] ?: it.categoryId) }
    fun save(id: Long, categoryId: Long) = scope.launch { AppGraph.ingestor.setCategory(id, categoryId); chosen.remove(id) }

    Scaffold(topBar = {
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(48.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Back") }
            Text("Review", style = MaterialTheme.typography.titleMedium)
        }
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 24.dp)) {
            waitingSection(
                waiting, categories, picks,
                onPick = { id, c -> chosen[id] = c },
                onSave = { row, c -> save(row.id, c) },
                onKeep = { row -> scope.launch { dao.markChecked(listOf(row.id)) } },
                onSaveReady = { picks.forEach { (id, c) -> if (c != null) save(id, c) } },
            )
            if (waiting.isEmpty() && unparsed.isEmpty() && dups.isEmpty() && other.isEmpty()) item {
                Text("All clear. Nothing needs review.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
            }
            if (unparsed.isNotEmpty()) {
                item { SectionTitle("BCA notifications Plutus couldn't read") }
                item {
                    Text(
                        "Their wording didn't match a known format, so nothing was recorded. Add it yourself if it was a real payment.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp),
                    )
                }
                items(unparsed, key = { "n${it.id}" }) { n ->
                    InsetGroup(Modifier.padding(vertical = 6.dp)) {
                        Column(Modifier.padding(16.dp)) {
                            val day = Instant.ofEpochMilli(n.postedAt).atZone(ZoneId.systemDefault()).toLocalDate()
                            Text("${dayLabel(day)} ${formatTime(n.postedAt)} · ${if (n.packageName == "com.bca") "BCA mobile" else if (n.packageName.contains("mybca")) "myBCA" else n.packageName}",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(n.rawText, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { onAddManually(n.id) }, shape = CircleShape) { Text("Add manually") }
                                OutlinedButton(onClick = { scope.launch { dao.dismissCapture(n.id) } }, shape = CircleShape) { Text("Not a payment") }
                            }
                        }
                    }
                }
            }
            if (dups.isNotEmpty()) {
                item { SectionTitle("Possible duplicates") }
                item {
                    Text(
                        "The same app reported the same amount twice within a few minutes. Keep both if you really paid twice.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp),
                    )
                }
                item {
                    InsetGroup {
                        dups.forEachIndexed { i, t ->
                            if (i > 0) GroupDivider(start = 64)
                            TxnItem(t) { onOpen(t.id) }
                            Row(Modifier.padding(start = 64.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = { scope.launch { dao.clearDuplicateFlag(t.id) } }, shape = CircleShape) { Text("Keep, it's real") }
                                OutlinedButton(onClick = { scope.launch { dao.deleteTransaction(t.id) } }, shape = CircleShape) { Text("Delete") }
                            }
                        }
                    }
                }
            }
            if (other.isNotEmpty()) {
                item {
                    SectionTitle("Other BCA notifications") {
                        TextButton(onClick = { showOther = !showOther }) { Text(if (showOther) "Hide" else "Show ${other.size}") }
                    }
                }
                item {
                    Text(
                        "BCA notifications that weren't a payment Plutus recognised, newest first. Codes are hidden. If money came in and it's listed here, send a screenshot so Plutus can learn the format.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp),
                    )
                }
                if (showOther) item {
                    InsetGroup {
                        other.forEachIndexed { i, n ->
                            if (i > 0) GroupDivider(start = 16)
                            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                Text(
                                    (if (n.packageName == "com.bca") "BCA mobile" else "myBCA") + " · " +
                                        java.time.Instant.ofEpochMilli(n.postedAt).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("d MMM HH:mm", java.util.Locale.US)),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(n.rawText.replace("\n", " · "), style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}
