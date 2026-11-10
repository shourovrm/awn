package app.awn.quran.feature.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnColors
import app.awn.quran.core.ui.theme.AwnFieldColors
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.raisedSurface
import app.awn.quran.feature.hifz.method.ListenWindow
import app.awn.quran.feature.hifz.method.PageTable
import app.awn.quran.feature.hifz.method.PartGrade
import app.awn.quran.feature.recite.MicrophoneAccess
import app.awn.quran.feature.recite.RecitationPhase
import app.awn.quran.feature.recite.ReciteBarMode
import app.awn.quran.feature.recite.ReciteController
import app.awn.quran.feature.recite.ReciteRevealButtons
import app.awn.quran.feature.recite.WordReview
import app.awn.quran.feature.recite.reciteBarMode
import app.awn.quran.feature.recite.rememberMicrophonePermission
import app.awn.quran.feature.recite.stopMicrophone
import app.awn.quran.player.PlaybackState

const val HIFZ_BAR_TAG = "hifz-bar"
const val HIFZ_BAR_HIDE_TAG = "hifz-bar-hide-words"
const val HIFZ_BAR_PLAY_TAG = "hifz-bar-play"
const val HIFZ_BAR_PREVIOUS_TAG = "hifz-bar-previous"
const val HIFZ_BAR_NEXT_TAG = "hifz-bar-next"
const val HIFZ_BAR_REPEAT_TAG = "hifz-bar-repeat"
const val HIFZ_BAR_MIC_TAG = "hifz-bar-mic"
const val HIFZ_BAR_REVEAL_WORD_TAG = "hifz-bar-reveal-word"
const val HIFZ_BAR_REVEAL_AYAH_TAG = "hifz-bar-reveal-ayah"
const val HIFZ_BAR_FINISH_TAG = "hifz-bar-finish"
const val HIFZ_BAR_CLOSE_TAG = "hifz-bar-close"

/** A grade button's tag is this prefix plus the grade name in lower case. */
const val HIFZ_BAR_GRADE_TAG_PREFIX = "hifz-bar-grade-"

private const val DISABLED_ALPHA = 0.38f

// Six buttons and the part chip share 360 dp: with 44 dp buttons the chip keeps about 64 dp.
private val BAR_PADDING = 4.dp
private val PILL_ELEVATION = 4.dp
private val repeatChoices = listOf(1, 3, 5, 10, 20)

/** The colours of the bar; in Awn mode the main button is the ochre of the mushaf's rosettes. */
internal data class HifzBarColors(
    val background: Color,
    val content: Color,
    val primaryFill: Color,
    val onPrimary: Color,
) {
    companion object {
        fun of(field: AwnFieldColors): HifzBarColors {
            // In Awn mode the button colour is the bar's own green, so a button in it would vanish.
            val buttonVanishes = field.buttonFill == field.barBackground
            return HifzBarColors(
                background = field.barBackground,
                content = field.onBar,
                primaryFill = if (buttonVanishes) AwnColors.ochre else field.buttonFill,
                onPrimary = if (buttonVanishes) AwnColors.ink else field.onButton,
            )
        }
    }
}

/**
 * The bar of the `hifzBar` slot of the Quran screen while a part is practised: one row with the
 * part chip, show or hide words, previous, play, next, repeat and the microphone, and finish with a
 * grade. While words are hidden a pill above the bar holds reveal word and reveal ayah. The window
 * starts as the part and moves by its own length with Previous and Next ayahs. Words and microphone
 * are the recite controller's own; the page, the word fills and following come from the Quran
 * screen's recite mode, which :app turns on together with the practice.
 *
 * [playRange] plays the ayahs with the chosen reciter; [onExit] leaves recite mode on the screen.
 * [onOpenPageWords] shows the words of the part's first page in the Learn tab; without it the part
 * menu has no such item. Leaving the composition stops reciting, restores the repeat setting of the
 * player and drops the practice if it was not finished.
 */
