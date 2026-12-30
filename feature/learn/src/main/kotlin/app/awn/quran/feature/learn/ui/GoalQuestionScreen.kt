package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.StudyGoal

/** What a user who reads already wants first. [initialGoal] is ticked when the screen opens. */
@Composable
internal fun GoalQuestionScreen(
    onStart: (StudyGoal) -> Unit,
    modifier: Modifier = Modifier,
    initialGoal: StudyGoal = StudyGoal.Meaning,
) {
    var goal by rememberSaveable { mutableStateOf(initialGoal) }
    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier.weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AwnSpacing.screenMargin, vertical = AwnSpacing.large),
            verticalArrangement = Arrangement.spacedBy(AwnSpacing.small),
        ) {
            Text(
                text = stringResource(R.string.goal_title),
                style = AwnTypography.title,
                color = Awn.field.content,
            )
            RadioChoiceRow(
                title = stringResource(R.string.goal_meaning),
                detail = stringResource(R.string.goal_meaning_detail),
                isSelected = goal == StudyGoal.Meaning,
                onClick = { goal = StudyGoal.Meaning },
            )
            RadioChoiceRow(
                title = stringResource(R.string.goal_tajweed),
                detail = stringResource(R.string.goal_tajweed_detail),
                isSelected = goal == StudyGoal.Tajweed,
                onClick = { goal = StudyGoal.Tajweed },
            )
            MutedLine(stringResource(R.string.goal_other_stays))
        }
        AwnButton(
            label = stringResource(R.string.course_start),
            onClick = { onStart(goal) },
            modifier = Modifier.fillMaxWidth().padding(AwnSpacing.screenMargin),
        )
    }
}
