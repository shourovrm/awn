package app.awn.quran.feature.learn.course

import android.content.res.AssetManager
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.WordKey
import org.json.JSONArray
import org.json.JSONObject

/** The courses; [folder] is the folder name in `content/lessons/<language>/`. */
enum class LessonCourse(val folder: String) {
    Grammar("grammar"),
    Letters("letters"),
    Tajweed("tajweed");

    companion object {
        fun ofFolder(folder: String): LessonCourse = entries.first { it.folder == folder }
    }
}

/** A piece of a lesson screen. Text is lesson markup: see [LessonMarkup]. */
sealed interface LessonBlock {
    data class Paragraph(val text: String) : LessonBlock

    data class Bullets(val items: List<String>) : LessonBlock

    data class Table(val header: List<String>, val rows: List<List<String>>) : LessonBlock

    /** An ayah drawn with its translation. */
    data class Ayah(val ayah: AyahRef) : LessonBlock

    /** Parts that make a word: `A + B = C`, each with a gloss. */
    data class Equation(val parts: List<Term>, val result: Term) : LessonBlock

    data class Term(val text: String, val gloss: String)

    /** A block that shows single letters rather than words or text. */
    sealed interface LetterBlock : LessonBlock

    /** A grid of letters, each with its name: the alphabet page of the first letters lesson. */
    data class Letters(val items: List<LetterName>) : LetterBlock

    data class LetterName(val letter: String, val name: String)

    /** Letters drawn with the same stroke, each group a card with its caption. */
    data class Groups(val items: List<LetterGroup>) : LetterBlock

    data class LetterGroup(val letters: List<String>, val caption: String)

    /** Two letters to compare with a caption; a tap plays [LetterPair.clip] when it is set. */
    data class Pairs(val items: List<LetterPair>) : LetterBlock

    data class LetterPair(val letters: List<String>, val caption: String, val clip: String?) {
        /** The sounds of the pair, in playing order; empty when it has none. */
        val clipIds: List<String>
            get() = clip?.split(CLIP_SEPARATOR).orEmpty()
    }

    /** The one letter a page is about, drawn large; a tap plays its name. */
    data class BigLetter(val letter: String, val clip: String) : LetterBlock

    /**
     * Letters under each other, each with its name and what to look for; a tap plays the letter.
     */
    data class Compare(val items: List<ComparedLetter>) : LetterBlock

    data class ComparedLetter(
        val letter: String,
        val name: String,
        val detail: String,
        val clip: String,
    )

    /** A grid of letters whose names show when the letter is tapped. */
    data class Reveal(val items: List<LetterName>) : LetterBlock

    /** Quran words as tiles that play when tapped; [mark] colours the letters each tile names. */
    data class Words(val mark: WordMark?, val items: List<WordTile>) : LessonBlock

    /** A short aside on a soft fill: something the reader can try. */
    data class Tip(val text: String) : LessonBlock

    /** The side view of the mouth with [areas] filled in; no areas shows only the labels. */
    data class Mouth(val areas: Set<MouthArea>) : LessonBlock
}

/** The areas of the mouth, throat and nose that the lesson on where letters are made names. */
enum class MouthArea(val stored: String) {
    Throat("throat"),
    Tongue("tongue"),
    Lips("lips"),
    Nose("nose"),
    OpenMouth("open_mouth");

    companion object {
        fun ofStored(stored: String): MouthArea =
            entries.firstOrNull { it.stored == stored }
                ?: error("Unknown mouth area $stored in the lesson data.")
    }
}

/**
 * A tile of a [LessonBlock.Words]: one Quran word, two neighbouring words for a rule that joins
 * them, or a phrase of three to six neighbouring words. [letters] are 1-based letter positions to
 * colour, counted across the words.
 */
data class WordTile(val keys: List<WordKey>, val caption: String, val letters: List<Int>) {
    val ayah: AyahRef
        get() = keys.first().let { AyahRef(it.surah, it.ayah) }

