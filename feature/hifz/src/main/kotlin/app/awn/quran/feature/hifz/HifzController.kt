package app.awn.quran.feature.hifz

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.ScriptId
import app.awn.quran.feature.hifz.data.HifzBackup
import app.awn.quran.feature.hifz.data.HifzRepository
import app.awn.quran.feature.hifz.method.AyahFirmness
import app.awn.quran.feature.hifz.method.HifzMethodId
import app.awn.quran.feature.hifz.method.HifzPlan
import app.awn.quran.feature.hifz.method.HifzProgress
import app.awn.quran.feature.hifz.method.Journal
import app.awn.quran.feature.hifz.method.JournalEntry
import app.awn.quran.feature.hifz.method.MethodDefaults
import app.awn.quran.feature.hifz.method.MethodSettings
import app.awn.quran.feature.hifz.method.MistakeRecord
import app.awn.quran.feature.hifz.method.PageLayoutFamily
import app.awn.quran.feature.hifz.method.PageStatus
import app.awn.quran.feature.hifz.method.PageTable
import app.awn.quran.feature.hifz.method.PageTableLoader
import app.awn.quran.feature.hifz.method.PartGrade
import app.awn.quran.feature.hifz.method.PartKind
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the Hifz tab can show. */
sealed interface HifzScreenState {
    data object Loading : HifzScreenState

    /** No plan yet: the tab offers the choice of a method. */
    data object NoPlan : HifzScreenState

    data class Ready(val state: HifzState) : HifzScreenState
}

