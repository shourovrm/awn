package app.awn.quran.feature.learn.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import app.awn.quran.core.ui.theme.AwnArabicFamily

/** True for lesson markup that is one `[[...]]` fragment, such as `[[ب]]`. */
internal fun isFragment(markup: String): Boolean = markup.startsWith("[[") && markup.endsWith("]]")

/** The Arabic inside one `[[...]]` fragment: `[[ب]]` gives `ب`. */
internal fun fragmentLetters(markup: String): String = markup.removePrefix("[[").removeSuffix("]]")

/** Arabic letters in the lesson font, centred. */
@Composable
internal fun ArabicText(
    text: String,
    size: TextUnit,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        modifier = modifier,
        fontFamily = AwnArabicFamily,
        fontSize = size,
        color = color,
        textAlign = TextAlign.Center,
    )
}
