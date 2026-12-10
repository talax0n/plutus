package com.plutus.money.ui.categories

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.plutus.money.AppGraph
import com.plutus.money.data.Category
import com.plutus.money.data.CategoryKind
import com.plutus.money.ui.CategoryBadge
import com.plutus.money.ui.pickableIcons
import kotlinx.coroutines.launch

@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val dao = AppGraph.dao
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories by remember { dao.categories() }.collectAsStateWithLifecycle(emptyList())
    var editing by remember { mutableStateOf<Category?>(null) }

    Scaffold(
        topBar = {
            Box(Modifier.fillMaxWidth().statusBarsPadding().height(48.dp), contentAlignment = Alignment.Center) {
                IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Back") }
                Text("Categories", style = MaterialTheme.typography.titleMedium)
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = Category(name = "", icon = "other", kind = CategoryKind.EXPENSE) },
                shape = CircleShape, containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Icon(Icons.Outlined.Add, "Add category") }
        },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding() + 8.dp, bottom = 96.dp)) {
            item {
                InsetGroup {
                    categories.forEachIndexed { i, c ->
                        if (i > 0) GroupDivider(start = 64)
                        Row(Modifier.fillMaxWidth().clickable { editing = c }.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                            CategoryBadge(c.icon)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    listOfNotNull(if (c.kind == CategoryKind.EXPENSE) "Spending" else "Income", "Not counted as spending".takeIf { c.excludeFromSpending }).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    editing?.let { c ->
        var name by remember(c) { mutableStateOf(c.name) }
        var icon by remember(c) { mutableStateOf(c.icon) }
        var kind by remember(c) { mutableStateOf(c.kind) }
        var exclude by remember(c) { mutableStateOf(c.excludeFromSpending) }
        AlertDialog(
            onDismissRequest = { editing = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(if (c.id == 0L) "New category" else "Edit category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(kind == CategoryKind.EXPENSE, { kind = CategoryKind.EXPENSE }, shape = CircleShape, label = { Text("Spending") })
                        FilterChip(kind == CategoryKind.INCOME, { kind = CategoryKind.INCOME }, shape = CircleShape, label = { Text("Income") })
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(pickableIcons) { key ->
                            FilterChip(icon == key, { icon = key }, shape = CircleShape, label = { CategoryBadge(key, size = 28) })
                        }
                    }
                    if (kind == CategoryKind.EXPENSE) Row(Modifier.fillMaxWidth().clickable { exclude = !exclude }, verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(exclude, { exclude = it })
                        Text("Don't count as spending (e.g. moving money between your own accounts)", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    scope.launch { dao.upsertCategory(c.copy(name = name.trim(), icon = icon, kind = kind, excludeFromSpending = exclude && kind == CategoryKind.EXPENSE)) }
                    editing = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    if (c.id != 0L) TextButton(onClick = {
                        scope.launch {
                            if (dao.deleteCategoryIfUnused(c)) editing = null
                            else Toast.makeText(ctx, "Move its transactions to another category first", Toast.LENGTH_LONG).show()
                        }
                    }) { Text("Delete") }
                    TextButton(onClick = { editing = null }) { Text("Cancel") }
                }
            },
        )
    }
}
