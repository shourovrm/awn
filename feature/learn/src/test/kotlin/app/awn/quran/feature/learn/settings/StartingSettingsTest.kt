package app.awn.quran.feature.learn.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.awn.quran.feature.learn.progress.LearnSettings
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class StartingSettingsTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = File.createTempFile("learn_settings", ".preferences_pb").also { it.delete() }
    private val settings = LearnSettings(PreferenceDataStoreFactory.create(scope = scope) { file })

    @After
    fun tearDown() {
        scope.cancel()
        file.delete()
    }

    @Test
    fun theSeenLevelsCanBeClearedAndPutBack() = runBlocking {
        settings.markLevelCelebrated(1)
        settings.markLevelCelebrated(2)
        val seen = settings.celebratedLevels.first()

        settings.setCelebratedLevels(emptySet())
        assertEquals(emptySet<Int>(), settings.celebratedLevels.first())

        settings.setCelebratedLevels(seen)
        assertEquals(setOf(1, 2), settings.celebratedLevels.first())
    }
}
