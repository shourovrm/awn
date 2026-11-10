package app.awn.quran.feature.recite

import android.database.sqlite.SQLiteException
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.QuranTextRepository
import app.awn.quran.core.data.Word
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.data.fakes.FakeProgressEvents
import app.awn.quran.core.data.fakes.FakeQuranTextRepository
import app.awn.quran.tracker.PhonemeEvent
import app.awn.quran.tracker.PhonemeSource
import app.awn.quran.tracker.ReferenceWord
import app.awn.quran.tracker.WordKeyLike
import app.awn.quran.tracker.fakes.FakeReferencePhonemes
import app.awn.quran.tracker.fakes.FakeTrackerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What a failed read or microphone does to the run: the strip gets the cause, the run ends in
 * [RecitationPhase.Error] only when the start itself failed, and a read that fails while listening
 * is tried again. Robolectric supplies the real database exception class.
 */
@Config(sdk = [34])
@RunWith(RobolectricTestRunner::class)
class RecitationFailuresTest {
    private val escaped = EscapedFailures()

    /** The sessions here throw on purpose; a failure that gets past the session fails the test. */
    @After fun noFailureEscapesTheSession() = escaped.assertNone()

    @Test
    fun aMicrophoneFailureEndsInErrorNamingTheMicrophone() = runTest {
        val fixture = SessionFixture()
        fixture.microphoneFails = true
        fixture.session.load(fixture.range)
        fixture.session.start()

        assertEquals(RecitationPhase.Error, fixture.session.phase.value)
        assertEquals(ReciteFailure.Microphone, fixture.session.failure.value)
    }

    @Test
    fun aMissingReferenceIsAFileFailureNotAnEmptyRange() = runTest {
        val fixture = SessionFixture()
        fixture.session.load(ReciteRange(surah = 1, firstAyah = 1, lastAyah = 9))

        assertEquals(RecitationPhase.Error, fixture.session.phase.value)
        assertEquals(ReciteFailure.RecitationFiles, fixture.session.failure.value)
    }

    @Test
    fun loadingAgainClearsTheEarlierFailure() = runTest {
        val fixture = SessionFixture()
        fixture.session.load(ReciteRange(surah = 1, firstAyah = 1, lastAyah = 9))
        fixture.session.load(fixture.range)

        assertEquals(RecitationPhase.Idle, fixture.session.phase.value)
        assertNull(fixture.session.failure.value)
    }

    @Test
    fun aDatabaseErrorWhileLoadingIsAQuranTextFailure() = runTest {
        val session = sessionOver(quranText = UnreadableQuranText(threeAyahText()))
        session.load(listOf(AyahRef(1, 1)))

        assertEquals(RecitationPhase.Error, session.phase.value)
        assertEquals(ReciteFailure.QuranText, session.failure.value)
        assertTrue(session.words.value.isEmpty())
    }

    @Test
    fun aFailedReadOfTheNextAyahsIsTriedAgainAtTheNextExtension() = runTest {
        var calls = 0
        val session =
            sessionOver(
                nextAyahs = {
                    calls++
                    if (calls == 1) throw SQLiteException("The Quran database is busy.")
                    listOf(AyahRef(1, 3))
                },
            )
        session.load(listOf(AyahRef(1, 1), AyahRef(1, 2)))

        session.start()
        assertEquals(ReciteFailure.QuranText, session.failure.value)
        assertEquals(3, session.words.value.size)

        session.start()
        assertNull(session.failure.value)
        assertEquals(4, session.words.value.size)
        assertEquals(2, calls)
    }

    @Test
    fun anEmptyAnswerIsTheEndOfTheQuranAndIsAskedOnce() = runTest {
        var calls = 0
        val session =
            sessionOver(
                nextAyahs = {
                    calls++
                    emptyList()
                },
            )
        session.load(listOf(AyahRef(1, 1), AyahRef(1, 2)))

        session.start()
        session.start()

        assertNull(session.failure.value)
        assertEquals(1, calls)
    }

    @Test
    fun eightSecondsOfHeardAudioWithNoMatchAsksForTheAyahOnScreen() = runTest {
        val session = sessionOver(source = { RisingOnsetSource() }, blocks = 10)
        session.load(listOf(AyahRef(1, 1), AyahRef(1, 2)))

        session.start()

        assertTrue(session.notAtExpectedPlace.value)
    }

    @Test
    fun aShortListenDoesNotAskYet() = runTest {
        val session = sessionOver(source = { RisingOnsetSource() }, blocks = 7)
        session.load(listOf(AyahRef(1, 1), AyahRef(1, 2)))

        session.start()

        assertEquals(false, session.notAtExpectedPlace.value)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun sessionOver(
        quranText: QuranTextRepository = threeAyahText(),
        source: () -> PhonemeSource = { OnePhonemePerBlockSource() },
        blocks: Int = 1,
        nextAyahs: suspend (AyahRef) -> List<AyahRef> = { emptyList() },
    ): RecitationSession {
        val dispatcher = UnconfinedTestDispatcher(TestCoroutineScheduler())
        return RecitationSession(
            quranText = quranText,
            referencePhonemes = threeAyahReferences(),
            trackerFactory = FakeTrackerFactory(),
            progressEvents = FakeProgressEvents(),
            phonemeSourceFactory = source,
            inputFactory = { ScriptedInput(blocks) },
            scope = CoroutineScope(dispatcher + escaped.handler),
            recognitionDispatcher = dispatcher,
            nextAyahs = nextAyahs,
        )
    }

    private fun threeAyahText() =
        FakeQuranTextRepository(
            wordsByAyah =
                mutableMapOf(
                    AyahRef(1, 1) to listOf(word(1, 1, 1), word(1, 1, 2)),
                    AyahRef(1, 2) to listOf(word(1, 2, 1)),
                    AyahRef(1, 3) to listOf(word(1, 3, 1)),
                ),
        )

    private fun threeAyahReferences() =
        FakeReferencePhonemes(
            mutableMapOf(
                (1 to 1) to listOf(reference(1, 1, 1), reference(1, 1, 2)),
                (1 to 2) to listOf(reference(1, 2, 1)),
                (1 to 3) to listOf(reference(1, 3, 1)),
            ),
        )

    private fun word(surah: Int, ayah: Int, position: Int) =
        Word(WordKey(surah, ayah, position), "word", null, null)

    private fun reference(surah: Int, ayah: Int, position: Int) =
        ReferenceWord(WordKeyLike(surah, ayah, position), listOf("a"))
}

/** A quran text whose word reads fail the way a database error does. */
private class UnreadableQuranText(private val delegate: QuranTextRepository) :
    QuranTextRepository by delegate {
    override suspend fun wordsOfAyah(ayah: AyahRef): List<Word> =
        throw SQLiteException("The Quran database is locked.")
}

/** Reports one phoneme per block, each starting a second after the one before, as speech does. */
private class RisingOnsetSource : PhonemeSource {
    private var onset = 0f

    override fun accept(block: FloatArray): List<PhonemeEvent> {
        val event = PhonemeEvent("a", onset, 1f)
        onset += 1f
        return listOf(event)
    }

    override fun finish(): List<PhonemeEvent> = emptyList()

    override fun close() = Unit
}
