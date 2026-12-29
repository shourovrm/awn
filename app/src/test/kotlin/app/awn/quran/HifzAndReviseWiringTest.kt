package app.awn.quran

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Source checks for the :app wiring of two fixes whose logic is tested in :feature:recite
 * (ReciteRunScopeTest): Hifz practice no longer saves "hide words" as the user's setting, and a new
 * lesson starts with the words shown.
 */
class HifzAndReviseWiringTest {

    private fun source(path: String) = File("src/main/kotlin/app/awn/quran/$path").readText()

    @Test
    fun hifzPracticeStartsARunInsteadOfChangingTheSavedSetting() {
        val services = source("services/AwnServices.kt")

        assertFalse(services.contains("recite.setHideWords("))
        assertTrue(services.contains("practiceFrom("))
    }

    @Test
    fun aNewLessonStartsWithTheWordsShown() {
        val services = source("services/AwnServices.kt")

        assertTrue(
            Regex("""hideWords\s*=\s*request\.kind\s*!=\s*PartKind\.NewLesson""")
                .containsMatchIn(services),
        )
    }
}
