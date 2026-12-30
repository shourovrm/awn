@file:Suppress("TooManyFunctions") // One small composable per course screen.

package app.awn.quran.feature.learn.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.PackRepository
import app.awn.quran.core.data.RootRepository
import app.awn.quran.core.data.TranslationRepository
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.downloads.PackDownloads
import app.awn.quran.core.data.downloads.PackTransfer
import app.awn.quran.feature.learn.CourseAssets
import app.awn.quran.feature.learn.LearnRouteContent
import app.awn.quran.feature.learn.LearnServices
import app.awn.quran.feature.learn.course.CourseChoices
import app.awn.quran.feature.learn.course.LearnTracks
import app.awn.quran.feature.learn.course.LearningArabic
import app.awn.quran.feature.learn.course.RepositoryWordInfoSource
import app.awn.quran.feature.learn.course.RepositoryWordMeanings
import app.awn.quran.feature.learn.progress.LearnClock
import app.awn.quran.feature.learn.progress.LearnSettings
import app.awn.quran.feature.learn.session.FixedSource
import app.awn.quran.feature.learn.session.ItemRef
import app.awn.quran.feature.learn.session.QuestionFactory
import app.awn.quran.feature.learn.session.SessionController
import app.awn.quran.feature.learn.session.SessionDependencies
import app.awn.quran.feature.learn.session.SessionSource
import app.awn.quran.feature.learn.session.TodaySource
import app.awn.quran.feature.learn.words.CourseSnapshot
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the course screens read from the rest of the app. */
internal class CourseDependencies(
    val services: LearnServices,
    val translations: TranslationRepository,
    val packs: PackRepository,
    val downloads: PackDownloads,
    val arabic: LearningArabic,
    /** "en" or "bn". */
    val languageCode: String,
)

/** The course data once it is loaded, with the lookups the screens and sessions share. */
internal class CourseRuntime(
    val assets: CourseAssets,
    private val dependencies: CourseDependencies,
    val roots: RootRepository,
) {
    private val infoSource =
        RepositoryWordInfoSource(
            assets.forms,
            dependencies.arabic,
            RepositoryWordMeanings(dependencies.translations, dependencies.languageCode),
        )

    val lookups = CourseLookups(assets.content, assets.forms, infoSource, dependencies.languageCode)

    fun sessionDependencies(choices: CourseChoices) =
        SessionDependencies(
            repository = dependencies.services.courseRepository,
            factory = QuestionFactory(assets.forms, infoSource),
            content = assets.content,
            frequency = assets.forms,
            infoSource = infoSource,
            arabic = dependencies.arabic,
            planner = assets.planner,
            choices = choices,
            languageCode = dependencies.languageCode,
            celebratedLevels = { dependencies.services.settings.celebratedLevels.first() },
            roots = roots,
        )

    fun todaySource(choices: CourseChoices, extraNewWords: Int) =
        TodaySource(
            repository = dependencies.services.courseRepository,
            planner = assets.planner,
            choices = choices,
            clock = LearnClock.System,
            extraNewWords = extraNewWords,
        )
}

/** A sitting on screen: today's work, or a quiz the user started with its items. */
internal sealed interface SessionRequest {
    /** Today's work; [extraNewWords] is what "Learn more" has added to today's allowance. */
    data class Today(val extraNewWords: Int) : SessionRequest

    data class Quiz(val items: List<ItemRef>) : SessionRequest
}

/** The word-by-word pack that gives the course its meanings: the app language, else English. */
internal fun wordMeaningsPackId(languageCode: String): String =
    if (languageCode == "bn") "wbw_bn" else "wbw_en"

private const val ENGLISH_MEANINGS_PACK = "wbw_en"

