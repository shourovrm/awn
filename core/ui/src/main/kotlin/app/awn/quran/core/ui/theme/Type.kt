package app.awn.quran.core.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Six sizes for the interface: 12, 14, 16, 22, 32 and 56 sp. The search results add a 15 sp
 * reference line, an 18 sp translation line and a 24 sp Quran line, because a result is read at a
 * glance and the interface sizes were too small for it. Roundo is not bundled yet, so the platform
 * sans-serif stands in until the font file is added.
 */
object AwnTypography {
    // No style sets a letter spacing: Android applies it to Bangla and Arabic text as well, where
    // it
    // takes joined letters apart and makes the measured width too small, so a short heading such as
    // "কণ্ঠ" wrapped letter by letter in a column that had room for it.
    private val interfaceFont = FontFamily.SansSerif

    /** Word-by-word meanings under each Quran word. */
    val caption =
        TextStyle(
            fontFamily = interfaceFont,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 1.5.em,
        )

    val small =
        TextStyle(
            fontFamily = interfaceFont,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 1.5.em,
        )

    val body =
        TextStyle(
            fontFamily = interfaceFont,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 1.5.em,
        )

    /** Body size at weight 600, for button labels and row values. */
    val bodyStrong = body.copy(fontWeight = FontWeight.SemiBold)

    val lead =
        TextStyle(
            fontFamily = interfaceFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            lineHeight = 1.2.em,
        )

    val title =
        TextStyle(
            fontFamily = interfaceFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 32.sp,
            lineHeight = 1.05.em,
        )

    val poster =
        TextStyle(
            fontFamily = interfaceFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = 56.sp,
            lineHeight = 1.05.em,
        )

    /**
     * Quran text in the bundled Uthmanic Hafs font; the user's zoom may scale it, nothing else may.
     * A getter, because the font family exists only after the theme installs it.
     */
    val quran: TextStyle
        get() =
            TextStyle(
                fontFamily = HafsFont.family,
                fontWeight = FontWeight.Normal,
                fontSize = 26.sp,
                lineHeight = 2.2.em,
            )

    /** The one ayah on the screen in listen mode; the user's text size scales it. */
    val listenAyah: TextStyle
        get() =
            TextStyle(
                fontFamily = HafsFont.family,
                fontWeight = FontWeight.Normal,
                fontSize = 36.sp,
                lineHeight = 1.9.em,
            )

    /**
     * A line of Quran text on the Quran tab (the continue card and the day's snippet): the lead
     * size, with the tall line height that Arabic marks above and below the letters need.
     */
    val quranLead: TextStyle
        get() =
            TextStyle(
                fontFamily = HafsFont.family,
                fontWeight = FontWeight.Normal,
                fontSize = 22.sp,
                lineHeight = 2.0.em,
            )

    /** The Arabic text of a search result: 24 sp with the line height that stacked marks need. */
    val searchResultArabic: TextStyle
        get() =
            TextStyle(
                fontFamily = HafsFont.family,
                fontWeight = FontWeight.Normal,
                fontSize = 24.sp,
                lineHeight = 2.2.em,
            )

    /** The translation text of a search result. */
    val searchResultTranslation =
        TextStyle(
            fontFamily = interfaceFont,
            fontWeight = FontWeight.Normal,
            fontSize = 18.sp,
            lineHeight = 1.5.em,
        )

    /** The line under a search result that names the surah, the ayah and the page. */
    val searchResultReference =
        TextStyle(
            fontFamily = interfaceFont,
            fontWeight = FontWeight.Medium,
            fontSize = 15.sp,
            lineHeight = 1.5.em,
        )

    // Large Arabic in the Learn lessons and quizzes: a letter card, a letter tile, a choice tile
    // and
    // the letter shown for a listen question.
    val lessonLetterSize: TextUnit = 48.sp
    val quizLetterSize: TextUnit = 40.sp
    val quizChoiceSize: TextUnit = 60.sp
    val quizShownLetterSize: TextUnit = 96.sp

    fun toMaterialTypography(): Typography =
        Typography(
            displayLarge = poster,
            headlineLarge = title,
            titleLarge = lead,
            bodyLarge = body,
            bodyMedium = body,
            bodySmall = small,
            labelLarge = bodyStrong,
            labelMedium = small,
            labelSmall = small,
        )
}
