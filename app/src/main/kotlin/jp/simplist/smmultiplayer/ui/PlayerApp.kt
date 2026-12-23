package jp.simplist.smmultiplayer.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.widget.Toast
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import jp.simplist.smmultiplayer.PlayerViewModel
import jp.simplist.smmultiplayer.R
import jp.simplist.smmultiplayer.billing.BillingManager
import jp.simplist.smmultiplayer.trial.TrialManager
import jp.simplist.smmultiplayer.ui.theme.PlayerBg
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TOP_BAR_AUTO_HIDE_MS = 5_000L

/** Mutually-exclusive full-screen overlays (Settings / Usage / FAQ). */
private enum class FullScreenOverlay { None, Settings, UsageGuide, Faq }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerApp(
    viewModel: PlayerViewModel,
    billing: BillingManager,
    trialTick: LongState,
    onCloseApp: () -> Unit,
) {
    // Re-evaluate trial entitlement whenever MainActivity bumps the tick
    // (onResume / purchase callback). canUsePlayback() is cheap (SharedPreferences).
    val tick by trialTick
    // Bumped when the free trial runs out while the app stays open, so the
    // check doesn't wait for the next onResume.
    var expiryTick by remember { mutableIntStateOf(0) }
    val canUsePlayback = remember(tick, expiryTick) { TrialManager.get().canUsePlayback() }
    LaunchedEffect(tick, expiryTick) {
        val tm = TrialManager.get()
        if (canUsePlayback && !tm.isTrialBypass() && tm.state() == TrialManager.State.ACTIVE) {
            delay(tm.remainingMillis() + 1_000L)
            expiryTick++
        }
    }

    val slots by viewModel.slots.collectAsStateWithLifecycle()
    val layoutMode by viewModel.layoutMode.collectAsStateWithLifecycle()
    val arrangement by viewModel.arrangement.collectAsStateWithLifecycle()
    val soloAudio by viewModel.soloAudio.collectAsStateWithLifecycle()
    val soloIndex by viewModel.soloIndex.collectAsStateWithLifecycle()
    val syncPlayback by viewModel.syncPlayback.collectAsStateWithLifecycle()
    val showVol by viewModel.showVolumeIndicator.collectAsStateWithLifecycle()
    val showSeek by viewModel.showSeekIndicator.collectAsStateWithLifecycle()
    val ctrlAlways by viewModel.controlsAlwaysVisible.collectAsStateWithLifecycle()
    val fastSeek by viewModel.fastSeek.collectAsStateWithLifecycle()
    val syncSpeed by viewModel.syncSpeed.collectAsStateWithLifecycle()
    val autoLoop by viewModel.autoLoop.collectAsStateWithLifecycle()
    val volumeGesture by viewModel.volumeGesture.collectAsStateWithLifecycle()
    val seekGesture by viewModel.seekGesture.collectAsStateWithLifecycle()
    val disableVolumeKeys by viewModel.disableVolumeKeys.collectAsStateWithLifecycle()
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    val anyPlaying by viewModel.anyPlaying.collectAsStateWithLifecycle()
    // Read-by-value inside long-lived pointerInput coroutines.
    val lockedState by rememberUpdatedState(locked)

    // Full-screen overlay screens (settings / usage / faq) — at most one at a time.
    var fullScreen by remember { mutableStateOf<FullScreenOverlay>(FullScreenOverlay.None) }
    var presetsOpen by remember { mutableStateOf(false) }
    var clearAllConfirmOpen by remember { mutableStateOf(false) }
    // Saveable: the OS may end the process while the picker is open, and the
    // result must still know which cell it was for.
    var pickerForSlot by rememberSaveable { mutableStateOf<Int?>(null) }
    // Cell enlarged to the whole screen via its focus button; null = normal grid.
    var focusedIndex by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(layoutMode, arrangement) { focusedIndex = null }

    // Overlay TopBar — hidden by default; pull down from the top edge to reveal.
    var topBarVisible by remember { mutableStateOf(false) }
    // Bumped on any TopBar interaction to reset the auto-hide timer.
    var interactionTick by remember { mutableIntStateOf(0) }
    val touch: () -> Unit = { interactionTick++ }

    // Held open while the layout picker is showing: choosing among eight
    // diagrams takes longer than the 5 s idle timeout.
    var topBarHold by remember { mutableStateOf(false) }
    // The picker lives inside the bar, so closing the bar also closes it.
    LaunchedEffect(topBarVisible) { if (!topBarVisible) topBarHold = false }
    var topBarHeightPx by remember { mutableIntStateOf(0) }
    val statusBarTop = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val topBarHeightDp = with(LocalDensity.current) { topBarHeightPx.toDp() }
    val gridTopInset by animateDpAsState(
        targetValue = if (topBarVisible && topBarHeightPx > 0) statusBarTop + topBarHeightDp else 0.dp,
        label = "gridTopInset",
    )

    LaunchedEffect(topBarVisible, interactionTick, topBarHold) {
        if (topBarVisible && !topBarHold) {
            delay(TOP_BAR_AUTO_HIDE_MS)
            topBarVisible = false
        }
    }

    // The "swipe-down-from-top" gesture that reveals our TopBar is the same
    // gesture the OS uses to reveal the status bar (BEHAVIOR_SHOW_TRANSIENT_
    // BARS_BY_SWIPE). Re-issue hide() the moment our TopBar opens so the
    // status / navigation bars don't end up sitting on top of it. The same
    // hide() also pulls the right-edge gesture nav strip back out of view.
    val rootView = LocalView.current
    LaunchedEffect(topBarVisible) {
        if (topBarVisible) {
            val window = (rootView.context as? Activity)?.window ?: return@LaunchedEffect
            WindowInsetsControllerCompat(window, rootView)
                .hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Open the picker where the user last picked from, not at "Recent".
    // Seeded from whatever video is already loaded so the first pick after a
    // relaunch also lands in the right folder.
    var lastPickedUri by remember {
        mutableStateOf<Uri?>(slots.firstNotNullOfOrNull { it.uri })
    }
    val openVideoContract = remember { OpenVideoContract() }
    val appContext = LocalContext.current.applicationContext
    val reportScope = androidx.compose.runtime.rememberCoroutineScope()
    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = openVideoContract,
    ) { uris ->
        val target = pickerForSlot
        pickerForSlot = null
        var filled: Set<Int> = emptySet()
        if (uris.isNotEmpty() && target != null) {
            // Several videos picked at once go into several cells.
            filled = viewModel.fillFromPicker(target, uris)
            lastPickedUri = uris.last()
            if (uris.size > 4) {
                Toast.makeText(appContext, R.string.picker_max_four, Toast.LENGTH_SHORT).show()
            }
        }
        // Leaving for the picker pauses everything (MainActivity.onPause).
        // Put back the cells that were playing; newly filled cells stay
        // paused on their first frame like any freshly loaded video.
        viewModel.resumeAfterPicker(exclude = filled)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayerBg)
            // Top-edge swipe-down trigger. Runs in the Initial pass so that we can
            // intercept *only* gestures starting in the top 40dp zone with a clear
            // downward intent — every other gesture flows through to the cells.
            .pointerInput(Unit) {
                val triggerHeightPx = 40.dp.toPx()
                val swipeThresholdPx = 24.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    // Suppress the TopBar pull-down trigger entirely while
                    // the screen is locked.
                    if (lockedState) return@awaitEachGesture
                    if (down.position.y > triggerHeightPx) return@awaitEachGesture
                    val pointerId = down.id
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        if (!change.pressed) break
                        val dy = change.position.y - down.position.y
                        if (dy > swipeThresholdPx) {
                            topBarVisible = true
                            interactionTick++
                            change.consume()
                            break
                        }
                    }
                }
            },
    ) {
        PlayerGrid(
            slots = slots,
            layoutMode = layoutMode,
            viewModel = viewModel,
            showVolumeIndicator = showVol,
            showSeekIndicator = showSeek,
            controlsAlwaysVisible = ctrlAlways,
            volumeGestureEnabled = volumeGesture,
            seekGestureEnabled = seekGesture,
            soloAudio = soloAudio,
            soloIndex = soloIndex,
            arrangement = arrangement,
            focusedIndex = focusedIndex,
            onToggleFocus = { idx -> focusedIndex = if (focusedIndex == idx) null else idx },
            onPickForSlot = { idx ->
                pickerForSlot = idx
                viewModel.rememberPlayingForPicker()
                openVideoContract.initialUri =
                    lastPickedUri ?: slots.firstNotNullOfOrNull { it.uri }
                pickVideoLauncher.launch(arrayOf("video/*"))
            },
            // While the top menu is open the videos move down below it.
            // Overlaying the menu left a strip of video showing above it (the
            // status-bar area in landscape), which looked like a gap.
            modifier = Modifier.fillMaxSize().padding(top = gridTopInset),
        )

        // Lock-mode overlay — declared BEFORE the TopBar's AnimatedVisibility
        // so that the TopBar (when somehow visible) renders above the
        // overlay and is still interactive. We additionally skip the
        // pull-down gesture above when locked, so this is mostly defence
        // in depth.
        if (locked) {
            // Tap toggles the hint so it can be put away; it covered part of a
            // video at the top. Long-press still unlocks.
            var lockHintVisible by remember { mutableStateOf(true) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        // Custom long-press detector with a 1.5 s threshold —
                        // long enough that an accidental finger rest on the
                        // screen does not unlock. (Compose's built-in
                        // detectTapGestures uses ViewConfiguration's
                        // longPressTimeout, ~400-500 ms, which was firing
                        // unintentionally and silently releasing the lock.)
                        // Movement past touch slop also cancels — the user
                        // must press *and hold still*.
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val slop = viewConfiguration.touchSlop
                            // NOTE: inside awaitEachGesture, `withTimeout` is
                            // the AwaitPointerEventScope overload — it throws
                            // PointerEventTimeoutCancellationException (not
                            // the kotlinx TimeoutCancellationException) when
                            // the deadline fires. Catching the wrong type
                            // means the timeout silently propagates and the
                            // unlock branch never runs.
                            var tapped = false
                            val held = try {
                                withTimeout(1_500L) {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes
                                            .firstOrNull { it.id == down.id } ?: return@withTimeout false
                                        if (!change.pressed) {
                                            tapped = true
                                            return@withTimeout false
                                        }
                                        if ((change.position - down.position).getDistance() > slop) {
                                            return@withTimeout false
                                        }
                                        change.consume()
                                    }
                                    @Suppress("UNREACHABLE_CODE") false
                                }
                            } catch (_: PointerEventTimeoutCancellationException) {
                                true
                            }
                            if (held) viewModel.setLocked(false)
                            else if (tapped) lockHintVisible = !lockHintVisible
                        }
                    },
            ) {
                if (lockHintVisible) Box(
                    modifier = Modifier
                        // Top, where the eye goes after locking from the top
                        // menu; at the bottom it went unnoticed.
                        .align(Alignment.TopCenter)
                        .padding(top = 24.dp)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    androidx.compose.foundation.layout.Row(
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = stringResource(jp.simplist.smmultiplayer.R.string.action_lock),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
                        Text(
                            text = stringResource(jp.simplist.smmultiplayer.R.string.action_unlock_hint),
                            color = Color.White,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = topBarVisible,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            // Use *IgnoringVisibility so the offset is constant regardless of
            // whether the system status bar is currently shown, hidden, or in a
            // transient reveal — this keeps the TopBar consistently anchored
            // below the status bar slot across repeated open/close cycles.
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .onSizeChanged { topBarHeightPx = it.height },
        ) {
            TopBar(
                layoutMode = layoutMode,
                soloAudio = soloAudio,
                syncPlayback = syncPlayback,
                isAnyPlaying = anyPlaying,
                onTogglePlayPause = {
                    if (anyPlaying) viewModel.pauseAll() else viewModel.playAll()
                    touch()
                },
                onClearAll = { clearAllConfirmOpen = true; touch() },
                arrangement = arrangement,
                onInteraction = touch,
                onPickerOpenChange = { open -> topBarHold = open; touch() },
                onLayoutChange = { count, arr -> viewModel.setLayout(count, arr); touch() },
                onToggleSolo = { viewModel.toggleSoloAudio(); touch() },
                onToggleSync = { viewModel.toggleSyncPlayback(); touch() },
                onOpenPresets = { presetsOpen = true; touch() },
                onOpenSettings = { fullScreen = FullScreenOverlay.Settings; touch() },
                onLock = {
                    viewModel.setLocked(true)
                    topBarVisible = false
                },
                onClose = { topBarVisible = false },
            )
        }
    }

    // System back walks the overlay stack instead of leaving the app:
    // guide / FAQ -> settings -> player. Without this the back gesture on any
    // full-screen overlay backgrounded the whole activity, and reopening the
    // app landed the user back inside settings.
    BackHandler(enabled = fullScreen != FullScreenOverlay.None) {
        fullScreen = when (fullScreen) {
            FullScreenOverlay.UsageGuide, FullScreenOverlay.Faq -> FullScreenOverlay.Settings
            else -> FullScreenOverlay.None
        }
    }
    // An enlarged cell goes back to the grid before anything else closes.
    BackHandler(enabled = fullScreen == FullScreenOverlay.None && !topBarVisible && focusedIndex != null) {
        focusedIndex = null
    }
    // With the top menu open, back closes the menu first.
    BackHandler(enabled = fullScreen == FullScreenOverlay.None && topBarVisible) {
        topBarVisible = false
    }
    when (fullScreen) {
        FullScreenOverlay.None -> Unit
        FullScreenOverlay.Settings -> SettingsScreen(
            showVolumeIndicator = showVol,
            showSeekIndicator = showSeek,
            controlsAlwaysVisible = ctrlAlways,
            fastSeek = fastSeek,
            syncSpeed = syncSpeed,
            autoLoop = autoLoop,
            volumeGesture = volumeGesture,
            seekGesture = seekGesture,
            disableVolumeKeys = disableVolumeKeys,
            billing = billing,
            trialTick = trialTick,
            onShowVolumeIndicator = { viewModel.setShowVolumeIndicator(it) },
            onShowSeekIndicator = { viewModel.setShowSeekIndicator(it) },
            onControlsAlwaysVisible = { viewModel.setControlsAlwaysVisible(it) },
            onFastSeek = { viewModel.setFastSeek(it) },
            onSyncSpeed = { viewModel.setSyncSpeed(it) },
            onAutoLoop = { viewModel.setAutoLoop(it) },
            onVolumeGesture = { viewModel.setVolumeGesture(it) },
            onSeekGesture = { viewModel.setSeekGesture(it) },
            onDisableVolumeKeys = { viewModel.setDisableVolumeKeys(it) },
            onOpenUsageGuide = { fullScreen = FullScreenOverlay.UsageGuide },
            onOpenFaq = { fullScreen = FullScreenOverlay.Faq },
            onReportIssue = {
                reportScope.launch {
                    jp.simplist.smmultiplayer.diagnostic.ReportSender.share(appContext, viewModel.diagLines())
                }
            },
            onBack = { fullScreen = FullScreenOverlay.None },
        )
        FullScreenOverlay.UsageGuide -> UsageGuideScreen(
            onBack = { fullScreen = FullScreenOverlay.Settings },
        )
        FullScreenOverlay.Faq -> FaqScreen(
            onBack = { fullScreen = FullScreenOverlay.Settings },
        )
    }

    if (clearAllConfirmOpen) {
        ConfirmDialog(
            title = stringResource(R.string.dialog_clear_all_title),
            message = stringResource(R.string.dialog_clear_all_message),
            confirmLabel = stringResource(R.string.action_clear_all),
            onConfirm = {
                viewModel.clearAllVideos()
                clearAllConfirmOpen = false
            },
            onDismiss = { clearAllConfirmOpen = false },
        )
    }

    if (presetsOpen) {
        PresetsDialog(
            viewModel = viewModel,
            onDismiss = { presetsOpen = false },
        )
    }

    // Trial-expired modal. Sits on top of every other overlay so the user
    // cannot interact with playback / settings until they purchase or close
    // the app. The dialog itself is non-cancelable.
    if (!canUsePlayback) {
        LaunchedEffect(Unit) {
            // The trial can run out mid-playback; stop what is playing.
            viewModel.pauseAll()
            jp.simplist.smmultiplayer.diagnostic.DiagnosticLogger.get(appContext).log(
                "unlock_dialog_shown", "trial" to TrialManager.get().state().name.lowercase())
        }
        UnlockDialog(
            billing = billing,
            onCloseApp = onCloseApp,
            // Settings is unreachable behind this modal, so the report button
            // has to live here too: "I paid but it still says expired" is
            // exactly the case we most need a log for.
            onReportIssue = {
                reportScope.launch {
                    jp.simplist.smmultiplayer.diagnostic.ReportSender.share(appContext, viewModel.diagLines())
                }
            },
        )
    }
}

/**
 * OpenDocument that starts in the folder of [initialUri] when one is set.
 * DocumentsUI treats EXTRA_INITIAL_URI as a hint; on providers that ignore it
 * the picker simply opens at its default location, as before.
 */
private class OpenVideoContract : ActivityResultContracts.OpenMultipleDocuments() {
    var initialUri: Uri? = null

    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).apply {
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, folderHintFor(initialUri))
        }
}

private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

/**
 * Where the picker should open.
 *
 * A file picked through a folder (external-storage provider) has a path-like
 * document id, so its parent folder is recoverable and the picker reopens
 * there. A file picked from "Recent" or "Videos" comes back as a media-store
 * document with no folder. DocumentsUI only honours folder hints (verified on
 * OPPO A101OP: a media "videos_root" hint is ignored and the picker opens at
 * Recent), so for those, and for the first pick ever, open the camera folder,
 * which is where videos recorded on the phone live.
 */
private fun folderHintFor(uri: Uri?): Uri {
    val cameraFolder = DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:DCIM/Camera")
    if (uri == null || uri.authority != EXTERNAL_STORAGE_AUTHORITY) return cameraFolder
    val docId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull() ?: return cameraFolder
    val parent = docId.substringBeforeLast('/', missingDelimiterValue = "")
    if (parent.isEmpty()) return cameraFolder
    return DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, parent)
}
