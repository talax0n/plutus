package com.plutus.money.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.plutus.money.BuildConfig
import com.plutus.money.MainActivity
import com.plutus.money.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Release(val version: String, val notes: String, val apkUrl: String, val pageUrl: String)

private fun parts(v: String): List<Int>? = v.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }

/** True when [candidate] (a tag like "v1.10.0") is a higher version than [current]; unparseable tags never are. */
fun isNewer(candidate: String, current: String): Boolean {
    val a = parts(candidate) ?: return false
    val b = parts(current) ?: return false
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}

/** GitHub "latest release" JSON → [Release]; null unless it carries an .apk asset. */
fun parseRelease(json: String): Release? = runCatching {
    val o = JSONObject(json)
    val assets = o.getJSONArray("assets")
    val apk = (0 until assets.length()).map { assets.getJSONObject(it) }.firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
    Release(
        version = o.getString("tag_name").removePrefix("v"),
        notes = o.optString("body"),
        apkUrl = apk.getString("browser_download_url"),
        pageUrl = o.getString("html_url"),
    )
}.getOrNull()

/** Notify about [release] once per version, and never about a version the user skipped. */
fun shouldNotify(release: Release?, notified: String?, skipped: String?): Boolean =
    release != null && release.version != notified && release.version != skipped

/**
 * The app's only network use: one GET to GitHub's public "latest release" endpoint, at most every [INTERVAL_MS].
 * Nothing about the user or their data is sent. Turned off with the Settings switch.
 */
object Updates {
    private const val LATEST = "https://api.github.com/repos/talax0n/plutus/releases/latest"
    private const val INTERVAL_MS = 6 * 60 * 60 * 1000L
    private const val PREFS = "updates"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun enabled(ctx: Context) = prefs(ctx).getBoolean("enabled", true)
    fun setEnabled(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("enabled", on).apply()
    fun skip(ctx: Context, version: String) = prefs(ctx).edit().putString("skipped", version).apply()

    /** Set when the user taps the update notification, so Overview opens the update dialog. */
    val openRequested = MutableStateFlow(false)

    /** Background path: posts one notification per new version. Called from the always-running capture service. */
    suspend fun notifyIfAvailable(ctx: Context) {
        val p = prefs(ctx)
        val release = available(ctx, BuildConfig.VERSION_NAME)
        if (!shouldNotify(release, p.getString("notified", null), p.getString("skipped", null))) return
        val nm = NotificationManagerCompat.from(ctx)
        if (!nm.areNotificationsEnabled()) return // asked again on next check once allowed
        nm.createNotificationChannel(NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_DEFAULT).setName("App updates").build())
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).putExtra(EXTRA_OPEN_UPDATE, true).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_update)
            .setContentTitle("Plutus ${release!!.version} is available")
            .setContentText(release.notes.lineSequence().firstOrNull { it.isNotBlank() } ?: "Tap to update")
            .setStyle(NotificationCompat.BigTextStyle().bigText(release.notes.ifBlank { "Tap to update" }))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        @android.annotation.SuppressLint("MissingPermission") // guarded by areNotificationsEnabled above
        nm.notify(NOTIFICATION_ID, n)
        p.edit().putString("notified", release.version).apply()
    }

    const val EXTRA_OPEN_UPDATE = "openUpdate"
    private const val CHANNEL = "updates"
    private const val NOTIFICATION_ID = 7001

    /** A release newer than [current] that the user hasn't dismissed, or null. [force] ignores the interval, the switch and the dismissal. */
    suspend fun available(ctx: Context, current: String, force: Boolean = false): Release? = withContext(Dispatchers.IO) {
        val p = prefs(ctx)
        if (!force && !enabled(ctx)) return@withContext null
        val stale = System.currentTimeMillis() - p.getLong("checkedAt", 0) > INTERVAL_MS
        if (force || stale) fetch()?.let { p.edit().putString("latest", it).putLong("checkedAt", System.currentTimeMillis()).apply() }
        val release = p.getString("latest", null)?.let(::parseRelease) ?: return@withContext null
        release.takeIf { isNewer(it.version, current) && (force || it.version != p.getString("skipped", null)) }
    }

    private fun fetch(): String? = runCatching {
        (URL(LATEST).openConnection() as HttpURLConnection).run {
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", "Plutus-Android")
            try { if (responseCode == 200) inputStream.bufferedReader().readText() else null } finally { disconnect() }
        }
    }.getOrNull()
}
