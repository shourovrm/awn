package app.awn.quran.feature.recite

import androidx.compose.ui.graphics.Color
import app.awn.quran.core.ui.theme.AwnColors
import app.awn.quran.core.ui.theme.AwnFieldColors

/** The colours of the recite bar, taken from the active colour mode. */
internal data class ReciteBarColors(
    val background: Color,
    val content: Color,
    /** The fill of the microphone button, the grade that was suggested, and a switch that is on. */
    val primaryFill: Color,
    val onPrimary: Color,
) {
    companion object {
        /**
         * The colours of the bar while reciting: the ochre of the mushaf's rosettes in every colour
         * mode, so the bar looks different from the audio bar at the same place. Ink text and a
         * green main button and switch, both with at least the contrast the colour-mode bars have.
         */
        fun reciting(): ReciteBarColors =
            ReciteBarColors(
                background = AwnColors.ochre,
                content = AwnColors.ink,
                primaryFill = AwnColors.green,
                onPrimary = AwnColors.paper,
            )

        fun of(field: AwnFieldColors): ReciteBarColors =
            ReciteBarColors(
                background = field.barBackground,
                content = field.onBar,
                primaryFill = field.buttonFill,
                onPrimary = field.onButton,
            )
    }
}