// One bar: its state, the two rows and the grade step belong together.
@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
fun HifzBar(
    controller: HifzController,
    recite: ReciteController,
    playRange: (first: AyahRef, last: AyahRef) -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPageWords: ((page: Int) -> Unit)? = null,
) {
    val request by controller.practice.collectAsState()
    val current = request ?: return
    val session = recite.session
    val phase by session.phase.collectAsState()
    val hideWords by session.hifzEnabled.collectAsState()
    val currentWord by session.currentWord.collectAsState()
    val reviews by session.reviews.collectAsState()
    val wordStates by session.wordStates.collectAsState()
    val speechState by recite.speechState.collectAsState()
    val colors = HifzBarColors.of(Awn.field)
    val permission = rememberMicrophonePermission()
    val playback by recite.audioPlayer.state.collectAsState(initial = PlaybackState.Idle)
    val isAudioActive = playback !is PlaybackState.Idle && playback !is PlaybackState.Error
    var repeatCount by remember(current) { mutableIntStateOf(current.repeatCount) }
    // The answers, the sheet and the window live as long as the part, and survive a rotation, so
    // Keep practising and End part again keep the edits.
    var isFinishing by rememberSaveable(current) { mutableStateOf(false) }
    var endAnswers by
        rememberSaveable(current, stateSaver = EndPartAnswersSaver) {
            mutableStateOf<EndPartAnswers?>(null)
        }
    var listenWindow by
        rememberSaveable(current, stateSaver = ListenWindowSaver) {
            mutableStateOf(ListenWindow(current.firstAyah, current.lastAyah))
        }
    // The mistakes already written for this part, so a stop does not write them again.
    val recordedWords =
        rememberSaveable(current, saver = RecordedWordsSaver) { mutableSetOf<WordKey>() }
    // The table is the print's pages; Previous and Next ayahs need it to find their neighbours.
    val table by
        produceState<PageTable?>(initialValue = null, controller) {
            value = controller.pageTable()
        }
    val previousWindow = table?.let { listenWindow.previous(it) }
    val nextWindow = table?.let { listenWindow.next(it) }

    fun playWindow(window: ListenWindow) {
        // The microphone would hear the reciter.
        recite.stopMicrophone()
        recite.audioPlayer.setOptions(
            recite.audioPlayer.options.value.copy(repeatEachAyah = repeatCount),
        )
        playRange(window.first, window.last)
    }

    // While audio plays, moving the window plays the new one at once; otherwise Play uses it.
    fun moveListenWindow(window: ListenWindow) {
        listenWindow = window
        if (isAudioActive) {
            recite.audioPlayer.stop()
            playWindow(window)
        }
    }

    // Extra practice saves nothing, so ending it only closes the bar.
    fun endPart() {
        recite.stopMicrophone()
        if (current.mode == PracticeMode.ExtraPractice) {
            controller.cancelPractice()
            onExit()
            return
        }
        val pageTable = table
        if (endAnswers == null && pageTable != null) {
            endAnswers = startingAnswers(current, pageTable, wordStates, reviews)
        }
        isFinishing = true
    }

    // The player's repeat setting belongs to the user's listening; practice borrows it.
    DisposableEffect(recite) {
        val before = recite.audioPlayer.options.value
        onDispose {
            recite.audioPlayer.setOptions(
                recite.audioPlayer.options.value.copy(repeatEachAyah = before.repeatEachAyah),
            )
            recite.exit()
            controller.cancelPractice()
        }
    }
    // The microphone is not available to an app in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { recite.stopMicrophone() }
    // A stopped recitation leaves its mistakes behind for the Weak spots list.
    LaunchedEffect(phase) {
        if (phase == RecitationPhase.Stopped) {
            recordNewMistakes(controller, reviews, recordedWords)
        }
    }

    val listening = phase == RecitationPhase.Listening
    val barMode = reciteBarMode(speechState)
    val words by session.words.collectAsState()
    val canListen = barMode == ReciteBarMode.Controls && words.isNotEmpty()

    Column(
        modifier
            .padding(horizontal = AwnSpacing.dockFloatGap)
            .padding(bottom = AwnSpacing.dockFloatGap)
            .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Above the bar, so the bar keeps its height whether words are hidden or not.
        if (hideWords && barMode == ReciteBarMode.Controls && !isFinishing) {
            RevealPill(controller, recite)
        }
        Column(
            Modifier.fillMaxWidth()
                .clip(AwnShapes.control)
                .background(colors.background)
                .padding(BAR_PADDING)
                .testTag(HIFZ_BAR_TAG),
        ) {
            if (barMode == ReciteBarMode.Preparing) {
                PreparingRow(colors) {
                    controller.cancelPractice()
                    onExit()
                }
                return@Column
            }
            // Space between: the chip takes what the six buttons leave and the rest is shared
            // evenly.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PartChip(
                    request = current,
                    currentAyah = currentWord?.let { AyahRef(it.surah, it.ayah) },
                    colors = colors,
                    onFinish = { endPart() },
                    onClose = {
                        controller.cancelPractice()
                        onExit()
                    },
                    modifier = Modifier.weight(1f, fill = false),
                    onWordsOnPage =
                        onOpenPageWords?.let { openWords ->
                            { openWords(current.pages.first()) }
                        },
                )
                BarToggle(
                    icon =
                        if (hideWords) R.drawable.ic_hifz_hide_words
                        else R.drawable.ic_hifz_show_words,
                    description =
                        stringResource(
                            if (hideWords) R.string.bar_show_words else R.string.bar_hide_words,
                        ),
                    checked = hideWords,
                    onCheckedChange = recite::setHideWords,
                    tag = HIFZ_BAR_HIDE_TAG,
                    colors = colors,
                )
                BarButton(
                    icon = R.drawable.ic_hifz_previous_ayahs,
                    description = stringResource(R.string.bar_previous_ayahs),
                    onClick = { previousWindow?.let { moveListenWindow(it) } },
                    tag = HIFZ_BAR_PREVIOUS_TAG,
                    colors = colors,
                    enabled = previousWindow != null,
                )
                BarButton(
                    icon = if (isAudioActive) R.drawable.ic_hifz_stop else R.drawable.ic_hifz_play,
                    description =
                        stringResource(if (isAudioActive) R.string.bar_stop else R.string.bar_play),
                    onClick = {
                        controller.notePracticeActivity()
                        if (isAudioActive) {
                            recite.audioPlayer.stop()
                        } else {
                            playWindow(listenWindow)
                        }
                    },
                    tag = HIFZ_BAR_PLAY_TAG,
                    colors = colors,
                )
                BarButton(
                    icon = R.drawable.ic_hifz_next_ayahs,
                    description = stringResource(R.string.bar_next_ayahs),
                    onClick = { nextWindow?.let { moveListenWindow(it) } },
                    tag = HIFZ_BAR_NEXT_TAG,
                    colors = colors,
                    enabled = nextWindow != null,
                )
                RepeatButton(repeatCount, { repeatCount = it }, colors)
                MicrophoneButton(
                    listening = listening,
                    enabled = (canListen && !isAudioActive) || listening,
                    colors = colors,
                    onClick = {
                        controller.notePracticeActivity()
                        when {
                            listening -> recite.stopMicrophone()
                            permission.access == MicrophoneAccess.Granted -> session.start()
                            permission.access == MicrophoneAccess.CanAsk ->
                                permission.requestAccess()
                            else -> permission.openAppSettings()
                        }
                    },
                )
            }
        }
    }
    val answers = endAnswers
    if (isFinishing && answers != null) {
        val ayahTexts = remember(words) { firstWordsByAyah(words) }
        EndPartSheet(
            answers = answers,
            context = endPartContext(current),
            ayahText = { ayahTexts[it] },
            onChange = { endAnswers = it },
            onSave = {
                recordNewMistakes(controller, reviews, recordedWords)
                if (saveAnswers(controller, answers)) {
                    isFinishing = false
                    onExit()
                }
            },
            onKeepPractising = { isFinishing = false },
        )
    }
}

