package app.awn.quran.feature.read

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.TranslationId
import app.awn.quran.core.data.TranslationText
import app.awn.quran.feature.read.quran.AyahTafsir
import app.awn.quran.feature.read.quran.PageContentLoader
import app.awn.quran.feature.read.settings.ShownTexts
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** A tafsir of a group of ayahs is drawn once, under the group's last ayah, with the range. */
class TafsirGroupTest {
    private val fixture = ReadFixture()
    private val loader = PageContentLoader(fixture.text, fixture.translations, wordLanguage = "en")
    private val tafsir = TranslationId("en_mukhtasar")
    private val commentary = "Commentary on three and four"

    private fun tafsirOnTheFixture() {
        val group = TranslationText(AyahRef(2, 3), 3, 4, commentary)
        fixture.translations.texts[tafsir] =
            mutableMapOf(
                AyahRef(2, 3) to group,
                AyahRef(2, 4) to group.copy(ayah = AyahRef(2, 4)),
                AyahRef(2, 5) to TranslationText(AyahRef(2, 5), 5, 5, "Commentary on five"),
            )
    }

    private suspend fun tafsirOf(ayah: AyahRef): AyahTafsir? =
        loader.loadBlock(ayah, ShownTexts(emptyList(), tafsir)).tafsir

    @Test
    fun theFirstAyahOfAGroupShowsNoTafsir() = runTest {
        tafsirOnTheFixture()

        assertNull(tafsirOf(AyahRef(2, 3)))
    }

    @Test
    fun theLastAyahOfAGroupShowsTheTafsirWithItsRange() = runTest {
        tafsirOnTheFixture()

        assertEquals(AyahTafsir("2:3-4", commentary), tafsirOf(AyahRef(2, 4)))
    }

    @Test
    fun anAyahOnItsOwnShowsItsTafsirWithoutARange() = runTest {
        tafsirOnTheFixture()

        assertEquals(AyahTafsir(null, "Commentary on five"), tafsirOf(AyahRef(2, 5)))
    }

    @Test
    fun noTafsirChosenShowsNothing() = runTest {
        tafsirOnTheFixture()

        assertNull(loader.loadBlock(AyahRef(2, 4), ShownTexts(emptyList(), null)).tafsir)
    }
}
