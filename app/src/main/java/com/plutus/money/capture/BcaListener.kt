package com.plutus.money.capture

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.plutus.money.AppGraph
import com.plutus.money.BuildConfig
import com.plutus.money.domain.shouldPrompt
import com.plutus.money.ui.quick.QuickTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.plutus.money.update.Updates
import java.time.Instant

class BcaListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var updateLoop: Job? = null
    private var waitingLoop: Job? = null

    override fun onListenerConnected() {
        ListenerHealth.markConnected(this)
        // Catch up on anything posted while the listener was dead; reposts are ignored by dedup.
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        active.sortedBy { it.postTime }.forEach(::handle)
        waitingLoop?.cancel()
        waitingLoop = scope.launch { runCatching { WaitingCheck.watch(this@BcaListener) }.onFailure { Log.e("Plutus", "waiting reminder failed", it) } }
        // This service already stays alive for capture, so it doubles as the background update checker.
        updateLoop?.cancel()
        updateLoop = scope.launch {
            while (isActive) {
                runCatching { Updates.notifyIfAvailable(this@BcaListener) }
                delay(60 * 60 * 1000L) // Updates throttles the actual network check to every 6 hours
            }
        }
    }

    override fun onListenerDisconnected() {
        updateLoop?.cancel()
        waitingLoop?.cancel()
        ListenerHealth.markDisconnected(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    private fun handle(sbn: StatusBarNotification) {
        if (!isCaptureSource(sbn.packageName, BuildConfig.DEBUG)) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = notificationBody(extras.getCharSequence(Notification.EXTRA_BIG_TEXT), extras.getCharSequence(Notification.EXTRA_TEXT))
        if (text == null && title.isNullOrBlank()) return // group summaries; a title-only alert still goes to the parser
        scope.launch {
            val posted = Instant.ofEpochMilli(sbn.postTime)
            runCatching { AppGraph.ingestor.ingest(sbn.packageName, sbn.key, title, text, posted) }
                .onFailure { Log.e("Plutus", "ingest failed", it) }
                .getOrNull()
                ?.takeIf { shouldPrompt(posted, Instant.now()) }
                ?.let { QuickTag.show(this@BcaListener, it) }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

object ListenerHealth {
    private const val PREFS = "listener"
    private const val CONNECTED = "connected"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun markConnected(ctx: Context) = prefs(ctx).edit().putBoolean(CONNECTED, true).apply()
    fun markDisconnected(ctx: Context) = prefs(ctx).edit().putBoolean(CONNECTED, false).apply()

    fun isGranted(ctx: Context) = ctx.packageName in NotificationManagerCompat.getEnabledListenerPackages(ctx)

    /** Granted but the system unbound us (e.g. MIUI battery saver); capture is paused until rebind. */
    fun isRunning(ctx: Context) = isGranted(ctx) && prefs(ctx).getBoolean(CONNECTED, false)

    fun requestRebind(ctx: Context) {
        if (isGranted(ctx)) NotificationListenerService.requestRebind(ComponentName(ctx, BcaListener::class.java))
    }
}
