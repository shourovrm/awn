package app.awn.quran.feature.read.listenmode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Chapter
import app.awn.quran.core.data.TranslationId
import app.awn.quran.core.data.TranslationInfo
import app.awn.quran.core.data.downloads.CatalogueModel
import app.awn.quran.core.data.downloads.CatalogueRow
import app.awn.quran.core.ui.text.normalizeFallbackText
import app.awn.quran.feature.read.ReadDependencies
import app.awn.quran.feature.read.quran.layerTranslations
import app.awn.quran.feature.read.settings.ReadSettings
import app.awn.quran.player.PlaybackState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One ayah cut into the parts the screen shows one after another. */
internal data class ListenAyah(
    val ayah: AyahRef,
    val words: List<String>,
    val parts: List<IntRange>,
    val partEnds: List<Float>,
    /** One text for each part; empty when no translation is shown. */
    val translations: List<String>,
)

internal data class ListenModeState(
    /** Null until the first ayah is loaded. */
    val shown: ListenAyah? = null,
    val chapter: Chapter? = null,
    /** The part of [shown] on the screen. */
    val part: Int = 0,
    /** The word being recited, counted from 1; null in a silence or without word timings. */
    val recitedWord: Int? = null,
    val isPlaying: Boolean = false,
    /** True while audio plays or is paused, so the buttons of this screen have work to do. */
    val hasAudio: Boolean = false,
    /** The page of [shown] in the reader's print. */
    val page: Int = 1,
    val reciterName: String = "",
    /** The download with the reciter's word timings; null when the reciter has none. */
    val wordTimings: CatalogueRow? = null,
    val installedTranslations: List<TranslationInfo> = emptyList(),
    val settings: ReadSettings = ReadSettings(),
) {
    /** The translation under the Arabic, or null for Arabic only. */
    val translation: TranslationId?
        get() = settings.listenTranslationAmong(installedTranslations.map { it.id })
}

/** Follows the audio and shows the ayah being recited, one part at a time. */
internal class ListenModeViewModel(private val dependencies: ReadDependencies) : ViewModel() {

    private val mutableState = MutableStateFlow(ListenModeState())
    val state: StateFlow<ListenModeState> = mutableState

    private var chapters: List<Chapter> = emptyList()
    private var reciterNames: Map<String, String> = emptyMap()

    /** The id of each reciter's word timings; a reciter without them is not in the map. */
    private var timingPacks: Map<String, String> = emptyMap()

    /** The reciter and ayah whose words were marked last: this recitation has word timings. */
    private var timedRecitation: Pair<String, AyahRef>? = null

    /** One ayah is loaded at a time, so an older load never replaces a newer one. */
    private val loading = Mutex()

    private val catalogue =
        CatalogueModel(dependencies.packs, dependencies.downloads, viewModelScope)

    /** Loads the surah and reciter names, needed before the first ayah is shown. */
    private val names = viewModelScope.launch {
        chapters = dependencies.quranText.chapters()
        val reciters = dependencies.reciters?.reciters().orEmpty()
        reciterNames = reciters.associate { it.id to it.name }
        for (reciter in reciters) {
            val pack = reciter.timingPack
            if (reciter.wordByWord && pack != null) timingPacks += reciter.id to pack
        }
    }

    init {
        viewModelScope.launch {
            names.join()
            launch {
                dependencies.settingsStore.settings.collect { settings ->
                    changeTranslation { it.copy(settings = settings) }
                }
            }
            launch {
                combine(dependencies.selectedReciterId, catalogue.state) { reciterId, rows ->
                        timingPacks[reciterId]?.let(rows::rowFor)
                    }
                    .collect { row -> mutableState.update { it.copy(wordTimings = row) } }
            }
            dependencies.audioPlayer.state.collect(::onPlayback)
        }
    }

    /** Reads which translations are on the phone; one may have been downloaded since. */
    fun refreshTranslations() {
        viewModelScope.launch {
            val installed = dependencies.translations.available().filter { it.installed }
            changeTranslation { it.copy(installedTranslations = layerTranslations(installed)) }
        }
    }

