package com.vertexbank.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.vertexbank.app.R
import com.vertexbank.app.data.repository.IncomingTransfer
import com.vertexbank.app.di.ServiceLocator
import com.vertexbank.app.ui.splash.SplashActivity
import com.vertexbank.app.util.Event
import com.vertexbank.app.util.Format

/**
 * Shows "money received" notifications. Called by RemoteSync whenever a sync with the server
 * finds transfers that other customers sent to this user.
 */
object TransferNotifier {

    private const val CHANNEL_ID = "incoming_transfers"
    private const val SUMMARY_ID = 1

    /** Also shown inside the app as a snackbar (MainActivity observes it). */
    private val _latest = MutableLiveData<Event<String>>()
    val latest: LiveData<Event<String>> = _latest

    /** Notification channel (Android 8+). Created once in VertexBankApp. */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_HIGH // heads-up banner
        ).apply { description = context.getString(R.string.notif_channel_description) }
        // Quiet channel for the ongoing "watching for transfers" notification of the service.
        val watch = NotificationChannel(
            WATCH_CHANNEL_ID,
            context.getString(R.string.watch_channel_name),
            NotificationManager.IMPORTANCE_MIN
        )
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(channel, watch))
    }

    const val WATCH_CHANNEL_ID = "transfer_watch"

    fun publish(transfers: List<IncomingTransfer>) {
        if (transfers.isEmpty()) return
        val context = ServiceLocator.appContext

        val inAppText = if (transfers.size == 1) {
            val t = transfers.first()
            context.getString(R.string.notif_received_title, Format.money(t.amount, t.currency)) +
                " " + context.getString(R.string.notif_received_from, t.fromName)
        } else {
            context.getString(R.string.notif_received_many, transfers.size)
        }
        _latest.postValue(Event(inAppText)) // postValue: called from a background coroutine

        if (!canNotify(context)) return
        val manager = NotificationManagerCompat.from(context)
        val tapIntent = PendingIntent.getActivity(
            context, 0,
            Intent(context, SplashActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        transfers.takeLast(3).forEach { t ->
            val body = buildString {
                append(context.getString(R.string.notif_received_from, t.fromName))
                if (!t.description.isNullOrBlank()) append("\n").append(t.description)
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(ContextCompat.getColor(context, R.color.brand_blue_600))
                .setContentTitle(context.getString(R.string.notif_received_title, Format.money(t.amount, t.currency)))
                .setContentText(context.getString(R.string.notif_received_from, t.fromName))
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(tapIntent)
                .build()
            notifySafely(manager, (t.transactionId % Int.MAX_VALUE).toInt() + SUMMARY_ID + 1, notification)
        }
        if (transfers.size > 3) {
            val summary = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(inAppText)
                .setAutoCancel(true)
                .setContentIntent(tapIntent)
                .build()
            notifySafely(manager, SUMMARY_ID, summary)
        }
    }

    /** Android 13+ needs the POST_NOTIFICATIONS permission (asked in MainActivity). */
    private fun canNotify(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun notifySafely(manager: NotificationManagerCompat, id: Int, n: android.app.Notification) {
        try {
            manager.notify(id, n)
        } catch (e: SecurityException) {
            // permission revoked between the check and the call – ignore, the snackbar still shows
        }
    }
}
