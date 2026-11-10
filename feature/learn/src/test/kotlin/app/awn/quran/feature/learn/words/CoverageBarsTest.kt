package app.awn.quran.feature.learn.words

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.awn.quran.feature.learn.session.FakeFrequency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CoverageBarsTest {

    // The shares differ by the list: forms give 69.5% at 1,000 and 87.7% at 5,000, dictionary words
    // 87.8% and 99.4%. Both lists must grow with each level end and pass these floors.
    @Test
    fun theRealWordFormsCoverMoreAtEachLevelEnd() {
        val assets = ApplicationProvider.getApplicationContext<Context>().assets
        val real = WordForms.read(assets.open(WordFormsAsset.PATH))

        val shares = CoverageBars.milestones(real).map { it.share }

        assertEquals(shares.sorted(), shares)
        assertTrue(shares[4] >= 0.69)
        assertTrue(shares.last() >= 0.87)
    }

    @Test
    fun theBarsAreTheSevenLevelEnds() {
        val milestones = CoverageBars.milestones(FakeFrequency(formCount = 6_000))

        assertEquals(
            listOf(100, 200, 300, 500, 1_000, 2_000, 5_000),
            milestones.map { it.wordCount },
        )
    }

    @Test
    fun aShortWordListCoversNoMoreThanItHas() {
        val milestones = CoverageBars.milestones(FakeFrequency(formCount = 150))

        assertEquals(1.0, milestones.last().share, 1e-9)
        assertEquals(100 * 3 / (150 * 3.0), milestones.first().share, 1e-9)
    }
}
