package app.awn.quran.feature.learn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.quranfont.QuranAyahText
import app.awn.quran.core.quranfont.QuranWordText
import app.awn.quran.core.quranfont.ShrinkToFit
import app.awn.quran.core.ui.components.AwnButton
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnShapes
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.mutedContent
import app.awn.quran.core.ui.theme.softFill
import app.awn.quran.feature.learn.R
import app.awn.quran.feature.learn.course.ArabicLetters
import app.awn.quran.feature.learn.course.LessonBlock
import app.awn.quran.feature.learn.course.WordMark
import app.awn.quran.feature.learn.course.WordTile
import app.awn.quran.feature.learn.sound.LocalUnitSounds
import app.awn.quran.feature.learn.sound.playTile
import kotlinx.coroutines.launch

/** Opens an ayah in the Quran; null where the host has no Quran screen (tests, previews). */
val LocalOpenAyah = compositionLocalOf<((AyahRef) -> Unit)?> { null }

/**
 * Quran words two to a row, or a phrase alone on its row, each with its caption and the surah it
 * comes from. A tap plays the tile as one stretch of the recitation; Play all plays the tiles in
 * order. The tile playing is filled, so the reader can follow along.
 */
@Composable
internal fun WordTiles(block: LessonBlock.Words) {
    val sounds = LocalUnitSounds.current
    val scope = rememberCoroutineScope()
    var playing by remember { mutableStateOf<WordTile?>(null) }
    var cannotPlay by remember { mutableStateOf(false) }
    val play = { tiles: List<WordTile> ->
        scope.launch {
            cannotPlay = false
            for (tile in tiles) {
                playing = tile
                if (!sounds.playTile(tile)) {
                    cannotPlay = true
                    break
                }
            }
            playing = null
        }
        Unit
    }
    Column(verticalArrangement = Arrangement.spacedBy(AwnSpacing.small)) {
        tileRows(block.items).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(AwnSpacing.small)) {
                row.forEach { tile ->
                    WordTileView(
                        tile = tile,
                        mark = block.mark,
                        isPlaying = playing == tile,
                        onPlay = { play(listOf(tile)) },
                        modifier =
                            if (tile.isWide) Modifier.fillMaxWidth() else Modifier.weight(1f),
                    )
                }
                // A wide tile fills its row by itself, so there is no empty half to fill.
                if (row.none(WordTile::isWide)) {
                    repeat(TILES_PER_ROW - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        AwnButton(
            label = stringResource(R.string.unit_grid_play_all),
            onClick = { play(block.items) },
            modifier = Modifier.fillMaxWidth(),
        )
        if (cannotPlay) CannotPlayLine()
    }
}

@Composable
private fun WordTileView(
    tile: WordTile,
    mark: WordMark?,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier,
) {
    val field = Awn.field
    val background = if (isPlaying) field.buttonFill else field.softFill
    val content = if (isPlaying) field.onButton else field.content
    Box(
        modifier =
            modifier
                .heightIn(min = AwnSpacing.wordTileHeight)
                .clip(AwnShapes.control)
                .background(background)
                .clickable(role = Role.Button, onClick = onPlay)
                .padding(AwnSpacing.small)
                .testTag(WORD_TILE_TAG),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_learn_play),
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(AwnSpacing.smallIconSize).align(Alignment.TopStart),
        )
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            MarkedWord(tile, markColor(mark, isPlaying), content)
            Text(
                text = tile.caption,
                style = AwnTypography.small,
                color = content,
                textAlign = TextAlign.Center,
            )
            AyahLink(tile.ayah, content)
        }
    }
}

/**
 * The word or words of [tile]. A tile that names letters draws its text in the learning font so
 * those letters can take [markColor], which a page-font glyph (one picture for the whole word)
 * cannot do; every other tile draws in the user's Mushaf print.
 */
@Composable
private fun MarkedWord(tile: WordTile, markColor: Color, content: Color) {
    if (tile.letters.isEmpty()) {
        PrintedTileWords(tile, content)
    } else {
        MarkedLettersWord(tile, markColor, content)
    }
}

/**
 * Two words on one line are too wide for a tile at full size, so the pair shrinks, not wraps. A
 * phrase keeps its full size and wraps onto a second line, as the words of a Mushaf line do.
 */
@Composable
private fun PrintedTileWords(tile: WordTile, content: Color) {
    val style = AwnTypography.quran.copy(fontSize = AwnTypography.quran.fontSize * WORD_SCALE)
    if (tile.isWide) {
        QuranAyahText(
            ayah = tile.ayah,
            wordRange = tile.keys.first().wordPosition..tile.keys.last().wordPosition,
            showEndMarker = false,
            style = style,
            color = content,
        )
    } else {
        ShrinkToFit {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Row(horizontalArrangement = Arrangement.spacedBy(AwnSpacing.small)) {
                    tile.keys.forEach { key ->
                        QuranWordText(key = key, style = style, color = content)
                    }
                }
            }
        }
    }
}

