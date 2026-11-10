package app.awn.quran.feature.learn.words

/**
 * The memory state of one word, keyed by its rank in the frequency list. A card exists once the
 * user has met the word; [WordCourseRepository] stores it under the word's packed key. [stability],
 * [difficulty] and [lastReview] are null until the first rating. [state] holds `FsrsState.value`;
 * [step] is the learning step the scheduler needs. [lastQuestionType] is the type the word was last
 * asked in, so the next question differs.
 */
data class WordCard(
    val rank: Int,
    val stability: Double?,
    val difficulty: Double?,
    /** Epoch milliseconds. */
    val due: Long,
    val lastReview: Long?,
    val reps: Int,
    val lapses: Int,
    val state: Int,
    val step: Int,
    /** Epoch milliseconds of the day the word was first shown. */
    val metAt: Long,
    val lastQuestionType: String?,
)
