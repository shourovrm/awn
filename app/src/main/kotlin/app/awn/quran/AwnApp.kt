package app.awn.quran

import android.content.res.Resources
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.core.ui.theme.ColourSettings
import app.awn.quran.core.ui.theme.LocalColourMode
import app.awn.quran.feature.listen.AudioBar
import app.awn.quran.feature.listen.PlayRangePanel
import app.awn.quran.feature.read.ReadField
import app.awn.quran.feature.read.quran.QuranScreen
import app.awn.quran.feature.read.quran.QuranScreenSlots
import app.awn.quran.feature.read.quran.QuranTarget
import app.awn.quran.feature.read.settings.PackListKind
import app.awn.quran.feature.read.settings.PageView
import app.awn.quran.feature.recite.MicrophoneAccess
import app.awn.quran.feature.recite.rememberMicrophonePermission
import app.awn.quran.feature.recite.rememberReciteCurrentAyah
import app.awn.quran.feature.recite.rememberReciteCurrentWord
import app.awn.quran.feature.recite.rememberReciteFocusedWord
import app.awn.quran.feature.recite.rememberReciteHintLetters
import app.awn.quran.feature.recite.rememberReciteWordProblems
import app.awn.quran.feature.recite.rememberReciteWordStates
import app.awn.quran.language.AppCompatLanguageApplier
import app.awn.quran.language.AppLanguage
import app.awn.quran.language.AppLanguageApplier
import app.awn.quran.language.FirstLaunchStep
import app.awn.quran.language.firstLaunchStep
import app.awn.quran.onboarding.LanguageScreen
import app.awn.quran.services.AwnServices
import app.awn.quran.tabs.AwnTab
import app.awn.quran.tabs.TabSlots
import app.awn.quran.tabs.defaultTabSlots
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun AwnApp(
    services: AwnServices,
    languageApplier: AppLanguageApplier = AppCompatLanguageApplier,
    tabSlots: TabSlots? = null,
) {
    val preferences = services.preferences
    val colourSettings by
        preferences.colourSettings.collectAsStateWithLifecycle(initialValue = ColourSettings())
    val colourMode = colourSettings.resolve(deviceIsDark = isSystemInDarkTheme())
    // null until DataStore has answered, so no first-launch screen flashes before the stored
    // answer.
    val noticeAccepted by
        preferences.noticeAccepted.collectAsStateWithLifecycle(initialValue = null)
    val languageChosen by
        preferences.languageChosen.collectAsStateWithLifecycle(initialValue = null)
    val coroutineScope = rememberCoroutineScope()

    CompositionLocalProvider(LocalColourMode provides colourMode) {
        val accepted = noticeAccepted
        val chosen = languageChosen
        if (accepted == null || chosen == null) {
            AwnTheme {}
            return@CompositionLocalProvider
        }
        when (firstLaunchStep(noticeAccepted = accepted, languageChosen = chosen)) {
            FirstLaunchStep.ChooseLanguage ->
                LanguageRoute(
                    onContinue = { language ->
                        coroutineScope.launch {
                            // The flag is written first: applying the language recreates the
                            // activity, and the screen must not come back afterwards.
                            preferences.markLanguageChosen()
                            languageApplier.apply(language)
                        }
                    },
                )
            FirstLaunchStep.Done -> {
                ProvideQuranPrint(services.readDependencies) {
                    AwnNavigation(
                        services,
                        colourSettings,
                        tabSlots ?: remember(services) { defaultTabSlots(services) },
                    )
                }
            }
        }
    }
}

/** Holds the highlighted language, which starts as the phone's language. */
@Composable
private fun LanguageRoute(onContinue: (AppLanguage) -> Unit) {
    val phoneLocale = Resources.getSystem().configuration.locales[0]
    var selectedTag by rememberSaveable {
        mutableStateOf(AppLanguage.preselectedFor(phoneLocale).languageTag)
    }
    val selected = AppLanguage.entries.first { it.languageTag == selectedTag }
    LanguageScreen(
        selected = selected,
        onSelect = { selectedTag = it.languageTag },
        onContinue = { onContinue(selected) },
    )
}

