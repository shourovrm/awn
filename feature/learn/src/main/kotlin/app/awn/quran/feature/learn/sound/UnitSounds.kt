package app.awn.quran.feature.learn.sound

import androidx.compose.runtime.compositionLocalOf
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.PackRepository
import app.awn.quran.core.data.WordKey
import app.awn.quran.feature.learn.course.WordTile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The voice of a Quran word, played by the app that hosts Learn. :app implements it with the word
 * reciter the user chose in Settings, so Learn does not know about reciters.
 */
fun interface WordSound {
    /** Plays [word] to its end; false when it could not be sounded, so the caller can say so. */
    suspend fun play(word: WordKey): Boolean

    /**
     * Plays words [first] to [last] of [ayah] from the recitation of the reciter the user listens
     * with, from the start of the first word to the end of the last. False when that recitation
     * cannot be played: the reciter has no word timings for the ayah, or its audio cannot be had.
     */
    suspend fun playRecitation(ayah: AyahRef, first: Int, last: Int): Boolean = false

    /** Whether [play] can sound [word] now; a host that cannot tell says it is ready. */
    suspend fun status(word: WordKey): WordSoundStatus = WordSoundStatus.Ready

    /** Starts the download of the word timings [packId] that a [WordSoundStatus.Missing] named. */
    fun download(packId: String) = Unit

    companion object {
        /** For hosts without word audio: no word is played. */
        val Silent = WordSound { false }
    }
}

const val NORMAL_SPEED = 1f

/** Plays one sound file and returns when it has ended. */
interface ClipPlayer {
    /** Plays [file] at [speed] times its normal speed. */
    suspend fun play(file: File, speed: Float = NORMAL_SPEED)

    fun stop()
}

/** What a unit screen can play: recorded clips and the audio of a Quran word. */
internal interface UnitSounds {

    /**
     * Plays [clipIds] one after another with no gap. Returns false when none of them could be
     * played because the sounds are not installed.
     */
    suspend fun playClips(clipIds: List<String>, speed: Float = NORMAL_SPEED): Boolean

    /** Plays [word]; false when it cannot be played, so the screen can say so. */
    suspend fun playWord(word: WordKey): Boolean

    /**
     * Plays words [first] to [last] of [ayah] as one stretch of the listening reciter's recitation,
     * word by word when that reciter has no timings for the ayah. False when nothing could be
     * played.
     */
    suspend fun playWords(ayah: AyahRef, first: Int, last: Int): Boolean

    /** True when every clip of [clipIds] is installed, so a question can rely on hearing them. */
    suspend fun hasClips(clipIds: List<String>): Boolean = false

    suspend fun wordStatus(word: WordKey): WordSoundStatus = WordSoundStatus.Ready

    fun downloadWordSound(packId: String) = Unit

    fun stop()

    companion object {
        /** For previews and tests of screens that have no sound. */
        val None =
            object : UnitSounds {
                override suspend fun playClips(clipIds: List<String>, speed: Float) = false

                override suspend fun playWord(word: WordKey) = false

                override suspend fun playWords(ayah: AyahRef, first: Int, last: Int) = false

                override fun stop() = Unit
            }
    }
}

internal val LocalUnitSounds = compositionLocalOf<UnitSounds> { UnitSounds.None }

/**
 * Plays a word tile: one word on its own, or its two to six neighbouring words as one clip, so the
 * words run together as the reciter joins them rather than cut apart. False when it cannot be
 * played.
 */
internal suspend fun UnitSounds.playTile(tile: WordTile): Boolean {
    val first = tile.keys.first()
    val last = tile.keys.last()
    if (tile.keys.size == 1) return playWord(first)
    return playWords(tile.ayah, first.wordPosition, last.wordPosition)
}

/** Finds the clip files in the installed sounds and plays them with [clipPlayer]. */
internal class PackUnitSounds(
    private val packs: PackRepository,
    private val clipPlayer: ClipPlayer,
    private val wordSound: WordSound,
) : UnitSounds {

    override suspend fun playClips(clipIds: List<String>, speed: Float): Boolean {
        var hasPlayedAny = false
        for (clipId in clipIds) {
            val played = playClip(clipId, speed)
            hasPlayedAny = hasPlayedAny || played
        }
        return hasPlayedAny
    }

    /** A Quran word is sounded by [wordSound]; any other clip id is a recorded file. */
    private suspend fun playClip(clipId: String, speed: Float): Boolean {
        val quranClip = parseQuranClip(clipId) ?: return playRecordedClip(clipId, speed)
        return playQuranClip(quranClip, wordSound)
    }

    /** False when the recorded file is not installed, so nothing was played. */
    private suspend fun playRecordedClip(clipId: String, speed: Float): Boolean {
        val file = withContext(Dispatchers.IO) { packs.learnAudioFile(clipId) } ?: return false
        clipPlayer.play(file, speed)
        return true
    }

    override suspend fun playWord(word: WordKey) = wordSound.play(word)

    override suspend fun playWords(ayah: AyahRef, first: Int, last: Int) =
        playQuranClip(QuranClip(ayah, first, last), wordSound)

    override suspend fun hasClips(clipIds: List<String>): Boolean = clipIds.all { isReady(it) }

    override suspend fun wordStatus(word: WordKey) = wordSound.status(word)

    override fun downloadWordSound(packId: String) = wordSound.download(packId)

    override fun stop() = clipPlayer.stop()

    /**
     * A Quran clip is ready when its first word can be sounded; a recorded clip is ready when its
     * file is installed.
     */
    private suspend fun isReady(clipId: String): Boolean {
        val quranClip = parseQuranClip(clipId)
        if (quranClip == null) {
            return withContext(Dispatchers.IO) { packs.learnAudioFile(clipId) != null }
        }
        return wordSound.status(quranClip.words.first()) == WordSoundStatus.Ready
    }
}
