package app.awn.quran.feature.learn.words

import app.awn.quran.core.data.RootWord
import app.awn.quran.core.data.WordKey

private const val SAME_ROOT_SHOWN = 3

/**
 * The sample words, at most three, of the other dictionary words of a root that the user knows or
 * is learning: known words first, then the more frequent ones, which [words] already lists first.
 * [newRank] is the word on screen; it is never named.
 */
fun sameRootWordKeys(
    words: List<RootWord>,
    frequency: WordFrequency,
    cards: Map<Int, WordCard>,
    newRank: Int,
): List<WordKey> {
    val metWords =
        words
            .map { word -> word.sample to frequency.rankOf(word.sample) }
            .filter { (_, rank) -> rank != newRank && cards.containsKey(rank) }
    val (known, learning) =
        metWords.partition { (_, rank) -> WordProgress.isKnown(cards.getValue(rank)) }
    return (known + learning).take(SAME_ROOT_SHOWN).map { (sample, _) -> sample }
}
