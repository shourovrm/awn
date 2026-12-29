package app.awn.quran.feature.duas.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DuaCardModeTest {

    @Test
    fun aSavedModeIsRestoredByName() {
        assertEquals(DuaCardMode.Recite, modeFromStoredName("Recite"))
        assertEquals(DuaCardMode.Listen, modeFromStoredName("Listen"))
    }

    @Test
    fun aNameThatIsNoModeOpensNone() {
        assertNull(modeFromStoredName("WordByWord"))
        assertNull(modeFromStoredName(""))
    }

    @Test
    fun theBarHasListenAndReciteOnly() {
        assertEquals(listOf(DuaCardMode.Listen, DuaCardMode.Recite), DuaCardMode.entries)
    }
}
