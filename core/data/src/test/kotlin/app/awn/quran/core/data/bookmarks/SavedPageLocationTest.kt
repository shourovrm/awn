package app.awn.quran.core.data.bookmarks

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.LineItem
import app.awn.quran.core.data.PageLayout
import app.awn.quran.core.data.PageLine
import app.awn.quran.core.data.ScriptId
import app.awn.quran.core.data.Word
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedPageLocationTest {

    @Test
    fun aSavedPageFollowsItsFirstAyahToThePageThatHoldsItNow() = runBlocking {
        val text = FakeQuranTextRepository(pageByAyah = mutableMapOf(AyahRef(2, 1) to 5))

        assertEquals(5, text.savedPageIn(3, AyahRef(2, 1), ScriptId.V2))
    }

    @Test
    fun aSavedPageWithoutAnAyahKeepsItsNumber() = runBlocking {
        assertEquals(3, FakeQuranTextRepository().savedPageIn(3, null, ScriptId.V2))
    }

    @Test
    fun aSavedAyahThatThePrintCannotPlaceKeepsThePageNumber() = runBlocking {
        assertEquals(3, FakeQuranTextRepository().savedPageIn(3, AyahRef(2, 1), ScriptId.V2))
    }

    @Test
    fun theFirstAyahStartingOnAPageSkipsOneThatBeganOnThePreviousPage() = runBlocking {
        val text =
            FakeQuranTextRepository(
                pageByAyah = mutableMapOf(AyahRef(2, 255) to 2, AyahRef(2, 256) to 3),
                pages = mutableMapOf(3 to pageWithWordsOf(AyahRef(2, 255), AyahRef(2, 256))),
            )

        assertEquals(AyahRef(2, 256), text.firstAyahStartingOn(3, ScriptId.V2))
    }

    @Test
    fun aPageWhereNoAyahStartsHasNoFirstAyah() = runBlocking {
        val text =
            FakeQuranTextRepository(
                pageByAyah = mutableMapOf(AyahRef(2, 255) to 2),
                pages = mutableMapOf(3 to pageWithWordsOf(AyahRef(2, 255))),
            )

        assertNull(text.firstAyahStartingOn(3, ScriptId.V2))
    }

    private fun pageWithWordsOf(vararg ayahs: AyahRef): PageLayout =
        PageLayout(
            page = 3,
            script = ScriptId.V2,
            lines =
                listOf(
                    PageLine(
                        line = 1,
                        items =
                            ayahs.map { ayah ->
                                LineItem.WordItem(
                                    Word(WordKey(ayah.surah, ayah.ayah, 1), "w", null, null),
                                )
                            },
                    ),
                ),
        )
}