/** What every course screen shares: the data, the state of the course and how to move. */
@Suppress("LongParameterList") // Holds what every course screen reads.
internal class CourseScreenContext(
    val dependencies: CourseDependencies,
    val runtime: CourseRuntime,
    val snapshot: CourseSnapshot,
    val choices: CourseChoices,
    val scope: CoroutineScope,
    val onRouteChange: (LearnRoute) -> Unit,
    val startSession: (SessionRequest) -> Unit,
) {
    val services: LearnServices
        get() = dependencies.services

    fun goHub() = onRouteChange(LearnRoute.Hub)

    fun goMore() = onRouteChange(LearnRoute.More)
}

/**
 * Draws the course screen for [route]; the routes that belong to the older lessons are drawn
 * elsewhere.
 */
@Composable
internal fun CourseRoutes(
    route: LearnRoute,
    onRouteChange: (LearnRoute) -> Unit,
    dependencies: CourseDependencies,
    runtime: CourseRuntime?,
    content: LearnRouteContent,
    onReviseAt: ((AyahRef) -> Unit)?,
    barActions: @Composable RowScope.() -> Unit,
    modifier: Modifier,
) {
    if (runtime == null) return
    val services = dependencies.services
    val snapshot by services.courseRepository.observeSnapshot().collectAsState(CourseSnapshot.Empty)
    val newWordsPerDay by
        services.settings.newWordsPerDay.collectAsState(LearnSettings.DEFAULT_NEW_WORDS_PER_DAY)
    val includeLetters by services.settings.includeLetters.collectAsState(false)
    var request by remember { mutableStateOf<SessionRequest?>(null) }
    val context =
        CourseScreenContext(
            dependencies = dependencies,
            runtime = runtime,
            snapshot = snapshot,
            choices = CourseChoices(newWordsPerDay, includeLetters),
            scope = rememberCoroutineScope(),
            onRouteChange = onRouteChange,
            startSession = { newRequest ->
                request = newRequest
                onRouteChange(LearnRoute.Session(newRequest is SessionRequest.Quiz))
            },
        )
    val dueAyahs = content.snapshot.dueToday
    val actions = hubActions(context)
    when (route) {
        LearnRoute.FirstOpen -> FirstOpenRoute(context, modifier)
        LearnRoute.CourseChoices -> CourseChoicesRoute(context, modifier)
        LearnRoute.Hub ->
            HubRoute(context, dueAyahs) {
                CourseHub(it, actions, modifier, barActions)
            }
        LearnRoute.More ->
            HubRoute(context, dueAyahs) {
                LearnMoreScreen(it, actions, onBack = context::goHub, modifier = modifier)
            }
        is LearnRoute.Track,
        is LearnRoute.SetPage,
        is LearnRoute.PageWords,
        is LearnRoute.CourseUnit -> TrackRoutes(route, context, actions, dueAyahs, modifier)
        is LearnRoute.Session -> SessionRouteOrHub(request, context, modifier)
        LearnRoute.QuizStart -> QuizStartRoute(context, modifier)
        LearnRoute.WordList,
        is LearnRoute.WordPage,
        is LearnRoute.WordAyahs,
        is LearnRoute.RootPage -> WordRoutes(route, context, content, modifier)
        LearnRoute.ReadingProgress,
        LearnRoute.ReviseAyahs ->
            ReadingOrReviseRoute(route, content, onReviseAt, context, modifier)
        LearnRoute.Sources,
        LearnRoute.Progress -> SourcesOrProgressRoute(route, context, modifier)
        else -> error("$route is not a course screen.")
    }
}

/** Groups the two screens that are built from the reading history rather than from the course. */
@Composable
private fun ReadingOrReviseRoute(
    route: LearnRoute,
    content: LearnRouteContent,
    onReviseAt: ((AyahRef) -> Unit)?,
    context: CourseScreenContext,
    modifier: Modifier,
) {
    if (route == LearnRoute.ReadingProgress) {
        ReadingProgressRoute(content, context, modifier)
    } else {
        ReviseAyahsRoute(content, onReviseAt, context, modifier)
    }
}

