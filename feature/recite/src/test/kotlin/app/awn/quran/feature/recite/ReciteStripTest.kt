package app.awn.quran.feature.recite

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which message the strip above the recite bar shows; the bar's buttons carry everything else. */
class ReciteStripTest {
    private val quiet =
        ReciteStripInputs(
            phase = RecitationPhase.Idle,
            access = MicrophoneAccess.Granted,
            gradeAyah = null,
            status = null,
            isRevising = false,
            revisionRemaining = 0,
            failure = null,
            notAtExpectedPlace = false,
        )

    @Test
    fun readyAndStoppedShowNoMessage() {
        for (phase in listOf(RecitationPhase.Idle, RecitationPhase.Stopped)) {
            assertNull(reciteStripMessageOf(quiet.copy(phase = phase)))
        }
    }

    @Test
    fun listeningSaysSoWhenNothingElseNeedsSaying() {
        assertEquals(
            ReciteStripMessage.Listening,
            reciteStripMessageOf(quiet.copy(phase = RecitationPhase.Listening)),
        )
    }

    @Test
    fun listeningWithNoMatchAfterAWhileAsksForTheAyahOnScreen() {
        val stuck = quiet.copy(phase = RecitationPhase.Listening, notAtExpectedPlace = true)

        assertEquals(ReciteStripMessage.StartOnScreen, reciteStripMessageOf(stuck))
    }

    @Test
    fun aFindingTakesThePlaceOfTheListeningLine() {
        val finding = ReciteStatus.Skipped(ayah = 2, wordPosition = 4)
        val listening = quiet.copy(phase = RecitationPhase.Listening, status = finding)

        assertEquals(ReciteStripMessage.Finding(finding), reciteStripMessageOf(listening))
    }

    @Test
    fun aMissingPermissionAsksForTheMicrophoneUntilTheUserListens() {
        val asking = quiet.copy(access = MicrophoneAccess.CanAsk)

        assertEquals(ReciteStripMessage.AllowMicrophone, reciteStripMessageOf(asking))
        assertEquals(
            ReciteStripMessage.Listening,
            reciteStripMessageOf(asking.copy(phase = RecitationPhase.Listening)),
        )
    }

    @Test
    fun aPermissionTurnedOffForGoodPointsToTheSettings() {
        val denied = quiet.copy(access = MicrophoneAccess.DeniedPermanently)

        assertEquals(ReciteStripMessage.MicrophoneOff, reciteStripMessageOf(denied))
    }

    @Test
    fun aFinishedAyahNamesItForTheGradeButtons() {
        assertEquals(
            ReciteStripMessage.Grade(3),
            reciteStripMessageOf(quiet.copy(gradeAyah = 3, phase = RecitationPhase.Stopped)),
        )
    }

    @Test
    fun whatTheRunFoundShowsAfterTheGradeAndBeforeTheRevisionCount() {
        val finding = ReciteStatus.Skipped(ayah = 2, wordPosition = 4)
        val busy = quiet.copy(status = finding, isRevising = true, revisionRemaining = 5)

        assertEquals(ReciteStripMessage.Finding(finding), reciteStripMessageOf(busy))
        assertEquals(
            ReciteStripMessage.Grade(2),
            reciteStripMessageOf(busy.copy(gradeAyah = 2)),
        )
    }

    @Test
    fun theRevisionCountShowsOnlyBeforeTheFirstRun() {
        val revising = quiet.copy(isRevising = true, revisionRemaining = 5)

        assertEquals(ReciteStripMessage.Revising(5), reciteStripMessageOf(revising))
        assertNull(reciteStripMessageOf(revising.copy(phase = RecitationPhase.Stopped)))
        assertNull(reciteStripMessageOf(revising.copy(revisionRemaining = 0)))
    }

    @Test
    fun eachFailureNamesItsOwnPart() {
        val failed = quiet.copy(phase = RecitationPhase.Error)

        assertEquals(
            ReciteStripMessage.NoMicrophone,
            reciteStripMessageOf(failed.copy(failure = ReciteFailure.Microphone)),
        )
        assertEquals(
            ReciteStripMessage.NoRecitationFiles,
            reciteStripMessageOf(failed.copy(failure = ReciteFailure.RecitationFiles)),
        )
        assertEquals(
            ReciteStripMessage.NoText,
            reciteStripMessageOf(failed.copy(failure = ReciteFailure.QuranText)),
        )
    }

    @Test
    fun aFailureShowsWhileListeningAndBeatsTheListeningLine() {
        val failedWhileListening =
            quiet.copy(phase = RecitationPhase.Listening, failure = ReciteFailure.QuranText)

        assertEquals(ReciteStripMessage.NoText, reciteStripMessageOf(failedWhileListening))
    }

    @Test
    fun aGradeThatCannotBeSavedSaysSoAboveItsPrompt() {
        val waiting = quiet.copy(gradeAyah = 1, failure = ReciteFailure.Grade)

        assertEquals(ReciteStripMessage.GradeNotSaved, reciteStripMessageOf(waiting))
        assertEquals(
            ReciteStripMessage.GradeNotSaved,
            reciteStripMessageOf(waiting.copy(phase = RecitationPhase.Listening)),
        )
    }

    @Test
    fun aClearedFailureShowsNoMessage() {
        val cleared = quiet.copy(phase = RecitationPhase.Stopped, failure = null)

        assertNull(reciteStripMessageOf(cleared))
    }
}