    /** A phrase is drawn as one wide tile that takes its row by itself. */
    val isWide: Boolean
        get() = keys.size >= PHRASE_MIN_WORDS
}

private const val PHRASE_MIN_WORDS = 3

/** What the coloured letters of a word tile show: a tajweed rule, or a grammar ending. */
enum class WordMark(val stored: String) {
    Ghunnah("ghunnah"),
    Qalqalah("qalqalah"),
    Madd("madd"),
    Ikhfa("ikhfa"),
    Idgham("idgham"),
    Iqlab("iqlab"),
    Heavy("heavy"),
    Silent("silent"),
    Ending("ending");

    companion object {
        fun ofStored(stored: String): WordMark =
            entries.firstOrNull { it.stored == stored }
                ?: error("Unknown word mark $stored in the lesson data.")
    }
}

/**
 * A question of a lesson; [correctIndex] counts from 0. The last three fields belong to practice
 * items: [clip] is the sound id played with the question, [explanation] the line shown after the
 * answer.
 */
data class LessonCheck(
    val question: String,
    val ayah: AyahRef?,
    val highlight: WordKey?,
    val options: List<String>,
    val correctIndex: Int,
    val clip: String? = null,
    val explanation: String? = null,
) {
    /** The sounds of the item, in playing order; empty when it has none. */
    val clipIds: List<String>
        get() = clip?.split(CLIP_SEPARATOR).orEmpty()
}

/**
 * One cell of a grid: the Arabic as written, its transliteration in the lesson's language, and the
 * id of the sound that a tap plays (for example `qaida-04/012`).
 */
data class GridCell(val arabic: String, val transliteration: String, val clip: String) {
    /** The sounds of the cell: one id, or several joined by `+` that play one after another. */
    val clipIds: List<String>
        get() = clip.split(CLIP_SEPARATOR)
}

internal const val CLIP_SEPARATOR = "+"

/** One item of a unit's practice pool: a question to answer, or a row to read aloud. */
sealed interface PracticeItem {
    val clipIds: List<String>

    /** The question to answer; null for a row to read aloud, where nothing is right or wrong. */
    val check: LessonCheck?
        get() = null

    data class Question(override val check: LessonCheck) : PracticeItem {
        override val clipIds: List<String>
            get() = check.clipIds
    }

    /**
     * A sound to listen to and four Arabic options, one of them right. Built from a unit's
     * read-aloud items when the Learn sounds are installed (see [ListenPick]).
     */
    data class ListenPick(override val check: LessonCheck) : PracticeItem {
        override val clipIds: List<String>
            get() = check.clipIds
    }

    /** Arabic [read] in lesson markup to read aloud, then listen to the clip. Nothing is judged. */
    data class ReadAloud(val read: String, val clip: String) : PracticeItem {
        override val clipIds: List<String>
            get() = clip.split(CLIP_SEPARATOR)
    }
}

enum class ScreenKind {
    Reading,
    Check,
    Answer,
    Grid,
    Practice,
    Quiz,
}

data class LessonScreenData(
    val kind: ScreenKind,
    val title: String,
    val blocks: List<LessonBlock>,
    val check: LessonCheck?,
    val cells: List<GridCell> = emptyList(),
    val readAloud: PracticeItem.ReadAloud? = null,
    val questions: List<QuizQuestion> = emptyList(),
) {
    /** True when a listen question or a block of this screen names a sound of its own. */
    val hasOwnSound: Boolean
        get() = questions.any { it is QuizQuestion.Listen } || blocks.any { it.hasSound }

    private val LessonBlock.hasSound: Boolean
        get() =
            when (this) {
                is LessonBlock.BigLetter,
                is LessonBlock.Compare -> true
                is LessonBlock.Pairs -> items.any { it.clip != null }
                else -> false
            }
}

