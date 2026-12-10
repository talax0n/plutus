package com.plutus.money.ui.spending

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.TxnItem
import com.plutus.money.ui.formatAmount
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.launch
import android.content.Intent
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.plutus.money.data.OpenShare
import com.plutus.money.domain.Share
import com.plutus.money.domain.owedByFriend
import com.plutus.money.domain.reminderMessage
import com.plutus.money.ui.Pill
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun OwedScreen(onBack: () -> Unit, onOpenTransaction: (Long) -> Unit) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val rows by remember { dao.owedRows() }.collectAsStateWithLifecycle(emptyList())
    val total by remember { dao.owedTotal() }.collectAsStateWithLifecycle(0L)
    val shares by remember { dao.openShares() }.collectAsStateWithLifecycle(emptyList())
    val debts = owedByFriend(shares.map { Share(it.friend, it.amount, settled = false) })
    var expanded by remember { mutableStateOf<String?>(null) }
    val ctx = LocalContext.current

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(48.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Back") }
            Text("To be paid back", style = MaterialTheme.typography.titleMedium)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatAmount(total), style = MaterialTheme.typography.displaySmall.amount)
                    Text("Friends owe you", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (debts.isEmpty() && rows.isEmpty()) item {
                Text(
                    "Nothing to be paid back. Split a bill from any payment, or turn on “To be paid back” when you lend money.",
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
            }
            if (debts.isNotEmpty()) {
                item { Text("SPLIT BILLS", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 32.dp, top = 8.dp)) }
                item {
                    InsetGroup {
                        debts.forEachIndexed { i, d ->
                            if (i > 0) GroupDivider(start = 16)
                            val mine = shares.filter { it.friend.trim().equals(d.friend, ignoreCase = true) }
                            val open = expanded == d.friend
                            Row(Modifier.fillMaxWidth().clickable { expanded = if (open) null else d.friend }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(d.friend, style = MaterialTheme.typography.bodyLarge)
                                    Text("${d.count} bill${if (d.count > 1) "s" else ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(formatAmount(d.amount), style = MaterialTheme.typography.bodyLarge.amount)
                            }
                            if (open) mine.forEach { sh ->
                                Row(Modifier.fillMaxWidth().clickable { onOpenTransaction(sh.transactionId) }.padding(start = 28.dp, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${what(sh)} · ${day(sh.occurredAt)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                    Text(formatAmount(sh.amount), style = MaterialTheme.typography.bodyMedium.amount)
                                    Spacer(Modifier.width(8.dp))
                                    Pill("Paid", MaterialTheme.colorScheme.primary, Modifier.clickable { scope.launch { dao.settleShare(sh.id, System.currentTimeMillis()) } })
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                                Pill("Remind", MaterialTheme.colorScheme.onSurfaceVariant, Modifier.clickable {
                                    val text = reminderMessage(d.friend, mine.map { Triple(what(it), day(it.occurredAt), formatAmount(it.amount)) }, formatAmount(d.amount))
                                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Remind ${d.friend}"))
                                })
                                Pill("Paid back", MaterialTheme.colorScheme.primary, Modifier.clickable { scope.launch { dao.settleFriend(d.friend, System.currentTimeMillis()) } })
                            }
                        }
                    }
                }
            }
            if (rows.isNotEmpty()) {
                item { Text("LENT", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 32.dp, top = 8.dp)) }
                item {
                    InsetGroup(Modifier.navigationBarsPadding()) {
                        rows.forEachIndexed { i, r ->
                            if (i > 0) GroupDivider(64)
                            TxnItem(r) { onOpenTransaction(r.id) }
                            Row(Modifier.fillMaxWidth().padding(end = 16.dp, bottom = 10.dp), horizontalArrangement = Arrangement.End) {
                                Pill("Paid back", MaterialTheme.colorScheme.primary, Modifier.clickable { scope.launch { dao.setOwedBack(r.id, false) } })
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun what(s: OpenShare) = s.note?.takeIf { it.isNotBlank() }?.substringBefore(" · ") ?: s.categoryName ?: "a payment"
private fun day(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", Locale.US))
