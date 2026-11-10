package app.awn.quran.feature.recite

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography

/**
 * A message the buttons of the recite bar cannot give. Whether the microphone listens is shown by
 * the microphone button itself, so there is no message for it.
 */
internal sealed interface ReciteStripMessage {
    data object AllowMicrophone : ReciteStripMessage

    data object MicrophoneOff : ReciteStripMessage

    data class Grade(val ayah: Int) : ReciteStripMessage

    /** The grade could not be saved; its prompt stays, so the user taps the grade again. */
    data object GradeNotSaved : ReciteStripMessage

    data class Finding(val status: ReciteStatus) : ReciteStripMessage

    data class Revising(val remaining: Int) : ReciteStripMessage

    /** Shown while the microphone listens and nothing else needs saying. */
    data object Listening : ReciteStripMessage

    /** Shown while listening has heard a while and no word is matched yet. */
    data object StartOnScreen : ReciteStripMessage

    data object NoText : ReciteStripMessage

    data object NoRecitationFiles : ReciteStripMessage

    data object NoMicrophone : ReciteStripMessage
}

/** What [reciteStripMessageOf] decides on. */
internal data class ReciteStripInputs(
    val phase: RecitationPhase,
    val access: MicrophoneAccess,
    val gradeAyah: Int?,
    val status: ReciteStatus?,
    val isRevising: Boolean,
    val revisionRemaining: Int,
    val failure: ReciteFailure?,
    val notAtExpectedPlace: Boolean,
)

/**
 * The one message to show above the bar, or null when there is none. The order is the order of
 * need: a missing permission blocks everything, then the ayah waiting for a grade, what the last
 * run found and the revision count; a failure comes before the plain listening line.
 */
internal fun reciteStripMessageOf(inputs: ReciteStripInputs): ReciteStripMessage? =
    permissionMessage(inputs)
        ?: progressMessage(inputs)
        ?: failureMessage(inputs)
        ?: listeningMessage(inputs)

private fun permissionMessage(inputs: ReciteStripInputs): ReciteStripMessage? {
    val isListening = inputs.phase == RecitationPhase.Listening
    return when {
        isListening -> null
        inputs.access == MicrophoneAccess.CanAsk -> ReciteStripMessage.AllowMicrophone
        inputs.access == MicrophoneAccess.DeniedPermanently -> ReciteStripMessage.MicrophoneOff
        else -> null
    }
}

private fun progressMessage(inputs: ReciteStripInputs): ReciteStripMessage? {
    val isListening = inputs.phase == RecitationPhase.Listening
    val isWaitingToStart = inputs.phase == RecitationPhase.Idle
    return when {
        inputs.failure == ReciteFailure.Grade -> ReciteStripMessage.GradeNotSaved
        inputs.gradeAyah != null && !isListening -> ReciteStripMessage.Grade(inputs.gradeAyah)
        inputs.status != null -> ReciteStripMessage.Finding(inputs.status)
        inputs.isRevising && inputs.revisionRemaining > 0 && isWaitingToStart ->
            ReciteStripMessage.Revising(inputs.revisionRemaining)
        else -> null
    }
}

private fun failureMessage(inputs: ReciteStripInputs): ReciteStripMessage? =
    when (inputs.failure) {
        null -> null
        // The grade line comes from progressMessage, above the grade prompt it belongs to.
        ReciteFailure.Grade -> null
        ReciteFailure.Microphone -> ReciteStripMessage.NoMicrophone
        ReciteFailure.RecitationFiles -> ReciteStripMessage.NoRecitationFiles
        ReciteFailure.QuranText -> ReciteStripMessage.NoText
    }

private fun listeningMessage(inputs: ReciteStripInputs): ReciteStripMessage? {
    val isListening = inputs.phase == RecitationPhase.Listening
    return when {
        !isListening -> null
        inputs.notAtExpectedPlace -> ReciteStripMessage.StartOnScreen
        else -> ReciteStripMessage.Listening
    }
}

