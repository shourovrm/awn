package app.awn.quran.feature.hifz.data

import androidx.room.withTransaction
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.fsrs.StudyDay
import app.awn.quran.feature.hifz.method.AyahFirmness
import app.awn.quran.feature.hifz.method.FinishedPart
import app.awn.quran.feature.hifz.method.FixedStepsSwitch
import app.awn.quran.feature.hifz.method.HifzPlan
import app.awn.quran.feature.hifz.method.HifzProgress
import app.awn.quran.feature.hifz.method.JournalEntry
import app.awn.quran.feature.hifz.method.LessonPart
import app.awn.quran.feature.hifz.method.MistakeRecord
import app.awn.quran.feature.hifz.method.PageMarking
import app.awn.quran.feature.hifz.method.PageProgressRules
import app.awn.quran.feature.hifz.method.PageRecord
import app.awn.quran.feature.hifz.method.PageStatus
import app.awn.quran.feature.hifz.method.PageTable
import app.awn.quran.feature.hifz.method.PartGrade
import app.awn.quran.feature.hifz.method.PartKind
import app.awn.quran.feature.hifz.method.RevisionSpacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What [HifzRepository.clearStudy] removed or changed. */
data class HifzBackup(
    val plan: PlanEntity?,
    val pages: List<PageProgressEntity>,
    val sessions: List<SessionWithResults>,
    val mistakes: List<MistakeEntity>,
)

/**
 * Reads and writes the hifz database in the terms of the method code. Every write that touches
 * several rows is one transaction, so a crash never leaves a lesson half recorded. The day of every
 * record is the study day of [clock] in [zone]: a day starts at 04:00.
 */
