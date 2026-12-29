package app.awn.quran.index

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.awn.quran.R
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import kotlinx.coroutines.delay

const val JUZ_SCROLL_HANDLE_TAG = "juz-scroll-handle"

private const val FADE_MILLIS = 120
private const val LINGER_MILLIS = 1_200L

/**
 * The handle at the end edge of the surah list. It shows while the list scrolls and a moment after;
 * dragging it calls [onJump] with the juz under the finger and names that juz beside it.
 */
@Composable
internal fun JuzScrollHandle(
    currentJuz: Int,
    isListScrolling: Boolean,
    onJump: (juz: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var draggedJuz by remember { mutableStateOf<Int?>(null) }
    var isShown by remember { mutableStateOf(false) }
    val isInUse = isListScrolling || draggedJuz != null
    LaunchedEffect(isInUse) {
        if (!isInUse) delay(LINGER_MILLIS)
        isShown = isInUse
    }
    AnimatedVisibility(
        visible = isShown,
        modifier = modifier.fillMaxHeight(),
        enter = fadeIn(tween(FADE_MILLIS)),
        exit = fadeOut(tween(FADE_MILLIS)),
    ) {
        HandleTrack(
            // The end of the list cannot scroll to its last juz, so a drag leads its own handle.
            juz = draggedJuz ?: currentJuz,
            isDragging = draggedJuz != null,
            onDrag = { juz ->
                if (juz != null && juz != draggedJuz) onJump(juz)
                draggedJuz = juz
            },
        )
    }
}

/** The strip the handle moves on; [onDrag] gets null when the finger lifts. */
@Composable
private fun HandleTrack(juz: Int, isDragging: Boolean, onDrag: (juz: Int?) -> Unit) {
    val currentOnDrag by rememberUpdatedState(onDrag)
    BoxWithConstraints(Modifier.fillMaxHeight(), contentAlignment = Alignment.TopEnd) {
        val travel = maxHeight - AwnSpacing.scrollHandleHeight
        Box(
            Modifier.fillMaxHeight()
                .width(AwnSpacing.scrollHandleStrip)
                .testTag(JUZ_SCROLL_HANDLE_TAG)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { currentOnDrag(null) },
                        onDragCancel = { currentOnDrag(null) },
                    ) { change, _ ->
                        change.consume()
                        currentOnDrag(JuzScroll.juzAtFraction(change.position.y / size.height))
                    }
                },
        )
        Handle(
            juz = juz,
            isDragging = isDragging,
            modifier = Modifier.offset(y = travel * JuzScroll.fractionOfJuz(juz)),
        )
    }
}

@Composable
private fun Handle(juz: Int, isDragging: Boolean, modifier: Modifier) {
    val field = Awn.field
    Row(
        modifier = modifier.height(AwnSpacing.scrollHandleHeight).padding(end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AwnSpacing.medium),
    ) {
        if (isDragging) {
            Text(
                text = stringResource(R.string.index_juz_header, juz),
                style = AwnTypography.bodyStrong,
                color = field.onButton,
                modifier =
                    Modifier.shadow(AwnSpacing.cardElevation, AwnShapes.control)
                        .background(field.buttonFill, AwnShapes.control)
                        .padding(horizontal = AwnSpacing.medium, vertical = AwnSpacing.small),
            )
        }
        Box(
            Modifier.size(AwnSpacing.scrollHandleWidth, AwnSpacing.scrollHandleHeight)
                .background(
                    if (isDragging) field.buttonFill else field.mutedContent,
                    CircleShape,
                ),
        )
    }
}
