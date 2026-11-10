package app.awn.quran.feature.hifz.method

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.fsrs.FsrsCard
import java.time.LocalDate

/** How well a page is known. [value] is stored in the database, so it never changes. */
@Suppress("MagicNumber") // The numbers are the stored values.
enum class PageStatus(val value: Int) {
    NotStarted(0),
    Learning(1),
    Memorised(2),
    Solid(3);

    val isKnown: Boolean
        get() = this == Memorised || this == Solid

    companion object {
        fun fromValue(value: Int): PageStatus =
            entries.firstOrNull { it.value == value }
                ?: error("Unknown page status $value in the hifz database.")
    }
}

/** The five ways to memorise. [storedName] is saved in the database, so it never changes. */
enum class HifzMethodId(val storedName: String) {
    SabaqSabqiManzil("sabaq_sabqi_manzil"),
    ThreeByThree("three_by_three"),
    AyahChain("ayah_chain"),
    FixedAyahs("fixed_ayahs"),
    TrackOnly("track_only");

    companion object {
        fun fromStoredName(name: String): HifzMethodId =
            entries.firstOrNull { it.storedName == name }
                ?: error("Unknown hifz method '$name' in the hifz database.")
    }
}

/** The size of one new lesson. */
sealed interface LessonSize {
    data object OnePage : LessonSize

    data object HalfPage : LessonSize

    data class Ayahs(val count: Int) : LessonSize {
        init {
            require(count >= 1) { "A lesson needs at least one ayah, got $count." }
        }
    }
}

/** The settings of the chosen method. Each method reads only the ones that apply to it. */
data class MethodSettings(
    val lessonSize: LessonSize = LessonSize.OnePage,
    /**
     * No rule reads this any more: old revision takes [revisionPageLimit] pages a day, and
     * [RevisionRound] states the round it makes. Kept so stored plans still read.
     */
    val manzilCycleDays: Int = DEFAULT_MANZIL_CYCLE_DAYS,
    /** Sabaq, Sabqi, Manzil: lessons younger than this many days are the recent lessons. */
    val recentDays: Int = DEFAULT_RECENT_DAYS,
    /** Methods with a fixed new lesson of ayahs. */
    val ayahsPerDay: Int = DEFAULT_AYAHS_PER_DAY,
    /** The most pages of revision one day asks for, so a missed day never piles up. */
    val revisionPageLimit: Int = DEFAULT_REVISION_PAGE_LIMIT,
    /** How old pages come back: Manzil's cycle, the user's own steps, or the memory model. */
    val revisionSpacing: RevisionSpacing = RevisionSpacing.ManzilCycle,
) {
    companion object {
        const val DEFAULT_MANZIL_CYCLE_DAYS = 7
        const val DEFAULT_RECENT_DAYS = 7
        const val DEFAULT_AYAHS_PER_DAY = 5
        const val DEFAULT_REVISION_PAGE_LIMIT = 10
        val manzilCycleChoices = listOf(7, 15, 30)
        val revisionLimitChoices = listOf(5, 10, 15, 20)
    }
}

/** How revision of old pages is spaced. */
sealed interface RevisionSpacing {
    /** Every old page once in each Manzil cycle, oldest revised first. */
    data object ManzilCycle : RevisionSpacing

    /**
     * A page comes back after each gap of [stepDays] in turn. Good moves one step on, Easy two,
     * Hard repeats the step and Forgot starts again at the first.
     */
    data class FixedSteps(val stepDays: List<Int> = DEFAULT_STEP_DAYS) : RevisionSpacing {
        init {
            require(stepDays.isNotEmpty()) { "Fixed spacing needs at least one step." }
            require(stepDays.all { it >= 1 }) { "Every step is at least one day: $stepDays." }
        }

        companion object {
            val DEFAULT_STEP_DAYS = listOf(1, 3, 7, 14, 30, 60)
        }
    }

    /** Each page's next day comes from the FSRS memory model and the user's grades. */
    data object Adaptive : RevisionSpacing
}

/**
 * The user's plan. [cursor] is the first ayah of the next new lesson; null starts from the first
 * page that is not known yet.
 */
data class HifzPlan(
    val method: HifzMethodId,
    val settings: MethodSettings,
    val cursor: AyahRef?,
    val printLayout: PageLayoutFamily,
    val startedOn: LocalDate,
)

/**
 * What the user knows of one page. [card] is the memory state used to time revision; it is null
 * until the page has had a graded review.
 */
data class PageRecord(
    val page: Int,
    val status: PageStatus,
    val learnedOn: LocalDate? = null,
    val lastRevisedOn: LocalDate? = null,
    val card: FsrsCard? = null,
    /** The index into [RevisionSpacing.FixedSteps.stepDays] of the page's next gap. */
    val spacingStep: Int = 0,
)

/** How the user rates a part, from worst to best. */
enum class PartGrade {
    Forgot,
    Hard,
    Good,
    Easy,
}

/**
 * How firmly the user knows one ayah of a new lesson, from not yet to very firm. [storedName] is
 * saved in the database, so it never changes.
 */
enum class AyahFirmness(val storedName: String) {
    NotYet("not_yet"),
    Shaky("shaky"),
    Firm("firm"),
    VeryFirm("very_firm");

    val isMemorised: Boolean
        get() = this != NotYet

    /** The page grade this firmness stands for; Not yet has none, because nothing was memorised. */
    val pageGrade: PartGrade?
        get() =
            when (this) {
                NotYet -> null
                Shaky -> PartGrade.Hard
                Firm -> PartGrade.Good
                VeryFirm -> PartGrade.Easy
            }

    companion object {
        fun fromStoredName(name: String): AyahFirmness =
            entries.firstOrNull { it.storedName == name }
                ?: error("Unknown ayah firmness '$name' in the hifz database.")
    }
}

/** What a finished part of a day was. */
enum class PartKind {
    NewLesson,
    Recent,
    Old,
}

/**
 * One saved part of a day, read back from the log. [pages] are the pages the part was given and
 * [gradedPages] the ones the user reached; a lesson saved before its last ayah is not [isComplete],
 * so it stays on Today with what is left.
 */
data class FinishedPart(
    val day: LocalDate,
    val kind: PartKind,
    val pages: List<Int>,
    val firstAyah: AyahRef?,
    val lastAyah: AyahRef?,
    val grade: PartGrade,
    val isComplete: Boolean = true,
    val gradedPages: List<Int> = pages,
)
