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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.simplist.smmultiplayer.R
import jp.simplist.smmultiplayer.player.PlaybackSpeeds
import jp.simplist.smmultiplayer.player.PlayerSlotState
import jp.simplist.smmultiplayer.player.ResizeMode
import jp.simplist.smmultiplayer.ui.theme.Accent
import jp.simplist.smmultiplayer.ui.theme.OverlayScrim
import jp.simplist.smmultiplayer.ui.theme.OverlayScrimSoft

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
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize().background(OverlayScrimSoft)) {
        // Top bar: title + swap/clear
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = slot.title.orEmpty(),
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            SpeedChip(current = slot.playbackSpeed, onChange = onSetPlaybackSpeed)
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onCycleResizeMode, modifier = Modifier.size(32.dp)) {
                val (icon, desc) = when (slot.resizeMode) {
                    ResizeMode.ZOOM -> Icons.Filled.Fullscreen to "ZOOM"
                    ResizeMode.FILL -> Icons.Filled.CropFree to "FILL"
                    else -> Icons.Filled.AspectRatio to "FIT"
                }
                Icon(icon, desc, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onPickVideo, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Filled.SwapHoriz,
                    stringResource(R.string.action_change_video),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onClearVideo, modifier = Modifier.size(32.dp)) {
                Icon(
                    Icons.Filled.Close,
                    stringResource(R.string.action_remove_video),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Center play/pause
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(if (isCompact) 56.dp else 72.dp)
                .background(OverlayScrim, CircleShape)
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (slot.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(
                    if (slot.isPlaying) R.string.action_pause else R.string.action_play,
                ),
                tint = Color.White,
                modifier = Modifier.size(if (isCompact) 32.dp else 40.dp),
            )
        }

        // Always render all 6 skip buttons; compact mode just uses smaller
        // typography / padding so the 4-screen cell doesn't crowd them out.
        val columnSpacing = if (isCompact) 6.dp else 10.dp
        val edgePadding = if (isCompact) 8.dp else 12.dp
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = edgePadding),
            verticalArrangement = Arrangement.spacedBy(columnSpacing),
        ) {
            SkipButton("2分", forward = false, isCompact = isCompact, onClick = { onSkip(-120_000L) })
            SkipButton("30秒", forward = false, isCompact = isCompact, onClick = { onSkip(-30_000L) })
            SkipButton("5秒", forward = false, isCompact = isCompact, onClick = { onSkip(-5_000L) })
        }
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = edgePadding),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(columnSpacing),
        ) {
            SkipButton("2分", forward = true, isCompact = isCompact, onClick = { onSkip(120_000L) })
            SkipButton("30秒", forward = true, isCompact = isCompact, onClick = { onSkip(30_000L) })
            SkipButton("5秒", forward = true, isCompact = isCompact, onClick = { onSkip(5_000L) })
        }

        // Bottom: time + seekbar.
        //
        // While the user is dragging the slider, we keep the value in a local
        // state and DO NOT call seekTo until they release. Calling seekTo on
        // every onValueChange floods ExoPlayer with seek requests; for large
        // files (multi-GB) those requests queue up and the late ones can land
        // after the user has already released, making the slider jump back to
        // an early-drag position. Single-shot seek on release avoids that.
        var dragValue by remember { mutableStateOf<Float?>(null) }
        val displayValue = dragValue ?: slot.positionMs.toFloat().coerceAtLeast(0f)
        val displayLabel = dragValue?.toLong() ?: slot.positionMs

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
        ) {
            // A/B-loop control row — only shown in non-compact (1/2/3 cell) mode,
            // since 4-cell compact cells are too narrow for it.
            if (!isCompact) {
                ABLoopRow(
                    aMs = slot.loopAMs,
                    bMs = slot.loopBMs,
                    enabled = slot.loopEnabled,
                    onSetA = onSetLoopA,
                    onSetB = onSetLoopB,
                    onClear = onClearLoop,
                )
                Spacer(Modifier.size(4.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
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
private fun SkipButton(
    label: String,
    forward: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
) {
    val fontSize: TextUnit = if (isCompact) 10.sp else 12.sp
    val iconSize: Dp = if (isCompact) 12.dp else 16.dp
    val padH: Dp = if (isCompact) 6.dp else 10.dp
    val padV: Dp = if (isCompact) 3.dp else 6.dp
    val gap: Dp = if (isCompact) 3.dp else 4.dp
    Row(
        modifier = Modifier
            .background(OverlayScrim, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = padH, vertical = padV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!forward) {
            Icon(
                Icons.Filled.FastRewind,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(iconSize),
            )
            Spacer(Modifier.width(gap))
            Text(label, color = Color.White, fontSize = fontSize, fontWeight = FontWeight.Medium)
        } else {
            Text(label, color = Color.White, fontSize = fontSize, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(gap))
            Icon(
                Icons.Filled.FastForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

/**
 * A/B loop control row: set A point, set B point, clear all.
 * Loop activates automatically when both A and B are set with A < B; the
 * "loop active" state is communicated by the chips' accent colour.
 * Only shown above the seekbar in non-compact cells.
 */
@Composable
private fun ABLoopRow(
    aMs: Long?,
    bMs: Long?,
    enabled: Boolean,
    onSetA: () -> Unit,
    onSetB: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ABChip(
            label = stringResource(R.string.action_loop_set_a),
            timeMs = aMs,
            // When the loop is actually active, both chips light up; if A is
            // set but B isn't (or range invalid), only A's "set" colour shows.
            highlight = aMs != null,
            active = enabled,
            onClick = onSetA,
        )
        ABChip(
            label = stringResource(R.string.action_loop_set_b),
            timeMs = bMs,
            highlight = bMs != null,
            active = enabled,
            onClick = onSetB,
        )
        // Clear button sits immediately to the right of A/B for discoverability.
        // Only render once something is actually set.
        if (aMs != null || bMs != null) {
            ClearChip(onClick = onClear)
        }
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ABChip(
    label: String,
    timeMs: Long?,
    highlight: Boolean,
    active: Boolean,
    onClick: () -> Unit,
) {
    val text = if (timeMs != null) "$label ${formatTime(timeMs)}" else label
    // Active loop → vivid accent. Set-but-loop-inactive → dim accent. Unset → scrim.
    val bg = when {
        active && highlight -> Accent
        highlight -> Accent.copy(alpha = 0.5f)
        else -> OverlayScrim
    }
    val textColor = if (highlight) Color.Black else Color.White
    Row(
        modifier = Modifier
            .background(bg, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ClearChip(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .background(OverlayScrim, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 3.dp),
    ) {
        Text(
            text = stringResource(R.string.action_loop_clear),
            color = Color.White,
            fontSize = 10.sp,
        )
    }
}

/**
 * Compact tappable label that shows the current playback speed (e.g. "1.0x")
 * and pops a menu of choices. Anchored in the controls' top-row, beside the
 * resize-mode button.
 */
@Composable
private fun SpeedChip(current: Float, onChange: (Float) -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .background(OverlayScrim, RoundedCornerShape(6.dp))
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
        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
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
