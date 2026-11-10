package app.awn.quran.feature.learn.words

import app.awn.quran.core.data.RootWord
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.WordRoot
import app.awn.quran.feature.learn.session.WordInfoSource

/** The state of a word on the root page. */
enum class RootWordChip {
    /** Not met yet. */
    New,

    /** Met, not yet known. */
    Learning,

    /** Known: recalled after separate days. */
    Known,

    /** Forgotten often and not known now. */
    Weak,
}

/**
 * One dictionary word of a root. [sample] is the Quran word the row draws, [rank] its form in the
 * word list, [meaning] the meaning the word list gives it, and [occurrences] how many Quran words
 * it covers.
 */
data class RootPageRow(
    val sample: WordKey,
    val rank: Int,
    val meaning: String?,
    val occurrences: Int,
    val chip: RootWordChip,
)

/** The root page: [root] and its dictionary words, most frequent first. */
data class RootPage(val root: WordRoot, val rows: List<RootPageRow>) {

    /** The number of dictionary words the user knows. */
    val knownCount: Int
        get() = rows.count { it.chip == RootWordChip.Known }

    /** The ranks of the dictionary words the user has not met, most frequent first. */
    val newRanks: List<Int>
        get() = rows.filter { it.chip == RootWordChip.New }.map { it.rank }
}

/** The chip of a word from its card; a word with no card has not been met. */
fun rootWordChipOf(card: WordCard?): RootWordChip =
    when {
        card == null -> RootWordChip.New
        WordProgress.isKnown(card) -> RootWordChip.Known
        WordProgress.isWeak(card) -> RootWordChip.Weak
        else -> RootWordChip.Learning
    }

/**
 * Reads the root page of [root] from its dictionary [words]. Each row takes its rank from
 * [frequency], its meaning from [infoSource] (the word list's source, by rank) and its chip from
 * [cards], the user's cards by rank.
 */
suspend fun rootPageOf(
    root: WordRoot,
    words: List<RootWord>,
    frequency: WordFrequency,
    cards: Map<Int, WordCard>,
    infoSource: WordInfoSource,
): RootPage {
    val rows = words.map { word ->
        val rank = frequency.rankOf(word.sample)
        RootPageRow(
            sample = word.sample,
            rank = rank,
            meaning = infoSource.info(rank)?.meaning,
            occurrences = word.occurrences,
            chip = rootWordChipOf(cards[rank]),
        )
    }
    return RootPage(root, rows)
}