/** One language of a lesson. [partTitle] names its part when the part has several lessons. */
data class LessonText(
    val title: String,
    val screens: List<LessonScreenData>,
    val partTitle: String? = null,
) {
    /** The letters this lesson introduces, one page each; empty for most lessons. */
    val taughtLetters: List<String>
        get() =
            screens
                .flatMap { it.blocks }
                .filterIsInstance<LessonBlock.BigLetter>()
                .map {
                    it.letter
                }

    val check: LessonCheck?
        get() = screens.firstOrNull { it.kind == ScreenKind.Check }?.check

    val answerBlocks: List<LessonBlock>
        get() = screens.firstOrNull { it.kind == ScreenKind.Answer }?.blocks.orEmpty()

    val readingScreens: List<LessonScreenData>
        get() = screens.filter { it.kind == ScreenKind.Reading }

    /** The unit's practice pool; each practice screen is one item. */
    val practiceItems: List<PracticeItem>
        get() =
            screens
                .filter { it.kind == ScreenKind.Practice }
                .mapNotNull { screen ->
                    screen.readAloud ?: screen.check?.let { PracticeItem.Question(it) }
                }

    /** True when any grid cell or practice item has a sound, so the unit offers the download. */
    val hasClips: Boolean
        get() =
            screens.any { screen -> screen.cells.isNotEmpty() || screen.hasOwnSound } ||
                practiceItems.any { it.clipIds.isNotEmpty() }

    /** Every check of the lesson with the explanation shown after it, in order. */
    val checks: List<CheckWithAnswer>
        get() = screens.mapIndexedNotNull { index, screen ->
            if (screen.kind != ScreenKind.Check) return@mapIndexedNotNull null
            val check = screen.check ?: return@mapIndexedNotNull null
            val answer = screens.getOrNull(index + 1)?.takeIf { it.kind == ScreenKind.Answer }
            CheckWithAnswer(screen.title, check, answer?.title, answer?.blocks.orEmpty())
        }
}

/** A check and the explanation that follows it. */
data class CheckWithAnswer(
    val title: String,
    val check: LessonCheck,
    val answerTitle: String?,
    val answerBlocks: List<LessonBlock>,
)

/**
 * One lesson of the path. [introducedBy] lists the words whose base form brings a grammar lesson
 * up; it is empty for the other courses. [reviewed] is false until a named reviewer has checked it.
 * [part] is the part of the Qaida a Reading lesson belongs to, and [order] then counts inside it.
 */
data class CourseLesson(
    val id: String,
    val course: LessonCourse,
    val part: Int?,
    val order: Int,
    val introducedBy: List<WordKey>,
    val licence: String,
    val reviewed: Boolean,
    private val languages: Map<String, LessonText>,
) {
    /** The text in [languageCode], or in English when the lesson has not been translated. */
    fun text(languageCode: String): LessonText =
        languages[languageCode] ?: checkNotNull(languages[ENGLISH]) { "$id has no English text." }

    /** True when the lesson ends with a question, which makes it a grammar point to revise. */
    val hasCheck: Boolean
        get() = text(ENGLISH).check != null

    /** The letters the lesson introduces; the same in every language. */
    val taughtLetters: List<String>
        get() = text(ENGLISH).taughtLetters

    companion object {
        const val ENGLISH = "en"
    }
}

/** A work the lessons follow, for the Sources screen. */
data class LessonReference(val label: String, val url: String)

data class CourseContent(val lessons: List<CourseLesson>, val references: List<LessonReference>) {
    fun lesson(id: String): CourseLesson? = lessons.firstOrNull { it.id == id }

    fun inCourse(course: LessonCourse): List<CourseLesson> =
        lessons
            .filter { it.course == course }
            .sortedWith(compareBy<CourseLesson> { it.part ?: 0 }.thenBy { it.order })
}

