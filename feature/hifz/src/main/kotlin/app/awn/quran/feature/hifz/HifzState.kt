package app.awn.quran.feature.hifz

import app.awn.quran.core.data.AyahRef
import app.awn.quran.feature.hifz.method.AssignedLesson
import app.awn.quran.feature.hifz.method.AssignmentGenerator
import app.awn.quran.feature.hifz.method.DayAssignment
import app.awn.quran.feature.hifz.method.FinishedPart
import app.awn.quran.feature.hifz.method.HifzMethodId
import app.awn.quran.feature.hifz.method.HifzPlan
import app.awn.quran.feature.hifz.method.HifzProgress
import app.awn.quran.feature.hifz.method.Journal
import app.awn.quran.feature.hifz.method.JournalEntry
import app.awn.quran.feature.hifz.method.LessonPart
import app.awn.quran.feature.hifz.method.MethodDefaults
import app.awn.quran.feature.hifz.method.MistakeRecord
import app.awn.quran.feature.hifz.method.PageGroup
import app.awn.quran.feature.hifz.method.PageLayoutFamily
import app.awn.quran.feature.hifz.method.PageRecord
import app.awn.quran.feature.hifz.method.PageTable
import app.awn.quran.feature.hifz.method.PartKind
import app.awn.quran.feature.hifz.method.ProgressMap
import app.awn.quran.feature.hifz.method.WeakSpot
import app.awn.quran.feature.hifz.method.WeakSpots
import app.awn.quran.feature.hifz.method.WeekSummary
import java.time.LocalDate
import java.time.ZoneId

/** Everything the Hifz tab draws once a plan exists. */
data class HifzState(
    val plan: HifzPlan,
    val assignment: DayAssignment,
    val progressMap: ProgressMap,
    val weakSpots: List<WeakSpot>,
    /** Page by page, for the surah and juz pickers of "Mark what I know". */
    val table: PageTable,
    /** Every page with a record, for the page sheet of the map. */
    val records: Map<Int, PageRecord> = emptyMap(),
    /** The mistakes of the last week, for the page sheet of the map. */
    val recentMistakes: List<MistakeRecord> = emptyList(),
    val week: WeekSummary = WeekSummary.EMPTY,
    /** The newest saved part, for the Journal row. */
    val latestEntry: JournalEntry? = null,
    /** The study day the plan is shown for; every count and due day of the state uses it. */
    val today: LocalDate,
    /** The zone `today` was read in; a due time is turned into a study day with it. */
    val zone: ZoneId,
)

/** Whether a practice request records its result or only lets the user practise again. */
enum class PracticeMode {
    /** The part as assigned: saving it records the grades, answers and mistakes. */
    Part,

    /** A part already done today, practised again: saving it records nothing. */
    ExtraPractice,
}

/** What the user is practising on the Quran screen. */
data class PracticeRequest(
    val kind: PartKind,
    val method: HifzMethodId,
    val pages: List<Int>,
    val firstAyah: AyahRef,
    /** The last ayah of the part: the lesson's last ayah, or the last ayah on the last page. */
    val lastAyah: AyahRef,
    val ayahCount: Int,
    val repeatCount: Int,
    /** The lesson itself, kept so that finishing it records the same ayahs that were shown. */
    val lesson: LessonPart?,
    /**
     * The pages today's revision group was given; [pages] are the ones still left of it, which a
     * revision saved part way leaves.
     */
    val givenPages: List<Int> = pages,
    val mode: PracticeMode,
    /** The print the plan follows: the Quran screen must show the pages of this print. */
    val printLayout: PageLayoutFamily,
)

object HifzStateBuilder {

    // Every input is a different table of the database; a holder would only rename them.
    @Suppress("LongParameterList")
    fun build(
        plan: HifzPlan,
        table: PageTable,
        records: Map<Int, PageRecord>,
        finishedToday: List<FinishedPart>,
        mistakes: List<MistakeRecord>,
        today: LocalDate,
        zone: ZoneId,
        recentEntries: List<JournalEntry> = emptyList(),
    ): HifzState =
        HifzState(
            plan = plan,
            assignment =
                AssignmentGenerator.generate(plan, table, records, finishedToday, today, zone),
            progressMap = HifzProgress.map(table, records),
            weakSpots = WeakSpots.of(mistakes),
            table = table,
            records = records,
            recentMistakes = mistakes,
            week = Journal.weekOf(recentEntries, today),
            latestEntry = recentEntries.firstOrNull(),
            today = today,
            zone = zone,
        )

    /**
     * The practice for [kind] today, or null when the assignment has no such part. A part already
     * done is practised again as [PracticeMode.ExtraPractice].
     */
    fun practiceFor(state: HifzState, kind: PartKind): PracticeRequest? {
        val assignment = state.assignment
        val method = state.plan.method
        val repeat = MethodDefaults.repeatCountFor(method)
        return when (kind) {
            PartKind.NewLesson -> assignment.newLesson?.let { lessonPractice(state, it, repeat) }
            PartKind.Recent -> assignment.recent?.let { revisionPractice(state, kind, it, repeat) }
            PartKind.Old -> assignment.old?.let { revisionPractice(state, kind, it, repeat) }
        }
    }

    private fun lessonPractice(
        state: HifzState,
        lesson: AssignedLesson,
        repeat: Int,
    ): PracticeRequest {
        val part = lesson.part
        return PracticeRequest(
            kind = PartKind.NewLesson,
            method = state.plan.method,
            pages = (part.firstPage..part.lastPage).toList(),
            firstAyah = part.first,
            lastAyah = part.last,
            ayahCount = part.ayahCount,
            repeatCount = repeat,
            lesson = part,
            mode = modeOf(lesson.isDone),
            printLayout = state.plan.printLayout,
        )
    }

    private fun revisionPractice(
        state: HifzState,
        kind: PartKind,
        group: PageGroup,
        repeat: Int,
    ): PracticeRequest {
        // A finished group can be practised again from its start; otherwise what is left of it.
        val pages = group.pagesLeft.ifEmpty { group.pages }
        val first = state.table.ayahsOn(pages.first()).first()
        val ayahCount = pages.sumOf { state.table.ayahsStartingOn(it).size }
        return PracticeRequest(
            kind = kind,
            method = state.plan.method,
            pages = pages,
            firstAyah = first,
            lastAyah = state.table.ayahsOn(pages.last()).last(),
            ayahCount = ayahCount,
            repeatCount = repeat,
            lesson = null,
            givenPages = group.pages,
            mode = modeOf(group.isDone),
            printLayout = state.plan.printLayout,
        )
    }

    private fun modeOf(isDone: Boolean): PracticeMode =
        if (isDone) PracticeMode.ExtraPractice else PracticeMode.Part
}
