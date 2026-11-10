package app.awn.quran.feature.hifz.method

import app.awn.quran.core.data.AyahRef

/** One row of the progress map: the pages of a juz and how well each is known. */
data class JuzRow(val juz: Int, val firstPage: Int, val statuses: List<PageStatus>)

/** The progress map and the number the tab shows above it. */
data class ProgressMap(val rows: List<JuzRow>, val memorisedPages: Int, val pageCount: Int)

object HifzProgress {

    fun map(table: PageTable, records: Map<Int, PageRecord>): ProgressMap {
        // Only juz that have a page in this print get a row; a full print has all 30.
        val juzList = (1..table.pageCount).map(table::juzOf).distinct()
        val rows = juzList.map { juz ->
            val pages = table.pagesOfJuz(juz)
            JuzRow(
                juz = juz,
                firstPage = pages.first,
                statuses = pages.map { records[it]?.status ?: PageStatus.NotStarted },
            )
        }
        val memorised = records.values.count { it.status.isKnown }
        return ProgressMap(rows, memorised, table.pageCount)
    }

    /**
     * Where each page of [oldTable] goes in [newTable]: the new page that holds the old page's
     * first ayah. The prints do not break at the same ayahs, so two old pages can land on one new
     * page.
     */
    fun pageMap(oldTable: PageTable, newTable: PageTable): Map<Int, Int> =
        (1..oldTable.pageCount).associateWith { page ->
            newTable.startPageOf(oldTable.ayahsOn(page).first())
        }

    /**
     * The records moved by [pageMap]. When several old pages land on one new page, the weakest
     * record stays: Learning before Memorised, then the earliest due day.
     */
    fun remapRecords(
        records: Map<Int, PageRecord>,
        pageMap: Map<Int, Int>,
    ): Map<Int, PageRecord> =
        records.values
            .groupBy { pageMap.getValue(it.page) }
            .mapValues { (newPage, landed) ->
                landed.sortedWith(WEAKEST_FIRST).first().copy(page = newPage)
            }

    /** The pages of a session moved by [pageMap], in page order without repeats. */
    fun remapPages(pages: List<Int>, pageMap: Map<Int, Int>): List<Int> =
        pages.map { pageMap.getValue(it) }.distinct().sorted()

    /** The page grades of a session moved by [pageMap]; the weaker grade stays where two land. */
    fun remapGrades(grades: Map<Int, PartGrade>, pageMap: Map<Int, Int>): Map<Int, PartGrade> =
        grades.entries.groupBy({ pageMap.getValue(it.key) }, { it.value }).mapValues { (_, landed)
            ->
            landed.min()
        }

    /**
     * A suggested grade for a finished part from the words the user got wrong while reciting. Both
     * sides are words per ayah: no wrong word is Good, at most one wrong word per ayah of the part
     * is Hard (the page had one mistake to fix for each ayah), and more is Forgot.
     */
    fun suggestedGrade(mistakenWords: Int, ayahCount: Int): PartGrade {
        val wrongWordsPerAyah = mistakenWords.toDouble() / ayahCount
        return when {
            mistakenWords == 0 -> PartGrade.Good
            wrongWordsPerAyah <= 1.0 -> PartGrade.Hard
            else -> PartGrade.Forgot
        }
    }

    private val WEAKEST_FIRST =
        compareBy<PageRecord>({ it.status.value }, { it.card?.dueMillis ?: Long.MIN_VALUE })
}

/** What went wrong in an ayah. */
enum class MistakeType {
    Skipped,
    OtherWord,
}

data class MistakeRecord(val ayah: AyahRef, val type: MistakeType, val atMillis: Long)

/** An ayah with repeated mistakes of one type; [count] is how many times in the window. */
data class WeakSpot(val ayah: AyahRef, val type: MistakeType, val count: Int)

object WeakSpots {
    const val MINIMUM_COUNT = 2
    const val LIST_SIZE = 5

    /**
     * Ayahs with the same mistake at least [MINIMUM_COUNT] times, worst first, then in reading
     * order.
     */
    fun of(mistakes: List<MistakeRecord>): List<WeakSpot> =
        mistakes
            .groupingBy { it.ayah to it.type }
            .eachCount()
            .filterValues { it >= MINIMUM_COUNT }
            .map { (key, count) -> WeakSpot(key.first, key.second, count) }
            .sortedWith(compareByDescending<WeakSpot> { it.count }.thenBy { it.ayah })
            .take(LIST_SIZE)
}