/** Reads `assets/learn/lessons.json`, which `tools/build_learn_content.py` writes at build time. */
// One small parser per lesson part.
@Suppress("TooManyFunctions")
object CourseContentReader {
    const val ASSET_PATH = "learn/lessons.json"
    private const val SUPPORTED_FORMAT = 1
    private val LETTER_BLOCK_TYPES =
        setOf("letters", "groups", "pairs", "reveal", "letter", "compare")

    fun read(assets: AssetManager): CourseContent =
        parse(assets.open(ASSET_PATH).bufferedReader(Charsets.UTF_8).use { it.readText() })

    fun parse(json: String): CourseContent {
        val root = JSONObject(json)
        val format = root.getInt("formatVersion")
        require(format == SUPPORTED_FORMAT) { "Unsupported lesson data format $format." }
        return CourseContent(
            lessons = root.getJSONArray("lessons").objects().map(::parseLesson),
            references =
                root.getJSONArray("references").objects().map {
                    LessonReference(it.getString("label"), it.getString("url"))
                },
        )
    }

    private fun parseLesson(lesson: JSONObject): CourseLesson {
        val languages = lesson.getJSONObject("languages")
        return CourseLesson(
            id = lesson.getString("id"),
            course = LessonCourse.ofFolder(lesson.getString("course")),
            part = if (lesson.isNull("part")) null else lesson.getInt("part"),
            order = lesson.getInt("order"),
            introducedBy = lesson.getJSONArray("introducedBy").strings().map(WordKey::parse),
            licence = lesson.getString("licence"),
            reviewed = lesson.getBoolean("reviewed"),
            languages =
                languages.keys().asSequence().associateWith { code ->
                    parseText(languages.getJSONObject(code))
                },
        )
    }

    private fun parseText(text: JSONObject) =
        LessonText(
            title = text.getString("title"),
            screens = text.getJSONArray("screens").objects().map(::parseScreen),
            partTitle = if (text.isNull("partTitle")) null else text.getString("partTitle"),
        )

    private fun parseScreen(screen: JSONObject): LessonScreenData {
        val kind =
            when (val stored = screen.getString("kind")) {
                "screen" -> ScreenKind.Reading
                "check" -> ScreenKind.Check
                "answer" -> ScreenKind.Answer
                "grid" -> ScreenKind.Grid
                "practice" -> ScreenKind.Practice
                "quiz" -> ScreenKind.Quiz
                else -> error("Unknown lesson screen kind $stored.")
            }
        return LessonScreenData(
            kind = kind,
            title = screen.getString("title"),
            blocks = screen.optJSONArray("blocks")?.objects()?.map(::parseBlock).orEmpty(),
            check = screen.optJSONObject("check")?.let(::parseCheck),
            cells = screen.optJSONArray("cells")?.objects()?.map(::parseCell).orEmpty(),
            readAloud =
                screen.optJSONObject("read_aloud")?.let {
                    PracticeItem.ReadAloud(it.getString("read"), it.getString("clip"))
                },
            questions = screen.optJSONArray("questions")?.let(::parseQuizQuestions).orEmpty(),
        )
    }

    private fun parseBlock(block: JSONObject): LessonBlock =
        when (val type = block.getString("type")) {
            "paragraph" -> LessonBlock.Paragraph(block.getString("text"))
            "bullets" -> LessonBlock.Bullets(block.getJSONArray("items").strings())
            "table" ->
                LessonBlock.Table(
                    header = block.getJSONArray("header").strings(),
                    rows = block.getJSONArray("rows").arrays().map { it.strings() },
                )
            "ayah" -> LessonBlock.Ayah(parseAyah(block.getString("key")))
            "equation" ->
                LessonBlock.Equation(
                    parts = block.getJSONArray("parts").objects().map(::parseTerm),
                    result = parseTerm(block.getJSONObject("result")),
                )
            "words" -> parseWords(block)
            "tip" -> LessonBlock.Tip(block.getString("text"))
            "mouth" ->
                LessonBlock.Mouth(
                    block.getJSONArray("areas").strings().map(MouthArea::ofStored).toSet(),
                )
            in LETTER_BLOCK_TYPES -> parseLetterBlock(type, block)
            else -> error("Unknown lesson block type $type.")
        }