@Composable
private fun SourcesOrProgressRoute(
    route: LearnRoute,
    context: CourseScreenContext,
    modifier: Modifier,
) {
    val content = context.runtime.assets
    if (route == LearnRoute.Sources) {
        SourcesScreen(content.content.references, onBack = context::goMore, modifier = modifier)
    } else {
        CourseProgressScreen(
            progress =
                buildCourseProgress(
                    context.snapshot.wordsMet,
                    context.snapshot.knownRanks,
                    content.forms,
                ),
            onBack = context::goMore,
            modifier = modifier,
        )
    }
}

@Composable
private fun FirstOpenRoute(context: CourseScreenContext, modifier: Modifier) {
    FirstOpenScreen(
        onContinue = { includeLetters ->
            context.scope.launch {
                val settings = context.services.settings
                settings.setIncludeLetters(includeLetters)
                settings.setCourseStarted()
                context.goHub()
            }
        },
        modifier = modifier,
    )
}

/** The first question again, with today's answer ticked; saving keeps the cards and progress. */
@Composable
private fun CourseChoicesRoute(context: CourseScreenContext, modifier: Modifier) {
    FirstOpenScreen(
        includeLetters = context.choices.includeLetters,
        onContinue = { includeLetters ->
            context.scope.launch {
                context.services.settings.setIncludeLetters(includeLetters)
                context.goHub()
            }
        },
        modifier = modifier,
    )
}

private fun hubActions(context: CourseScreenContext): HubActions =
    HubActions(
        onStart = { context.startSession(SessionRequest.Today(extraNewWords = 0)) },
        onProgress = { context.onRouteChange(LearnRoute.Progress) },
        onWordList = { context.onRouteChange(LearnRoute.WordList) },
        onQuiz = { context.onRouteChange(LearnRoute.QuizStart) },
        onTrack = { context.onRouteChange(LearnRoute.Track(it)) },
        onReadingProgress = { context.onRouteChange(LearnRoute.ReadingProgress) },
        onReviseAyahs = { context.onRouteChange(LearnRoute.ReviseAyahs) },
        onNewWordsPerDay = { count ->
            context.scope.launch { context.services.settings.setNewWordsPerDay(count) }
        },
        onSources = { context.onRouteChange(LearnRoute.Sources) },
        onDownloadMeanings = {
            context.dependencies.downloads.request(
                wordMeaningsPackId(context.dependencies.languageCode),
            )
        },
        // Only the Quran words track draws these links, so Back returns to it.
        onLesson = {
            val track = LearnTracks.trackOf(it, context.runtime.assets.content)
            context.onRouteChange(LearnRoute.CourseUnit(it, track, isOpenedFromWords = true))
        },
        onChangeChoices = { context.onRouteChange(LearnRoute.CourseChoices) },
        onContinueUnit = { unit ->
            context.onRouteChange(LearnRoute.CourseUnit(unit.lessonId, unit.track))
        },
        // Opened from the home page, not from a track, so Back returns home.
        onStartLesson = { context.onRouteChange(LearnRoute.CourseUnit(it, track = null)) },
        onMore = { context.onRouteChange(LearnRoute.More) },
    )

@Composable
private fun SessionRouteOrHub(
    request: SessionRequest?,
    context: CourseScreenContext,
    modifier: Modifier,
) {
    if (request == null) {
        // The request is lost when the tab is rebuilt; there is nothing to continue.
        LaunchedEffect(Unit) { context.goHub() }
    } else {
        SessionRoute(
            request,
            context.runtime,
            context.choices,
            context.services.settings,
            startSession = context.startSession,
            onFinished = context::goHub,
            modifier,
        )
    }
}

