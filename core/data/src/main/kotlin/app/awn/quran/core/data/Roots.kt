package app.awn.quran.core.data

import app.awn.quran.core.data.search.SearchNormaliser

/**
 * An Arabic root such as ر ح م, with [letters] in single-spaced form and the number of Quran words
 * that carry it.
 */
data class WordRoot(val id: Int, val letters: String, val quranWordCount: Int)

/**
 * A dictionary word of a root: [sample] is a Quran word of its commonest spelling, drawn by its key
 * and looked up like any other word; [occurrences] is how many Quran words it covers.
 */
data class RootWord(val sample: WordKey, val occurrences: Int)

/**
 * The letters of a root as one string, for comparing typed letters with stored ones: vowel signs,
 * tatweel and spaces are dropped and the alef forms are folded (see [SearchNormaliser]).
 */
fun rootLettersKey(letters: String): String = SearchNormaliser.normalise(letters).replace(" ", "")

/** The Word roots pack. Every answer is empty until the pack is installed. */
interface RootRepository {

    /** True when the Word roots pack is on the phone. */
    suspend fun isInstalled(): Boolean

    /** Returns the root of [word], or null when the word has none or the pack is not installed. */
    suspend fun rootOf(word: WordKey): WordRoot?

    /** Returns the root whose letters match the typed [letters] (see [rootLettersKey]), or null. */
    suspend fun rootByLetters(letters: String): WordRoot?

    /** Returns the dictionary words of root [rootId], most frequent first. */
    suspend fun wordsOfRoot(rootId: Int): List<RootWord>

    /** Returns the ayahs that hold a word of root [rootId], in reading order, each once. */
    suspend fun ayahsOfRoot(rootId: Int): List<AyahRef>

    /** Returns the words of root [rootId] in [ayah], in reading order. */
    suspend fun wordsOfRootIn(rootId: Int, ayah: AyahRef): List<WordKey>
}
