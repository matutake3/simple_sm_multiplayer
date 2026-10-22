package jp.simplist.smmultiplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloseFullscreen
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.simplist.smmultiplayer.R
import jp.simplist.smmultiplayer.player.PlaybackSpeeds
import jp.simplist.smmultiplayer.player.PlayerSlotState
import jp.simplist.smmultiplayer.player.ResizeMode
import jp.simplist.smmultiplayer.ui.theme.Accent
import jp.simplist.smmultiplayer.ui.theme.OverlayScrim
import jp.simplist.smmultiplayer.ui.theme.OverlayScrimSoft

/** Skip step for the centre buttons and the double-tap gesture. */
const val SKIP_STEP_MS = 10_000L

/**
 * Per-cell controls overlay, YouTube-style (1.0.2).
 *
 * Through 1.0.1 a cell carried six skip buttons (2 min / 30 s / 5 s each way)
 * around the play button, which covered most of the video in 2x2 and made
 * narrow cells overlap. Now the centre has three buttons only (back 10 s,
 * play/pause, forward 10 s); double-tapping the left or right half skips 5 s
 * and further taps add 5 s each (handled in [PlayerCell]). Larger jumps use
 * the seek bar. Less frequent actions (display size, change / remove video,
 * A-B loop) live in the "more" menu, and the A-B row only appears once the
 * loop is in use.
 *
 * Corners are square (Simplist 0dp rule) and nothing here is permanent: the
 * whole overlay comes and goes with a tap.
 */
@Composable
fun PlayerControls(
    slot: PlayerSlotState,
    isCompact: Boolean,
    onTogglePlay: () -> Unit,
    onSkip: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onPickVideo: () -> Unit,
    onClearVideo: () -> Unit,
    onCycleResizeMode: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    soloAudio: Boolean = false,
    isSoloTarget: Boolean = false,
    onActivateSolo: () -> Unit = {},
    showFocusButton: Boolean = false,
    isFocused: Boolean = false,
    onToggleFocus: () -> Unit = {},
    // A menu (speed / more) is open: the cell must not auto-hide its controls,
    // or the menu vanishes with them after 3 s while the user is still reading.
    onMenuOpenChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // A-B row: opened from the menu, and kept open while a point is set.
    var abRequested by remember(slot.uri) { mutableStateOf(false) }
    val abInUse = slot.loopAMs != null || slot.loopBMs != null
    val showAb = abRequested || abInUse

    Box(modifier = modifier.fillMaxSize().background(OverlayScrimSoft)) {
        // ---- Top row: [speaker] title [speed] [focus] [more] ----
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Solo-audio source marker; tapping it is the one way to move the
            // sound to this cell (a plain tap on the cell no longer does).
            if (soloAudio) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .background(if (isSoloTarget) Accent else OverlayScrim)
                        .clickable(enabled = !isSoloTarget, onClick = onActivateSolo),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isSoloTarget) Icons.AutoMirrored.Filled.VolumeUp
                        else Icons.AutoMirrored.Filled.VolumeOff,
                        contentDescription = stringResource(
                            if (isSoloTarget) R.string.solo_audio_active else R.string.solo_audio_muted,
                        ),
                        tint = if (isSoloTarget) Color.Black else Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = slot.title.orEmpty(),
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            SpeedChip(current = slot.playbackSpeed, onChange = onSetPlaybackSpeed, onMenuOpenChange = onMenuOpenChange)
            Spacer(Modifier.width(4.dp))
            if (showFocusButton) {
                IconButton(onClick = onToggleFocus, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (isFocused) Icons.Filled.CloseFullscreen else Icons.Filled.OpenInFull,
                        stringResource(if (isFocused) R.string.action_unfocus_cell else R.string.action_focus_cell),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            MoreMenu(
                resizeMode = slot.resizeMode,
                abShown = showAb,
                onCycleResizeMode = onCycleResizeMode,
                onPickVideo = onPickVideo,
                onClearVideo = onClearVideo,
                onToggleAb = {
                    if (showAb) {
                        onClearLoop()
                        abRequested = false
                    } else {
                        abRequested = true
                    }
                },
                onMenuOpenChange = onMenuOpenChange,
            )
        }

        // ---- Centre: back 10 s / play / forward 10 s ----
        val playSize: Dp = if (isCompact) 52.dp else 68.dp
        val skipSize: Dp = if (isCompact) 40.dp else 52.dp
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 14.dp else 28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CentreButton(
                icon = Icons.Filled.Replay10,
                description = stringResource(R.string.action_replay_10),
                size = skipSize,
                onClick = { onSkip(-SKIP_STEP_MS) },
            )
            CentreButton(
                icon = if (slot.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                description = stringResource(if (slot.isPlaying) R.string.action_pause else R.string.action_play),
                size = playSize,
                onClick = onTogglePlay,
            )
            CentreButton(
                icon = Icons.Filled.Forward10,
                description = stringResource(R.string.action_forward_10),
                size = skipSize,
                onClick = { onSkip(SKIP_STEP_MS) },
            )
        }

        // ---- Bottom: [A-B row] + time / seek bar ----
        //
        // While the user is dragging the slider, keep the value locally and
        // seek once on release. Seeking on every onValueChange floods
        // ExoPlayer; on multi-GB files late seeks landed after release and
        // made the thumb jump back.
        var dragValue by remember { mutableStateOf<Float?>(null) }
        val displayValue = dragValue ?: slot.positionMs.toFloat().coerceAtLeast(0f)
        val displayLabel = dragValue?.toLong() ?: slot.positionMs

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = if (isCompact) 8.dp else 12.dp, vertical = 6.dp),
        ) {
            if (showAb) {
                ABLoopRow(
                    aMs = slot.loopAMs,
                    bMs = slot.loopBMs,
                    enabled = slot.loopEnabled,
                    compact = isCompact,
                    onSetA = onSetLoopA,
                    onSetB = onSetLoopB,
                    onClear = onClearLoop,
                )
                Spacer(Modifier.size(4.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(displayLabel), color = Color.White, fontSize = 11.sp)
                Slider(
                    value = displayValue,
                    onValueChange = { v -> dragValue = v },
                    onValueChangeFinished = {
                        dragValue?.let { onSeekTo(it.toLong()) }
                        dragValue = null
                    },
                    valueRange = 0f..(slot.durationMs.coerceAtLeast(1L).toFloat()),
                    colors = SliderDefaults.colors(
                        thumbColor = Accent,
                        activeTrackColor = Accent,
                        inactiveTrackColor = Color.White.copy(alpha = 0.4f),
                    ),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                Text(formatTime(slot.durationMs), color = Color.White, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun CentreButton(
    icon: ImageVector,
    description: String,
    size: Dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(size)
            .background(OverlayScrim)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(size * 0.58f))
    }
}

@Composable
private fun MoreMenu(
    resizeMode: Int,
    abShown: Boolean,
    onCycleResizeMode: () -> Unit,
    onPickVideo: () -> Unit,
    onClearVideo: () -> Unit,
    onToggleAb: () -> Unit,
    onMenuOpenChange: (Boolean) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(open) { onMenuOpenChange(open) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Filled.MoreVert, stringResource(R.string.action_more), tint = Color.White, modifier = Modifier.size(20.dp))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_resize_mode)) },
                leadingIcon = { Icon(resizeIcon(resizeMode), null) },
                // Stays open so the user can step through the three sizes.
                onClick = { onCycleResizeMode() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(if (abShown) R.string.action_ab_loop_off else R.string.action_ab_loop)) },
                leadingIcon = { Icon(Icons.Filled.Repeat, null) },
                onClick = { open = false; onToggleAb() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_change_video)) },
                leadingIcon = { Icon(Icons.Filled.SwapHoriz, null) },
                onClick = { open = false; onPickVideo() },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.action_remove_video)) },
                leadingIcon = { Icon(Icons.Filled.Close, null) },
                onClick = { open = false; onClearVideo() },
            )
        }
    }
}

