package app.awn.quran.feature.learn.course

/**
 * The small grammar rules of 2026-12-30 that teach what each of the eighteen earlier grammar
 * lessons taught. Six rules teach something new and are not listed: does not, one word and its
 * three endings, who the action falls on, was, what and that which, and done without saying by
 * whom.
 */
internal val RULES_BY_EARLIER_LESSON: Map<String, List<String>> =
    mapOf(
        "grammar-01-three-kinds-of-words" to
            listOf(
                "grammar-names-does-joins",
            ),
        "grammar-02-the-word-al-and-tanween" to
            listOf(
                "grammar-the-word-the",
                "grammar-the-double-vowel",
            ),
        "grammar-03-small-words-joined-to-the-front" to
            listOf(
                "grammar-one-letter-words",
            ),
        "grammar-04-masculine-and-feminine" to
            listOf(
                "grammar-masculine-and-feminine",
            ),
        "grammar-05-one-two-and-many" to
            listOf(
                "grammar-many-people",
                "grammar-many-things",
                "grammar-plurals-that-change-inside",
                "grammar-two-of-a-thing",
            ),
        "grammar-06-he-she-they-you-i-we" to
            listOf(
                "grammar-he-and-they",
                "grammar-you-i-we",
            ),
        "grammar-07-his-their-your-our-endings" to
            listOf(
                "grammar-his-her-their",
                "grammar-your-my-our",
                "grammar-endings-after-small-words",
            ),
        "grammar-08-this-that-and-the-one-who" to
            listOf(
                "grammar-this-and-that",
                "grammar-the-one-who",
            ),
        "grammar-09-in-on-from-to" to
            listOf(
                "grammar-after-in-on-from-to",
            ),
        "grammar-10-two-nouns-together" to
            listOf(
                "grammar-two-naming-words",
                "grammar-an-ending-makes-a-pair",
            ),
        "grammar-11-noun-and-describing-word" to
            listOf(
                "grammar-a-describing-word",
                "grammar-the-describing-word-matches",
            ),
        "grammar-12-sentences-with-no-verb" to
            listOf(
                "grammar-a-sentence-with-no-is",
                "grammar-inna",
            ),
        "grammar-13-three-letter-roots" to
            listOf(
                "grammar-three-root-letters",
                "grammar-one-root-many-words",
            ),
        "grammar-14-the-past-tense" to
            listOf(
                "grammar-he-did",
                "grammar-they-did",
                "grammar-i-you-we-did",
            ),
        "grammar-15-the-present-tense" to
            listOf(
                "grammar-he-does-they-do",
                "grammar-you-i-we-do",
                "grammar-will-and-soon",
            ),
        "grammar-16-commands-and-do-not" to
            listOf(
                "grammar-do-this",
                "grammar-do-not",
            ),
        "grammar-17-not-and-never" to
            listOf(
                "grammar-did-not",
                "grammar-will-never",
                "grammar-none-but",
            ),
        "grammar-18-questions" to
            listOf(
                "grammar-yes-or-no",
                "grammar-how-where-when",
                "grammar-who-what-why",
            ),
    )
