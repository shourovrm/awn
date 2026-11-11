package app.awn.quran

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.ui.theme.ColourSettings
import app.awn.quran.feature.learn.LearnScreen
import app.awn.quran.feature.read.settings.PageView
import app.awn.quran.index.BookmarksScreen
import app.awn.quran.index.IndexViewModel
import app.awn.quran.index.QuranTabScreen
import app.awn.quran.notice.LearnNoticeGate
import app.awn.quran.search.SearchScreen
import app.awn.quran.search.SearchViewModel
import app.awn.quran.search.SpeechModelOffer
import app.awn.quran.search.VoiceSearchActions
import app.awn.quran.search.VoiceSearchSlot
import app.awn.quran.search.VoiceSearchViewModel
import app.awn.quran.services.AwnServices
import app.awn.quran.tabs.AwnTab
import app.awn.quran.tabs.TabActions
import app.awn.quran.tabs.TabSlots
import app.awn.quran.tabs.TabsHost
import app.awn.quran.tabs.TodayNavigation
import app.awn.quran.tabs.rememberTodayTiles
import kotlinx.coroutines.launch

/**
 * Lets the services open an ayah in the Quran screen and a root page in the Learn tab through this
 * navigation, for as long as it is shown. Revision moves to the next due ayah through the first.
 */
@Composable
internal fun BindServiceNavigation(
    services: AwnServices,
    navController: NavController,
    pageWords: PageWordsNavigation,
) {
    DisposableEffect(navController) {
        services.openQuranAt = { ayah, script, view ->
            navController.openQuran(page = null, ayah = ayah, script = script, view = view)
        }
        onDispose { services.openQuranAt = { _, _, _ -> } }
    }
    DisposableEffect(pageWords) {
        services.openRootPage = { root, quranPage -> pageWords.showRootPage(root, quranPage) }
        onDispose { services.openRootPage = { _, _ -> } }
    }
}

/** The screens of the app: the tabs, the Quran screen and the screens that open above them. */
@Composable
internal fun AwnNavHost(
    services: AwnServices,
    navController: NavHostController,
    viewModelFactory: ViewModelProvider.Factory,
    colourSettings: ColourSettings,
    tabSlots: TabSlots,
    tabNavigation: TabNavigation,
    pageWords: PageWordsNavigation,
    selected: AwnTab,
    learnPageWordsRequest: Int?,
    onLearnPageWordsShown: () -> Unit,
    learnRootRequest: WordRoot?,
    onLearnRootRequestShown: () -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = Routes.TABS,
        enterTransition = ScreenTransitions.enter,
        exitTransition = ScreenTransitions.exit,
        popEnterTransition = ScreenTransitions.popEnter,
        popExitTransition = ScreenTransitions.popExit,
    ) {
        composable(
            route = Routes.QURAN,
            arguments =
                listOf(
                    optionalIntArgument(Routes.PAGE_ARGUMENT),
                    optionalIntArgument(Routes.SURAH_ARGUMENT),
                    optionalIntArgument(Routes.AYAH_ARGUMENT),
                    navArgument(Routes.SCRIPT_ARGUMENT) {
                        type = NavType.StringType
                        defaultValue = Routes.NO_SCRIPT
                    },
                    navArgument(Routes.VIEW_ARGUMENT) {
                        type = NavType.StringType
                        defaultValue = Routes.NO_VIEW
                    },
                ),
        ) { entry ->
            QuranRoute(services, entry, tabNavigation, pageWords, navController)
        }
        indexDestinations(navController, viewModelFactory, services)
        settingsDestinations(services, navController, viewModelFactory, colourSettings)
        composable(Routes.TABS) {
            TabsRoute(
                services = services,
                viewModelFactory = viewModelFactory,
                navigation = tabNavigation,
                pageWords = pageWords,
                selected = selected,
                tabSlots = tabSlots,
                learnPageWordsRequest = learnPageWordsRequest,
                onLearnPageWordsShown = onLearnPageWordsShown,
                learnRootRequest = learnRootRequest,
                onLearnRootRequestShown = onLearnRootRequestShown,
            )
        }
    }
}

