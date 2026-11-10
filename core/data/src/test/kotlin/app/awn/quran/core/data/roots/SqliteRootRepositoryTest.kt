package app.awn.quran.core.data.roots

import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.CatalogueGroup
import app.awn.quran.core.data.MapBundledAssets
import app.awn.quran.core.data.RootWord
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.WordRoot
import app.awn.quran.core.data.createPackDatabase
import app.awn.quran.core.data.manifestEntry
import app.awn.quran.core.data.packs.CatalogueGrouping
import app.awn.quran.core.data.packs.ManifestCatalog
import app.awn.quran.core.data.packs.PackStorage
import app.awn.quran.core.data.packs.ReadOnlyDatabases
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Reads a small roots.sqlite built like tools/build_roots_pack.py builds it. Root 1356 has three
 * Quran words and three dictionary words; root 37 has one Quran word and no dictionary word.
 */
@RunWith(RobolectricTestRunner::class)
class SqliteRootRepositoryTest {

    @get:Rule val temporaryFolder = TemporaryFolder()

    // Each test instance gets its own fixture, made once, however often repository() is called.
    private val source: File by lazy {
        temporaryFolder.newFile("roots-source.sqlite").also { createRootsDatabase(it) }
    }

    private val filesDirectory: File by lazy { temporaryFolder.newFolder("files") }

    private fun createRootsDatabase(file: File) {
        createPackDatabase(
            file,
            1,
            "CREATE TABLE root (id INTEGER PRIMARY KEY, letters TEXT NOT NULL)",
            "INSERT INTO root VALUES (1356, 'ر ح م'), (37, 'ب ل د')",
            "CREATE TABLE dictionary_word (id INTEGER PRIMARY KEY, root_id INTEGER, " +
                "occurrences INTEGER NOT NULL, sample_surah INTEGER NOT NULL, " +
                "sample_ayah INTEGER NOT NULL, sample_position INTEGER NOT NULL)",
            "INSERT INTO dictionary_word VALUES (10, 1356, 57, 1, 2, 1), (11, 1356, 116, 2, 3, 1), " +
                "(14, 1356, 14, 5, 1, 1)",
            "CREATE TABLE word (surah INTEGER NOT NULL, ayah INTEGER NOT NULL, " +
                "position INTEGER NOT NULL, root_id INTEGER, dictionary_word_id INTEGER, " +
                "PRIMARY KEY (surah, ayah, position)) WITHOUT ROWID",
            "INSERT INTO word VALUES (1, 2, 1, 1356, 10), (2, 3, 1, 1356, 11), " +
                "(5, 1, 1, 1356, 14), (1, 1, 2, 37, NULL)",
        )
    }

    private fun assetsFor(source: File): MapBundledAssets {
        val entry = manifestEntry("word-roots", "word-roots", source, "roots.sqlite")
        return MapBundledAssets(
            mapOf(
                "scripts.json" to """{"format_version":1,"packs":[$entry]}""".toByteArray(),
                "translations.json" to """{"format_version":1,"packs":[]}""".toByteArray(),
                "reciters.json" to """{"format_version":1,"reciters":[]}""".toByteArray(),
            ),
        )
    }

    private fun repository(installed: Boolean): SqliteRootRepository {
        val assets = assetsFor(source)
        val catalog = ManifestCatalog(assets)
        val storage = PackStorage(filesDirectory, assets, catalog)
        if (installed) {
            File(filesDirectory, "packs").mkdirs()
            source.copyTo(File(filesDirectory, "packs/roots.sqlite"))
        }
        return SqliteRootRepository(catalog, storage, ReadOnlyDatabases())
    }

    @Test
    fun withoutThePackNothingIsShownAboutRoots() = runBlocking {
        val repository = repository(installed = false)

        assertFalse(repository.isInstalled())
        assertNull(repository.rootOf(WordKey(1, 2, 1)))
        assertTrue(repository.wordsOfRoot(1356).isEmpty())
        assertTrue(repository.ayahsOfRoot(1356).isEmpty())
    }

    @Test
    fun aWordWithARootGivesTheLettersAndTheNumberOfQuranWordsOfTheRoot() = runBlocking {
        val repository = repository(installed = true)

        assertTrue(repository.isInstalled())
        assertEquals(WordRoot(1356, "ر ح م", 3), repository.rootOf(WordKey(1, 2, 1)))
        assertEquals(WordRoot(37, "ب ل د", 1), repository.rootOf(WordKey(1, 1, 2)))
    }

    @Test
    fun aWordWithoutARootGivesNoRoot() = runBlocking {
        assertNull(repository(installed = true).rootOf(WordKey(1, 1, 1)))
    }

    @Test
    fun theDictionaryWordsOfARootAreMostFrequentFirst() = runBlocking {
        val words = repository(installed = true).wordsOfRoot(1356)

        assertEquals(
            listOf(
                RootWord(WordKey(2, 3, 1), 116),
                RootWord(WordKey(1, 2, 1), 57),
                RootWord(WordKey(5, 1, 1), 14),
            ),
            words,
        )
    }

    @Test
    fun typedLettersFindTheRootWhateverTheVowelsSpacesAndTatweelAre() = runBlocking {
        val repository = repository(installed = true)

        assertEquals(WordRoot(1356, "ر ح م", 3), repository.rootByLetters("رَحِمَ"))
        assertEquals(WordRoot(1356, "ر ح م", 3), repository.rootByLetters("ر ح م"))
        assertEquals(WordRoot(1356, "ر ح م", 3), repository.rootByLetters("رحـم"))
        assertNull(repository.rootByLetters("رحن"))
    }

    @Test
    fun withoutThePackTypedLettersFindNoRoot() = runBlocking {
        assertNull(repository(installed = false).rootByLetters("رحم"))
    }

    @Test
    fun theAyahsOfARootAreListedInReadingOrderOnce() = runBlocking {
        assertEquals(
            listOf(AyahRef(1, 2), AyahRef(2, 3), AyahRef(5, 1)),
            repository(installed = true).ayahsOfRoot(1356),
        )
    }

    @Test
    fun theWordsOfARootInAnAyahAreTheirPositions() = runBlocking {
        val repository = repository(installed = true)

        assertEquals(listOf(WordKey(1, 2, 1)), repository.wordsOfRootIn(1356, AyahRef(1, 2)))
        assertTrue(repository.wordsOfRootIn(1356, AyahRef(1, 1)).isEmpty())
    }

    @Test
    fun thePackIsListedAsWordRootsAndNotAsAScript() {
        val listed = temporaryFolder.newFile("roots-listed.sqlite")
        createRootsDatabase(listed)
        val catalog = ManifestCatalog(assetsFor(listed))

        val record = catalog.wordRootsPacks.single()

        assertEquals(CatalogueGroup.WordRoots, CatalogueGrouping.groupOf(record, isBundled = false))
        assertTrue(catalog.scriptPacks.isEmpty())
    }
}
