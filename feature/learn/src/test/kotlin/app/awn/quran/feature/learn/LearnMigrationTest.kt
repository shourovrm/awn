package app.awn.quran.feature.learn

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import app.awn.quran.feature.learn.data.LearnDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Add a `Migration` to [LearnDatabase.migrations] when the schema version goes up; this class then
 * checks, without edits, that every older exported schema migrates to the current one.
 */
@RunWith(RobolectricTestRunner::class)
class LearnMigrationTest {

    @get:Rule
    val migrationHelper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            LearnDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )

    @Test
    fun migrationsFormAForwardOnlyChainToTheCurrentVersion() {
        val steps = LearnDatabase.migrations.sortedBy { it.startVersion }

        steps.forEach { assertEquals(it.startVersion + 1, it.endVersion) }
        assertEquals(
            (1 until LearnDatabase.CURRENT_VERSION).toList(),
            steps.map { it.startVersion },
        )
    }

    @Test
    fun everyOlderSchemaMigratesToTheCurrentVersion() {
        for (oldVersion in 1..LearnDatabase.CURRENT_VERSION) {
            val databaseName = "migration-from-$oldVersion"
            migrationHelper.createDatabase(databaseName, oldVersion).close()

            migrationHelper
                .runMigrationsAndValidate(
                    databaseName,
                    LearnDatabase.CURRENT_VERSION,
                    true,
                    *LearnDatabase.migrations.toTypedArray(),
                )
                .close()
        }
    }

    @Test
    fun versionTwoKeepsTheAyahCardsAndAddsEmptyWordTables() {
        val databaseName = "migration-keeps-cards"
        migrationHelper.createDatabase(databaseName, 1).apply {
            execSQL(
                "INSERT INTO card (surah, ayah, stability, difficulty, due, last_review, " +
                    "reps, lapses, state, step) VALUES (2, 255, 3.5, 5.0, 1000, 500, 4, 1, 2, 0)",
            )
            close()
        }

        val migrated =
            migrationHelper.runMigrationsAndValidate(
                databaseName,
                2,
                true,
                *LearnDatabase.migrations.toTypedArray(),
            )

        migrated.query("SELECT reps FROM card WHERE surah = 2 AND ayah = 255").use {
            assertEquals(true, it.moveToFirst())
            assertEquals(4, it.getInt(0))
        }
        migrated.query("SELECT COUNT(*) FROM word_card").use {
            it.moveToFirst()
            assertEquals(0, it.getInt(0))
        }
        migrated.close()
    }

    @Test
    fun versionFourClearsTheWordProgressAndKeepsLessonsAndGrammar() {
        val databaseName = "migration-clears-words"
        migrationHelper.createDatabase(databaseName, 3).apply {
            execSQL(
                "INSERT INTO word_card (rank, due, reps, lapses, state, step, met_at) " +
                    "VALUES (5, 1000, 1, 0, 2, 0, 500)",
            )
            execSQL("INSERT INTO queued_word (rank, added_at) VALUES (6, 500)")
            execSQL("INSERT INTO learn_set (number, started_at) VALUES (1, 500)")
            execSQL(
                "INSERT INTO learn_step (at, kind, item_kind, item, outcome, millis, is_own_quiz) " +
                    "VALUES (500, 'review', 'word', '5', 'correct', 1000, 0)",
            )
            execSQL(
                "INSERT INTO learn_step (at, kind, item_kind, item, outcome, millis, is_own_quiz) " +
                    "VALUES (500, 'lesson', 'lesson', 'basics-01', 'seen', 1000, 0)",
            )
            execSQL("INSERT INTO lesson_done (lesson_id, done_at) VALUES ('basics-01', 500)")
            execSQL(
                "INSERT INTO grammar_card (lesson_id, stability, difficulty, due, last_review, " +
                    "reps, lapses, state, step) " +
                    "VALUES ('grammar-03', 3.0, 5.0, 1000, 500, 2, 0, 2, 0)",
            )
            close()
        }

        val migrated =
            migrationHelper.runMigrationsAndValidate(
                databaseName,
                4,
                true,
                *LearnDatabase.migrations.toTypedArray(),
            )

        assertEquals(0, countRows(migrated, "word_card"))
        assertEquals(0, countRows(migrated, "queued_word"))
        assertEquals(0, countRows(migrated, "learn_set"))
        assertEquals(0, countRows(migrated, "learn_step WHERE item_kind = 'word'"))
        assertEquals(0, countRows(migrated, "sqlite_master WHERE name = 'session_log'"))
        assertEquals(1, countRows(migrated, "learn_step"))
        assertEquals(1, countRows(migrated, "lesson_done"))
        assertEquals(1, countRows(migrated, "grammar_card"))
        migrated.close()
    }

    @Test
    fun versionFiveClearsTheWordProgressAgainAndKeepsTheRest() {
        val databaseName = "migration-clears-words-again"
        migrationHelper.createDatabase(databaseName, 4).apply {
            execSQL(
                "INSERT INTO word_card (word, due, reps, lapses, state, step, met_at) " +
                    "VALUES (1000005, 1000, 1, 0, 2, 0, 500)",
            )
            execSQL("INSERT INTO queued_word (word, added_at) VALUES (1000006, 500)")
            execSQL("INSERT INTO learn_set (number, started_at) VALUES (1, 500)")
            execSQL(
                "INSERT INTO learn_step (at, kind, item_kind, item, outcome, millis, is_own_quiz) " +
                    "VALUES (500, 'review', 'word', '1000005', 'correct', 1000, 0)",
            )
            execSQL(
                "INSERT INTO learn_step (at, kind, item_kind, item, outcome, millis, is_own_quiz) " +
                    "VALUES (500, 'lesson', 'lesson', 'basics-01', 'seen', 1000, 0)",
            )
            execSQL("INSERT INTO lesson_done (lesson_id, done_at) VALUES ('basics-01', 500)")
            execSQL(
                "INSERT INTO card (surah, ayah, stability, difficulty, due, last_review, " +
                    "reps, lapses, state, step) VALUES (2, 255, 3.5, 5.0, 1000, 500, 4, 1, 2, 0)",
            )
            close()
        }

        val migrated =
            migrationHelper.runMigrationsAndValidate(
                databaseName,
                5,
                true,
                *LearnDatabase.migrations.toTypedArray(),
            )

        assertEquals(0, countRows(migrated, "word_card"))
        assertEquals(0, countRows(migrated, "queued_word"))
        assertEquals(0, countRows(migrated, "learn_set"))
        assertEquals(0, countRows(migrated, "learn_step WHERE item_kind = 'word'"))
        assertEquals(1, countRows(migrated, "learn_step"))
        assertEquals(1, countRows(migrated, "lesson_done"))
        assertEquals(1, countRows(migrated, "card"))
        migrated.close()
    }

    /** The number of rows of [source], a table name or a table name with a WHERE clause. */
    private fun countRows(database: SupportSQLiteDatabase, source: String): Int =
        database.query("SELECT COUNT(*) FROM $source").use {
            it.moveToFirst()
            it.getInt(0)
        }
}
