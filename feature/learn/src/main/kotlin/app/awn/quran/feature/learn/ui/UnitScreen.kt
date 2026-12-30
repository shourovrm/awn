package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.softFill
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.CheckWithAnswer
import app.awn.quran.feature.learn.course.CourseLesson
import app.awn.quran.feature.learn.course.KnownLetters
import app.awn.quran.feature.learn.course.LearnTrack
import app.awn.quran.feature.learn.course.PracticeRun
import app.awn.quran.feature.learn.course.TrackUnit
import app.awn.quran.feature.learn.course.UnitAnswers
import app.awn.quran.feature.learn.course.UnitPage
import app.awn.quran.feature.learn.course.unitPages
import app.awn.quran.feature.learn.progress.resumePage
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Where a unit sits in its track, for the closing page. [letters] are the letters known once the
 * unit is finished; null when the unit teaches none.
 */
internal class UnitPlace(
    val track: LearnTrack,
    val number: Int,
    val next: TrackUnit?,
    val letters: KnownLetters? = null,
)

/** What the unit screen does when the user leaves it, finishes it or moves between its pages. */
internal class UnitActions(
    val onBack: () -> Unit,
    /** Called once, when the closing page first shows with every check answered. */
    val onFinished: (answers: UnitAnswers) -> Unit,
    val onNextUnit: (TrackUnit) -> Unit,
    /** Called with the page index each time a reading or check page is shown. */
    val onPageChange: (page: Int) -> Unit = {},
    /** Called each time the closing page is shown, so a finished unit opens on its first page. */
    val onDonePageShown: () -> Unit = {},
    /** Called when the user starts the unit again; the screen itself scrolls back to page one. */
    val onStartAgain: () -> Unit = {},
)

/**
 * A unit opened from a track: its reading screens, then its checks, then a closing page, one page
 * at a time. The user taps Next, swipes, or taps the bar; a check shows the explanation as soon as
 * an answer is picked.
 */
@Composable
internal fun UnitScreen(
    lesson: CourseLesson,
    languageCode: String,
    place: UnitPlace?,
    actions: UnitActions,
    modifier: Modifier = Modifier,
    soundsOffer: SoundsOfferState = SoundsOfferState.None,
    /** The page the user left this unit on; the unit opens there. */
    savedPage: Int = 0,
) {
    val text = lesson.text(languageCode)
    val pages = remember(text) { unitPages(text) }
    val pagerState =
        rememberPagerState(
            initialPage = resumePage(savedPage, pages.size),
            pageCount = { pages.size },
        )
    val scope = rememberCoroutineScope()
    // Starting again is a new attempt: its answers are empty and it can be finished once more.
    var attempt by rememberSaveable(lesson.id) { mutableIntStateOf(0) }
    var answers by remember(lesson.id, attempt) { mutableStateOf(UnitAnswers()) }
    // The seed is saved so that a turned screen keeps the same ten items.
    var practiceSeed by rememberSaveable(lesson.id, attempt) { mutableStateOf(Random.nextLong()) }
    var practiceRun by rememberPracticeRun(lesson.id, text, practiceSeed)
    val startAgain: () -> Unit = {
        attempt++
        scope.launch { pagerState.scrollToPage(0) }
        actions.onStartAgain()
    }
    val practiceAgain =
        practiceAgainAction(pages, pagerState, scope) { practiceSeed = Random.nextLong() }
    val backToCheck: (Int) -> Unit = { checkIndex ->
        scope.launch { pagerState.animateScrollToPage(pageOfCheck(pages, checkIndex)) }
    }
    ReportPage(pagerState, pages, attempt, answers, text.checks, actions)
    Column(modifier = modifier.fillMaxSize()) {
        PagerBar(
            title = text.title,
            currentPage = pagerState.currentPage,
            pageCount = pages.size,
            onBack = actions.onBack,
            menu = {
                StartAgainMenu(
                    description = stringResource(R.string.unit_options),
                    label = stringResource(R.string.unit_start_again),
                    onStartAgain = startAgain,
                )
            },
        )
        PageSteps(pages.size, pagerState)
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f).testTag(UNIT_PAGER_TAG),
        ) { index ->
            UnitPageContent(
                page = pages[index],
                answers = answers,
                onAnswersChange = { answers = it },
                checks = text.checks,
                practice = PracticeState(practiceRun) { practiceRun = it },
                offer = soundsOffer.takeIf { index == 0 && text.hasClips } ?: SoundsOfferState.None,
                place = place,
                actions = actions,
                onPracticeAgain = practiceAgain,
                onContinue = { scope.launch { pagerState.animateScrollToPage(index + 1) } },
                onCheckLeft = backToCheck,
            )
        }
    }
}

