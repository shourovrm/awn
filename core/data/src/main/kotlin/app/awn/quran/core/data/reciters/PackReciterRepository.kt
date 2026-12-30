package app.awn.quran.core.data.reciters

import app.awn.quran.core.data.AyahAudio
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.Reciter
import app.awn.quran.core.data.ReciterRepository
import app.awn.quran.core.data.packs.ManifestCatalog
import app.awn.quran.core.data.packs.PackEntry
import app.awn.quran.core.data.packs.PackStorage
import app.awn.quran.core.data.packs.ReadOnlyDatabases
import app.awn.quran.core.data.packs.ReciterRecord
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Builds reciters from `reciters.json` and attaches word timings from the timing packs that are
 * installed (docs/packs.md).
 */
class PackReciterRepository(
    private val catalog: ManifestCatalog,
    private val storage: PackStorage,
    private val databases: ReadOnlyDatabases,
    private val installPack: suspend (PackEntry) -> Unit,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ReciterRepository {

    /** One install at a time, so two requests for the same pack download it once. */
    private val installLock = Mutex()

    override suspend fun reciters(): List<Reciter> =
        catalog.reciters.map { record ->
            Reciter(
                id = record.id,
                name = record.name,
                surahUrlPattern = record.surahUrlPattern,
                ayahUrlPattern = record.ayahUrlPattern,
                wordByWord = record.wordByWord,
                timingPack = record.timingPack?.entry?.id,
                basmalahInAyahOne = record.basmalahInAyahOne,
            )
        }

    @Suppress("ReturnCount") // Unknown reciter and no audio source are separate null cases.
    override suspend fun ayahAudio(reciterId: String, ayah: AyahRef): AyahAudio? {
        val reciter = catalog.reciters.firstOrNull { it.id == reciterId } ?: return null
        val pattern = reciter.ayahUrlPattern ?: return wholeSurahAyahAudio(reciter, ayah)
        val url = fillPattern(pattern, ayah)
        val timing = withContext(ioDispatcher) { timingPackOf(reciter)?.timingOf(ayah) }
        return AyahAudio(ayah, url, timing?.durationMs, timing?.words.orEmpty())
    }

    override suspend fun installAyahTimes(reciterId: String) {
        val reciter = catalog.reciters.firstOrNull { it.id == reciterId }
        if (reciter == null || reciter.ayahUrlPattern != null) return
        val pack = reciter.timingPack ?: return
        installLock.withLock {
            val isInstalled = withContext(ioDispatcher) { storage.locate(pack) != null }
            if (!isInstalled) installPack(pack.entry)
        }
    }

    /**
     * A reciter with one file per surah has no per-ayah file, so the timing pack is the only place
     * that says which surah file holds the ayah and where the ayah starts and ends in it. Null when
     * the pack is missing or has no row for the ayah, and the caller then has no audio to play.
     */
    private suspend fun wholeSurahAyahAudio(reciter: ReciterRecord, ayah: AyahRef): AyahAudio? {
        val timing =
            withContext(ioDispatcher) { timingPackOf(reciter)?.timingOf(ayah) } ?: return null
        val surahUrl =
            checkNotNull(timing.url) {
                "Timing pack of reciter ${reciter.id} has no url for ${ayah.surah}:${ayah.ayah}."
            }
        val byteRange = withContext(ioDispatcher) { timingPackOf(reciter)?.byteRangeOf(ayah) }
        return AyahAudio(
            ayah = ayah,
            url = surahUrl,
            durationMs = timing.durationMs,
            words = timing.words,
            startMs = timing.startMs,
            isInWholeSurahFile = true,
            startByte = byteRange?.startByte,
            endByte = byteRange?.endByte,
            startByteMs = byteRange?.startByteMs,
        )
    }

    /** The timing pack of [reciter], or null when it has none or it is not installed. */
    private fun timingPackOf(reciter: ReciterRecord): TimingPackReader? =
        reciter.timingPack?.let(storage::locate)?.let { TimingPackReader(databases.open(it)) }

    private fun fillPattern(pattern: String, ayah: AyahRef): String =
        pattern
            .replace("{SSS}", ayah.surah.toString().padStart(PADDED_DIGITS, '0'))
            .replace("{AAA}", ayah.ayah.toString().padStart(PADDED_DIGITS, '0'))

    private companion object {
        const val PADDED_DIGITS = 3
    }
}
