package jp.simplist.smmultiplayer.data

/**
 * How the visible cells are laid out. Stored as an Int (DataStore / preset
 * JSON) next to the screen count in `layout_mode`.
 *
 * [AUTO] is what every install had before 1.0.2: 2 and 3 cells stack in
 * portrait and sit side by side in landscape, 4 cells are a 2x2 grid. The
 * explicit values come from the layout picker and do not change with the
 * device orientation, so a portrait phone can show tall videos side by side.
 */
object Arrangement {
    const val AUTO = 0
    /** Side by side, one row. */
    const val COLUMNS = 1
    /** Stacked, one column. */
    const val ROWS = 2
    /** 2x2. Only meaningful for 4 cells. */
    const val GRID = 3

    fun sanitize(v: Int): Int = if (v in AUTO..GRID) v else AUTO

    /** Resolve [AUTO] (and GRID for fewer than 4 cells) for the current orientation. */
    fun resolve(arrangement: Int, count: Int, isPortrait: Boolean): Int = when {
        count == 4 && (arrangement == AUTO || arrangement == GRID) -> GRID
        arrangement == COLUMNS || arrangement == ROWS -> arrangement
        else -> if (isPortrait) ROWS else COLUMNS
    }
}
