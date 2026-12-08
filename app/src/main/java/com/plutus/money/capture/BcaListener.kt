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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Instant

class BcaListener : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        ListenerHealth.markConnected(this)
        // Catch up on anything posted while the listener was dead; reposts are ignored by dedup.
        val active = runCatching { activeNotifications }.getOrNull().orEmpty()
        active.sortedBy { it.postTime }.forEach(::handle)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) = handle(sbn)

    private fun handle(sbn: StatusBarNotification) {
        if (!isCaptureSource(sbn.packageName, BuildConfig.DEBUG)) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()
        if (text.isNullOrBlank()) return
        scope.launch {
            runCatching { AppGraph.ingestor.ingest(sbn.packageName, sbn.key, title, text, Instant.ofEpochMilli(sbn.postTime)) }
                .onFailure { Log.e("Plutus", "ingest failed", it) }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}

object ListenerHealth {
    private const val PREFS = "listener"
    private const val KEY = "last_connected"

    fun markConnected(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY, System.currentTimeMillis()).apply()

    fun isGranted(ctx: Context) = ctx.packageName in NotificationManagerCompat.getEnabledListenerPackages(ctx)

    fun lastConnected(ctx: Context): Long = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY, 0)

    fun requestRebind(ctx: Context) {
        if (isGranted(ctx)) NotificationListenerService.requestRebind(ComponentName(ctx, BcaListener::class.java))
    }
}
