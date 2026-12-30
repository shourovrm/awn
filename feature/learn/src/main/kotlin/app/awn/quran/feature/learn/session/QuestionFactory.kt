package app.awn.quran.feature.learn.session

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey
import app.awn.quran.feature.learn.course.CourseLesson
import app.awn.quran.feature.learn.course.LessonBlock
import app.awn.quran.feature.learn.course.LessonCheck
import app.awn.quran.feature.learn.words.WordFrequency
import kotlin.random.Random

/**
 * Builds the questions of a session. A scheduled review is always the Arabic word, asked for its
 * meaning. A quiz gets a random type each time a word comes back. The question for a grammar point
 * is the check at the end of its lesson, with its options shuffled.
 */
class QuestionFactory(
    private val frequency: WordFrequency,
    private val infoSource: WordInfoSource,
    private val random: Random = Random.Default,
) {

    /**
     * The question of a scheduled review of the form of [rank]: the Arabic word, asked for its
     * meaning. Null when no meaning is installed for it or for any similar form.
     */
    suspend fun forReview(rank: Int): Question? {
        val target = infoSource.info(rank) ?: return null
        val distractors = distractorsFor(target)
        return if (distractors.isEmpty()) null
        else questionOf(target, distractors, QuestionType.Meaning, reviewPrompt(target))
    }

    /**
     * Returns a question about the form of [rank] in a quiz, or null when no meaning is installed
     * for it or for any similar form. [last] is the type this word was asked in last time. A word
     * the user often forgets ([isWeak]) is asked only in the two recognition types, the easiest.
     */
    @Suppress("ReturnCount") // A word without a meaning or distractors has no question.
    suspend fun forWord(rank: Int, last: QuestionType?, isWeak: Boolean): Question? {
        val target = infoSource.info(rank) ?: return null
        val distractors = distractorsFor(target)
        if (distractors.isEmpty()) return null
        val type = QuestionTypeChoice.choose(availableTypes(target, isWeak), last, random)
        return questionOf(target, distractors, type, wordPrompt(type, target))
    }

    /** The check of grammar lesson [lesson] as a question, or null when the lesson has no check. */
    fun forGrammar(lesson: CourseLesson, languageCode: String): Question? {
        val text = lesson.text(languageCode)
        return text.check?.let { grammarQuestion(lesson, it, text.answerBlocks) }
    }

    /**
     * A question on grammar rule [lesson] for a review: its check or one of its practice questions,
     * so a rule comes back on different words.
     */
    fun forGrammarReview(lesson: CourseLesson, languageCode: String): Question? {
        val practice = lesson.text(languageCode).practiceItems.mapNotNull { it.check }
        val check = (listOf(null) + practice).random(random)
        if (check == null) return forGrammar(lesson, languageCode)
        val explanation = listOfNotNull(check.explanation?.let { LessonBlock.Paragraph(it) })
        return grammarQuestion(lesson, check, explanation)
    }

    private fun grammarQuestion(
        lesson: CourseLesson,
        check: LessonCheck,
        explanation: List<LessonBlock>,
    ): Question {
        val order = check.options.indices.shuffled(random)
        return Question(
            type = QuestionType.Grammar,
            subject = ItemRef.Grammar(lesson.id),
            prompt = QuestionPrompt.LessonCheck(check.question, check.ayah, check.highlight),
            options = order.map { check.options[it] },
            correctIndex = order.indexOf(check.correctIndex),
            answerWord = null,
            explanation = explanation,
        )
    }

    private fun questionOf(
        target: WordInfo,
        distractors: List<WordInfo>,
        type: QuestionType,
        prompt: QuestionPrompt,
    ): Question {
        val optionInfos = (distractors + target).shuffled(random)
        val options = optionInfos.map {
            if (type == QuestionType.Meaning) it.meaning else wordMarkup(it.representative)
        }
        return Question(
            type = type,
            subject = ItemRef.Word(target.rank),
            prompt = prompt,
            options = options,
            correctIndex = optionInfos.indexOfFirst { it.rank == target.rank },
            answerWord = target.representative,
            answerOccurrences = occurrencesInAyahOf(target.representative, target.rank),
        )
    }

    private fun wordPrompt(type: QuestionType, target: WordInfo): QuestionPrompt =
        when (type) {
            QuestionType.Meaning -> QuestionPrompt.Markup(wordMarkup(target.representative))
            QuestionType.Reverse -> QuestionPrompt.Markup(target.meaning)
            QuestionType.FillAyah ->
                QuestionPrompt.AyahWithBlank(
                    ayah = AyahRef(target.representative.surah, target.representative.ayah),
                    blankPosition = target.representative.wordPosition,
                )
            QuestionType.Grammar -> error("A word is never asked as a grammar question.")
        }

    /**
     * The word inside its ayah when the ayah is short enough to read at a glance, else the word
     * alone.
     */
    private fun reviewPrompt(target: WordInfo): QuestionPrompt {
        val word = target.representative
        if (target.ayahWordCount > REVIEW_AYAH_WORDS) return QuestionPrompt.Markup(wordMarkup(word))
        val ayah = AyahRef(word.surah, word.ayah)
        return QuestionPrompt.WordInAyah(ayah, occurrencesInAyahOf(word, target.rank))
    }

    // The same form often stands twice in one ayah (ثُمَّ in 2:28); marking one of them looks
    // wrong.
    private fun occurrencesInAyahOf(word: WordKey, rank: Int): List<WordKey> =
        frequency.occurrences(rank).filter { it.surah == word.surah && it.ayah == word.ayah }

    private suspend fun distractorsFor(target: WordInfo): List<WordInfo> {
        val candidates =
            DistractorChoice.candidateRanks(target.rank, frequency.formCount).mapNotNull {
                infoSource.info(it)
            }
        return DistractorChoice.choose(target, candidates, DISTRACTOR_COUNT, random)
    }

    private fun availableTypes(target: WordInfo, isWeak: Boolean): List<QuestionType> {
        val types = mutableListOf(QuestionType.Meaning, QuestionType.Reverse)
        val fitsAnAyah = target.ayahWordCount in MINIMUM_AYAH_WORDS..MAXIMUM_AYAH_WORDS
        // With the form twice in the ayah, the other copy would give the answer away.
        val standsOnce = occurrencesInAyahOf(target.representative, target.rank).size == 1
        if (fitsAnAyah && !isWeak && standsOnce) types += QuestionType.FillAyah
        return types
    }

    private fun wordMarkup(key: WordKey): String = "{{$key}}"

    companion object {
        /** Three wrong answers and the right one. */
        const val DISTRACTOR_COUNT = 3

        /** An ayah of one or two words has nothing left to read once a word is hidden. */
        const val MINIMUM_AYAH_WORDS = 3

        /** A longer ayah would not fit on the question screen beside four answers. */
        const val MAXIMUM_AYAH_WORDS = 30

        /** A scheduled review shows the word inside its ayah only when the ayah is this short. */
        const val REVIEW_AYAH_WORDS = 12
    }
}
