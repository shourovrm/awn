package app.awn.quran.feature.read.listenmode

import app.awn.quran.core.data.downloads.CatalogueModel
import app.awn.quran.core.data.downloads.CatalogueRow
import app.awn.quran.feature.read.ReadDependencies
import app.awn.quran.feature.read.quran.shouldDownloadWordAudio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/** The word timings of the listening reciter, which let the mark follow the recited word. */
internal class ReciterTimings(
    private val dependencies: ReadDependencies,
    scope: CoroutineScope,
) {
    private val catalogue = CatalogueModel(dependencies.packs, dependencies.downloads, scope)

    /** Not asked for again by itself, so a download the user cancelled stays cancelled. */
    private val requestedIds = mutableSetOf<String>()

    /** The timings and their download; null when the reciter has none. */
    val download: Flow<CatalogueRow?> =
        combine(dependencies.selectedReciterId, catalogue.state) { reciterId, state ->
            val reciters = dependencies.reciters?.reciters().orEmpty()
            val reciter = reciters.firstOrNull { it.id == reciterId && it.wordByWord }
            reciter?.timingPack?.let(state::rowFor)
        }

    fun install(timings: CatalogueRow) = catalogue.install(timings.item.id)

    /** Installs [timings] once by itself, when the mark is on and the network is not metered. */
    suspend fun installUnasked(timings: CatalogueRow) {
        val mayInstall =
            shouldDownloadWordAudio(
                row = timings,
                isChosenByUser = dependencies.settingsStore.settings.first().colourRecitedWord,
                isNetworkMetered = dependencies.isNetworkMetered(),
                alreadyRequestedIds = requestedIds,
            )
        if (!mayInstall) return
        requestedIds += timings.item.id
        install(timings)
    }
}
