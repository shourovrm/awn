package app.awn.quran

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.awn.quran.core.data.ScriptId
import app.awn.quran.feature.hifz.HifzScreenState
import app.awn.quran.feature.hifz.HifzServices
import app.awn.quran.feature.hifz.HifzToday
import app.awn.quran.feature.learn.progress.HifzStudy
import app.awn.quran.feature.learn.progress.UndoStudyReset
import app.awn.quran.feature.learn.ui.LearnPageLinks
import app.awn.quran.feature.read.settings.PageView
import app.awn.quran.feature.read.settings.ReadSettings
import app.awn.quran.services.AwnServices
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * What the Learn tab needs to know about the other tabs: the page the Quran tab continues from, the
 * page of today's Hifz lesson (null without a Hifz plan or when the lesson is done), the print the
 * user reads, and how to show a page in the Quran screen.
 */
@Composable
internal fun rememberLearnPageLinks(
    services: AwnServices,
    navigation: TabNavigation,
): LearnPageLinks {
    val lastReadPage by
        remember(services) { lastReadPageFlow(services) }.collectAsStateWithLifecycle(null)
    val hifzScreenState by services.hifz.controller.screenState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val script by
        remember(services) { readScriptFlow(services) }
            .collectAsStateWithLifecycle(ReadSettings().script)
    val hifzStudy = remember(services) { AwnHifzStudy(services.hifz) }
    return LearnPageLinks(
        hifzStudy = hifzStudy,
        lastReadPage = lastReadPage,
        hifzTodayPage = hifzTodayPageOf(hifzScreenState),
        script = script,
        onOpenPage = { page -> navigation.openQuran(page = page, ayah = null) },
        onOpenAyahInLines = { ayah ->
            // The view is a saved choice, the same one the view button of the Quran screen sets.
            scope.launch {
                services.readDependencies.settingsStore.update {
                    it.copy(pageView = PageView.LineByLine)
                }
                navigation.openQuran(page = null, ayah = ayah)
            }
        },
    )
}

/** The Hifz tab's study, for Learn's "Start again" page. */
private class AwnHifzStudy(private val hifz: HifzServices) : HifzStudy {
    override fun knownPages(): Flow<Int> =
        hifz.repository.observeRecords().map { records ->
            records.values.count { it.status.isKnown }
        }

    override suspend fun clear(): UndoStudyReset {
        val backup = hifz.controller.startAgain()
        return UndoStudyReset { hifz.controller.restoreStudy(backup) }
    }
}

private fun lastReadPageFlow(services: AwnServices): Flow<Int?> =
    services.coreData.bookmarks
        .recentPages()
        .map { recentPages -> recentPages.firstOrNull()?.page }
        .distinctUntilChanged()

private fun readScriptFlow(services: AwnServices): Flow<ScriptId> =
    services.readDependencies.settingsStore.settings
        .map { settings -> settings.script }
        .distinctUntilChanged()

private fun hifzTodayPageOf(screenState: HifzScreenState): Int? {
    val ready = screenState as? HifzScreenState.Ready ?: return null
    return HifzToday.summaryOf(ready.state)?.lessonPage
}