private val ListenWindowSaver: Saver<ListenWindow, Any> =
    listSaver<ListenWindow, Int>(
        save = { window ->
            listOf(window.first.surah, window.first.ayah, window.last.surah, window.last.ayah)
        },
        restore = { ends -> ListenWindow(AyahRef(ends[0], ends[1]), AyahRef(ends[2], ends[3])) },
    )

private val RecordedWordsSaver: Saver<MutableSet<WordKey>, Any> =
    listSaver<MutableSet<WordKey>, String>(
        save = { words -> words.map { it.toString() } },
        restore = { keys -> keys.map { WordKey.parse(it) }.toMutableSet() },
    )

/**
 * Writes the flagged words of the run that are not written yet, then notes them in [recorded]. A
 * pause is a stop, so the recitation is read again each time; only what is new is written.
 */
private fun recordNewMistakes(
    controller: HifzController,
    reviews: Map<AyahRef, List<WordReview>>,
    recorded: MutableSet<WordKey>,
) {
    val fresh = PracticeMistakes.unrecorded(reviews, recorded)
    controller.recordMistakes(PracticeMistakes.recordsOf(fresh, System.currentTimeMillis()))
    recorded.addAll(fresh.values.flatten().map { it.key })
}

/**
 * Saves the answers of the sheet and says whether they were saved. A revision with no page graded
 * is not saved, so the sheet stays open.
 */
private fun saveAnswers(controller: HifzController, answers: EndPartAnswers): Boolean =
    when (answers) {
        is EndPartAnswers.Lesson -> {
            controller.saveLesson(answers.answers)
            true
        }
        is EndPartAnswers.Revision -> controller.saveRevision(answers.grades)
    }

/**
 * Reveal word and reveal ayah in a small pill centred above the bar while words are hidden. A
 * second row inside the bar made it taller and left the two buttons alone in one corner.
 */
