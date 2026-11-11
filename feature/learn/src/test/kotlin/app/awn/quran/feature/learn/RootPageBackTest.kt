package app.awn.quran.feature.learn

import app.awn.quran.core.data.WordRoot
import app.awn.quran.feature.learn.ui.LearnRoute
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Back handler that returns to the Quran page must be on only for a root page the Quran screen
 * opened. It was on for every Learn screen, so system Back did nothing in lessons.
 */
class RootPageBackTest {

    private val root = WordRoot(id = 1, letters = "ن ز ل", quranWordCount = 293)

    @Test
    fun aRootPageOpenedFromTheQuranReturnsThere() {
        assertTrue(isRootPageFromQuran(LearnRoute.RootPage(root), hasQuranBack = true))
    }

    @Test
    fun aRootPageOpenedInsideLearnUsesLearnBack() {
        val fromHub = LearnRoute.RootPage(root, from = LearnRoute.Hub)

        assertFalse(isRootPageFromQuran(fromHub, hasQuranBack = true))
    }

    @Test
    fun anyOtherLearnScreenUsesLearnBack() {
        assertFalse(isRootPageFromQuran(LearnRoute.Hub, hasQuranBack = true))
        assertFalse(isRootPageFromQuran(null, hasQuranBack = true))
    }
}
