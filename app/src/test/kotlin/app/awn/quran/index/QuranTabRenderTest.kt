package app.awn.quran.index

import android.app.Application
import android.content.ComponentName
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.ui.theme.ColourMode
import app.awn.quran.core.ui.theme.LocalColourMode
import app.awn.quran.feature.duas.content.AyahPassage
import app.awn.quran.feature.duas.content.LocalName
import app.awn.quran.feature.duas.content.Topic
import app.awn.quran.feature.duas.content.TopicCatalogue
import app.awn.quran.feature.duas.content.TopicCategory
import app.awn.quran.feature.duas.content.TopicPart
import app.awn.quran.tabs.AwnTab
import app.awn.quran.tabs.AwnTabBar
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.Shadows
import org.robolectric.annotation.Config

/** Renders the Quran tab and the tab bar in Awn and Black modes at font scales 1.0 and 1.3. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp", application = Application::class)
class QuranTabRenderTest(private val mode: ColourMode, private val fontScale: Float) {

    @get:Rule val composeRule = createComposeRule()

    init {
        val application = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(application.packageManager)
            .addActivityIfNotPresent(
                ComponentName(application.packageName, "androidx.activity.ComponentActivity"),
            )
    }

    private val chapters =
        (1..114).map { number ->
            Chapter(
                number = number,
                nameArabic = "س$number",
                nameSimple = "Surah $number",
                nameBangla = null,
                versesCount = 7,
                revelationPlace = "makkah",
                bismillahPre = true,
            )
        }
    private val surahPages = (1..114).associateWith { it * 5 - 4 }
    private val juzPages = (1..30).associateWith { it * 20 - 19 }

    private val content =
        IndexContent(
            script = ScriptId.V2,
            chapters = chapters,
            surahRows = buildSurahRows(chapters, surahPages, juzPages),
            juzRows = buildJuzRows(chapters, juzPages),
        )

    private val state =
        IndexState(
            content = content,
            continueReading =
                ContinueReading(
                    page = 294,
                    chapter = chapters[17],
                    firstWord = WordKey(18, 5, 1),
                    isStart = false,
                ),
            recentPages = listOf(RecentRow(page = 294, surah = 18)),
            bookmarks =
                listOf(
                    BookmarkEntry.AyahMark(
                        AyahRef(2, 255),
                        page = 42,
                        createdAt = 2,
                        translation = "The Living",
                    ),
                    BookmarkEntry.PageMark(page = 562, createdAt = 1, surah = 67),
                ),
        )

    private val topics =
        HomeTopics(
            duaCount = 89,
            duaGroupCount = 17,
            topics =
                TopicCatalogue(
                    categories = listOf(TopicCategory("family", LocalName("Family", "পরিবার"))),
                    topics =
                        listOf(
                            Topic(
                                key = "parents",
                                categoryKey = "family",
                                name = LocalName("Parents", "মা-বাবা"),
                                parts =
                                    listOf(
                                        TopicPart(
                                            "kindness",
                                            LocalName("Kindness", ""),
                                            listOf(AyahPassage(17, 23, 24)),
                                        ),
                                    ),
                                duasGroupKey = null,
                            ),
                        ),
                ),
        )

    private val opened = mutableListOf<String>()

    private fun show() {
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalColourMode provides mode,
                LocalDensity provides Density(density.density, fontScale = fontScale),
            ) {
                QuranTabScreen(
                    state = state,
                    topics = topics,
                    actions =
                        QuranTabActions(
                            onSearch = {},
                            onSettings = {},
                            onDuas = { opened += "duas" },
                            onTopic = { opened += it },
                            onOpen = { page, ayah -> opened += "page $page ${ayah?.ayah}" },
                        ),
                    onSortChange = { opened += it.name },
                )
            }
        }
    }

    private fun openTab(name: String) {
        composeRule.onNode(hasText(name) and isSelectable()).performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun theContinueBlockNamesTheSurahAndPageAndOpensThePage() {
        show()

        composeRule.onNodeWithText("Surah 18, page 294").assertIsDisplayed()
        composeRule.onNodeWithText("Continue reading").performClick()

        assertEquals(listOf("page 294 null"), opened)
    }

    @Test
    fun theTabsStayAndABookButtonResumesOnceTheBlockHasScrolledAway() {
        show()
        composeRule.onNodeWithContentDescription("Continue reading").assertDoesNotExist()

        composeRule.onNodeWithTag(SURAH_LIST_TAG).performScrollToIndex(60)

        composeRule.onNodeWithText("Surahs").assertIsDisplayed()
        composeRule.onNodeWithText("Saved").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Continue reading").performClick()
        assertEquals(listOf("page 294 null"), opened)
    }

    @Test
    fun theJuzTabListsWhereEachJuzStarts() {
        show()

        openTab("Juz")

        composeRule.onNodeWithText("Surah 1 1:1").assertIsDisplayed()
    }

    @Test
    fun theTopicsTabStartsWithTheDuasAndOpensATopic() {
        show()

        openTab("Topics")
        composeRule.onNodeWithText("89 duas in 17 groups").performClick()
        composeRule.onNodeWithText("Family").assertIsDisplayed()
        composeRule.onNodeWithText("2 ayahs").assertIsDisplayed()
        composeRule.onNodeWithText("Parents").performClick()

        assertEquals(listOf("duas", "parents"), opened)
    }

    @Test
    fun theSavedTabShowsRecentPagesAndBookmarksWithTheirTranslation() {
        show()

        openTab("Saved")
        composeRule.onNodeWithText("Page 294").assertIsDisplayed()
        composeRule.onNodeWithText("Whole page").assertIsDisplayed()
        composeRule.onNodeWithText("The Living").performClick()

        assertEquals(listOf("page 42 255"), opened)
    }

    @Test
    fun theBookmarksHeadingChangesTheirOrder() {
        show()

        openTab("Saved")
        composeRule.onNodeWithText("Newest first").performClick()
        composeRule.onNodeWithText("In Quran order").performClick()

        assertEquals(listOf("Position"), opened)
    }

    @Test
    fun draggingTheHandleToTheBottomReachesTheLastJuz() {
        show()
        composeRule.mainClock.autoAdvance = false
        // The handle shows only while the list moves.
        composeRule.onNodeWithTag(SURAH_LIST_TAG).performTouchInput { swipeUp() }
        composeRule.mainClock.advanceTimeBy(HANDLE_FADE_IN_MILLIS)

        composeRule.onNodeWithTag(JUZ_SCROLL_HANDLE_TAG).performTouchInput {
            down(topCenter)
            moveTo(center)
            moveTo(bottomCenter)
        }
        composeRule.mainClock.advanceTimeBy(HANDLE_FADE_IN_MILLIS)

        composeRule.onNodeWithText("Surah 78").assertIsDisplayed()
    }

    @Test
    fun theTabBarShowsThreeDestinations() {
        composeRule.setContent {
            CompositionLocalProvider(LocalColourMode provides mode) {
                AwnTabBar(selected = AwnTab.Learn, onSelect = {})
            }
        }

        composeRule.onNodeWithText("Quran").assertIsDisplayed()
        composeRule.onNodeWithText("Learn").assertIsDisplayed()
        composeRule.onNodeWithText("Hifz").assertIsDisplayed()
    }

    companion object {
        const val HANDLE_FADE_IN_MILLIS = 300L

        @JvmStatic
        @Parameters(name = "{0} at font scale {1}")
        fun parameters(): List<Array<Any>> =
            listOf(
                arrayOf(ColourMode.Awn, 1.0f),
                arrayOf(ColourMode.Awn, 1.3f),
                arrayOf(ColourMode.Black, 1.0f),
                arrayOf(ColourMode.Black, 1.3f),
            )
    }
}