@Composable
private fun RevealPill(controller: HifzController, recite: ReciteController) {
    val field = Awn.field
    // The pill is a surface of its own, so its buttons take the page's ink, not the bar's.
    val pillColors =
        HifzBarColors(
            background = field.raisedSurface,
            content = field.content,
            primaryFill = field.buttonFill,
            onPrimary = field.onButton,
        )
    Row(
        Modifier.padding(bottom = AwnSpacing.small)
            .shadow(PILL_ELEVATION, CircleShape)
            .background(pillColors.background, CircleShape)
            .padding(horizontal = AwnSpacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReciteRevealButtons(
            recite,
            wordTag = HIFZ_BAR_REVEAL_WORD_TAG,
            ayahTag = HIFZ_BAR_REVEAL_AYAH_TAG,
        ) { icon, description, onClick, tag ->
            BarButton(
                icon,
                description,
                {
                    controller.notePracticeActivity()
                    onClick()
                },
                tag,
                pillColors,
            )
        }
    }
}

@Composable
private fun PreparingRow(colors: HifzBarColors, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.padding(horizontal = AwnSpacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(AwnSpacing.large),
                color = colors.content,
                strokeWidth = AwnSpacing.spinnerStroke,
            )
            Text(
                text = stringResource(R.string.bar_getting_ready),
                style = AwnTypography.small,
                color = colors.content,
                modifier = Modifier.padding(start = AwnSpacing.small),
            )
        }
        BarButton(
            icon = R.drawable.ic_hifz_close,
            description = stringResource(R.string.bar_close),
            onClick = onClose,
            tag = HIFZ_BAR_CLOSE_TAG,
            colors = colors,
        )
    }
}

/** Four grade buttons in a row, the suggested one filled; one tap records the part. */
@Composable
internal fun gradeLabel(grade: PartGrade): String =
    stringResource(
        when (grade) {
            PartGrade.Easy -> R.string.grade_easy
            PartGrade.Good -> R.string.grade_good
            PartGrade.Hard -> R.string.grade_hard
            PartGrade.Forgot -> R.string.grade_forgot
        },
    )

@Composable
private fun RepeatButton(count: Int, onChange: (Int) -> Unit, colors: HifzBarColors) {
    var isOpen by remember { mutableStateOf(false) }
    val description = stringResource(R.string.bar_repeat)
    Box {
        Box(
            Modifier.requiredSize(AwnSpacing.compactButton)
                .semantics { contentDescription = description }
                .clickable(role = Role.Button) { isOpen = true }
                .testTag(HIFZ_BAR_REPEAT_TAG),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_hifz_repeat),
                contentDescription = null,
                tint = colors.content,
            )
            // The count sits over the corner of the icon to keep the button 44 dp wide.
            Text(
                text = stringResource(R.string.bar_repeat_value, count),
                style = AwnTypography.caption,
                color = colors.content,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp),
            )
        }
        DropdownMenu(
            expanded = isOpen,
            onDismissRequest = { isOpen = false },
            containerColor = Awn.field.background,
        ) {
            repeatChoices.forEach { choice ->
                Row(
                    Modifier.defaultMinSize(minHeight = AwnSpacing.touchTarget)
                        .fillMaxWidth()
                        .clickable(role = Role.RadioButton) {
                            onChange(choice)
                            isOpen = false
                        }
                        .padding(horizontal = AwnSpacing.medium),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.bar_repeat_value, choice),
                        style =
                            if (choice == count) AwnTypography.bodyStrong else AwnTypography.body,
                        color = Awn.field.content,
                    )
                }
            }
        }
    }
}

@Composable
private fun MicrophoneButton(
    listening: Boolean,
    enabled: Boolean,
    colors: HifzBarColors,
    onClick: () -> Unit,
) {
    val description =
        stringResource(if (listening) R.string.bar_stop_reciting else R.string.bar_recite)
    Box(
        modifier =
            Modifier.requiredSize(AwnSpacing.compactButton)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clip(AwnShapes.control)
                .background(colors.primaryFill)
                .semantics { contentDescription = description }
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .testTag(HIFZ_BAR_MIC_TAG),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter =
                painterResource(if (listening) R.drawable.ic_hifz_stop else R.drawable.ic_hifz_mic),
            contentDescription = null,
            tint = colors.onPrimary,
        )
    }
}

@Composable
private fun BarButton(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    tag: String,
    colors: HifzBarColors,
    enabled: Boolean = true,
) {
    Box(
        modifier =
            Modifier.requiredSize(AwnSpacing.compactButton)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .semantics { contentDescription = description }
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = colors.content)
    }
}

/** A switch drawn as an icon; the icon takes the accent colour while it is on. */
@Composable
private fun BarToggle(
    icon: Int,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    colors: HifzBarColors,
) {
    Box(
        modifier =
            Modifier.requiredSize(AwnSpacing.compactButton)
                .semantics { contentDescription = description }
                .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
                .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = if (checked) colors.primaryFill else colors.content,
        )
    }
}
