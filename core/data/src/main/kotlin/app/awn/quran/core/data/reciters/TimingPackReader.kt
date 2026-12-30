package app.awn.quran.core.data.reciters

import android.database.sqlite.SQLiteDatabase
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordTiming

/**
 * What a timing pack says about one ayah. [startMs] and [durationMs] are in milliseconds from the
 * start of the file at [url]; [durationMs] is the end of the ayah there, or null when the pack does
 * not know it. [words] are counted from the same start. [url] is null when the pack gives none.
 */
internal data class AyahTiming(
    val url: String?,
    val startMs: Int,
    val durationMs: Int?,
    val words: List<WordTiming>,
)

/**
 * One `ayah_bytes` row: [startByte] is the first byte kept for the ayah, [endByte] is null for the
 * last ayah of a surah, and [startByteMs] is the time of [startByte] in the file.
 */
internal data class AyahByteRange(val startByte: Long, val endByte: Long?, val startByteMs: Int?)

/** Reads one reciter's timing pack (docs/packs.md, Timings). */
internal class TimingPackReader(private val database: SQLiteDatabase) {

    /** Returns null when the pack has no row for [ayah]. */
    fun timingOf(ayah: AyahRef): AyahTiming? {
        val cursor =
            database.rawQuery(
                "SELECT url, duration_ms, offset_ms FROM ayah_audio WHERE surah = ? AND ayah = ?",
                argumentsOf(ayah),
            )
        return cursor.use {
            if (!it.moveToFirst()) return null
            val offsetMs = it.getInt(2)
            AyahTiming(
                url = it.getString(0),
                startMs = offsetMs,
                durationMs = if (it.isNull(1)) null else it.getInt(1) + offsetMs,
                words = wordsOf(ayah, offsetMs),
            )
        }
    }

    /**
     * Returns the bytes of [ayah] in its surah file, or null when the pack has no row for it. Only
     * packs of reciters with whole-surah files have the `ayah_bytes` table.
     */
    fun byteRangeOf(ayah: AyahRef): AyahByteRange? {
        val cursor =
            database.rawQuery(
                "SELECT start_byte, end_byte, start_byte_ms FROM ayah_bytes " +
                    "WHERE surah = ? AND ayah = ?",
                argumentsOf(ayah),
            )
        return cursor.use {
            if (it.moveToFirst()) {
                AyahByteRange(
                    startByte = it.getLong(0),
                    endByte = if (it.isNull(1)) null else it.getLong(1),
                    startByteMs = if (it.isNull(2)) null else it.getInt(2),
                )
            } else {
                null
            }
        }
    }

    /** Word times are stored from the ayah start, so [offsetMs] moves them to the file start. */
    private fun wordsOf(ayah: AyahRef, offsetMs: Int): List<WordTiming> {
        val cursor =
            database.rawQuery(
                "SELECT position, start_ms, end_ms FROM segment WHERE surah = ? AND ayah = ? " +
                    "ORDER BY position",
                argumentsOf(ayah),
            )
        return cursor.use {
            buildList {
                while (it.moveToNext()) {
                    add(WordTiming(it.getInt(0), it.getInt(1) + offsetMs, it.getInt(2) + offsetMs))
                }
            }
        }
    }

    private fun argumentsOf(ayah: AyahRef) = arrayOf(ayah.surah.toString(), ayah.ayah.toString())
}
