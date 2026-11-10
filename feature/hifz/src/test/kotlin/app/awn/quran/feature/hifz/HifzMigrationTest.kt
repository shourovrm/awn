package app.awn.quran.feature.hifz

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import app.awn.quran.feature.hifz.data.HifzDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Add a `Migration` to [HifzDatabase.migrations] when the schema version goes up; this class then
 * checks, without edits, that every older exported schema migrates to the current one.
 */
@RunWith(RobolectricTestRunner::class)
class HifzMigrationTest {

    @get:Rule
    val migrationHelper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            HifzDatabase::class.java,
            emptyList(),
            FrameworkSQLiteOpenHelperFactory(),
        )

    @Test
    fun migrationsFormAForwardOnlyChainToTheCurrentVersion() {
        val steps = HifzDatabase.migrations.sortedBy { it.startVersion }

        steps.forEach { assertEquals(it.startVersion + 1, it.endVersion) }
        assertEquals(
            (1 until HifzDatabase.CURRENT_VERSION).toList(),
            steps.map { it.startVersion },
        )
    }

    @Test
    fun everyOlderSchemaMigratesToTheCurrentVersion() {
        for (oldVersion in 1..HifzDatabase.CURRENT_VERSION) {
            val databaseName = "migration-from-$oldVersion"
            migrationHelper.createDatabase(databaseName, oldVersion).close()

            migrationHelper
                .runMigrationsAndValidate(
                    databaseName,
                    HifzDatabase.CURRENT_VERSION,
                    true,
                    *HifzDatabase.migrations.toTypedArray(),
                )
                .close()
        }
    }

    @Test
    fun aPlanWithNoFinishedLessonStartsAtTheFirstAyah() {
        val databaseName = "cursor-not-started"
        val db = migrationHelper.createDatabase(databaseName, 2)
        db.execSQL(INSERT_PLAN_WITHOUT_CURSOR)
        db.close()

        migrateToCurrentVersion(databaseName).use { migrated ->
            migrated.query("SELECT cursor_surah, cursor_ayah FROM plan").use { cursor ->
                cursor.moveToFirst()
                assertEquals(1, cursor.getInt(0))
                assertEquals(1, cursor.getInt(1))
            }
        }
    }

    @Test
    fun aFinishedQuranKeepsItsNullCursor() {
        val databaseName = "cursor-finished"
        val db = migrationHelper.createDatabase(databaseName, 2)
        db.execSQL(INSERT_PLAN_WITHOUT_CURSOR)
        db.execSQL(INSERT_FINISHED_LESSON)
        db.close()

        migrateToCurrentVersion(databaseName).use { migrated ->
            migrated.query("SELECT cursor_surah, cursor_ayah FROM plan").use { cursor ->
                cursor.moveToFirst()
                assertTrue(cursor.isNull(0))
                assertTrue(cursor.isNull(1))
            }
        }
    }

    private fun migrateToCurrentVersion(databaseName: String): SupportSQLiteDatabase =
        migrationHelper.runMigrationsAndValidate(
            databaseName,
            HifzDatabase.CURRENT_VERSION,
            true,
            *HifzDatabase.migrations.toTypedArray(),
        )

    private companion object {
        const val INSERT_PLAN_WITHOUT_CURSOR =
            "INSERT INTO plan (id, method, lesson_kind, lesson_ayahs, manzil_cycle_days, " +
                "recent_days, ayahs_per_day, revision_page_limit, cursor_surah, cursor_ayah, " +
                "print_layout, started_on) VALUES (1, 'sabaq_sabqi_manzil', 'page', 0, 7, 7, 5, " +
                "10, NULL, NULL, 'madani_1421', 20000)"
        const val INSERT_FINISHED_LESSON =
            "INSERT INTO session (day, kind, pages, grade, at, is_complete) " +
                "VALUES (20000, 'new_lesson', '604', 'Good', 0, 1)"
    }
}
