package app.awn.quran.core.data.roots

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.RootRepository
import app.awn.quran.core.data.RootWord
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.packs.ManifestCatalog
import app.awn.quran.core.data.packs.PackStorage
import app.awn.quran.core.data.packs.ReadOnlyDatabases
import app.awn.quran.core.data.rootLettersKey
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The column of `occurrences` in the query of [SqliteRootRepository.wordsOfRoot]. */
private const val OCCURRENCES_COLUMN = 3

/** Reads the Word roots pack, `roots.sqlite` (docs/packs.md). */
class SqliteRootRepository(
    private val catalog: ManifestCatalog,
    private val storage: PackStorage,
    private val databases: ReadOnlyDatabases,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : RootRepository {

    override suspend fun isInstalled(): Boolean =
        withContext(ioDispatcher) { databaseFile() != null }

    override suspend fun rootOf(word: WordKey): WordRoot? =
        withContext(ioDispatcher) {
            val file = databaseFile() ?: return@withContext null
            val cursor =
                databases
                    .open(file)
                    .rawQuery(
                        "SELECT root.id, root.letters, " +
                            "(SELECT COUNT(*) FROM word WHERE root_id = root.id) " +
                            "FROM word JOIN root ON root.id = word.root_id " +
                            "WHERE word.surah = ? AND word.ayah = ? AND word.position = ?",
                        arrayOf(
                            word.surah.toString(),
                            word.ayah.toString(),
                            word.wordPosition.toString(),
                        ),
                    )
            cursor.use {
                if (it.moveToFirst()) {
                    WordRoot(it.getInt(0), it.getString(1), it.getInt(2))
                } else {
                    null
                }
            }
        }

    override suspend fun wordsOfRoot(rootId: Int): List<RootWord> =
        withContext(ioDispatcher) {
            val file = databaseFile() ?: return@withContext emptyList()
            val cursor =
                databases
                    .open(file)
                    .rawQuery(
                        "SELECT sample_surah, sample_ayah, sample_position, occurrences " +
                            "FROM dictionary_word WHERE root_id = ? ORDER BY occurrences DESC, id",
                        arrayOf(rootId.toString()),
                    )
            cursor.use {
                buildList {
                    while (it.moveToNext()) {
                        val sample = WordKey(it.getInt(0), it.getInt(1), it.getInt(2))
                        add(RootWord(sample, it.getInt(OCCURRENCES_COLUMN)))
                    }
                }
            }
        }

    override suspend fun rootByLetters(letters: String): WordRoot? =
        withContext(ioDispatcher) {
            val file = databaseFile() ?: return@withContext null
            val id = rootIdOfKey(file, rootLettersKey(letters)) ?: return@withContext null
            rootById(file, id)
        }

    override suspend fun ayahsOfRoot(rootId: Int): List<AyahRef> =
        withContext(ioDispatcher) {
            val file = databaseFile() ?: return@withContext emptyList()
            val cursor =
                databases
                    .open(file)
                    .rawQuery(
                        "SELECT DISTINCT surah, ayah FROM word WHERE root_id = ? " +
                            "ORDER BY surah, ayah",
                        arrayOf(rootId.toString()),
                    )
            cursor.use {
                buildList {
                    while (it.moveToNext()) add(AyahRef(it.getInt(0), it.getInt(1)))
                }
            }
        }

    override suspend fun wordsOfRootIn(rootId: Int, ayah: AyahRef): List<WordKey> =
        withContext(ioDispatcher) {
            val file = databaseFile() ?: return@withContext emptyList()
            val cursor =
                databases
                    .open(file)
                    .rawQuery(
                        "SELECT position FROM word WHERE root_id = ? AND surah = ? AND ayah = ? " +
                            "ORDER BY position",
                        arrayOf(rootId.toString(), ayah.surah.toString(), ayah.ayah.toString()),
                    )
            cursor.use {
                buildList {
                    while (it.moveToNext()) add(WordKey(ayah.surah, ayah.ayah, it.getInt(0)))
                }
            }
        }

    /** The id of the root whose stored letters have the key [wanted] (see [rootLettersKey]). */
    private fun rootIdOfKey(file: File, wanted: String): Int? {
        val cursor = databases.open(file).rawQuery("SELECT id, letters FROM root", null)
        return cursor.use {
            var found: Int? = null
            while (found == null && it.moveToNext()) {
                if (rootLettersKey(it.getString(1)) == wanted) found = it.getInt(0)
            }
            found
        }
    }

    private fun rootById(file: File, id: Int): WordRoot {
        val cursor =
            databases
                .open(file)
                .rawQuery(
                    "SELECT letters, (SELECT COUNT(*) FROM word WHERE root_id = root.id) " +
                        "FROM root WHERE id = ?",
                    arrayOf(id.toString()),
                )
        return cursor.use {
            it.moveToFirst()
            WordRoot(id, it.getString(0), it.getInt(1))
        }
    }

    /** The installed pack file, or null when the Word roots pack is not on the phone. */
    private fun databaseFile(): File? =
        catalog.wordRootsPacks.firstOrNull()?.let { storage.locate(it) }
}
