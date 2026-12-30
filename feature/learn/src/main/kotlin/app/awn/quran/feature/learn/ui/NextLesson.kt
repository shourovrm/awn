package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.ReadingPart
import app.awn.quran.feature.learn.course.TrackUnit

/** The next Reading lesson as the home page offers it. */
internal data class NextLesson(val unit: TrackUnit, val minutes: Int)

/** The next lesson: where it is in the course, its title, its letters and the one button. */
@Composable
internal fun NextLessonBlock(lesson: NextLesson, isStarted: Boolean, onStart: () -> Unit) {
    val unit = lesson.unit
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = AwnSpacing.medium),
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
    ) {
        unit.part?.let { MutedLine(lessonPlace(unit, it)) }
        Text(text = unit.title, style = AwnTypography.title, color = Awn.field.content)
        if (unit.letters.isNotEmpty()) {
            ArabicText(
                text = unit.letters.joinToString(" "),
                size = AwnTypography.lessonLetterSize,
                color = Awn.field.content,
                modifier = Modifier.align(Alignment.End),
            )
        }
        MutedLine(minutesText(lesson.minutes))
        AwnButton(
            label =
                stringResource(if (isStarted) R.string.continue_label else R.string.course_start),
            onClick = onStart,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** "The letters, lesson 3 of 10", or "Part 2" for a part of one lesson. */
@Composable
private fun lessonPlace(unit: TrackUnit, part: ReadingPart): String =
    if (part.lessonCount > 1) {
        stringResource(R.string.home_lesson_place, part.title, unit.number, part.lessonCount)
    } else {
        stringResource(R.string.home_part_place, part.number)
    }

/** "About 4 minutes". */
@Composable
internal fun minutesText(minutes: Int): String =
    pluralStringResource(R.plurals.home_minutes, minutes, minutes)
