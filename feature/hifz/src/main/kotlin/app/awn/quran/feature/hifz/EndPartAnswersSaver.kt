package app.awn.quran.feature.hifz

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import app.awn.quran.core.data.AyahRef
import app.awn.quran.feature.hifz.method.AyahFirmness
import app.awn.quran.feature.hifz.method.PartGrade

/**
 * Keeps the answers of the End part sheet through a rotation. Each lesson ayah or revision page is
 * one text row with its answer and the recitation's note. Null, when the sheet has no answers yet,
 * saves nothing.
 */
internal val EndPartAnswersSaver: Saver<EndPartAnswers?, Any> =
    listSaver<EndPartAnswers?, String>(
        save = { answers -> answers?.let(::rowsOf).orEmpty() },
        // No rows were saved when the sheet had no answers yet.
        restore = { rows -> if (rows.isEmpty()) null else answersOf(rows) },
    )

private const val LESSON_ROWS = "lesson"
private const val REVISION_ROWS = "revision"
private const val FIELD_SEPARATOR = "|"
private const val FIELD_COUNT = 3
private const val NO_GRADE = "not_reached"
private const val NOT_RECITED = "not_recited"
private const val WORDS_WRONG = "wrong:"

private data class SavedRow(val key: String, val value: String, val note: String)

private fun rowsOf(answers: EndPartAnswers): List<String> =
    when (answers) {
        is EndPartAnswers.Lesson ->
            listOf(LESSON_ROWS) +
                answers.ayahs.map { ayah ->
                    answerRow(
                        key = "${ayah.surah}:${ayah.ayah}",
                        value = (answers.answers[ayah] ?: AyahFirmness.NotYet).storedName,
                        note = noteText(answers.notes[ayah]),
                    )
                }
        is EndPartAnswers.Revision ->
            listOf(REVISION_ROWS) +
                answers.pages.map { page ->
                    answerRow(
                        key = page.toString(),
                        value = answers.answers[page]?.name ?: NO_GRADE,
                        note = noteText(answers.notes[page]),
                    )
                }
    }

private fun answerRow(key: String, value: String, note: String): String =
    listOf(key, value, note).joinToString(FIELD_SEPARATOR)

private fun noteText(note: RecitationNote?): String =
    when (note) {
        null -> ""
        RecitationNote.NotRecited -> NOT_RECITED
        is RecitationNote.WordsWrong -> WORDS_WRONG + note.count
    }

private fun answersOf(rows: List<String>): EndPartAnswers {
    val saved = rows.drop(1).map(::savedRow)
    return when (rows.first()) {
        LESSON_ROWS -> lessonOf(saved)
        REVISION_ROWS -> revisionOf(saved)
        else -> error("Unknown end part answers '${rows.first()}'.")
    }
}

private fun savedRow(text: String): SavedRow {
    val fields = text.split(FIELD_SEPARATOR)
    require(fields.size == FIELD_COUNT) { "An end part answer has three fields: '$text'." }
    return SavedRow(fields[0], fields[1], fields[2])
}

private fun lessonOf(rows: List<SavedRow>): EndPartAnswers.Lesson =
    EndPartAnswers.Lesson(
        ayahs = rows.map { ayahOf(it.key) },
        answers = rows.associate { ayahOf(it.key) to AyahFirmness.fromStoredName(it.value) },
        notes = rows.mapNotNull { row -> noteOf(row.note)?.let { ayahOf(row.key) to it } }.toMap(),
    )

private fun revisionOf(rows: List<SavedRow>): EndPartAnswers.Revision =
    EndPartAnswers.Revision(
        pages = rows.map { it.key.toInt() },
        answers = rows.associate { it.key.toInt() to gradeOf(it.value) },
        notes = rows.mapNotNull { row -> noteOf(row.note)?.let { row.key.toInt() to it } }.toMap(),
    )

private fun gradeOf(text: String): PartGrade? =
    if (text == NO_GRADE) null else PartGrade.valueOf(text)

private fun noteOf(text: String): RecitationNote? =
    when {
        text.isEmpty() -> null
        text == NOT_RECITED -> RecitationNote.NotRecited
        text.startsWith(WORDS_WRONG) ->
            RecitationNote.WordsWrong(text.removePrefix(WORDS_WRONG).toInt())
        else -> error("Unknown recitation note '$text'.")
    }

private fun ayahOf(key: String): AyahRef {
    val (surah, ayah) = key.split(":").map { it.toInt() }
    return AyahRef(surah, ayah)
}
