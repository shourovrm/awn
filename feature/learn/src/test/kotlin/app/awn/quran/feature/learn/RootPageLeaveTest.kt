package app.awn.quran.feature.learn

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.downloads.PackDownloads
import app.awn.quran.core.data.fakes.FakePackRepository
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.core.data.fakes.FakeRootRepository
import app.awn.quran.core.data.fakes.FakeTranslationRepository
import app.awn.quran.core.data.fakes.InMemoryWantedPackStore
import app.awn.quran.core.data.fakes.RecordingPackWorkScheduler
import app.awn.quran.core.ui.theme.AwnTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Back from a root page the Quran word card opened returns to the Quran page, and Learn goes home
 * first. Without that, the root page stayed as Learn's screen after the Quran page was shown again,
 * and on the next visit to Learn neither Back nor the arrow could leave it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RootPageLeaveTest {

    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test
    fun backFromARootPageOpenedFromTheQuranLeavesLearnAtItsHome() {
        val services = LearnServices.get(context)
        runBlocking {
            services.settings.setIncludeLetters(true)
            services.settings.setCourseStarted()
        }
        var backToQuranCalls = 0
        composeRule.setContent {
            AwnTheme {
                LearnScreen(
                    quranText = FakeQuranTextRepository(),
                    translations = FakeTranslationRepository(),
                    packs = FakePackRepository(),
                    downloads =
                        PackDownloads(InMemoryWantedPackStore(), RecordingPackWorkScheduler()),
                    roots = FakeRootRepository(installed = false),
                    // The Quran page was already returned to, so going back there does nothing.
                    onPageWordsBack = { backToQuranCalls++ },
                    rootRequest = WordRoot(id = 1, letters = "ا ل ه", quranWordCount = 2851),
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }

        composeRule.waitUntil(timeoutMillis = WAIT_MILLIS) {
            composeRule.onAllNodes(hasText("Quran words")).fetchSemanticsNodes().isNotEmpty()
        }
        assertEquals(1, backToQuranCalls)
    }

    private companion object {
        const val WAIT_MILLIS = 20_000L
    }
}
