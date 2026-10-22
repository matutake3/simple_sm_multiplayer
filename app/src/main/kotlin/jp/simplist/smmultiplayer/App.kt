package jp.simplist.smmultiplayer

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import jp.simplist.smmultiplayer.trial.TrialManager
import jp.simplist.smmultiplayer.update.UpdateCheckWorker

class App : Application() {

    override fun onCreate() {
        super.onCreate()
        TrialManager.initialize(this)
        createNotificationChannels()
        // Daily Play check that posts "update available" (1.0.2+).
        UpdateCheckWorker.schedule(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATE,
                getString(R.string.notif_channel_update),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = getString(R.string.notif_channel_update_desc)
            },
        )
    }

    companion object {
        const val CHANNEL_UPDATE = "update"
    }
}
