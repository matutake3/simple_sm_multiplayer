package jp.simplist.smmultiplayer

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.viewModels
import androidx.compose.runtime.mutableLongStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import jp.simplist.smmultiplayer.billing.BillingManager
import jp.simplist.smmultiplayer.ui.PlayerApp
import jp.simplist.smmultiplayer.update.ImmediateUpdateGate
import jp.simplist.smmultiplayer.ui.theme.SimpleSmMultiplayerTheme
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: PlayerViewModel by viewModels()

    /**
     * Bumped on every onResume() and on a verified purchase callback so any
     * Composable observing trial state re-reads from TrialManager. We don't
     * need a Flow because TrialManager.state() is a cheap pure call against
     * SharedPreferences that have already been backed by Auto Backup.
     */
    private val trialTick = mutableLongStateOf(0L)

    private lateinit var billing: BillingManager
    private lateinit var updateGate: ImmediateUpdateGate

    // Android 13+ needs runtime permission for the "update available" notice.
    // Asked once; a refusal is respected (the in-app update still works).
    private val notifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    /**
     * Cached "should-block-volume-keys" flag, refreshed from the ViewModel.
     * Read synchronously inside [dispatchKeyEvent] to decide whether to swallow
     * VOLUME_UP / VOLUME_DOWN events. Set true when either:
     *   - the "音量ボタンを無効化" setting is on, or
     *   - the screen is currently in lock-mode.
     */
    @Volatile
    private var blockVolumeKeys: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Hide status & nav bars; user can swipe from edge to transiently reveal them.
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        billing = BillingManager(this) {
            // Successful purchase → bump tick so PlayerApp re-evaluates state.
            trialTick.longValue = trialTick.longValue + 1
        }
        updateGate = ImmediateUpdateGate(this)
        askNotificationPermissionOnce()

        // Keep blockVolumeKeys in sync with the ViewModel state. Combine of two
        // StateFlows means the latest of either flips the local cache.
        lifecycleScope.launch {
            combine(viewModel.disableVolumeKeys, viewModel.locked) { d, l -> d || l }
                .collect { blockVolumeKeys = it }
        }

        setContent {
            SimpleSmMultiplayerTheme {
                PlayerApp(
                    viewModel = viewModel,
                    billing = billing,
                    trialTick = trialTick,
                    onCloseApp = { finish() },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Every visit, not only the first: a slow payment may have completed
        // while the app sat in recents (see BillingManager).
        if (::billing.isInitialized) billing.connect()
        // Trial state on change only (this runs on every resume). The line
        // says why playback is blocked when the unlock dialog shows.
        val trial = jp.simplist.smmultiplayer.trial.TrialManager.get()
        jp.simplist.smmultiplayer.diagnostic.DiagnosticLogger.get(this).logIfChanged(
            "trial_state", trial.state().name + "/" + trial.canUsePlayback(), "trial_state",
            "state" to trial.state().name.lowercase(), "can_play" to trial.canUsePlayback(),
            "bypass" to trial.isTrialBypass(), "left_h" to trial.remainingHours())
        // Time-based trial state can change while the activity is paused
        // (user crossed the trial boundary). Re-pull on every resume.
        trialTick.longValue = trialTick.longValue + 1
        // A newer version on Play opens Play's full-screen update first.
        updateGate.check()
    }

    private fun askNotificationPermissionOnce() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        ) return
        val prefs = getSharedPreferences(PREFS_APP, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_NOTIF_ASKED, false)) return
        prefs.edit().putBoolean(KEY_NOTIF_ASKED, true).apply()
        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private companion object {
        const val PREFS_APP = "app_state"
        const val KEY_NOTIF_ASKED = "notif_permission_asked"
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (blockVolumeKeys && (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
                event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN)) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onPause() {
        super.onPause()
        // Pause all videos when activity goes to background.
        viewModel.pauseAll()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            WindowInsetsControllerCompat(window, window.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::billing.isInitialized) billing.release()
    }
}
