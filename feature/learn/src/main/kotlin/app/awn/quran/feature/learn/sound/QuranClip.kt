package app.awn.quran.feature.learn.sound

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey

/**
 * A lesson clip that is Quran words rather than a recorded file: one word, or words [first] to
 * [last] of one ayah. Positions count from 1 and both ends are included.
 */
internal data class QuranClip(val ayah: AyahRef, val first: Int, val last: Int) {
    val isWord: Boolean
        get() = first == last

    val words: List<WordKey>
        get() = (first..last).map { WordKey(ayah.surah, ayah.ayah, it) }
}

// `S:A:P` names one word, `S:A:P-Q` the words P to Q of ayah S:A; the build has checked P < Q.
private val QURAN_CLIP_PATTERN = Regex("""(\d+):(\d+):(\d+)(?:-(\d+))?""")

// Group positions in QURAN_CLIP_PATTERN: surah, ayah, first word, and the optional last word.
private const val SURAH_GROUP = 1
private const val AYAH_GROUP = 2
private const val FIRST_WORD_GROUP = 3
private const val LAST_WORD_GROUP = 4

/** The Quran words a clip id names; null for a recorded clip id such as `qaida-04/012`. */
internal fun parseQuranClip(clipId: String): QuranClip? {
    val match = QURAN_CLIP_PATTERN.matchEntire(clipId) ?: return null
    val groups = match.groupValues
    val first = groups[FIRST_WORD_GROUP].toInt()
    val last = groups[LAST_WORD_GROUP].toIntOrNull() ?: first
    val ayah = AyahRef(groups[SURAH_GROUP].toInt(), groups[AYAH_GROUP].toInt())
    return QuranClip(ayah, first, last)
}
