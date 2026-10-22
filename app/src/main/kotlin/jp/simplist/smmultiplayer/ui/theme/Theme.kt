package jp.simplist.smmultiplayer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = PlayerBg,
    secondary = AccentSecondary,
    onSecondary = PlayerBg,
    background = PlayerBg,
    onBackground = androidx.compose.ui.graphics.Color.White,
    surface = PlayerEmptyBg,
    onSurface = androidx.compose.ui.graphics.Color.White,
)

// Square corners everywhere (Simplist series rule: 0dp). Dialogs, menus and
// text fields all read their corner radius from here.
private val SquareShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp),
)

@Composable
fun SimpleSmMultiplayerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppTypography,
        shapes = SquareShapes,
        content = content,
    )
}
