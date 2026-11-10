package app.awn.quran.core.data.search

/** A query shorter than this many letters matches whole words only. */
private const val WHOLE_WORD_BELOW_LETTERS = 3

/**
 * The start of each occurrence of [query] in [text] that does not overlap the one before. A query
 * of fewer than [WHOLE_WORD_BELOW_LETTERS] letters matches only whole words, so "is" does not find
 * "this"; a longer query matches inside words.
 */
internal fun occurrencesOf(text: String, query: String): List<Int> {
    val isWholeWordsOnly = CloseMatches.letterCount(query) < WHOLE_WORD_BELOW_LETTERS
    val starts = mutableListOf<Int>()
    var from = 0
    while (true) {
        val start = text.indexOf(query, from)
        if (start < 0) return starts
        val end = start + query.length
        if (!isWholeWordsOnly || isWholeWord(text, start, end)) {
            starts += start
            from = end
        } else {
            from = start + 1
        }
    }
}

private fun isWholeWord(text: String, start: Int, end: Int): Boolean =
    (start == 0 || !isWordCharacter(text[start - 1])) &&
        (end == text.length || !isWordCharacter(text[end]))

// A vowel sign or other mark belongs to the letter before it, so it is part of the word.
private fun isWordCharacter(character: Char): Boolean =
    character.isLetterOrDigit() ||
        Character.getType(character) == Character.NON_SPACING_MARK.toInt() ||
        Character.getType(character) == Character.COMBINING_SPACING_MARK.toInt()
