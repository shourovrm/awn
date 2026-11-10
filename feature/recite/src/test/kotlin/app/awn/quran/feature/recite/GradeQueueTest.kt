package app.awn.quran.feature.recite

import app.awn.quran.core.data.AyahRef
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class GradeQueueTest {

    @Test
    fun aSecondFinishedAyahWaitsBehindTheFirstPrompt() = runTest {
        val fixture = SessionFixture()
        fixture.session.load(fixture.range)
        fixture.session.setHifzEnabled(true)
        fixture.session.revealAyah()
        fixture.session.revealAyah()

        assertEquals(AyahRef(1, 1), fixture.session.gradePrompt.value?.ayah)

        fixture.session.grade(AyahGrade.Good)

        assertEquals(listOf(AyahRef(1, 1) to AyahGrade.Good), fixture.graded)
        assertEquals(AyahRef(1, 2), fixture.session.gradePrompt.value?.ayah)
    }

    @Test
    fun aGradeThatCannotBeSavedKeepsItsPrompt() = runTest {
        val fixture = SessionFixture()
        fixture.session.load(fixture.range)
        fixture.session.setHifzEnabled(true)
        fixture.session.revealAyah()
        fixture.failGrades = true

        assertFalse(runCatching { fixture.session.grade(AyahGrade.Good) }.isSuccess)
        assertEquals(AyahRef(1, 1), fixture.session.gradePrompt.value?.ayah)

        fixture.failGrades = false
        fixture.session.grade(AyahGrade.Good)

        assertEquals(listOf(AyahRef(1, 1) to AyahGrade.Good), fixture.graded)
        assertNull(fixture.session.gradePrompt.value)
    }
}
