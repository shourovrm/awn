package app.awn.quran.feature.recite

import android.database.sqlite.SQLiteException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What stopped the recitation, for the line the bar shows; cleared when a new attempt starts. */
internal class ReciteFailures {
    private val mutableFailure = MutableStateFlow<ReciteFailure?>(null)

    val failure: StateFlow<ReciteFailure?> = mutableFailure.asStateFlow()

    fun record(failure: ReciteFailure) {
        mutableFailure.value = failure
    }

    fun clear() {
        mutableFailure.value = null
    }

    /**
     * Runs [read] and returns its result, or null when it failed; the failure is recorded and a
     * read that works again clears it. Cancellation is not a failure, so it propagates.
     */
    suspend fun <T : Any> reading(read: suspend () -> T): T? {
        val result =
            try {
                read()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IllegalStateException) {
                // The speech model or the reference text is not ready.
                record(ReciteFailure.RecitationFiles)
                null
            } catch (_: SQLiteException) {
                record(ReciteFailure.QuranText)
                null
            }
        if (result != null) clear()
        return result
    }
}