/**
 * Screens slide for [ScreenTransitions.SLIDE_MILLIS] ms. Navigation Compose's default is a 700 ms
 * cross-fade on every navigate and pop, which made Back feel slow; the four transitions below
 * replace it (NavTransitionsTest checks the NavHost in AwnNavHost.kt). The manifest opts out of the
 * system's predictive back, whose back-to-home animation shrank the whole app.
 */
@Composable
private fun AwnNavigation(
    services: AwnServices,
    colourSettings: ColourSettings,
    tabSlots: TabSlots,
) {
    val navController = rememberNavController()
    ApplyAppOrientation(services.readDependencies.settingsStore, navController)
    val viewModelFactory = remember(services) { AwnViewModelFactory(services) }
    // A fresh start opens the Quran tab; the choice survives rotation but nothing else.
    var selectedTabName by rememberSaveable { mutableStateOf(AwnTab.Quran.name) }
    // A page whose words the Learn tab should open; cleared once the tab has shown it.
    var learnPageWordsRequest by rememberSaveable { mutableStateOf<Int?>(null) }
    // A root whose page the Learn tab should open, from the Quran word card; cleared once shown.
    var learnRootRequest by remember { mutableStateOf<WordRoot?>(null) }
    // Where Back from those page words goes: the Quran page they were opened from.
    val pageWordsReturn = rememberPageWordsReturn()
    val tabNavigation =
        TabNavigation(navController = navController, selectTab = { selectedTabName = it.name })
    val pageWords =
        PageWordsNavigation(
            tabs = tabNavigation,
            currentTab = AwnTab.valueOf(selectedTabName),
            requestPageWords = { page -> learnPageWordsRequest = page },
            requestRootPage = { root -> learnRootRequest = root },
            returnTo = pageWordsReturn,
        )
    BindServiceNavigation(services, navController, pageWords)
    AwnNavHost(
        services = services,
        navController = navController,
        viewModelFactory = viewModelFactory,
        colourSettings = colourSettings,
        tabSlots = tabSlots,
        tabNavigation = tabNavigation,
        pageWords = pageWords,
        selected = AwnTab.valueOf(selectedTabName),
        learnPageWordsRequest = learnPageWordsRequest,
        onLearnPageWordsShown = { learnPageWordsRequest = null },
        learnRootRequest = learnRootRequest,
        onLearnRootRequestShown = { learnRootRequest = null },
    )
}

/**
 * The Quran screen with every feature plugged into its slots: the audio bar and play panel from
 * :feature:listen, the recite bar from :feature:recite, day and night from the app preferences.
 * [Routes.SURAH_ARGUMENT] and [Routes.AYAH_ARGUMENT] select an ayah, else [Routes.PAGE_ARGUMENT]
 * opens a page, else the page read last opens.
 */