/** The word or words in the learning font, with the letters the lesson names in [markColor]. */
@Composable
private fun MarkedLettersWord(tile: WordTile, markColor: Color, content: Color) {
    val environment = LocalLearnEnvironment.current
    val texts = rememberWordTexts(remember(tile.keys) { tile.keys.toSet() })
    val words =
        tile.keys.joinToString(WORD_SEPARATOR) { key ->
            ArabicLetters.withoutPauseSign(texts[key].orEmpty())
        }
    val styled = remember(words, tile.letters, markColor) { colourLetters(words, tile, markColor) }
    val largestSize = AwnTypography.quran.fontSize * WORD_SCALE
    val style = wordTileTextStyle(environment?.arabic?.fontFamily, largestSize, content)
    if (tile.isWide) {
        // A phrase keeps the full size and wraps onto a second line; the tile grows to hold it.
        BasicText(text = styled, style = style)
    } else {
        // Two words on one line are too wide for a tile at the full size; they shrink rather than
        // wrap, because a wrapped pair reads as two separate examples. softWrap is off because a
        // word that does not fit would otherwise break between letters and maxLines would hide the
        // rest.
        BasicText(
            text = styled,
            style = style,
            maxLines = 1,
            softWrap = false,
            autoSize =
                TextAutoSize.StepBased(
                    minFontSize = AwnTypography.lead.fontSize,
                    maxFontSize = largestSize,
                ),
        )
    }
}

/**
 * The style of a word in a tile: the Quran style, whose 2.2 line height leaves room for the marks
 * above and below the letters and which has no letter spacing. The interface title style used
 * before has a 1.05 line height and a negative letter spacing, which cut the marks and shortened
 * the measured width of the word below its drawn width.
 */
internal fun wordTileTextStyle(fontFamily: FontFamily?, fontSize: TextUnit, color: Color) =
    AwnTypography.quran.copy(
        fontFamily = fontFamily ?: AwnTypography.quran.fontFamily,
        fontSize = fontSize,
        color = color,
        textDirection = TextDirection.Rtl,
        textAlign = TextAlign.Center,
    )

private fun colourLetters(word: String, tile: WordTile, markColor: Color): AnnotatedString {
    val marked = ArabicLetters.rangesAt(word, tile.letters)
    return buildAnnotatedString {
        append(word)
        marked.forEach { range ->
            addStyle(SpanStyle(color = markColor), range.first, range.last + 1)
        }
    }
}

/** The surah and ayah of a word; a tap opens it in the Quran when the host can. */
@Composable
private fun AyahLink(ayah: AyahRef, content: Color) {
    val environment = LocalLearnEnvironment.current
    val openAyah = LocalOpenAyah.current
    val label = environment?.ayahReference(ayah) ?: ayah.toString()
    val clickable =
        if (openAyah != null) {
            // The link is small text inside a tile; it still gets a full-size touch area.
            Modifier.minimumInteractiveComponentSize().clickable(role = Role.Button) {
                openAyah(ayah)
            }
        } else {
            Modifier
        }
    Text(
        text = label,
        style = AwnTypography.small,
        color = if (openAyah != null) content else Awn.field.mutedContent,
        modifier = clickable.testTag(WORD_TILE_AYAH_TAG),
    )
}

/** A short aside on a soft fill. */
@Composable
internal fun TipView(tip: LessonBlock.Tip) {
    RichText(
        text = tip.text,
        modifier =
            Modifier.fillMaxWidth()
                .clip(AwnShapes.control)
                .background(Awn.field.softFill)
                .padding(AwnSpacing.medium),
    )
}

/**
 * The ink of the marked letters. While a tile plays it is filled with the button colour, where the
 * rule inks would be hard to read, so the whole word takes the button's text colour.
 */
@Composable
private fun markColor(mark: WordMark?, isPlaying: Boolean): Color {
    val field = Awn.field
    return when {
        isPlaying -> field.onButton
        mark == null -> field.buttonFill
        field.isLight -> dayMarkInk(mark)
        else -> nightMarkInk(mark)
    }
}

private const val WORD_SEPARATOR = " "

// A tile word is drawn larger than ayah text: it stands alone and the coloured letters must read.
private const val WORD_SCALE = 1.4f

internal const val WORD_TILE_AYAH_TAG = "word-tile-ayah"
internal const val WORD_TILE_TAG = "word-tile"