/** The pager page that shows the check with [checkIndex]. */
private fun pageOfCheck(pages: List<UnitPage>, checkIndex: Int): Int = pages.indexOfFirst {
    it is UnitPage.Check && it.index == checkIndex
}

/** Draws a fresh practice run and shows its page; null when the unit has no practice page. */
private fun practiceAgainAction(
    pages: List<UnitPage>,
    pagerState: PagerState,
    scope: CoroutineScope,
    drawNewRun: () -> Unit,
): (() -> Unit)? {
    val practicePage = pages.indexOf(UnitPage.Practice)
    if (practicePage < 0) return null
    return {
        drawNewRun()
        scope.launch { pagerState.animateScrollToPage(practicePage) }
    }
}

/**
 * Tells the caller which page is on screen. The closing page ends the unit only when every check is
 * answered. The finished step is recorded once in each [attempt].
 */
@Composable
private fun ReportPage(
    pagerState: PagerState,
    pages: List<UnitPage>,
    attempt: Int,
    answers: UnitAnswers,
    checks: List<CheckWithAnswer>,
    actions: UnitActions,
) {
    var finishReported by rememberSaveable(attempt) { mutableStateOf(false) }
    LaunchedEffect(pagerState.currentPage) {
        if (pages[pagerState.currentPage] != UnitPage.Done) {
            actions.onPageChange(pagerState.currentPage)
            return@LaunchedEffect
        }
        if (answers.unanswered(checks.size).isNotEmpty()) return@LaunchedEffect
        actions.onDonePageShown()
        if (!finishReported) {
            finishReported = true
            actions.onFinished(answers)
        }
    }
}

@Composable
private fun UnitPageContent(
    page: UnitPage,
    answers: UnitAnswers,
    onAnswersChange: (UnitAnswers) -> Unit,
    checks: List<CheckWithAnswer>,
    practice: PracticeState,
    offer: SoundsOfferState,
    place: UnitPlace?,
    actions: UnitActions,
    onPracticeAgain: (() -> Unit)?,
    onContinue: () -> Unit,
    onCheckLeft: (Int) -> Unit,
) {
    val pageModifier =
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.medium)
    when (page) {
        is UnitPage.Teaching ->
            Column(Modifier.fillMaxSize()) {
                TeachingPage(page, offer, Modifier.weight(1f).then(pageModifier))
                AwnButton(
                    label = stringResource(R.string.practice_next),
                    onClick = onContinue,
                    modifier = Modifier.fillMaxWidth().padding(AwnSpacing.screenMargin),
                )
            }
        is UnitPage.Quiz -> QuizPage(page.screen.questions, onContinue, pageModifier)
        UnitPage.Practice -> PracticePage(practice.run, practice.onChange, pageModifier)
        is UnitPage.Check ->
            CheckPage(
                check = page.check,
                chosen = answers.chosen[page.index],
                onChoose = { onAnswersChange(answers.choose(page.index, it)) },
                onContinue = onContinue,
                modifier = pageModifier,
            )
        UnitPage.Done -> {
            val checksLeft = answers.unanswered(checks.size)
            if (checksLeft.isEmpty()) {
                DonePage(
                    rightCount = answers.rightCount(checks),
                    checkCount = checks.size,
                    place = place,
                    actions = actions,
                    onPracticeAgain = onPracticeAgain,
                    modifier = pageModifier,
                )
            } else {
                ChecksLeftPage(
                    checksLeft = checksLeft,
                    onCheckLeft = { onCheckLeft(checksLeft.first()) },
                    modifier = pageModifier,
                )
            }
        }
    }
}

