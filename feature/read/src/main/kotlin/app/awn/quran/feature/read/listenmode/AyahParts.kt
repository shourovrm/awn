package app.awn.quran.feature.read.listenmode

/** An ayah of more words than this is shown in parts, so its letters never have to shrink. */
private const val MAX_PART_WORDS = 16

/** A stop sign this early in a part does not end it: tiny parts would flicker past. */
private const val MIN_PART_WORDS = 6

/** Fewer words than this left over stay with the part before them. */
private const val MIN_LAST_PART_WORDS = 3

/** The small signs over a word where a reciter may stop. */
private const val STOP_SIGNS = "\u06D6\u06D7\u06D8\u06DA\u06DB"

/** Ends only before a space, so the stops inside "i.e.," do not cut a sentence. */
private val SENTENCE =
    Regex("\\S.*?(?:[.?!।;]+[”’\"')\\]]*(?=\\s|$)|$)", RegexOption.DOT_MATCHES_ALL)

/** The word indices of each part of an ayah: a short ayah is one part, a long one ends at stops. */
internal fun ayahParts(words: List<String>): List<IntRange> {
    if (words.size <= MAX_PART_WORDS) return listOf(words.indices)
    val parts = mutableListOf<IntRange>()
    var start = 0
    words.forEachIndexed { index, word ->
        val length = index - start + 1
        val wordsLeft = words.lastIndex - index
        val isAtStop = length >= MIN_PART_WORDS && word.any { it in STOP_SIGNS }
        val canEnd = wordsLeft >= MIN_LAST_PART_WORDS && (isAtStop || length >= MAX_PART_WORDS)
        if (canEnd || wordsLeft == 0) {
            parts += start..index
            start = index + 1
        }
    }
    return parts
}

/** Where each part ends as a share of the letters of the ayah, from 0 to 1. */
internal fun partEnds(words: List<String>, parts: List<IntRange>): List<Float> {
    val total = words.sumOf { it.length }.toFloat()
    var lettersSoFar = 0
    return parts.map { part ->
        lettersSoFar += part.sumOf { words[it].length }
        lettersSoFar / total
    }
}

/** The part that is [share] of the way through the ayah. */
internal fun partAt(share: Float, partEnds: List<Float>): Int {
    val part = partEnds.indexOfFirst { share < it }
    return if (part >= 0) part else partEnds.lastIndex
}

/**
 * The sentences of [translation] that go with each part. No translation is matched to the Arabic
 * word by word, so a sentence goes to the part its middle falls in by length. A part that gets no
 * sentence shows the one that runs through it.
 */
internal fun translationParts(translation: String, partEnds: List<Float>): List<String> {
    if (partEnds.size == 1) return listOf(translation)
    val sentences = SENTENCE.findAll(translation).toList()
    val length = translation.length.toFloat()
    val partOfSentence = sentences.map { partAt(it.range.middle() / length, partEnds) }
    return partEnds.indices.map { part ->
        val own = sentences.filterIndexed { index, _ -> partOfSentence[index] == part }
        val partStart = if (part == 0) 0f else partEnds[part - 1]
        val partMiddle = (partStart + partEnds[part]) / 2 * length
        val shown = own.ifEmpty {
            listOfNotNull(sentences.lastOrNull { it.range.first <= partMiddle })
        }
        shown.joinToString(" ") { it.value.trim() }
    }
}

private fun IntRange.middle(): Float = (first + last + 1) / 2f
