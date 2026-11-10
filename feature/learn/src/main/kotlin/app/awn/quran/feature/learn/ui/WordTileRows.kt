package app.awn.quran.feature.learn.ui

import app.awn.quran.feature.learn.course.WordTile

/** Narrow tiles to a row. */
internal const val TILES_PER_ROW = 2

/**
 * Lays the tiles out in rows, in order: narrow tiles two to a row, and a wide tile alone on a row.
 * A wide tile breaks the row, so the narrow tiles before it finish their row, and one left over
 * stands alone with an empty half.
 */
internal fun tileRows(tiles: List<WordTile>): List<List<WordTile>> {
    val rows = mutableListOf<List<WordTile>>()
    val narrow = mutableListOf<WordTile>()
    for (tile in tiles) {
        if (tile.isWide) {
            rows.addAll(narrow.chunked(TILES_PER_ROW))
            narrow.clear()
            rows.add(listOf(tile))
        } else {
            narrow.add(tile)
        }
    }
    rows.addAll(narrow.chunked(TILES_PER_ROW))
    return rows
}
