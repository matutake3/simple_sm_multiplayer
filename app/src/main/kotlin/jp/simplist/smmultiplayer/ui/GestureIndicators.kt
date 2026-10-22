package jp.simplist.smmultiplayer.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VolumeMute
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import jp.simplist.smmultiplayer.ui.theme.Accent
import jp.simplist.smmultiplayer.ui.theme.OverlayScrim
import kotlin.math.roundToInt

@Composable
fun VolumeIndicator(volume: Float, modifier: Modifier = Modifier) {
    // Width follows the cell (up to 260dp) and never the value, so the
    // backdrop neither jumps while dragging nor runs past a narrow 2x2 cell.
    Box(
        modifier = modifier
            .fillMaxWidth(0.88f)
            .widthIn(max = 260.dp)
            .background(OverlayScrim)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = if (volume == 0f) Icons.Filled.VolumeMute else Icons.Filled.VolumeUp,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    
                    .background(Color.White.copy(alpha = 0.3f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(volume.coerceIn(0f, 1f))
                        .background(Accent),
                )
            }
            Spacer(Modifier.width(10.dp))
            // Fixed width: "0%" / "50%" / "100%" used to resize the whole
            // backdrop in two visible steps while dragging.
            Text(
                text = "${(volume * 100).roundToInt()}%",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.width(40.dp),
            )
        }
    }
}

@Composable
fun SeekIndicator(currentMs: Long, targetMs: Long, modifier: Modifier = Modifier) {
    val deltaMs = targetMs - currentMs
    val sign = if (deltaMs >= 0) "+" else "-"
    val absSec = Math.abs(deltaMs) / 1000
    val deltaLabel = if (absSec >= 60) {
        "%s%d:%02d".format(sign, absSec / 60, absSec % 60)
    } else {
        "%s%ds".format(sign, absSec)
    }
    Box(
        modifier = modifier
            .background(OverlayScrim)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = "${formatTime(currentMs)}  →  ${formatTime(targetMs)}",
                color = Color.White,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = deltaLabel,
                color = Accent,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
    }
}
