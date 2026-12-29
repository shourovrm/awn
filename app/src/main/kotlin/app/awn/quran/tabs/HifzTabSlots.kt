package app.awn.quran.tabs

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.awn.quran.R
import app.awn.quran.core.ui.components.AwnIconButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnField
import app.awn.quran.core.ui.theme.AwnTheme
import app.awn.quran.feature.hifz.HifzTab
import app.awn.quran.services.AwnServices

/** The slots with the real Hifz tab. */
fun defaultTabSlots(services: AwnServices): TabSlots =
    TabSlots(
        hifzTab = { actions ->
            HifzTabContent(
                services = services,
                actions = actions,
            )
        },
    )

@Composable
private fun HifzTabContent(services: AwnServices, actions: TabActions) {
    AwnTheme(field = AwnField.Paper, barBehindStatusBar = true) {
        HifzTab(
            controller = services.hifz.controller,
            quranText = services.coreData.quranText,
            onStartPractice = services::startHifzPractice,
            // The Quran screen opens at the ayah; the page argument is ignored when an ayah is
            // given.
            onOpenAyah = { ayah -> actions.openQuran(FIRST_PAGE, ayah) },
            topBarActions = {
                AwnIconButton(
                    icon = R.drawable.ic_app_settings,
                    contentDescription = stringResource(R.string.index_settings),
                    onClick = actions.openSettings,
                    tint = Awn.field.onBar,
                )
            },
        )
    }
}

private const val FIRST_PAGE = 1
