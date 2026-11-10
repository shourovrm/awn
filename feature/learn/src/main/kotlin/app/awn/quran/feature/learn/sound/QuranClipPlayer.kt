package app.awn.quran.feature.learn.sound

import app.awn.quran.core.data.WordKey

/**
 * Plays a Quran clip of a lesson in the first way that works. One word is sounded with the word
 * reciter. A stretch is played from the listening reciter's recitation; when that cannot be played
 * the words are played one after another with the word reciter. False means nothing could be
 * played, and the caller shows that.
 */
internal suspend fun playQuranClip(clip: QuranClip, sound: WordSound): Boolean =
    if (clip.isWord) {
        sound.play(clip.words.single())
    } else {
        sound.playRecitation(clip.ayah, clip.first, clip.last) || playWordsInTurn(clip.words, sound)
    }

/** Plays [words] in order and stops at the first word that cannot be sounded. */
private suspend fun playWordsInTurn(words: List<WordKey>, sound: WordSound): Boolean {
    for (word in words) {
        if (!sound.play(word)) return false
    }
    return true
}