/** Collects what the message depends on, so only the strip recomposes when it changes. */
@Composable
internal fun rememberReciteStripMessage(
    controller: ReciteController,
    phase: RecitationPhase,
    access: MicrophoneAccess,
): ReciteStripMessage? {
    val session = controller.session
    val status by session.status.collectAsState()
    val gradePrompt by session.gradePrompt.collectAsState()
    val failure by session.failure.collectAsState()
    val notAtExpectedPlace by session.notAtExpectedPlace.collectAsState()
    val isRevising by controller.isRevising.collectAsState()
    val revisionRemaining by controller.revisionRemaining.collectAsState()
    return reciteStripMessageOf(
        ReciteStripInputs(
            phase = phase,
            access = access,
            gradeAyah = gradePrompt?.ayah?.ayah,
            status = status,
            isRevising = isRevising,
            revisionRemaining = revisionRemaining,
            failure = failure,
            notAtExpectedPlace = notAtExpectedPlace,
        ),
    )
}

/**
 * The strip above the bar: a message, Next page when the recitation went on past the page shown
 * ([onNextPage] not null), and after a run the way to review the words that went wrong. Draws
 * nothing when there is none of them.
 */
@Composable
internal fun ReciteStrip(
    message: ReciteStripMessage?,
    canReview: Boolean,
    onReview: () -> Unit,
    colors: ReciteBarColors,
    onNextPage: (() -> Unit)? = null,
) {
    if (message == null && !canReview && onNextPage == null) return
    Row(
        Modifier.fillMaxWidth()
            .clip(AwnShapes.control)
            .background(colors.background)
            .padding(horizontal = AwnSpacing.small),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (message != null) {
            Text(
                text = stripText(message),
                style = AwnTypography.small,
                color = colors.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).testTag(RECITE_BAR_STATUS_TAG),
            )
        }
        if (onNextPage != null) {
            StripAction(
                text = stringResource(R.string.recite_next_page),
                onClick = onNextPage,
                tag = RECITE_BAR_NEXT_PAGE_TAG,
                colors = colors,
            )
        }
        if (canReview) {
            StripAction(
                text = stringResource(R.string.recite_review),
                onClick = onReview,
                tag = RECITE_BAR_REVIEW_TAG,
                colors = colors,
            )
        }
    }
}

@Composable
private fun StripAction(text: String, onClick: () -> Unit, tag: String, colors: ReciteBarColors) {
    Text(
        text = text,
        style = AwnTypography.bodyStrong,
        color = colors.content,
        modifier =
            Modifier.defaultMinSize(minHeight = AwnSpacing.touchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = AwnSpacing.small)
                .testTag(tag),
    )
}

@Composable
private fun stripText(message: ReciteStripMessage): String =
    when (message) {
        ReciteStripMessage.AllowMicrophone ->
            stringResource(R.string.recite_status_allow_microphone)
        ReciteStripMessage.MicrophoneOff -> stringResource(R.string.recite_status_microphone_off)
        is ReciteStripMessage.Grade -> stringResource(R.string.recite_status_grade, message.ayah)
        is ReciteStripMessage.Finding -> findingText(message.status)
        is ReciteStripMessage.Revising ->
            pluralStringResource(
                R.plurals.recite_status_revising,
                message.remaining,
                message.remaining,
            )
        ReciteStripMessage.Listening -> stringResource(R.string.recite_status_listening)
        ReciteStripMessage.StartOnScreen -> stringResource(R.string.recite_status_start_on_screen)
        ReciteStripMessage.NoText -> stringResource(R.string.recite_status_no_text)
        ReciteStripMessage.NoRecitationFiles ->
            stringResource(R.string.recite_status_no_recitation_files)
        ReciteStripMessage.NoMicrophone -> stringResource(R.string.recite_status_no_microphone)
        ReciteStripMessage.GradeNotSaved -> stringResource(R.string.recite_status_grade_not_saved)
    }

@Composable
private fun findingText(status: ReciteStatus): String {
    val template =
        when (status) {
            is ReciteStatus.Skipped -> R.string.recite_status_skipped
            is ReciteStatus.Inserted -> R.string.recite_status_inserted
            is ReciteStatus.Anchored -> R.string.recite_status_anchored
        }
    return stringResource(template, status.ayah, status.wordPosition)
}
