package app.awn.quran.core.data.fakes

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.RootRepository
import app.awn.quran.core.data.RootWord
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.rootLettersKey

/**
 * In-memory roots for tests. The pack counts as installed when [installed] is true. The ayahs and
 * words of a root are the keys of [rootsByWord] whose root it is.
 */
class FakeRootRepository(
    var installed: Boolean = true,
    val rootsByWord: MutableMap<WordKey, WordRoot> = mutableMapOf(),
    val wordsByRoot: MutableMap<Int, List<RootWord>> = mutableMapOf(),
) : RootRepository {

    override suspend fun isInstalled(): Boolean = installed

    override suspend fun rootOf(word: WordKey): WordRoot? =
        if (installed) rootsByWord[word] else null

    override suspend fun rootByLetters(letters: String): WordRoot? =
        if (installed) {
            rootsByWord.values.firstOrNull { rootLettersKey(it.letters) == rootLettersKey(letters) }
        } else {
            null
        }

    override suspend fun wordsOfRoot(rootId: Int): List<RootWord> =
        if (installed) wordsByRoot[rootId].orEmpty() else emptyList()

    override suspend fun ayahsOfRoot(rootId: Int): List<AyahRef> =
        if (installed) {
            rootsByWord
                .filterValues { it.id == rootId }
                .keys
                .map { AyahRef(it.surah, it.ayah) }
                .distinct()
                .sorted()
        } else {
            emptyList()
        }

    override suspend fun wordsOfRootIn(rootId: Int, ayah: AyahRef): List<WordKey> =
        if (installed) {
            rootsByWord
                .filter { (key, root) ->
                    root.id == rootId && AyahRef(key.surah, key.ayah) == ayah
                }
                .keys
                .sortedBy { it.wordPosition }
        } else {
            emptyList()
        }
}
