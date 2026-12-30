package app.awn.quran.player

import app.awn.quran.core.data.AyahAudio
import app.awn.quran.core.data.WordTiming

/**
 * How long the ayah plays, in milliseconds: from [ResolvedAudio.windowStartMs] to the end of the
 * window, or to the end of the file when the window has no end. [measuredFileLengthMs] is used when
 * neither the window nor the timing pack says where the file ends.
 */
internal fun ResolvedAudio.playedLengthMs(measuredFileLengthMs: Long): Long {
    val endMs = windowEndMs ?: durationMs ?: measuredFileLengthMs
    return (endMs - windowStartMs).coerceAtLeast(0L)
}

/**
 * Builds the audio of an ayah that lies inside a surah file ([AyahAudio.isInWholeSurahFile]).
 * [source] names the surah file; only the ayah's own bytes of it are played, downloaded or not.
 * They start at [AyahAudio.startByteMs] of the surah file, so every time is moved back by that
 * much.
 */
internal fun clipOfSurahFile(timed: AyahAudio, source: AudioSource): ResolvedAudio {
    val startByte = checkNotNull(timed.startByte) { "No byte position for ${timed.ayah}" }
    val clipStartMs = checkNotNull(timed.startByteMs) { "No byte position for ${timed.ayah}" }
    // The pack's end byte is where the next ayah's audio starts.
    val byteRange = ByteRange(startByte, lastByte = timed.endByte?.minus(1L))
    val endMs = timed.durationMs?.minus(clipStartMs)?.toLong()
    return ResolvedAudio(
        source = source.copy(byteRange = byteRange),
        durationMs = endMs,
        words = timed.words.map { it.movedBack(clipStartMs) },
        coversWholeSurah = false,
        windowStartMs = (timed.startMs - clipStartMs).toLong().coerceAtLeast(0L),
        windowEndMs = endMs,
    )
}

private fun WordTiming.movedBack(offsetMs: Int): WordTiming =
    copy(
        startMs = (startMs - offsetMs).coerceAtLeast(0),
        endMs = (endMs - offsetMs).coerceAtLeast(0),
    )