@Composable
internal fun QuranRoute(
    services: AwnServices,
    entry: NavBackStackEntry,
    navigation: TabNavigation,
    pageWords: PageWordsNavigation,
    navController: NavController,
) {
    val target = quranTargetOf(entry)
    QuranRouteEffects(services)
    val nightToggle = rememberNightToggle(services.preferences)
    val isReciting by services.recite.isActive.collectAsStateWithLifecycle()
    val practice by services.hifz.controller.practice.collectAsStateWithLifecycle()
    val isAudioActive = rememberIsAudioActive(services)
    val busyState = rememberBusyState(services)
    val toggleBusy = rememberBusyToggle(services, busyState)
    // The audio bar maps a page to its ayahs in the print the reader shows.
    LaunchedEffect(services) {
        services.readDependencies.settingsStore.settings
            .map { it.script }
            .distinctUntilChanged()
            .collect(services.audio::useScript)
    }
    val slots =
        QuranScreenSlots(
            audioBar = { currentPage -> QuranAudioBar(services, currentPage) },
            playPanel = { selected, currentPage ->
                PlayRangePanel(services.audio, selected, currentPage)
            },
            onPlayFrom = services.audio.controller::playFrom,
            reciteBar = { onExit -> ReciteBarOrDownload(services, onExit) },
            onReciteFrom = services.recite::reciteFrom,
            reciteWordStates = { rememberReciteWordStates(services.recite) },
            reciteWordProblems = { rememberReciteWordProblems(services.recite) },
            reciteHintLetters = { rememberReciteHintLetters(services.recite) },
            isNight = nightToggle.isNight,
            onToggleNight = nightToggle.toggle,
            onOpenIndex = { navigation.showTab(AwnTab.Quran) },
            onBackWhenIdle = { navController.leaveQuran() },
            onOpenSearch = navigation::openSearch,
            onOpenPageWords = pageWords::showPageWords,
            onOpenSettings = navigation::openSettings,
            onOpenTafsirDownloads = {
                navController.navigate(packListRoute(PackListKind.Tafsir))
            },
            onPlayRange = { first, last -> services.audio.controller.playRange(first, last) },
            isReciteActive = isReciting,
            reciteCurrentAyah = { rememberReciteCurrentAyah(services.recite) },
            reciteCurrentWord = { rememberReciteCurrentWord(services.recite) },
            reciteFocusedWord = { rememberReciteFocusedWord(services.recite) },
            onReciteFocusWord = services.recite::focusWord,
            hifzBar =
                hifzBarSlot(
                    services,
                    isPracticing = practice != null,
                    onOpenPageWords = pageWords::showPageWords,
                ),
            isAudioActive = isAudioActive,
            busyState = { busyState },
            onToggleBusy = toggleBusy,
        )
    AwnTheme(field = ReadField) {
        Box(Modifier.fillMaxSize()) {
            QuranScreen(dependencies = services.readDependencies, slots = slots, target = target)
        }
    }
}

/** Where the Quran screen opens: an ayah, a page, or null for the last place read. */
private fun quranTargetOf(entry: NavBackStackEntry): QuranTarget? {
    val arguments = entry.arguments
    val page = arguments?.getInt(Routes.PAGE_ARGUMENT)?.takeIf { it != Routes.NOT_GIVEN }
    val surah = arguments?.getInt(Routes.SURAH_ARGUMENT)?.takeIf { it != Routes.NOT_GIVEN }
    val ayah = arguments?.getInt(Routes.AYAH_ARGUMENT)?.takeIf { it != Routes.NOT_GIVEN }
    val script =
        arguments
            ?.getString(Routes.SCRIPT_ARGUMENT)
            ?.takeIf { it != Routes.NO_SCRIPT }
            ?.let {
                ScriptId.valueOf(it)
            }
    val view =
        arguments
            ?.getString(Routes.VIEW_ARGUMENT)
            ?.takeIf { it != Routes.NO_VIEW }
            ?.let { PageView.valueOf(it) }
    return when {
        surah != null && ayah != null -> QuranTarget.Ayah(AyahRef(surah, ayah), script, view)
        page != null -> QuranTarget.Page(page, script, view)
        else -> null
    }
}

/**
 * The audio bar with its microphone: the recite bar takes the bar's place, and the Quran screen
 * enters recite mode by itself when the controller turns active.
 */
@Composable
private fun QuranAudioBar(services: AwnServices, currentPage: Int) {
    val microphone = rememberMicrophonePermission()
    AudioBar(
        services.audio,
        currentPage,
        onRecite = { ayah ->
            // Shown while reciting too: the microphone then goes back to the recitation where the
            // listening left off instead of loading it again.
            if (!services.recite.isActive.value) {
                services.recite.reciteFrom(ayah)
            } else {
                when (microphone.access) {
                    MicrophoneAccess.Granted -> services.recite.resumeReciting()
                    MicrophoneAccess.CanAsk -> microphone.requestAccess()
                    else -> microphone.openAppSettings()
                }
            }
        },
    )
}