/** The Hifz tab's state and everything it can do; one per process, shared with the Quran screen. */
// The controller is the one place the tab and the practice bar both call, so it has many entries.
@Suppress("TooManyFunctions")
class HifzController(
    private val repository: HifzRepository,
    private val tables: PageTableLoader,
    private val scripts: Flow<ScriptId>,
    private val scope: CoroutineScope,
) {
    private val mutablePractice = MutableStateFlow<PracticeRequest?>(null)
    private var practiceCountedMillis = 0L
    private var practiceLastActivityMillis: Long? = null

    /** The part being practised on the Quran screen, null when none is. */
    val practice: StateFlow<PracticeRequest?> = mutablePractice.asStateFlow()

    /** The print the reader shows; "Change Mushaf" on the Method page moves the plan to it. */
    val readerLayout: Flow<PageLayoutFamily> = scripts.map { PageLayoutFamily.of(it) }

    val screenState: StateFlow<HifzScreenState> = flow {
        emitAll(stateOnStudyDay())
    }
        .stateIn(
            scope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            HifzScreenState.Loading,
        )

    /**
     * The state of today's study day. The day is read each time the flow is collected, so a
     * collection after 4:00 shows the new day's plan and files its saves under that day.
     */
    private fun stateOnStudyDay(): Flow<HifzScreenState> {
        val today = repository.today()
        return combine(
            repository.observePlan(),
            repository.observeRecords(),
            repository.observeFinishedOn(today),
            repository.observeMistakesSince(
                repository.dayStartMillis(today.minusDays(WEAK_SPOT_DAYS)),
            ),
            repository.observeJournalFrom(today.minusDays(Journal.WEEK_DAYS - 1)),
        ) { plan, records, finished, mistakes, week ->
            if (plan == null) {
                HifzScreenState.NoPlan
            } else {
                HifzScreenState.Ready(
                    HifzStateBuilder.build(
                        plan,
                        tables.load(plan.printLayout),
                        records,
                        finished,
                        mistakes,
                        today,
                        repository.studyZone(),
                        week,
                    ),
                )
            }
        }
    }

    /**
     * Starts the plan with [method], or changes its method and settings. Page records and the print
     * stay: an existing plan keeps its print, so a change of the reader's print never moves it.
     */
    fun chooseMethod(
        method: HifzMethodId,
        settings: MethodSettings = MethodDefaults.settingsFor(method),
    ) {
        scope.launch {
            val existing = repository.plan()
            val layout = existing?.printLayout ?: PageLayoutFamily.of(scripts.first())
            // A null cursor on a saved plan means the Quran is finished, so it stays null.
            val cursor =
                if (existing == null) tables.load(layout).allAyahs.first() else existing.cursor
            val plan =
                HifzPlan(
                    method = method,
                    settings = settings,
                    cursor = cursor,
                    printLayout = layout,
                    startedOn = existing?.startedOn ?: repository.today(),
                )
            repository.savePlan(plan)
        }
    }

    /**
     * The explicit "change Hifz print" action: moves the records, the saved parts and the plan to
     * the pages of [newFamily]. Nothing else moves the plan's print.
     */
    fun moveToPrint(newFamily: PageLayoutFamily) {
        scope.launch {
            val plan = checkNotNull(repository.plan()) { "The print can only change with a plan." }
            if (plan.printLayout != newFamily) {
                val pageMap =
                    HifzProgress.pageMap(tables.load(plan.printLayout), tables.load(newFamily))
                repository.movePrint(plan.copy(printLayout = newFamily), pageMap)
            }
        }
    }

    fun markPages(pages: IntRange, status: PageStatus) {
        scope.launch { repository.markPages(pages, status) }
    }

    /** Says the user has memorised everything up to [ayah]; see [HifzRepository.setKnownUpTo]. */
    fun setKnownUpTo(ayah: AyahRef) {
        scope.launch {
            repository.setKnownUpTo(
                tables.load(repository.plan()?.printLayout ?: return@launch),
                ayah,
            )
        }
    }

    /** Opens [kind] for practice and returns the request, or null when today has no such part. */
    @Suppress("ReturnCount") // Guards: tab not ready, no such part today.
    fun startPractice(kind: PartKind): PracticeRequest? {
        val ready = screenState.value as? HifzScreenState.Ready ?: return null
        val request = HifzStateBuilder.practiceFor(ready.state, kind) ?: return null
        mutablePractice.value = request
        practiceCountedMillis = 0L
        practiceLastActivityMillis = repository.nowMillis()
        return request
    }

    /** Opens the part the primary button offers, or returns null when today is done. */
    @Suppress("ReturnCount") // Guards: tab not ready, day done.
    fun startNextPart(): PracticeRequest? {
        val ready = screenState.value as? HifzScreenState.Ready ?: return null
        val next = ready.state.assignment.nextPart() ?: return null
        return startPractice(next)
    }

    /** Leaves practice without recording anything. */
    fun cancelPractice() {
        mutablePractice.value = null
        practiceCountedMillis = 0L
        practiceLastActivityMillis = null
    }

    /**
     * Says the user did something in the practice in progress, such as reciting or playing. Only
     * the time since the last activity counts, and at most [MAX_IDLE_MILLIS] of it.
     */
    fun notePracticeActivity() {
        val last = practiceLastActivityMillis ?: return
        val now = repository.nowMillis()
        practiceCountedMillis += (now - last).coerceIn(0L, MAX_IDLE_MILLIS)
        practiceLastActivityMillis = now
    }

    /**
     * Records the practised lesson with what the user said of each ayah and leaves practice. Ayahs
     * after the first Not yet stay for the next lesson. Extra practice records nothing.
     */
    fun saveLesson(firmness: Map<AyahRef, AyahFirmness>) {
        val request = mutablePractice.value ?: return
        val duration = practiceDuration()
        cancelPractice()
        if (request.mode == PracticeMode.ExtraPractice) return
        val lesson = checkNotNull(request.lesson) { "Only a new lesson has ayah answers." }
        scope.launch {
            val plan = checkNotNull(repository.plan()) { "Practice ended without a plan." }
            repository.finishLesson(tables.load(plan.printLayout), lesson, firmness, duration)
        }
    }

    /**
     * Records the practised revision with one grade per page reached and leaves practice. Returns
     * false, and keeps practice open, when no page was reached: nothing is saved then.
     */
    fun saveRevision(grades: Map<Int, PartGrade>): Boolean {
        val request = mutablePractice.value ?: return false
        require(request.kind != PartKind.NewLesson) { "A new lesson is saved with saveLesson." }
        val reached = grades.isNotEmpty()
        if (reached) finishRevision(request, grades)
        return reached
    }

    private fun finishRevision(request: PracticeRequest, grades: Map<Int, PartGrade>) {
        val duration = practiceDuration()
        cancelPractice()
        if (request.mode == PracticeMode.ExtraPractice) return
        scope.launch {
            repository.finishRevision(request.kind, request.givenPages, grades, duration)
        }
    }

    /** The practice time counted so far, including the stretch since the last activity. */
    private fun practiceDuration(): Long {
        notePracticeActivity()
        return practiceCountedMillis
    }

    /** Every saved part of the last [JOURNAL_DAYS] days, newest first, for the journal. */
    fun journal(): Flow<List<JournalEntry>> =
        repository.observeJournalFrom(repository.today().minusDays(JOURNAL_DAYS - 1))

    /** The mistakes of the journal's days, to count those of each entry. */
    fun journalMistakes(): Flow<List<MistakeRecord>> {
        val firstDay = repository.today().minusDays(JOURNAL_DAYS - 1)
        return repository.observeMistakesSince(repository.dayStartMillis(firstDay))
    }

    /** What the user last said of each ayah, for the page sheet of the map. */
    fun latestAnswers(): Flow<Map<AyahRef, AyahFirmness>> = repository.observeLatestAnswers()

    /** Records the mistakes of the practice in progress; extra practice records none. */
    fun recordMistakes(mistakes: List<MistakeRecord>) {
        if (mutablePractice.value?.mode == PracticeMode.ExtraPractice) return
        scope.launch { repository.recordMistakes(mistakes) }
    }

    /**
     * Forgets what the user learned and starts the plan again from the first ayah of its print. A
     * practice in progress is left unsaved, so it cannot write old results back.
     */
    suspend fun startAgain(): HifzBackup {
        cancelPractice()
        return repository.clearStudy(pageTable().allAyahs.first())
    }

    /** Puts back what [startAgain] removed. */
    suspend fun restoreStudy(backup: HifzBackup) = repository.restoreStudy(backup)

    fun today(): LocalDate = repository.today()

    /** The table of the print the plan follows, or of the reader's script before a plan exists. */
    suspend fun pageTable(): PageTable {
        val layout = repository.plan()?.printLayout ?: PageLayoutFamily.of(scripts.first())
        return tables.load(layout)
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L

        /**
         * The most practice time one stretch without activity counts. A practice left open, or a
         * phone put down during it, does not add its idle hours to the Journal.
         */
        const val MAX_IDLE_MILLIS = 30 * 60 * 1_000L
        const val JOURNAL_DAYS = 60L
        const val WEAK_SPOT_DAYS = 7L
    }
}
