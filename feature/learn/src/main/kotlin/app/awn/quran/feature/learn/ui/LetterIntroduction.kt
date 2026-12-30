package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.core.ui.theme.softFill
import app.awn.quran.feature.learn.course.LessonBlock
import app.awn.quran.feature.learn.sound.LocalUnitSounds
import kotlinx.coroutines.launch

/** The one letter a page is about, very large, with the button that plays its name. */
@Composable
internal fun BigLetterView(block: LessonBlock.BigLetter) {
    val sounds = LocalUnitSounds.current
    val scope = rememberCoroutineScope()
    var cannotPlay by remember(block) { mutableStateOf(false) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        ArabicText(block.letter, AwnTypography.quizShownLetterSize, Awn.field.content)
        PlaySoundButton { scope.launch { cannotPlay = !sounds.playClips(listOf(block.clip)) } }
        if (cannotPlay) CannotPlayLine()
    }
}

/** Letters to compare, one row each: the name and what to look for, then the letter. */
@Composable
internal fun ComparedLetters(block: LessonBlock.Compare) {
    Column(verticalArrangement = Arrangement.spacedBy(AwnSpacing.small)) {
        block.items.forEach { ComparedLetterRow(it) }
    }
}

@Composable
private fun ComparedLetterRow(item: LessonBlock.ComparedLetter) {
    val sounds = LocalUnitSounds.current
    val scope = rememberCoroutineScope()
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .clip(AwnShapes.control)
                .background(Awn.field.softFill)
                .clickable(role = Role.Button) {
                    scope.launch { sounds.playClips(listOf(item.clip)) }
                }
                .padding(horizontal = AwnSpacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.name, style = AwnTypography.bodyStrong, color = Awn.field.content)
            Text(text = item.detail, style = AwnTypography.small, color = Awn.field.mutedContent)
        }
        ArabicText(item.letter, AwnTypography.lessonLetterSize, Awn.field.content)
    }
}