/** The closing page while checks are unanswered: which ones, and a way back to the first. */
@Composable
private fun ChecksLeftPage(checksLeft: List<Int>, onCheckLeft: () -> Unit, modifier: Modifier) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.unit_checks_left_title),
            style = AwnTypography.title,
            color = Awn.field.content,
        )
        val numbers = checksLeft.joinToString { (it + 1).toString() }
        MutedLine(stringResource(R.string.unit_checks_left, numbers))
        AwnButton(
            label = stringResource(R.string.unit_back_to_check, checksLeft.first() + 1),
            onClick = onCheckLeft,
            modifier = Modifier.fillMaxWidth().testTag(UNIT_CHECK_LEFT_TAG),
        )
    }
}

/** The practice run of the unit and how to change it. */
private class PracticeState(val run: PracticeRun, val onChange: (PracticeRun) -> Unit)

@Composable
private fun CheckPage(
    check: CheckWithAnswer,
    chosen: Int?,
    onChoose: (Int) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium)) {
        RichText(check.check.question, style = AwnTypography.title)
        check.check.ayah?.let { AyahCard(it, highlight = check.check.highlight) }
        check.check.options.forEachIndexed { index, option ->
            val state =
                when {
                    chosen == null -> AnswerRowState.Open
                    index == check.check.correctIndex -> AnswerRowState.Right
                    index == chosen -> AnswerRowState.Wrong
                    else -> AnswerRowState.Open
                }
            AnswerRow(
                markup = option,
                state = state,
                onClick = if (chosen == null) ({ onChoose(index) }) else null,
            )
        }
        if (chosen != null) {
            check.answerTitle?.let { RichText(it, style = AwnTypography.bodyStrong) }
            LessonBlocks(check.answerBlocks)
            AwnButton(
                label = stringResource(R.string.practice_next),
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DonePage(
    rightCount: Int,
    checkCount: Int,
    place: UnitPlace?,
    actions: UnitActions,
    onPracticeAgain: (() -> Unit)?,
    modifier: Modifier,
) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val letters = place?.letters
        Text(
            text =
                when {
                    letters != null -> knownLettersTitle(letters)
                    place != null -> stringResource(R.string.unit_done_numbered, place.number)
                    else -> stringResource(R.string.unit_done)
                },
            style = AwnTypography.title,
            color = Awn.field.content,
        )
        if (letters != null) KnownLettersGrid(letters)
        if (checkCount > 0) {
            MutedLine(stringResource(R.string.unit_checks_right, rightCount, checkCount))
        }
        val next = place?.next
        if (next != null) {
            Column(
                modifier =
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(AwnSpacing.small))
                        .background(Awn.field.softFill)
                        .padding(AwnSpacing.medium),
            ) {
                MutedLine(stringResource(R.string.unit_next_in, trackName(place.track)))
                Text(
                    text = stringResource(R.string.unit_numbered_title, next.number, next.title),
                    style = AwnTypography.bodyStrong,
                    color = Awn.field.content,
                )
            }
            AwnButton(
                label = stringResource(R.string.unit_next),
                onClick = { actions.onNextUnit(next) },
                modifier = Modifier.fillMaxWidth().testTag(UNIT_NEXT_TAG),
            )
        }
        if (onPracticeAgain != null) {
            QuietButton(
                label = stringResource(R.string.unit_practice_again),
                onClick = onPracticeAgain,
                modifier = Modifier.testTag(UNIT_PRACTICE_AGAIN_TAG),
            )
        }
        QuietButton(
            label = stringResource(R.string.unit_done_for_today),
            onClick = actions.onBack,
        )
    }
}

/** The name of a track as the hub and the unit pages show it. */
@Composable
internal fun trackName(track: LearnTrack): String =
    stringResource(
        when (track) {
            LearnTrack.Reading -> R.string.track_reading
            LearnTrack.Tajweed -> R.string.track_tajweed
            LearnTrack.Grammar -> R.string.track_grammar
            LearnTrack.Words -> R.string.track_words
        },
    )

internal const val UNIT_PRACTICE_AGAIN_TAG = "unit-practice-again"
internal const val UNIT_PAGER_TAG = "unit-pager"
internal const val UNIT_NEXT_TAG = "unit-next"
internal const val UNIT_CHECK_LEFT_TAG = "unit-check-left"
