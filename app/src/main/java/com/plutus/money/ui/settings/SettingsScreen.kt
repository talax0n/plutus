package com.plutus.money.ui.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryAlert
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.plutus.money.AppGraph
import com.plutus.money.capture.ListenerHealth
import com.plutus.money.data.BackupData
import com.plutus.money.data.DecodeResult
import com.plutus.money.data.decodeBackup
import com.plutus.money.data.encodeBackup
import com.plutus.money.data.replaceAll
import com.plutus.money.data.snapshot
import com.plutus.money.ui.SectionTitle
import com.plutus.money.ui.rememberResumeCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate

fun openNotificationAccess(ctx: Context) =
    ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

/** Xiaomi's autostart screen if present, else this app's system info page (battery: "No restrictions"). */
fun openAutostart(ctx: Context) {
    val miui = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
    runCatching { ctx.startActivity(miui.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { openAppInfo(ctx) }
}

fun openAppInfo(ctx: Context) = ctx.startActivity(
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
)

@Composable
fun SettingsScreen(padding: PaddingValues, onCategories: () -> Unit, onReview: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val resumes = rememberResumeCount()
    val granted = remember(resumes) { ListenerHealth.isGranted(ctx) }
    val running = remember(resumes) { ListenerHealth.isRunning(ctx) }
    val reviewCount by remember { AppGraph.dao.reviewCount() }.collectAsState(0)
    val startImport = rememberBackupImport()

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val data = AppGraph.db.snapshot()
                    ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(encodeBackup(data, Instant.now()).toByteArray()) }
                    data.transactions.size
                }
            }
            toast(result.fold({ "Exported $it transactions" }, { "Export failed: ${it.message}" }))
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding())) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 20.dp, top = 16.dp))

        SectionTitle("Auto-capture")
        Item(
            Icons.Outlined.NotificationsActive, "Notification access",
            when { !granted -> "Off · Plutus can't see BCA notifications"; !running -> "Granted, but stopped by the system · open Plutus again or tap to re-enable"; else -> "On · capturing myBCA and BCA mobile" },
            warn = !running,
        ) { openNotificationAccess(ctx) }
        Item(Icons.Outlined.BatteryAlert, "Autostart & battery", "Allow autostart and set battery to \"No restrictions\" so Xiaomi doesn't stop capture") { openAutostart(ctx) }
        Item(Icons.Outlined.ReportProblem, "Review", if (reviewCount == 0) "Nothing to review" else "$reviewCount item(s) need a look", warn = reviewCount > 0, onClick = onReview)

        SectionTitle("Data")
        Item(Icons.Outlined.Category, "Categories", "Add, rename or remove categories", onClick = onCategories)
        Item(Icons.Outlined.Upload, "Export backup", "Save everything to a file you choose") { exporter.launch("plutus-backup-${LocalDate.now()}.json") }
        Item(Icons.Outlined.Download, "Import backup", "Replace all data with a backup file") { startImport() }
    }

}

/** Returns a launcher that picks a backup file, confirms, and replaces all data. Hosts its own dialogs. */
@Composable
fun rememberBackupImport(): () -> Unit {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingImport by remember { mutableStateOf<BackupData?>(null) }
    var importError by remember { mutableStateOf<String?>(null) }
    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            val text = runCatching { withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } } }
            when (val r = text.fold({ decodeBackup(it) }, { DecodeResult.Error("Couldn't read the file: ${it.message}") })) {
                is DecodeResult.Ok -> pendingImport = r.data
                is DecodeResult.Error -> importError = r.message
            }
        }
    }

    pendingImport?.let { data ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Replace all data?") },
            text = { Text("This backup has ${data.transactions.size} transactions, ${data.categories.size} categories and ${data.budgets.size} budgets. Everything currently in Plutus will be replaced.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingImport = null
                    scope.launch {
                        val r = runCatching { AppGraph.db.replaceAll(data) }
                        toast(r.fold({ "Imported ${data.transactions.size} transactions" }, { "Import failed, nothing changed: ${it.message}" }))
                    }
                }) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text("Cancel") } },
        )
    }
    importError?.let {
        AlertDialog(onDismissRequest = { importError = null }, title = { Text("Can't import") }, text = { Text(it) },
            confirmButton = { TextButton(onClick = { importError = null }) { Text("OK") } })
    }
    return { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
}

@Composable
private fun Item(icon: ImageVector, title: String, subtitle: String, warn: Boolean = false, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle, color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant) },
        leadingContent = { Icon(icon, null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 4.dp),
    )
}
