package app.awn.quran.feature.learn.course

/**
 * Carries the progress made in lessons that were replaced over to the units that cover them, so
 * nobody who finished a lesson sees its subject as new. The older tajweed lessons became the nine
 * older tajweed units (11 to 19), and those became tajweed units 12 to 18.
 *
 * The one long lesson on the letters became the ten short lessons of Reading part 1 (2026-12-30),
 * so whoever finished it has finished them. Reading progress from before 2026-11-08 is not carried
 * over: the Averroes lessons teach the letters in a new order with new material, so the earlier
 * Wikibooks and Noorani units (now in content/lessons/archive) count as different lessons.
 *
 * A unit counts as done when every older lesson of one of its sets is done: unit 11 covers both
 * makharij and sifat, so a user who read only makharij still has unit 11 to read. A new unit counts
 * as done when every older unit it replaces is done.
 *
 * The four basics lessons and the thirteen older grammar lessons were replaced by the eighteen
 * grammar lessons of 2026-11-10 (content/lessons/archive/README.md). Grammar lessons 10, 11 and 12
 * replace none of them, so they are not in the list below and no older progress marks them done.
 * The eighteen lessons were split into small rules on 2026-12-30; see [RULES_BY_EARLIER_LESSON].
 */
object LegacyLessonProgress {

    /** An older unit, and the sets of older lessons of which one finished set finishes it. */
    private class Coverage(val olderUnit: String, vararg val olderLessonSets: Set<String>)

    private val COVERAGES =
        listOf(
            Coverage(
                "tajweed-11-where-letters-are-made",
                setOf("makharij", "sifat"),
            ),
            Coverage("tajweed-12-heavy-and-light-letters", setOf("raa", "lam-of-allah")),
            Coverage("tajweed-13-noon-saakin-and-tanween", setOf("noon-sakinah-tanween")),
            Coverage("tajweed-14-meem-saakin", setOf("meem-sakinah")),
            Coverage("tajweed-15-nasal-sound", setOf("ghunnah")),
            Coverage("tajweed-16-echo-letters", setOf("qalqalah")),
            Coverage("tajweed-17-long-vowels-held-longer", setOf("madd-natural", "madd-extended")),
            Coverage("tajweed-18-stopping-and-starting", setOf("hamzat-al-wasl")),
            Coverage("tajweed-19-stop-signs", setOf("waqf-signs")),
        )

    /** A unit of the course now, and the older units it replaces; done when all of them are. */
    private class Replacement(val unit: String, val olderUnits: List<String>)

    private val LETTERS_LESSONS =
        listOf(
                "letters-01-01-alif-to-tha",
                "letters-01-02-jim-to-kha",
                "letters-01-03-dal-to-zay",
                "letters-01-04-sin-to-dad",
                "letters-01-05-ta-to-ghayn",
                "letters-01-06-fa-to-lam",
                "letters-01-07-mim-to-waw",
                "letters-01-08-ha-to-ya",
                "letters-01-09-heavy-letters-and-close-pairs",
                "letters-01-10-all-letters-mixed",
            )
            .map { Replacement(it, listOf("letters-01-all-letters")) }

    // Old units 15 and 16 (nasal sound, echo letters) have no unit of the new course.
    private val OTHER_REPLACEMENTS =
        listOf(
            Replacement("tajweed-12-makharij-review", listOf("tajweed-11-where-letters-are-made")),
            Replacement(
                "tajweed-13-the-word-allah",
                listOf("tajweed-12-heavy-and-light-letters"),
            ),
            Replacement("tajweed-14-kinds-of-madd", listOf("tajweed-17-long-vowels-held-longer")),
            Replacement(
                "tajweed-15-nun-and-mim-with-sukun",
                listOf("tajweed-13-noon-saakin-and-tanween", "tajweed-14-meem-saakin"),
            ),
            Replacement(
                "tajweed-16-heavy-and-light-ra",
                listOf("tajweed-12-heavy-and-light-letters"),
            ),
            Replacement(
                "tajweed-17-stopping-and-starting",
                listOf("tajweed-18-stopping-and-starting"),
            ),
            Replacement("tajweed-18-stop-signs", listOf("tajweed-19-stop-signs")),
            Replacement("grammar-01-three-kinds-of-words", listOf("grammar-04-noun-verb-particle")),
            Replacement("grammar-02-the-word-al-and-tanween", listOf("basics-03-definite-article")),
            Replacement(
                "grammar-03-small-words-joined-to-the-front",
                listOf("basics-04-attached-words"),
            ),
            Replacement(
                "grammar-04-masculine-and-feminine",
                listOf("grammar-14-masculine-feminine"),
            ),
            Replacement("grammar-05-one-two-and-many", listOf("grammar-13-one-two-many")),
            Replacement("grammar-06-he-she-they-you-i-we", listOf("grammar-05-pronouns")),
            Replacement(
                "grammar-07-his-their-your-our-endings",
                listOf("grammar-03-pronoun-endings"),
            ),
            Replacement(
                "grammar-08-this-that-and-the-one-who",
                listOf("grammar-06-this-and-that", "grammar-07-who-and-what"),
            ),
            Replacement("grammar-09-in-on-from-to", listOf("grammar-08-in-on-from")),
            Replacement("grammar-13-three-letter-roots", listOf("basics-02-three-letter-roots")),
            Replacement("grammar-14-the-past-tense", listOf("grammar-09-past-tense")),
            Replacement("grammar-15-the-present-tense", listOf("grammar-10-present-tense")),
            Replacement("grammar-16-commands-and-do-not", listOf("grammar-11-commands")),
            Replacement("grammar-17-not-and-never", listOf("grammar-12-not-and-never")),
            Replacement("grammar-18-questions", listOf("grammar-15-questions")),
        )

    private val REPLACEMENTS = LETTERS_LESSONS + OTHER_REPLACEMENTS

    /**
     * [doneIds] with the older units they cover, the units those replace, and the grammar rules.
     */
    fun withCarriedOver(doneIds: Set<String>): Set<String> {
        val olderUnits = doneIds + coveredOlderUnits(doneIds)
        val replacingUnits =
            REPLACEMENTS.filter { olderUnits.containsAll(it.olderUnits) }.map { it.unit }
        val units = olderUnits + replacingUnits
        return units + units.flatMap { RULES_BY_EARLIER_LESSON[it].orEmpty() }
    }

    private fun coveredOlderUnits(doneIds: Set<String>): List<String> =
        COVERAGES.filter { coverage ->
                coverage.olderLessonSets.any { olderLessons -> doneIds.containsAll(olderLessons) }
            }
            .map { it.olderUnit }
}
