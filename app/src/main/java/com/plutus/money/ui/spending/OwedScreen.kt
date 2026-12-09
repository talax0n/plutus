package com.plutus.money.ui.spending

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
import androidx.compose.runtime.collectAsState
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

@Composable
fun OwedScreen(onBack: () -> Unit, onOpenTransaction: (Long) -> Unit) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val rows by remember { dao.owedRows() }.collectAsState(emptyList())
    val total by remember { dao.owedTotal() }.collectAsState(0L)

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Box(Modifier.fillMaxWidth().statusBarsPadding().height(48.dp), contentAlignment = Alignment.Center) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Back") }
            Text("To be paid back", style = MaterialTheme.typography.titleMedium)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(formatAmount(total), style = MaterialTheme.typography.displaySmall.amount)
                    Text("Friends owe you", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (rows.isEmpty()) item {
                Text(
                    "Nothing to be paid back. When you lend money, turn on “To be paid back” on that transaction.",
                    Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                )
            } else item {
                InsetGroup(Modifier.navigationBarsPadding()) {
                    rows.forEachIndexed { i, r ->
                        if (i > 0) GroupDivider(64)
                        TxnItem(r) { onOpenTransaction(r.id) }
                        Row(Modifier.fillMaxWidth().padding(end = 16.dp, bottom = 10.dp), horizontalArrangement = Arrangement.End) {
                            Text(
                                "Paid back", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                    .clickable { scope.launch { dao.setOwedBack(r.id, false) } }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