@Composable
private fun TabsRoute(
    services: AwnServices,
    viewModelFactory: ViewModelProvider.Factory,
    navigation: TabNavigation,
    pageWords: PageWordsNavigation,
    selected: AwnTab,
    tabSlots: TabSlots,
    learnPageWordsRequest: Int?,
    onLearnPageWordsShown: () -> Unit,
    learnRootRequest: WordRoot?,
    onLearnRootRequestShown: () -> Unit,
) {
    val tabActions = TabActions(navigation::openSettings, navigation::openQuran)
    val todayNavigation =
        TodayNavigation(
            openLearnTab = { navigation.selectTab(AwnTab.Learn) },
            openHifzTab = { navigation.selectTab(AwnTab.Hifz) },
            reviseAt = { ayah, limit ->
                navigation.openQuran(page = null, ayah = ayah)
                services.recite.reviseAt(ayah, limit = limit)
            },
        )
    TabsHost(
        selected = selected,
        onSelect = navigation.selectTab,
        quranTab = {
            val viewModel: IndexViewModel = viewModel(factory = viewModelFactory)
            val state by viewModel.state.collectAsStateWithLifecycle()
            QuranTabScreen(
                state = state,
                todayTiles =
                    rememberTodayTiles(tabSlots.hifzToday, tabSlots.learnToday, todayNavigation),
                actions = navigation.quranTabActions(),
                duaCount = rememberDuaCount(services),
                topicCount = rememberTopicCount(services),
            )
        },
        learnTab = {
            LearnNoticeGate(services.preferences) {
                LearnScreen(
                    quranText = services.coreData.quranText,
                    translations = services.coreData.translations,
                    packs = services.coreData.packs,
                    downloads = services.coreData.packDownloads,
                    roots = services.coreData.roots,
                    wordSound = services.learnWordSound,
                    pageLinks = rememberLearnPageLinks(services, navigation),
                    pageWordsRequest = learnPageWordsRequest,
                    onPageWordsRequestHandled = onLearnPageWordsShown,
                    onPageWordsBack = pageWords::leavePageWords,
                    rootRequest = learnRootRequest,
                    onRootRequestHandled = onLearnRootRequestShown,
                    onReviseAt = { ayah ->
                        navigation.openQuran(page = null, ayah = ayah)
                        services.recite.reviseAt(ayah)
                    },
                    onOpenAyah = { ayah -> navigation.openQuran(page = null, ayah = ayah) },
                    barActions = { LearnBarActions(navigation) },
                )
            }
        },
        hifzTab = { tabSlots.hifzTab(tabActions) },
    )
}

private fun optionalIntArgument(name: String) =
    navArgument(name) {
        type = NavType.IntType
        defaultValue = Routes.NOT_GIVEN
    }

/**
 * Opens the Quran screen directly above the tabs and drops the screens between, so Back always
 * returns to the tab.
 */
internal fun NavController.openQuran(page: Int?, ayah: AyahRef?) {
    openQuran(page, ayah, script = null, view = null)
}

/**
 * [openQuran] in [script] and [view] for this visit only, when they are given; the saved print and
 * view are kept.
 */
internal fun NavController.openQuran(
    page: Int?,
    ayah: AyahRef?,
    script: ScriptId?,
    view: PageView?,
) {
    navigate(Routes.quran(page, ayah, script, view)) {
        popUpTo(Routes.TABS) { inclusive = false }
        launchSingleTop = true
    }
}

private fun NavGraphBuilder.indexDestinations(
    navController: NavController,
    viewModelFactory: ViewModelProvider.Factory,
    services: AwnServices,
) {
    composable(Routes.BOOKMARKS) {
        val viewModel: IndexViewModel = viewModel(factory = viewModelFactory)
        val state by viewModel.state.collectAsStateWithLifecycle()
        BookmarksScreen(
            state = state,
            onSortChange = viewModel::setSort,
            onBack = { navController.popBackStack() },
            onOpen = navController::openQuran,
        )
    }
    collectionDestinations(services, navController)
    composable(Routes.SEARCH) {
        val viewModel: SearchViewModel = viewModel(factory = viewModelFactory)
        val voiceViewModel: VoiceSearchViewModel = viewModel(factory = viewModelFactory)
        val state by viewModel.state.collectAsStateWithLifecycle()
        val voiceState by voiceViewModel.state.collectAsStateWithLifecycle()
        val speechModelState by services.speechModel.state.collectAsStateWithLifecycle()
        val typedQuery by viewModel.typedQuery.collectAsStateWithLifecycle()
        val coroutineScope = rememberCoroutineScope()
        SearchScreen(
            typedQuery = typedQuery,
            state = state,
            onQueryChange = viewModel::setQuery,
            onBack = { navController.popBackStack() },
            onOpen = navController::openQuran,
            onOpenSurah = { surah ->
                coroutineScope.launch {
                    navController.openQuran(page = viewModel.firstPageOf(surah), ayah = null)
                }
            },
            onOpenRoot = { root, page -> services.openRootPage(root, page) },
            voice =
                VoiceSearchSlot(
                    state = voiceState,
                    speechModel =
                        SpeechModelOffer(speechModelState, services.speechModel.totalBytes),
                    actions =
                        VoiceSearchActions(
                            onStart = voiceViewModel::startListening,
                            onStop = voiceViewModel::stopListening,
                            onClose = voiceViewModel::close,
                            onDownloadModel = { services.speechModel.download() },
                            onCancelDownload = services.speechModel::cancel,
                        ),
                    onOpen = voiceViewModel::open,
                ),
        )
    }
}
