package jp.simplist.smmultiplayer.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.android.play.core.ktx.requestAppUpdateInfo
import jp.simplist.smmultiplayer.App
import jp.simplist.smmultiplayer.R
import java.util.concurrent.TimeUnit

/**
 * Daily background check against Google Play for a newer version of this
 * app. When one exists, posts an "update available" notification that opens
 * the Play Store listing.
 *
 * Ported from Simple Volume (1.3.5), where a shipped build had a trial bug
 * and there was no way to tell installed copies to update. Multi Player gets
 * the same channel from 1.0.2 so a future fix can reach users who never
 * open Play.
 *
 * Talks to the Play Store app over IPC; the app itself still has no INTERNET
 * permission and sends nothing anywhere.
 */
class UpdateCheckWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // A payment that completed while the app was closed must reach the app
        // within three days, or Play refunds it (see BillingManager).
        runCatching { jp.simplist.smmultiplayer.billing.BillingManager.syncInBackground(applicationContext) }
        val info = try {
            AppUpdateManagerFactory.create(applicationContext).requestAppUpdateInfo()
        } catch (_: Exception) {
            // No Play Store, Play not signed in, sideloaded build, etc.
            // Retry on the next period rather than back off: the condition
            // is environmental, not transient.
            return Result.success()
        }
        if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
            postNotification(applicationContext, info.availableVersionCode())
        }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "update_check"
        private const val NOTIF_ID = 1003
        private const val REQ_TAP = 20

        /** Idempotent: safe to call on every process start. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(1, TimeUnit.DAYS)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        private fun postNotification(ctx: Context, availableVersionCode: Int) {
            val nm = NotificationManagerCompat.from(ctx)
            if (!nm.areNotificationsEnabled()) return
            val store = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=${ctx.packageName}"),
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            val tap = PendingIntent.getActivity(
                ctx,
                REQ_TAP,
                store,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val body = ctx.getString(R.string.notif_update_available_body)
            val notif = NotificationCompat.Builder(ctx, App.CHANNEL_UPDATE)
                .setSmallIcon(R.drawable.ic_stat_update)
                .setContentTitle(ctx.getString(R.string.notif_update_available_title))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(tap)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOnlyAlertOnce(true)
                .build()
            try {
                // Same id every time: a newer available version replaces the
                // previous notice rather than stacking.
                nm.notify(NOTIF_ID, notif)
            } catch (_: SecurityException) {
            }
        }
    }
}
