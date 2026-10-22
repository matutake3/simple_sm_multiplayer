package jp.simplist.smmultiplayer.ui

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.simplist.smmultiplayer.R
import jp.simplist.smmultiplayer.data.Arrangement as LayoutArrangement
import jp.simplist.smmultiplayer.ui.theme.Accent
import jp.simplist.smmultiplayer.ui.theme.OverlayScrim
import jp.simplist.smmultiplayer.ui.theme.PlayerEmptyBg

/**
 * The swipe-down top menu.
 *
 * Every button is an icon with a short label under it, in both orientations.
 * Through 1.0.1 portrait showed icons only (labels needed 600dp of width), and
 * "sync off" as a broken-chain icon meant nothing without its label.
 *
 * Corners are square on purpose: the Simplist series uses 0dp everywhere.
 */
@Composable
fun TopBar(
    layoutMode: Int,
    soloAudio: Boolean,
    syncPlayback: Boolean,
    isAnyPlaying: Boolean,
    onTogglePlayPause: () -> Unit,
    onClearAll: () -> Unit,
    onLayoutChange: (count: Int, arrangement: Int) -> Unit,
    onToggleSolo: () -> Unit,
    onToggleSync: () -> Unit,
    onOpenPresets: () -> Unit,
    onOpenSettings: () -> Unit,
    onLock: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    arrangement: Int = LayoutArrangement.AUTO,
    onInteraction: () -> Unit = {},
    onPickerOpenChange: (Boolean) -> Unit = {},
) {
    val configuration = LocalConfiguration.current
    val isPortrait = configuration.orientation == Configuration.ORIENTATION_PORTRAIT
    // Portrait: buttons share the full width. Landscape: fixed width, centred.
    val buttonWidth: Dp? = if (isPortrait) null else 76.dp
    val labelSize = if (isPortrait) 9.sp else 11.sp
    var layoutPickerOpen by remember { mutableStateOf(false) }
    val currentArr = LayoutArrangement.resolve(arrangement, layoutMode, isPortrait)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(PlayerEmptyBg)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BarButton(
                icon = if (isAnyPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                label = stringResource(if (isAnyPlaying) R.string.bar_pause_all else R.string.bar_play_all),
                width = buttonWidth, labelSize = labelSize,
                onClick = onTogglePlayPause,
            )
            BarButton(
                icon = Icons.Filled.DeleteSweep,
                label = stringResource(R.string.bar_clear_all),
                width = buttonWidth, labelSize = labelSize,
                onClick = onClearAll,
            )
            BarButton(
                diagram = { c -> LayoutDiagram(layoutMode, currentArr, 22.dp, 16.dp, c) },
                label = stringResource(R.string.bar_layout),
                width = buttonWidth, labelSize = labelSize,
                highlight = layoutPickerOpen,
                onClick = {
                    layoutPickerOpen = !layoutPickerOpen
                    onPickerOpenChange(layoutPickerOpen)
                },
            )
            BarButton(
                icon = Icons.Filled.Sync,
                label = stringResource(R.string.bar_sync),
                width = buttonWidth, labelSize = labelSize,
                highlight = syncPlayback,
                onClick = onToggleSync,
            )
            BarButton(
                icon = Icons.Filled.Headphones,
                label = stringResource(R.string.bar_solo),
                width = buttonWidth, labelSize = labelSize,
                highlight = soloAudio,
                onClick = onToggleSolo,
            )
            BarButton(
                icon = Icons.Filled.Bookmarks,
                label = stringResource(R.string.bar_presets),
                width = buttonWidth, labelSize = labelSize,
                onClick = onOpenPresets,
            )
            BarButton(
                icon = Icons.Filled.Lock,
                label = stringResource(R.string.bar_lock),
                width = buttonWidth, labelSize = labelSize,
                onClick = onLock,
            )
            BarButton(
                icon = Icons.Filled.Settings,
                label = stringResource(R.string.bar_settings),
                width = buttonWidth, labelSize = labelSize,
                onClick = onOpenSettings,
            )
        }

        if (layoutPickerOpen) {
            LayoutPickerRow(
                layoutMode = layoutMode,
                currentArr = currentArr,
                tileWidth = buttonWidth,
                onPick = { count, arr ->
                    onLayoutChange(count, arr)
                    layoutPickerOpen = false
                    onPickerOpenChange(false)
                },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .clickable(onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = stringResource(R.string.action_close),
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RowScope.BarButton(
    label: String,
    width: Dp?,
    labelSize: TextUnit,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    diagram: (@Composable (Color) -> Unit)? = null,
    highlight: Boolean = false,
) {
    val fg = if (highlight) Color.Black else Color.White
    Column(
        modifier = (if (width != null) Modifier.width(width) else Modifier.weight(1f))
            .height(52.dp)
            .background(if (highlight) Accent else OverlayScrim)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(Modifier.height(20.dp), contentAlignment = Alignment.Center) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
            } else {
                diagram?.invoke(fg)
            }
        }
        Text(
            text = label,
            color = fg,
            fontSize = labelSize,
            fontWeight = FontWeight.Medium,
            // Tight tracking so 5-character Japanese labels ("プリセット")
            // fit the narrow portrait columns without clipping.
            letterSpacing = (-0.4).sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Clip,
        )
    }
}

/** The eight layouts the picker offers, in display order. */
private val LayoutChoices: List<Pair<Int, Int>> = listOf(
    1 to LayoutArrangement.AUTO,
    2 to LayoutArrangement.COLUMNS,
    2 to LayoutArrangement.ROWS,
    3 to LayoutArrangement.COLUMNS,
    3 to LayoutArrangement.ROWS,
    4 to LayoutArrangement.GRID,
    4 to LayoutArrangement.COLUMNS,
    4 to LayoutArrangement.ROWS,
)

@Composable
private fun LayoutPickerRow(
    layoutMode: Int,
    currentArr: Int,
    tileWidth: Dp?,
    onPick: (Int, Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
    ) {
        for ((count, arr) in LayoutChoices) {
            val selected = count == layoutMode && (count == 1 || arr == currentArr)
            Box(
                modifier = (if (tileWidth != null) Modifier.width(tileWidth) else Modifier.weight(1f))
                    .height(44.dp)
                    .background(OverlayScrim)
                    // Selection is an outline, not a fill: a filled accent
                    // tile hides the diagram drawn inside it.
                    .then(if (selected) Modifier.border(2.dp, Accent) else Modifier)
                    .clickable { onPick(count, arr) },
                contentAlignment = Alignment.Center,
            ) {
                LayoutDiagram(
                    count = count,
                    arrangement = arr,
                    width = 30.dp,
                    height = 22.dp,
                    color = if (selected) Accent else Color.White,
                )
            }
        }
    }
}

/** Small schematic of a layout: one outlined box per cell. */
@Composable
fun LayoutDiagram(count: Int, arrangement: Int, width: Dp, height: Dp, color: Color) {
    val gap = 2.dp
    val cell: @Composable (Modifier) -> Unit = { m ->
        Box(m.border(1.5.dp, color))
    }
    Box(Modifier.size(width, height)) {
        when {
            count <= 1 -> cell(Modifier.fillMaxSize())
            count == 4 && arrangement == LayoutArrangement.GRID ->
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(2) {
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                            cell(Modifier.weight(1f).fillMaxHeight())
                            cell(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            arrangement == LayoutArrangement.COLUMNS ->
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(count) { cell(Modifier.weight(1f).fillMaxHeight()) }
                }
            else ->
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(count) { cell(Modifier.weight(1f).fillMaxWidth()) }
                }
        }
    }
}
