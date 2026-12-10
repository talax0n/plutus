package com.plutus.money.capture

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.plutus.money.AppGraph
import com.plutus.money.MainActivity
import com.plutus.money.R
import com.plutus.money.domain.Waiting
import com.plutus.money.domain.waitingDelay
import com.plutus.money.domain.waitingNote
import com.plutus.money.ui.PendingNav
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/**
 * Keeps one quiet "Waiting for your check" notification in step with the payments nobody has tagged.
 * Runs inside the always-on capture service; a change to the waiting list restarts the wait, so
 * answering the pop-up in time means no reminder at all.
 */
object WaitingCheck {
    private const val CHANNEL = "waiting"
    private const val ID = 7002

    suspend fun watch(ctx: Context) {
        val nm = NotificationManagerCompat.from(ctx)
        AppGraph.dao.waiting().collectLatest { rows ->
            if (rows.isEmpty()) { nm.cancel(ID); return@collectLatest }
            delay(waitingDelay(rows.maxOf { it.occurredAt }, System.currentTimeMillis()))
            val note = waitingNote(rows.map { Waiting(it.amount, it.direction, it.note ?: it.categoryName ?: it.bankCategory ?: "Bank notification") }) ?: return@collectLatest
            if (!nm.areNotificationsEnabled()) return@collectLatest
            nm.createNotificationChannel(
                NotificationChannelCompat.Builder(CHANNEL, NotificationManagerCompat.IMPORTANCE_LOW).setName("Payments to check").build(),
            )
            val open = PendingIntent.getActivity(
                ctx, ID, Intent(ctx, MainActivity::class.java).putExtra(PendingNav.EXTRA, "review").addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            val style = NotificationCompat.InboxStyle().also { s -> note.lines.take(6).forEach(s::addLine) }
            if (note.lines.size > 6) style.setSummaryText("+${note.lines.size - 6} more")
            @SuppressLint("MissingPermission") // guarded by areNotificationsEnabled above
            nm.notify(
                ID,
                NotificationCompat.Builder(ctx, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_waiting)
                    .setContentTitle(note.title)
                    .setContentText(note.text)
                    .setStyle(if (note.lines.size > 1) style else null)
                    .setNumber(note.lines.size)
                    .setContentIntent(open)
                    .setOnlyAlertOnce(true)
                    .build(),
            )
        }
    }
}
