package app.awn.quran.feature.learn.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.data.fakes.FakePackRepository
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.core.data.fakes.FakeTranslationRepository
import app.awn.quran.feature.learn.course.LearningArabic
import java.util.Locale
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Compose tests run on Android 15: Espresso calls an InputManager method that Android 16 removed.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AyahReferenceDigitsTest {

    @get:Rule val composeRule = createComposeRule()

    private val baqarah =
        Chapter(
            number = 2,
            nameArabic = "البقرة",
            nameSimple = "Al-Baqarah",
            nameBangla = "আল-বাকারা",
            versesCount = 286,
            revelationPlace = "madinah",
            bismillahPre = true,
        )

    @Test
    fun banglaAppLanguageShowsTheSurahAndAyahInBanglaDigits() {
        composeRule.setContent {
            CompositionLocalProvider(LocalConfiguration provides configuration("bn")) {
                Text(environment("bn").ayahReference(AyahRef(2, 214)))
            }
        }

        composeRule.onNodeWithText("আল-বাকারা ২:২১৪").assertExists()
    }

    @Test
    fun englishAppLanguageShowsTheSurahAndAyahInLatinDigits() {
        composeRule.setContent {
            CompositionLocalProvider(LocalConfiguration provides configuration("en")) {
                Text(environment("en").ayahReference(AyahRef(2, 214)))
            }
        }

        composeRule.onNodeWithText("Al-Baqarah 2:214").assertExists()
    }

    private fun environment(languageCode: String) =
        LearnEnvironment(
            arabic = LearningArabic(FakeQuranTextRepository(), FakePackRepository()),
            quranText = FakeQuranTextRepository(),
            translations = FakeTranslationRepository(),
            languageCode = languageCode,
            chapters = listOf(baqarah),
            fallbackSurahName = { "" },
        )

    private fun configuration(languageTag: String): Configuration {
        val configuration =
            Configuration(
                ApplicationProvider.getApplicationContext<Context>().resources.configuration,
            )
        configuration.setLocale(Locale.forLanguageTag(languageTag))
        return configuration
    }
}
