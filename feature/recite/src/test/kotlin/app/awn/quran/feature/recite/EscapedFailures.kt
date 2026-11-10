package app.awn.quran.feature.recite

import kotlinx.coroutines.CoroutineExceptionHandler

/**
 * Keeps the failures that escape a test's coroutines. Without a handler such a failure goes to the
 * thread's uncaught-exception handler and fails whichever test runs next, so [assertNone] fails the
 * test that caused it.
 */
class EscapedFailures {
    private val escaped = mutableListOf<Throwable>()

    val handler = CoroutineExceptionHandler { _, failure ->
        synchronized(escaped) { escaped += failure }
    }

    /** Fails the test with the first failure that escaped, if any did. */
    fun assertNone() {
        val failures = synchronized(escaped) { escaped.toList() }
        if (failures.isNotEmpty()) {
            throw AssertionError("a coroutine failed with nothing to catch it", failures.first())
        }
    }
}