    private fun parseLetterBlock(type: String, block: JSONObject): LessonBlock =
        when (type) {
            "letters" ->
                LessonBlock.Letters(
                    block.getJSONArray("items").objects().map {
                        LessonBlock.LetterName(it.getString("letter"), it.getString("name"))
                    },
                )
            "groups" -> parseGroups(block)
            "pairs" -> parsePairs(block)
            "letter" -> LessonBlock.BigLetter(block.getString("letter"), block.getString("clip"))
            "compare" -> parseCompare(block)
            "reveal" ->
                LessonBlock.Reveal(
                    block.getJSONArray("items").objects().map {
                        LessonBlock.LetterName(it.getString("letter"), it.getString("name"))
                    },
                )
            else -> error("Unknown letter block type $type.")
        }

    private fun parseWords(block: JSONObject): LessonBlock.Words {
        // optString turns a JSON null into "null", so the absent mark is checked first.
        val mark = if (block.isNull("mark")) null else WordMark.ofStored(block.getString("mark"))
        val items =
            block.getJSONArray("items").objects().map { item ->
                val letters = item.getJSONArray("letters")
                WordTile(
                    keys = item.getJSONArray("keys").strings().map(WordKey::parse),
                    caption = item.getString("caption"),
                    letters = (0 until letters.length()).map { letters.getInt(it) },
                )
            }
        return LessonBlock.Words(mark, items)
    }

    private fun parseGroups(block: JSONObject) =
        LessonBlock.Groups(
            block.getJSONArray("items").objects().map {
                LessonBlock.LetterGroup(
                    it.getJSONArray("letters").strings(),
                    it.getString("caption"),
                )
            },
        )

    private fun parsePairs(block: JSONObject) =
        LessonBlock.Pairs(
            block.getJSONArray("items").objects().map {
                LessonBlock.LetterPair(
                    letters = it.getJSONArray("letters").strings(),
                    caption = it.getString("caption"),
                    // optString would turn a JSON null into "null", so the absent clip is checked
                    // first.
                    clip = if (it.isNull("clip")) null else it.getString("clip"),
                )
            },
        )

    private fun parseCompare(block: JSONObject) =
        LessonBlock.Compare(
            block.getJSONArray("items").objects().map {
                LessonBlock.ComparedLetter(
                    letter = it.getString("letter"),
                    name = it.getString("name"),
                    detail = it.getString("detail"),
                    clip = it.getString("clip"),
                )
            },
        )

    private fun parseCell(cell: JSONObject) =
        GridCell(
            arabic = cell.getString("arabic"),
            transliteration = cell.getString("transliteration"),
            clip = cell.getString("clip"),
        )

    private fun parseTerm(term: JSONObject) =
        LessonBlock.Term(term.getString("text"), term.getString("gloss"))

    private fun parseCheck(check: JSONObject) =
        LessonCheck(
            question = check.getString("question"),
            ayah = check.optString("ayah").takeIf { it.isNotEmpty() }?.let(::parseAyah),
            highlight =
                check.optString("highlight").takeIf { it.isNotEmpty() }?.let(WordKey::parse),
            options = check.getJSONArray("options").strings(),
            correctIndex = check.getInt("answer"),
            clip = check.optString("clip").takeIf { it.isNotEmpty() },
            explanation = check.optString("explain").takeIf { it.isNotEmpty() },
        )

    private fun parseAyah(key: String): AyahRef {
        val parts = key.split(':')
        require(parts.size == 2) { "An ayah key looks like 2:255 but was '$key'." }
        return AyahRef(parts[0].toInt(), parts[1].toInt())
    }

    private fun JSONArray.arrays(): List<JSONArray> = (0 until length()).map { getJSONArray(it) }
}

internal fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }

internal fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
