package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.feature.learn.course.LessonBlock
import app.awn.quran.feature.learn.course.LessonScreenData
import app.awn.quran.feature.learn.course.ScreenKind
import app.awn.quran.feature.learn.course.UnitPage

/**
 * A reading screen with the grids after it. The first screen titles the page; a grid keeps its own
 * heading unless it repeats that title.
 */
@Composable
internal fun TeachingPage(page: UnitPage.Teaching, offer: SoundsOfferState, modifier: Modifier) {
    val firstScreen = page.screens.first()
    val letter = firstScreen.blocks.firstOrNull() as? LessonBlock.BigLetter
    if (letter != null) {
        LetterPage(firstScreen, letter, offer, modifier)
        return
    }
    val pageTitle = firstScreen.title
    Column(modifier, verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium)) {
        RichText(pageTitle, style = AwnTypography.title)
        SoundsOfferRow(offer)
        page.screens.forEach { screen ->
            if (screen.kind == ScreenKind.Grid) {
                if (screen.title != pageTitle) RichText(screen.title, style = AwnTypography.lead)
                QaidaGrid(screen.cells)
            } else {
                LessonBlocks(screen.blocks)
            }
        }
    }
}

/** The page of one letter: the letter and its sound, its name, and how to know and say it. */
@Composable
private fun LetterPage(
    screen: LessonScreenData,
    letter: LessonBlock.BigLetter,
    offer: SoundsOfferState,
    modifier: Modifier,
) {
    Column(
        modifier,
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SoundsOfferRow(offer)
        BigLetterView(letter)
        Text(text = screen.title, style = AwnTypography.title, color = Awn.field.content)
        screen.blocks.filterIsInstance<LessonBlock.Paragraph>().forEach {
            RichText(it.text, style = AwnTypography.lead, textAlign = TextAlign.Center)
        }
    }
}