@Composable
private fun QuizStartRoute(context: CourseScreenContext, modifier: Modifier) {
    QuizStartScreen(
        counts = quizCounts(context.snapshot, Instant.now().toEpochMilli()),
        onStart = { quizScope, length ->
            val nowMillis = Instant.now().toEpochMilli()
            val items = buildOwnQuiz(quizScope, length, context.snapshot, nowMillis)
            if (items.isNotEmpty()) context.startSession(SessionRequest.Quiz(items))
        },
        onBack = context::goHub,
        modifier = modifier,
    )
}

/** The Words screens: the list, a word, the ayahs of a word and the root of a word. */
@Composable
private fun WordRoutes(
    route: LearnRoute,
    context: CourseScreenContext,
    content: LearnRouteContent,
    modifier: Modifier,
) {
    when (route) {
        LearnRoute.WordList -> WordListRoute(context, modifier)
        is LearnRoute.WordPage -> WordPageRoute(route, context, modifier)
        is LearnRoute.WordAyahs -> WordAyahsRoute(route, context, modifier)
        is LearnRoute.RootPage -> RootPageRoute(route, context, content, modifier)
        else -> error("$route is not a word screen.")
    }
}

@Composable
private fun WordListRoute(context: CourseScreenContext, modifier: Modifier) {
    val lookups = context.runtime.lookups
    val snapshot = context.snapshot
    val rows by
        produceState(emptyList<WordListRow>(), snapshot, lookups) {
            value = withContext(Dispatchers.Default) { buildWordListRows(lookups, snapshot) }
        }
    WordListScreen(
        rows = rows,
        onOpen = { context.onRouteChange(LearnRoute.WordPage(it)) },
        onBack = context::goHub,
        modifier = modifier,
    )
}

/** The word page: swipes between the words of the set it was opened from. */
@Composable
private fun WordPageRoute(
    route: LearnRoute.WordPage,
    context: CourseScreenContext,
    modifier: Modifier,
) {
    val plan = rememberWordPagerPlan(route, context.runtime.lookups.frequency.formCount)
    WordPagerScreen(
        plan = plan,
        onBack = { context.onRouteChange(learnBackFrom(route) ?: LearnRoute.WordList) },
        modifier = modifier,
    ) { rank ->
        WordPageOfRank(
            rank,
            context,
            onOpenRoot = { root ->
                context.onRouteChange(
                    LearnRoute.RootPage(root, LearnRoute.WordPage(rank, route.from)),
                )
            },
            onOpenAyahs = {
                context.onRouteChange(
                    LearnRoute.WordAyahs(rank, LearnRoute.WordPage(rank, route.from)),
                )
            },
        )
    }
}

@Composable
private fun WordPageOfRank(
    rank: Int,
    context: CourseScreenContext,
    onOpenRoot: (WordRoot) -> Unit,
    onOpenAyahs: () -> Unit,
) {
    val lookups = context.runtime.lookups
    val snapshot = context.snapshot
    val details by
        produceState<WordDetails?>(null, rank, snapshot, lookups) {
            val nowMillis = Instant.now().toEpochMilli()
            value =
                withContext(Dispatchers.Default) {
                    buildWordDetails(lookups, snapshot, rank, nowMillis)
                }
        }
    val root by
        produceState<WordRoot?>(null, rank) {
            value = context.runtime.roots.rootOf(lookups.frequency.representative(rank))
        }
    details?.let { shown ->
        WordPageBody(
            details = shown,
            onReviseNow = { context.startSession(SessionRequest.Quiz(singleWordQuiz(rank))) },
            onAdd = { context.scope.launch { context.services.courseRepository.queueWord(rank) } },
            onOpenAyahs = onOpenAyahs,
            root = root,
            onOpenRoot = { root?.let(onOpenRoot) },
        )
    }
}

