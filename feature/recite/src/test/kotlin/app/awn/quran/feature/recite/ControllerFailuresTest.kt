package app.awn.quran.feature.recite

import app.awn.quran.core.data.AyahRef
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the controller does when a grade cannot be saved or an ayah has no page: the failure reaches
 * the strip, and nothing escapes its coroutines. Robolectric supplies the real SQLiteException.
 */
@Config(sdk = [34])
@RunWith(RobolectricTestRunner::class)
class ControllerFailuresTest {

    @get:Rule val folder = TemporaryFolder()

    @get:Rule val fixtures = ControllerFixtures()

    @Test
    fun aGradeThatCannotBeSavedKeepsItsPromptAndTheGradeTapsAgain() = runTest {
        val fixture = ControllerFixture(folder.root)
        fixture.controller.reciteFrom(AyahRef(1, 1))
        fixture.controller.joinPendingWork()
        fixture.controller.session.setHifzEnabled(true)
        fixture.controller.session.revealAyah()
        fixture.failGrades = true

        fixture.controller.grade(AyahGrade.Good)

        assertEquals(AyahRef(1, 1), fixture.controller.session.gradePrompt.value?.ayah)
        assertEquals(ReciteFailure.Grade, fixture.controller.session.failure.value)
        assertTrue(fixture.graded.isEmpty())

        fixture.failGrades = false
        fixture.controller.grade(AyahGrade.Good)

        assertEquals(listOf(AyahRef(1, 1) to AyahGrade.Good), fixture.graded)
        assertNull(fixture.controller.session.failure.value)
        assertNull(fixture.controller.session.gradePrompt.value)
    }

    @Test
    fun anAyahWithNoPageFailsTheLoadAsAnUnreadableText() = runTest {
        val fixture = ControllerFixture(folder.root)
        fixture.text.pageByAyah.remove(AyahRef(1, 1))

        fixture.controller.reciteFrom(AyahRef(1, 1))
        fixture.controller.joinPendingWork()

        assertEquals(RecitationPhase.Error, fixture.controller.session.phase.value)
        assertEquals(ReciteFailure.QuranText, fixture.controller.session.failure.value)
    }
}
