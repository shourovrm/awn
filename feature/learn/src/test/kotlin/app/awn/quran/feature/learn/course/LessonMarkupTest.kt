package app.awn.quran.feature.learn.course

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import app.awn.quran.core.ui.theme.AwnArabicFamily
import org.junit.Assert.assertEquals
import org.junit.Test

class LessonMarkupTest {

    @Test
    fun `a lone letter uses the font that keeps the dots of ya`() {
        assertEquals(listOf(AwnArabicFamily), arabicFontsIn("Read [[ي]] as yā"))
    }

    @Test
    fun `a typed word uses the learning font`() {
        assertEquals(listOf(FontFamily.Serif), arabicFontsIn("The word [[هُمْ]] means they"))
    }

    private fun arabicFontsIn(text: String): List<FontFamily?> =
        LessonMarkup.build(
                text = text,
                wordTexts = emptyMap(),
                arabicFont = FontFamily.Serif,
                arabicSize = 20.sp,
            )
            .spanStyles
            .map { it.item.fontFamily }
}