/** Builds the hub state off the main thread and draws [screen] with it: the hub or Words. */
@Composable
internal fun HubRoute(
    context: CourseScreenContext,
    dueAyahs: List<AyahRef>,
    screen: @Composable (HubState) -> Unit,
) {
    val meanings = rememberMeaningsState(context.dependencies)
    val snapshot = context.snapshot
    val choices = context.choices
    val lookups = context.runtime.lookups
    val unitProgress by context.services.unitProgress.all().collectAsState(emptyList())
    val state by
        produceState<HubState?>(
            null,
            snapshot,
            choices,
            meanings,
            dueAyahs,
            lookups,
            unitProgress,
        ) {
            value =
                withContext(Dispatchers.Default) {
                    val queue = context.services.queueToday(snapshot, choices)
                    val pace = context.services.courseRepository.pace()
                    val hub =
                        buildHubState(
                            lookups,
                            snapshot,
                            queue,
                            queue.minutes(pace),
                            choices,
                            dueAyahs.size,
                            meanings,
                        )
                    val card = continueUnitCard(unitProgress, lookups, snapshot, choices)
                    hub.copy(continueUnit = card)
                }
        }
    val sayingLoad =
        rememberSayingLoad(
            repository = context.services.snippets,
            languageCode = context.dependencies.languageCode,
            environment = LocalLearnEnvironment.current,
        )
    // The rows wait for the saying, so the card never appears after them and moves them down.
    val hubState = state
    if (hubState != null && sayingLoad != null) {
        screen(hubState.copy(sayings = sayingLoad.deck))
    }
}

@Composable
private fun rememberMeaningsState(dependencies: CourseDependencies): MeaningsState {
    val installed by
        remember(dependencies.packs) { dependencies.packs.installed() }.collectAsState(emptyList())
    val transfers by dependencies.downloads.transfers.collectAsState(emptyMap())
    val wantedId = wordMeaningsPackId(dependencies.languageCode)
    val isInstalled = installed.any { it.id == wantedId || it.id == ENGLISH_MEANINGS_PACK }
    return when {
        isInstalled -> MeaningsState.Ready
        transfers[wantedId].let { it is PackTransfer.Waiting || it is PackTransfer.Running } ->
            MeaningsState.Downloading
        else -> MeaningsState.Missing
    }
}

@Composable
private fun SessionRoute(
    request: SessionRequest,
    runtime: CourseRuntime,
    choices: CourseChoices,
    settings: LearnSettings,
    startSession: (SessionRequest) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier,
) {
    val controller =
        remember(request) {
            SessionController(
                sourceOf(request, runtime, choices),
                runtime.sessionDependencies(choices),
                isOwnQuiz = request is SessionRequest.Quiz,
            )
        }
    val scope = rememberCoroutineScope()
    LaunchedEffect(controller) { controller.start() }
    val state by controller.state.collectAsState()
    BackHandler(onBack = onFinished)
    val learnMore =
        if (request is SessionRequest.Today) {
            val count = choices.newWordsPerDay
            LearnMore(count) { startSession(SessionRequest.Today(request.extraNewWords + count)) }
        } else {
            null
        }
    SessionScreen(
        state = state,
        actions =
            SessionActions(
                onClose = onFinished,
                onNext = { scope.launch { controller.next() } },
                onRate = { rating -> scope.launch { controller.rate(rating) } },
                onAnswer = { optionIndex -> scope.launch { controller.answer(optionIndex) } },
                onKnowNewWord = { scope.launch { controller.knowNewWord() } },
                onLevelCelebrated = { level ->
                    scope.launch { settings.markLevelCelebrated(level) }
                },
            ),
        modifier = modifier,
        learnMore = learnMore,
    )
}

/** Today's work reads the database before each screen; a quiz is the list it was started with. */
private fun sourceOf(
    request: SessionRequest,
    runtime: CourseRuntime,
    choices: CourseChoices,
): SessionSource =
    when (request) {
        is SessionRequest.Today -> runtime.todaySource(choices, request.extraNewWords)
        is SessionRequest.Quiz -> FixedSource(request.items)
    }
