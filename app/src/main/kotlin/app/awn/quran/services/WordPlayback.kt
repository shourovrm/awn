package app.awn.quran.services

import app.awn.quran.core.data.AyahRef
import app.awn.quran.player.AudioPlayer
import app.awn.quran.player.PlaybackState
import app.awn.quran.player.playWord
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Plays one word and returns when it has finished, true when it sounded. The player returns as soon
 * as playback starts, so without the wait a list of words would cut each other off and a lesson
 * could not mark the word that is sounding.
 */
internal suspend fun AudioPlayer.playWordToEnd(
    reciterId: String,
    ayah: AyahRef,
    position: Int,
): Boolean {
    playWord(reciterId, ayah, position)
    return waitUntilSoundEnds()
}

/** Plays words [first] to [last] of [ayah] to their end; true when they sounded. */
internal suspend fun AudioPlayer.playWordsToEnd(
    reciterId: String,
    ayah: AyahRef,
    first: Int,
    last: Int,
): Boolean {
    playWords(reciterId, ayah, first, last)
    return waitUntilSoundEnds()
}

/** False when the sound never started: no audio could be found, or the player failed. */
private suspend fun AudioPlayer.waitUntilSoundEnds(): Boolean {
    // The first play of a reciter may download its audio before it sounds.
    val outcome =
        withTimeoutOrNull(START_TIMEOUT_MILLIS) {
            state.first { it is PlaybackState.Playing || it is PlaybackState.Error }
        }
    if (outcome !is PlaybackState.Playing) return false
    withTimeoutOrNull(WORD_TIMEOUT_MILLIS) { state.first { it !is PlaybackState.Playing } }
    return true
}

private const val START_TIMEOUT_MILLIS = 15_000L

// A single word is a few seconds long; the limit only guards against a player that never stops.
private const val WORD_TIMEOUT_MILLIS = 20_000L