    /** Shows the ayah being played; with no audio, [play] starts from the first ayah of [page]. */
    fun open(page: Int, play: (AyahRef) -> Unit) {
        viewModelScope.launch {
            val playback = dependencies.audioPlayer.state.first()
            if (playback !is PlaybackState.Idle && playback !is PlaybackState.Error) return@launch
            val script = dependencies.settingsStore.settings.first().script
            val firstAyah =
                dependencies.quranText.ayahsOnPage(page, script).minOrNull() ?: return@launch
            names.join()
            show(firstAyah)
            play(firstAyah)
        }
    }

    fun togglePlaying() {
        if (state.value.isPlaying) dependencies.audioPlayer.pause()
        else dependencies.audioPlayer.resume()
    }

    fun previous() = dependencies.audioPlayer.previous()

    fun next() = dependencies.audioPlayer.next()

    fun updateSettings(transform: (ReadSettings) -> ReadSettings) {
        viewModelScope.launch { dependencies.settingsStore.update(transform) }
    }

    /** Turns the colour of the recited word on or off; it needs the word timings on the phone. */
    fun colourRecitedWord(isOn: Boolean) {
        updateSettings { it.copy(colourRecitedWord = isOn) }
        val timings = state.value.wordTimings ?: return
        if (isOn && !timings.item.isInstalled) catalogue.install(timings.item.id)
    }

    /** Makes [change], and loads the ayah again when another translation shows because of it. */
    private suspend fun changeTranslation(change: (ListenModeState) -> ListenModeState) {
        val before = state.value.translation
        mutableState.update(change)
        val shown = state.value.shown
        if (shown != null && state.value.translation != before) show(shown.ayah)
    }

    private suspend fun onPlayback(playback: PlaybackState) {
        when (playback) {
            is PlaybackState.Playing -> {
                if (playback.ayah != state.value.shown?.ayah) show(playback.ayah)
                if (playback.wordPosition != null) {
                    timedRecitation = playback.reciterId to playback.ayah
                }
                val hasWordTimings = timedRecitation == playback.reciterId to playback.ayah
                mutableState.update {
                    it.copy(
                        part = partOf(playback, it, hasWordTimings),
                        recitedWord = playback.wordPosition,
                        isPlaying = true,
                        hasAudio = true,
                        reciterName = reciterNames[playback.reciterId].orEmpty(),
                    )
                }
            }
            is PlaybackState.Paused -> {
                if (playback.ayah != state.value.shown?.ayah) show(playback.ayah)
                mutableState.update {
                    it.copy(
                        isPlaying = false,
                        hasAudio = true,
                        reciterName = reciterNames[playback.reciterId].orEmpty(),
                    )
                }
            }
            is PlaybackState.Idle,
            is PlaybackState.Downloading,
            is PlaybackState.Error ->
                mutableState.update {
                    it.copy(isPlaying = false, hasAudio = false, recitedWord = null)
                }
        }
    }

    private suspend fun show(ayah: AyahRef) = loading.withLock {
        val words =
            dependencies.quranText.wordsOfAyah(ayah).map { normalizeFallbackText(it.textUthmani) }
        val parts = ayahParts(words)
        val ends = partEnds(words, parts)
        val passage = state.value.translation?.let { dependencies.translations.text(it, ayah) }
        val page = dependencies.quranText.pageOf(ayah, state.value.settings.script)
        val shown =
            ListenAyah(
                ayah = ayah,
                words = words,
                parts = parts,
                partEnds = ends,
                translations = passage?.let { translationParts(it.text, ends) }.orEmpty(),
            )
        mutableState.update {
            val isSameAyah = it.shown?.ayah == ayah
            it.copy(
                shown = shown,
                chapter = chapters.firstOrNull { chapter -> chapter.number == ayah.surah },
                part = if (isSameAyah) it.part else 0,
                recitedWord = if (isSameAyah) it.recitedWord else null,
                page = page,
            )
        }
    }
}

/**
 * The part that holds the recited word. A reciter without word timings is followed by the share of
 * the ayah already played, which is close but not exact.
 */
private fun partOf(
    playback: PlaybackState.Playing,
    state: ListenModeState,
    hasWordTimings: Boolean,
): Int {
    val shown = state.shown ?: return 0
    val word = playback.wordPosition
    val duration = playback.durationMs
    return when {
        word != null -> shown.parts.indexOfFirst { word - 1 in it }.coerceAtLeast(0)
        // A silence between two words, or a length not known yet: the part stays.
        hasWordTimings || duration == null || duration <= 0 -> state.part
        else -> partAt(playback.positionMs.toFloat() / duration, shown.partEnds)
    }
}