// One function per thing the screens read or record.
@Suppress("TooManyFunctions")
class HifzRepository(
    private val database: HifzDatabase,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    private val dao = database.dao()

    fun today(): LocalDate = StudyDay.of(Instant.ofEpochMilli(clock()), zone())

    fun nowMillis(): Long = clock()

    fun studyZone(): ZoneId = zone()

    /** The instant the study day [day] starts, in milliseconds. */
    fun dayStartMillis(day: LocalDate): Long = StudyDay.startOf(day, zone()).toEpochMilli()

    fun observePlan(): Flow<HifzPlan?> = dao.observePlan().map { it?.toPlan() }

    fun observeRecords(): Flow<Map<Int, PageRecord>> =
        dao.observePages().map { rows -> rows.map { it.toRecord() }.associateBy { it.page } }

    fun observeFinishedOn(day: LocalDate): Flow<List<FinishedPart>> =
        dao.observeSessionsOn(day.toEpochDay()).map { rows -> rows.map { it.toFinishedPart() } }

    /** Every saved part from [firstDay] on, newest first. */
    fun observeJournalFrom(firstDay: LocalDate): Flow<List<JournalEntry>> =
        dao.observeSessionsFrom(firstDay.toEpochDay()).map { rows ->
            rows.map { it.toJournalEntry() }
        }

    /** What the user last said of each ayah they saved a lesson answer for. */
    fun observeLatestAnswers(): Flow<Map<AyahRef, AyahFirmness>> =
        dao.observeAyahAnswers().map { it.latestByAyah() }

    fun observeMistakesSince(sinceMillis: Long): Flow<List<MistakeRecord>> =
        dao.observeMistakesSince(sinceMillis).map { rows -> rows.map { it.toRecord() } }

    suspend fun plan(): HifzPlan? = dao.findPlan()?.toPlan()

    suspend fun records(): Map<Int, PageRecord> =
        dao.allPages().map { it.toRecord() }.associateBy { it.page }

    /**
     * Saves the plan. Switching to fixed steps sets each known page's step from the gap it already
     * has, so the steps start where the pages are rather than at the first step.
     */
    suspend fun savePlan(plan: HifzPlan) {
        database.withTransaction {
            val previous = dao.findPlan()?.toPlan()
            dao.upsertPlan(plan.toEntity())
            val steps = (plan.settings.revisionSpacing as? RevisionSpacing.FixedSteps)?.stepDays
            val wasFixed = previous?.settings?.revisionSpacing is RevisionSpacing.FixedSteps
            if (steps != null && !wasFixed) {
                val switched =
                    FixedStepsSwitch.recordsOnSwitch(records(), steps, today(), studyZone())
                dao.upsertPages(switched.values.map { it.toEntity() })
            }
        }
    }

    /**
     * Moves everything the database keeps by page to another print: the page records, the pages and
     * grades of each saved part, and the plan's print. [pageMap] gives the new page of each old
     * page; the plan is saved with [plan]'s print.
     */
    suspend fun movePrint(plan: HifzPlan, pageMap: Map<Int, Int>) {
        database.withTransaction {
            val moved = HifzProgress.remapRecords(records(), pageMap)
            dao.deleteAllPages()
            dao.upsertPages(moved.values.map { it.toEntity() })
            dao.upsertPlan(plan.toEntity())
            val sessions = dao.allSessions()
            sessions.forEach { session ->
                val pages = HifzProgress.remapPages(session.session.pages.pageNumbers(), pageMap)
                dao.updateSessionPages(session.session.id, pages.joinToString(","))
            }
            dao.deleteAllSessionPages()
            dao.insertSessionPages(sessions.flatMap { remappedGrades(it, pageMap) })
        }
    }

    private fun remappedGrades(
        session: SessionWithResults,
        pageMap: Map<Int, Int>,
    ): List<SessionPageEntity> {
        val grades = session.pages.associate { it.page to PartGrade.valueOf(it.grade) }
        return HifzProgress.remapGrades(grades, pageMap).map { (page, grade) ->
            SessionPageEntity(session.session.id, page, grade.name)
        }
    }

    private fun String.pageNumbers(): List<Int> =
        split(',').filter { it.isNotBlank() }.map { it.trim().toInt() }

    /**
     * Sets what the user says they know about [pages]; Not started removes the rows. A page that
     * already has a memory keeps it, and newly known pages come back spread over up to
     * [PageMarking.SPREAD_DAYS] days.
     */
    suspend fun markPages(pages: IntRange, status: PageStatus) {
        val nowMillis = clock()
        val day = today()
        database.withTransaction {
            if (status == PageStatus.NotStarted) {
                dao.deletePages(pages.toList())
            } else {
                val existing = records()
                val pageList = pages.toList()
                dao.upsertPages(
                    pageList.mapIndexed { index, page ->
                        PageMarking.markPage(
                                page = page,
                                status = status,
                                today = day,
                                nowMillis = nowMillis,
                                existing = existing[page],
                                firstRevisionInDays = PageMarking.spreadDays(index, pageList.size),
                            )
                            .toEntity()
                    },
                )
            }
        }
    }

    /**
     * Sets how far the user has memorised: the plan's next lesson starts after [ayah], and every
     * page that ends at or before [ayah] becomes Memorised unless it already has a known status.
     * The page [ayah] falls inside stays open because the rest of it is still to learn. Without a
     * plan nothing is written. After the last ayah the Quran is finished, so the cursor is cleared.
     */
    suspend fun setKnownUpTo(table: PageTable, ayah: AyahRef) {
        val nowMillis = clock()
        val day = today()
        database.withTransaction {
            val plan = dao.findPlan() ?: return@withTransaction
            val existing = records()
            val pagesBefore =
                (1..table.pageCount).filter { page ->
                    existing[page]?.status?.isKnown != true &&
                        table.ayahsOn(page).all { it <= ayah }
                }
            dao.upsertPages(
                pagesBefore.mapIndexed { index, page ->
                    PageMarking.markPage(
                            page = page,
                            status = PageStatus.Memorised,
                            today = day,
                            nowMillis = nowMillis,
                            existing = existing[page],
                            firstRevisionInDays = PageMarking.spreadDays(index, pagesBefore.size),
                        )
                        .toEntity()
                },
            )
            val next = table.ayahAfter(ayah)
            dao.upsertPlan(plan.copy(cursorSurah = next?.surah, cursorAyah = next?.ayah))
        }
    }

    /**
     * Records a saved new lesson: its pages, the plan's cursor, the log and what the user said of
     * each ayah. Ayahs after the first Not yet are saved as Not yet. The session's grade is the
     * weakest page grade, or Forgot when nothing was memorised; [durationMillis] is how long the
     * practice lasted.
     */
    suspend fun finishLesson(
        table: PageTable,
        part: LessonPart,
        firmness: Map<AyahRef, AyahFirmness>,
        durationMillis: Long,
    ) {
        val nowMillis = clock()
        val day = today()
        database.withTransaction {
            val plan = checkNotNull(dao.findPlan()) { "A lesson was finished without a plan." }
            val outcome =
                PageProgressRules.completeLesson(
                    table = table,
                    part = part,
                    firmness = firmness,
                    today = day,
                    nowMillis = nowMillis,
                    records = records(),
                )
            dao.upsertPages(outcome.records.map { it.toEntity() })
            dao.upsertPlan(
                plan.copy(
                    cursorSurah = outcome.nextCursor?.surah,
                    cursorAyah = outcome.nextCursor?.ayah,
                ),
            )
            val weakest = outcome.answers.values.filter { it.isMemorised }.minOrNull()
            val sessionId =
                dao.insertSession(
                    SessionEntity(
                        day = day.toEpochDay(),
                        kind = PartKind.NewLesson.storedName(),
                        pages = (part.firstPage..part.lastPage).joinToString(","),
                        firstSurah = part.first.surah,
                        firstAyah = part.first.ayah,
                        lastSurah = part.last.surah,
                        lastAyah = part.last.ayah,
                        grade = (weakest?.pageGrade ?: PartGrade.Forgot).name,
                        at = nowMillis,
                        isComplete = outcome.isComplete,
                        durationMillis = durationMillis,
                    ),
                )
            dao.insertSessionAyahs(
                outcome.answers.map { (ayah, answer) ->
                    SessionAyahEntity(sessionId, ayah.surah, ayah.ayah, answer.storedName)
                },
            )
        }
    }

    /**
     * Records a saved revision of the [pages] the part was given. Only the pages in [grades] were
     * reached: they are graded one by one, the others stay on Today. The caller saves nothing when
     * no page was reached.
     */
    suspend fun finishRevision(
        kind: PartKind,
        pages: List<Int>,
        grades: Map<Int, PartGrade>,
        durationMillis: Long,
    ) {
        require(kind != PartKind.NewLesson) { "A new lesson is finished with finishLesson." }
        require(grades.isNotEmpty()) { "A revision is saved with at least one graded page." }
        val nowMillis = clock()
        val day = today()
        database.withTransaction {
            val plan =
                checkNotNull(dao.findPlan()) { "A revision was finished without a plan." }.toPlan()
            val current = records()
            val updated = grades.map { (page, grade) ->
                val record = current[page] ?: PageRecord(page, PageStatus.NotStarted)
                PageProgressRules.gradeRevision(
                    record,
                    grade,
                    day,
                    nowMillis,
                    plan.settings.revisionSpacing,
                )
            }
            dao.upsertPages(updated.map { it.toEntity() })
            val donePages = finishedOn(day, kind).flatMap { it.gradedPages }.toSet() + grades.keys
            val sessionId =
                dao.insertSession(
                    SessionEntity(
                        day = day.toEpochDay(),
                        kind = kind.storedName(),
                        pages = pages.joinToString(","),
                        firstSurah = null,
                        firstAyah = null,
                        lastSurah = null,
                        lastAyah = null,
                        grade = grades.values.min().name,
                        at = nowMillis,
                        isComplete = donePages.containsAll(pages),
                        durationMillis = durationMillis,
                    ),
                )
            dao.insertSessionPages(
                grades.map { (page, grade) -> SessionPageEntity(sessionId, page, grade.name) },
            )
        }
    }

    private suspend fun finishedOn(day: LocalDate, kind: PartKind): List<FinishedPart> =
        dao.sessionsOn(day.toEpochDay()).map { it.toFinishedPart() }.filter { it.kind == kind }

    /**
     * Forgets what the user learned: the pages, the saved parts and the mistakes. The plan keeps
     * its method and settings; its next new lesson is at [firstAyah] again and it starts today.
     */
    suspend fun clearStudy(firstAyah: AyahRef): HifzBackup =
        database.withTransaction {
            val backup =
                HifzBackup(dao.findPlan(), dao.allPages(), dao.allSessions(), dao.mistakesSince(0))
            dao.deleteAllPages()
            dao.deleteAllSessions()
            dao.deleteAllSessionAyahs()
            dao.deleteAllSessionPages()
            dao.deleteAllMistakes()
            backup.plan?.let {
                dao.upsertPlan(
                    it.copy(
                        cursorSurah = firstAyah.surah,
                        cursorAyah = firstAyah.ayah,
                        startedOn = today().toEpochDay(),
                    ),
                )
            }
            backup
        }

    /** Puts back what [clearStudy] removed and the plan as it was. */
    suspend fun restoreStudy(backup: HifzBackup) {
        database.withTransaction {
            backup.plan?.let { dao.upsertPlan(it) }
            dao.upsertPages(backup.pages)
            backup.sessions.forEach { dao.insertSession(it.session) }
            dao.insertSessionAyahs(backup.sessions.flatMap { it.ayahs })
            dao.insertSessionPages(backup.sessions.flatMap { it.pages })
            dao.insertMistakes(backup.mistakes)
        }
    }

    suspend fun recordMistakes(mistakes: List<MistakeRecord>) {
        if (mistakes.isEmpty()) return
        dao.insertMistakes(mistakes.map { it.toEntity() })
    }
}
