package com.plutus.money.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val dao = AppGraph.dao
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val categories by remember { dao.categories() }.collectAsState(emptyList())
    var editing by remember { mutableStateOf<Category?>(null) }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Categories") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } }) },
        floatingActionButton = { FloatingActionButton(onClick = { editing = Category(name = "", icon = "other", kind = CategoryKind.EXPENSE) }) { Icon(Icons.Outlined.Add, "Add category") } },
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = 96.dp)) {
            items(categories, key = { it.id }) { c ->
                ListItem(
                    headlineContent = { Text(c.name) },
                    supportingContent = {
                        Text(listOfNotNull(if (c.kind == CategoryKind.EXPENSE) "Spending" else "Income", "Not counted as spending".takeIf { c.excludeFromSpending }).joinToString(" · "))
                    },
                    leadingContent = { CategoryBadge(c.icon) },
                    modifier = Modifier.clickable { editing = c },
                )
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
            title = { Text(if (c.id == 0L) "New category" else "Edit category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(kind == CategoryKind.EXPENSE, { kind = CategoryKind.EXPENSE }, label = { Text("Spending") })
                        FilterChip(kind == CategoryKind.INCOME, { kind = CategoryKind.INCOME }, label = { Text("Income") })
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(pickableIcons) { key ->
                            FilterChip(icon == key, { icon = key }, label = { CategoryBadge(key, size = 28) })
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
                            if (dao.countInCategory(c.id) > 0) Toast.makeText(ctx, "Move its transactions to another category first", Toast.LENGTH_LONG).show()
                            else { dao.deleteCategory(c); editing = null }
                        }
                    }) { Text("Delete") }
                    TextButton(onClick = { editing = null }) { Text("Cancel") }
                }
            },
        )
    }
}