/**
 * A/B loop row: set A, set B, clear. Fixed widths so nothing moves when a
 * point gets set (a widening A chip used to push B out from under the finger,
 * and the next tap cleared A instead).
 */
@Composable
private fun ABLoopRow(
    aMs: Long?,
    bMs: Long?,
    enabled: Boolean,
    compact: Boolean,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onClear: () -> Unit,
) {
    // Compact sizes fit a 2x2 portrait cell (about 200dp wide) with room to spare.
    val chipWidth = if (compact) 54.dp else 76.dp
    val clearWidth = if (compact) 42.dp else 56.dp
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        ABChip(stringResource(R.string.action_loop_set_a), aMs, aMs != null, enabled, chipWidth, compact, onSetA)
        ABChip(stringResource(R.string.action_loop_set_b), bMs, bMs != null, enabled, chipWidth, compact, onSetB)
        ClearChip(enabled = aMs != null || bMs != null, width = clearWidth, compact = compact, onClick = onClear)
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ABChip(
    label: String,
    timeMs: Long?,
    highlight: Boolean,
    active: Boolean,
    width: Dp,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val text = "$label ${if (timeMs != null) formatTime(timeMs) else "--:--"}"
    val bg = when {
        active && highlight -> Accent
        highlight -> Accent.copy(alpha = 0.5f)
        else -> OverlayScrim
    }
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = 32.dp)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (highlight) Color.Black else Color.White,
            fontSize = if (compact) 10.sp else 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
private fun ClearChip(enabled: Boolean, width: Dp, compact: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = 32.dp)
            .background(OverlayScrim)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.action_loop_clear),
            color = Color.White.copy(alpha = if (enabled) 1f else 0.35f),
            fontSize = if (compact) 10.sp else 11.sp,
            maxLines = 1,
        )
    }
}

/** Current speed ("1.0x"); tap for the list of speeds. */
@Composable
private fun SpeedChip(current: Float, onChange: (Float) -> Unit, onMenuOpenChange: (Boolean) -> Unit = {}) {
    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(menuOpen) { onMenuOpenChange(menuOpen) }
    Box {
        Row(
            modifier = Modifier
                .background(OverlayScrim)
                .clickable { menuOpen = true }
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${formatSpeed(current)}x",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            PlaybackSpeeds.forEach { s ->
                DropdownMenuItem(
                    text = { Text("${formatSpeed(s)}x") },
                    onClick = {
                        onChange(s)
                        menuOpen = false
                    },
                )
            }
        }
    }
}

private fun resizeIcon(mode: Int) = when (mode) {
    ResizeMode.ZOOM -> Icons.Filled.Fullscreen
    ResizeMode.FILL -> Icons.Filled.CropFree
    else -> Icons.Filled.AspectRatio
}

private fun formatSpeed(s: Float): String =
    if (s == s.toInt().toFloat()) "${s.toInt()}.0" else s.toString()

internal fun formatTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
