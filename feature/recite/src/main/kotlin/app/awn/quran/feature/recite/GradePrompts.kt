package app.awn.quran.feature.recite

import app.awn.quran.core.data.AyahRef
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The ayahs finished in hide-words mode that wait for the user's grade, oldest first. The screen
 * shows [first]; an ayah finished while an earlier one still waits queues behind it, so no grade is
 * lost when the user recites on.
 */
internal class GradePrompts(private val save: suspend (AyahRef, AyahGrade) -> Unit) {

    // Serialises [grade], so two taps cannot save the same prompt twice.
    private val saving = Mutex()

    // Guarded by itself.
    private val waiting = ArrayDeque<GradePrompt>()

    private val mutableFirst = MutableStateFlow<GradePrompt?>(null)

    /** The prompt to show now, or null when none waits. */
    val first: StateFlow<GradePrompt?> = mutableFirst.asStateFlow()

    fun ask(prompt: GradePrompt) {
        synchronized(waiting) {
            waiting.addLast(prompt)
            mutableFirst.value = waiting.first()
        }
    }

    fun clear() {
        synchronized(waiting) {
            waiting.clear()
            mutableFirst.value = null
        }
    }

    /**
     * Saves [grade] for the first waiting ayah. The prompt leaves the queue only once the grade is
     * saved, so a failed write keeps it. Returns the ayah that was graded, or null when none
     * waited.
     */
    suspend fun grade(grade: AyahGrade): AyahRef? = saving.withLock {
        val prompt = synchronized(waiting) { waiting.firstOrNull() } ?: return@withLock null
        save(prompt.ayah, grade)
        synchronized(waiting) {
            waiting.remove(prompt)
            mutableFirst.value = waiting.firstOrNull()
        }
        prompt.ayah
    }
}
