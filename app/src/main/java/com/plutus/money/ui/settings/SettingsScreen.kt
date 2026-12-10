package com.plutus.money.ui.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.LaunchedEffect
import com.plutus.money.update.InstallState
import androidx.compose.material3.Switch
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SystemUpdate
import com.plutus.money.update.Updates
import com.plutus.money.update.Installer
import com.plutus.money.BuildConfig
import com.plutus.money.ui.quick.QuickTag
import androidx.compose.material.icons.outlined.Layers
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import com.plutus.money.ui.GroupDivider
import com.plutus.money.ui.InsetGroup
import com.plutus.money.ui.LargeTitle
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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

fun openPopupPermission(ctx: Context) = ctx.startActivity(
    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
)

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
    val popup = remember(resumes) { QuickTag.canShow(ctx) }
    val reviewCount by remember { AppGraph.dao.reviewCount() }.collectAsStateWithLifecycle(0)
    val startImport = rememberBackupImport()

    fun toast(msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
    val install by Installer.state.collectAsStateWithLifecycle()
    LaunchedEffect(install) { (install as? InstallState.Failed)?.let { toast(it.message) } }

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

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 24.dp)) {
        LargeTitle("Settings")

        GroupHeader("Auto-capture")
        InsetGroup {
            Item(
                Icons.Outlined.NotificationsActive, Color(0xFFFF3B30), "Notification access",
                when { !granted -> "Off · Plutus can't see BCA notifications"; !running -> "Granted, but stopped by the system · open Plutus again or tap to re-enable"; else -> "On · capturing myBCA and BCA mobile" },
                warn = !running,
            ) { openNotificationAccess(ctx) }
            GroupDivider(start = 56)
            Item(
                Icons.Outlined.Layers, Color(0xFF0A84FF), "Ask after each payment",
                if (popup) "On · a sheet pops up over any app to tag each new BCA payment" else "Off · tap, find Plutus, allow \"Display over other apps\"",
                warn = !popup,
            ) { openPopupPermission(ctx) }
            GroupDivider(start = 56)
            Item(Icons.Outlined.BatteryAlert, Color(0xFF34C759), "Autostart & battery", "Allow autostart and set battery to \"No restrictions\" so Xiaomi doesn't stop capture") { openAutostart(ctx) }
            GroupDivider(start = 56)
            Item(Icons.Outlined.ReportProblem, Color(0xFFFF9500), "Review", if (reviewCount == 0) "Nothing to review" else "$reviewCount item(s) need a look", warn = reviewCount > 0, onClick = onReview)
        }

        GroupHeader("Data")
        InsetGroup {
            Item(Icons.Outlined.Category, Color(0xFF5E5CE6), "Categories", "Add, rename or remove categories", onClick = onCategories)
            GroupDivider(start = 56)
            Item(Icons.Outlined.Upload, Color(0xFF0A84FF), "Export backup", "Save everything to a file you choose") { exporter.launch("plutus-backup-${LocalDate.now()}.json") }
            GroupDivider(start = 56)
            Item(Icons.Outlined.Download, Color(0xFF8E8E93), "Import backup", "Replace all data with a backup file") { startImport() }
        }

        GroupHeader("Updates")
        InsetGroup {
            var auto by remember { mutableStateOf(Updates.enabled(ctx)) }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFF30D158)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.SystemUpdate, null, Modifier.size(18.dp), tint = Color.White)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Check for updates", style = MaterialTheme.typography.bodyLarge)
                    Text("Asks GitHub for the latest release every few hours. Nothing else leaves your phone.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(auto, { auto = it; Updates.setEnabled(ctx, it) })
            }
            GroupDivider(start = 56)
            Item(Icons.Outlined.Info, Color(0xFF8E8E93), "Version ${BuildConfig.VERSION_NAME}", "Tap to check now") {
                scope.launch {
                    val r = Updates.available(ctx, BuildConfig.VERSION_NAME, force = true)
                    if (r == null) toast("You're on the latest version") else { toast("Updating to ${r.version}"); Installer.start(ctx, r) }
                }
            }
        }
    }
}

@Composable
private fun GroupHeader(text: String) {
    Text(text.uppercase(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 24.dp, bottom = 6.dp))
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
            onDismissRequest = { pendingImport = null }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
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
        AlertDialog(onDismissRequest = { importError = null }, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh, title = { Text("Can't import") }, text = { Text(it) },
            confirmButton = { TextButton(onClick = { importError = null }) { Text("OK") } })
    }
    return { importer.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }
}

@Composable
private fun Item(icon: ImageVector, tint: Color, title: String, subtitle: String, warn: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(7.dp)).background(tint), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(18.dp), tint = Color.White)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
