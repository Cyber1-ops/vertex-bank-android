package com.vertexbank.app.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.vertexbank.app.R
import com.vertexbank.app.di.ServiceLocator
import com.vertexbank.app.ui.splash.SplashActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Server mode only: keeps the Room cache in sync with the Vertex Bank server every few seconds,
 * even while the app is in the background, so "money received" notifications arrive at once.
 *
 * Android freezes background apps, so a plain coroutine loop would stop; a foreground service
 * (with its small ongoing notification) is the supported way to keep working.
 */
class TransferWatchService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loop: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val session = ServiceLocator.session
        if (!session.isLoggedIn || !session.serverMode) {
            stopSelf()
            return START_NOT_STICKY
        }
        ServiceCompat.startForeground(
            this, ONGOING_ID, ongoingNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        )
        if (loop?.isActive != true) {
            loop = scope.launch {
                while (isActive) {
                    if (!session.isLoggedIn || !session.serverMode) break
                    // RemoteSync.pull() stores the snapshot in Room and calls TransferNotifier
                    // for every new incoming transfer. Network errors: just try again next tick.
                    ServiceLocator.accountRepository().refresh(session.userId)
                    delay(POLL_INTERVAL_MS)
                }
                stopSelf()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun ongoingNotification() =
        NotificationCompat.Builder(this, TransferNotifier.WATCH_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.brand_blue_600))
            .setContentTitle(getString(R.string.watch_title))
            .setContentText(getString(R.string.watch_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 1, Intent(this, SplashActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    companion object {
        private const val ONGOING_ID = 42
        private const val POLL_INTERVAL_MS = 5_000L

        /** Called by MainActivity (app in foreground) when the user is logged in to the server. */
        fun start(context: Context) {
            if (!ServiceLocator.session.serverMode) return
            try {
                ContextCompat.startForegroundService(context, Intent(context, TransferWatchService::class.java))
            } catch (e: IllegalStateException) {
                // Not allowed to start right now (e.g. app already in background): ignore.
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TransferWatchService::class.java))
        }
    }
}
