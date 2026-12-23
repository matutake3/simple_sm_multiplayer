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
        // 診断ログ: 起動の印 (前回の終わり方を含む) を最初に残し、未捕捉例外を拾う。
        val diag = jp.simplist.smmultiplayer.diagnostic.DiagnosticLogger.get(this)
        diag.logProcessStart()
        diag.installCrashHandler()
        TrialManager.initialize(this)
        diag.logIfChanged("trial_state", TrialManager.get().state().name + "/" + TrialManager.get().canUsePlayback(),
            "trial_state", "state" to TrialManager.get().state().name.lowercase(),
            "can_play" to TrialManager.get().canUsePlayback(), "bypass" to TrialManager.get().isTrialBypass(),
            "left_h" to TrialManager.get().remainingHours())
        createNotificationChannels()
        // Daily Play check that posts "update available" (1.0.2+).
        UpdateCheckWorker.schedule(this)
    }

    /** Memory pressure while four decoders run: the step before an OS kill. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        jp.simplist.smmultiplayer.diagnostic.DiagnosticLogger.get(this).log(
            "trim_memory", "level" to level,
            "heap_mb" to Runtime.getRuntime().let { (it.totalMemory() - it.freeMemory()) / (1024 * 1024) })
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return
        // Update notices are silent: the daily check runs at whatever hour the
        // WorkManager slot lands on. A channel's importance can't be lowered
        // once created, hence a new id; the old sounding channel is removed.
        nm.deleteNotificationChannel(CHANNEL_UPDATE_LEGACY)
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATE,
                getString(R.string.notif_channel_update),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notif_channel_update_desc)
            },
        )
    }

    companion object {
        const val CHANNEL_UPDATE = "update_silent"
        private const val CHANNEL_UPDATE_LEGACY = "update"
    }
}
