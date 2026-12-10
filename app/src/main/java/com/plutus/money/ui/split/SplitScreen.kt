package com.plutus.money.ui.split

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.data.SplitShare
import com.plutus.money.data.Transaction
import com.plutus.money.domain.remainingForMe
import com.plutus.money.domain.splitEqually
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.Segmented
import com.plutus.money.ui.categoryColor
import com.plutus.money.ui.formatAmount
import com.plutus.money.ui.theme.amount
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private class Person(val name: String, amount: Long, val settledAt: Long?) {
    var amount by mutableStateOf(amount)
}

/** Split one payment with friends: equal shares or custom amounts; the owner keeps whatever is left. */
@Composable
fun SplitScreen(txnId: Long, onBack: () -> Unit, onSaved: () -> Unit) {
    val dao = AppGraph.dao
    val scope = rememberCoroutineScope()
    val txn by produceState<Transaction?>(null, txnId) { value = dao.transaction(txnId) }
    val recent by remember { dao.recentFriends() }.collectAsStateWithLifecycle(emptyList())
    val people = remember { mutableStateListOf<Person>() }
    var equal by remember { mutableStateOf(true) }
    var adding by remember { mutableStateOf("") }
    var hadSplit by remember { mutableStateOf(false) }

    LaunchedEffect(txnId) {
        val existing = dao.splitsFor(txnId)
        people.addAll(existing.map { Person(it.friend, it.amount, it.settledAt) })
        hadSplit = existing.isNotEmpty()
        if (existing.map { it.amount }.distinct().size > 1) equal = false
    }

    val t = txn ?: return
    if (equal) splitEqually(t.amount, people.size).let { s -> people.forEach { it.amount = s.friendShare } }
    val mine = remainingForMe(t.amount, people.map { it.amount })
    val valid = people.isNotEmpty() && mine >= 0 && people.all { it.amount > 0 }

    fun add(name: String) {
        val n = name.trim()
        if (n.isEmpty() || people.any { it.name.equals(n, ignoreCase = true) }) return
        people.add(Person(n, 0, null))
        adding = ""
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Box(Modifier.fillMaxWidth().height(52.dp)) {
            IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Back") }
            Text("Split bill", style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.Center))
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                InsetGroup {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.note ?: t.bankCategory ?: "Payment", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "You paid · " + Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", Locale.US)),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(formatAmount(t.amount), style = MaterialTheme.typography.titleLarge.amount)
                    }
                }
            }
            item {
                Segmented(listOf(true to "Split equally", false to "Custom amounts"), equal, { equal = it }, Modifier.padding(horizontal = 16.dp))
            }
            item {
                OutlinedTextField(
                    value = adding, onValueChange = { adding = it.take(30) },
                    placeholder = { Text("Add a friend's name") }, singleLine = true, shape = CircleShape,
                    trailingIcon = { if (adding.isNotBlank()) IconButton(onClick = { add(adding) }) { Icon(Icons.Outlined.Add, "Add") } },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add(adding) }),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                )
            }
            val suggestions = recent.filter { r -> people.none { it.name.equals(r.trim(), ignoreCase = true) } }
            if (suggestions.isNotEmpty()) item {
                LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(suggestions) { name ->
                        Text(
                            "+ $name", style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { add(name) }.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
            item {
                InsetGroup {
                    PersonRow("You", if (mine < 0) "Shares add up to more than you paid" else "Your share", mine, error = mine < 0)
                    people.forEach { p ->
                        GroupDivider(start = 68)
                        PersonRow(
                            p.name, if (p.settledAt != null) "Paid you back" else "Owes you", p.amount,
                            editable = !equal, onAmount = { p.amount = it }, onRemove = { people.remove(p) },
                        )
                    }
                }
            }
            if (people.isEmpty()) item {
                Text(
                    "Add the friends who joined. Plutus works out each share and keeps track of who still owes you.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp), textAlign = TextAlign.Center,
                )
            }
        }
        Column(Modifier.padding(16.dp)) {
            if (people.isNotEmpty() && !equal) Text(
                "Left for you: ${formatAmount(mine)}", style = MaterialTheme.typography.bodySmall,
                color = if (mine < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), textAlign = TextAlign.Center,
            )
            Button(
                onClick = {
                    scope.launch {
                        dao.replaceSplits(t.id, people.map { SplitShare(transactionId = t.id, friend = it.name, amount = it.amount, settledAt = it.settledAt) })
                        onSaved()
                    }
                },
                enabled = valid || (people.isEmpty() && hadSplit),
                shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface),
            ) {
                Text(
                    when (people.size) { 0 -> if (hadSplit) "Remove split" else "Add friends to split"; 1 -> "Split with ${people[0].name}"; else -> "Split with ${people.size} friends" },
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun PersonRow(
    name: String, caption: String, amount: Long, error: Boolean = false,
    editable: Boolean = false, onAmount: (Long) -> Unit = {}, onRemove: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val tint = categoryColor(listOf("food", "transport", "shopping", "entertainment", "transfer", "heart", "bank")[(name.lowercase().hashCode() and 0x7fffffff) % 7])
        Box(Modifier.size(40.dp).clip(CircleShape).background(tint.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Text(name.split(" ").mapNotNull { it.firstOrNull()?.uppercaseChar() }.take(2).joinToString(""), style = MaterialTheme.typography.labelLarge, color = tint)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(caption, style = MaterialTheme.typography.bodySmall, color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (editable) {
            var text by remember(name) { mutableStateOf(if (amount > 0) amount.toString() else "") }
            BasicTextField(
                value = text,
                onValueChange = { s -> text = s.filter(Char::isDigit).take(12); onAmount(text.toLongOrNull() ?: 0) },
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End).merge(MaterialTheme.typography.bodyLarge.amount),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(110.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 12.dp, vertical = 8.dp),
                decorationBox = { inner -> if (text.isEmpty()) Text("0", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End) else inner() },
            )
        } else {
            Text(formatAmount(amount), style = MaterialTheme.typography.bodyLarge.amount.copy(fontWeight = FontWeight.SemiBold), color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        }
        if (onRemove != null) IconButton(onClick = onRemove) { Icon(Icons.Outlined.Close, "Remove $name", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        else Spacer(Modifier.width(8.dp))
    }
}
