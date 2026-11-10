package app.awn.quran.feature.recite

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import app.awn.quran.tracker.TrackerInput

/**
 * Reads the microphone as 16 kHz mono 16-bit PCM and hands it out in 100 ms blocks scaled to
 * -1.0..1.0. `VOICE_RECOGNITION` is used because it switches off the effects that change the speech
 * spectrum on most phones.
 *
 * [nextBlock] blocks until a full block was recorded, so the caller must run it on a thread of its
 * own; [RecitationSession] does. [close] may be called from any thread and makes a waiting
 * [nextBlock] return null. Any other end, such as a microphone that cannot be opened or stops
 * giving audio, throws [MicrophoneFailure], so it is never taken for the end of the recitation.
 */
class MicrophoneTrackerInput(private val context: Context) : TrackerInput, AutoCloseable {

    private val lock = Any()
    private var record: AudioRecord? = null
    @Volatile private var closed = false

    override fun nextBlock(): FloatArray? {
        val activeRecord = openRecord() ?: return null
        val samples = ShortArray(SAMPLES_PER_BLOCK)
        readBlock(activeRecord, samples)
        return if (closed) {
            releaseRecord()
            null
        } else {
            samplesToFloats(samples)
        }
    }

    override fun close() {
        closed = true
        synchronized(lock) {
            // stop() makes a read that is waiting on another thread return, which then releases.
            record?.stop()
        }
    }

    // Fills [samples] unless the input is closed first. A read that gives nothing while the input
    // is still open is a failure; the record is released before it is reported.
    private fun readBlock(activeRecord: AudioRecord, samples: ShortArray) {
        var filled = 0
        while (filled < SAMPLES_PER_BLOCK && !closed) {
            val readCount = activeRecord.read(samples, filled, SAMPLES_PER_BLOCK - filled)
            // close() sets [closed] before it stops the record, so a read that ends for that reason
            // is the normal end and is not a failure.
            if (readCount <= 0 && !closed) {
                releaseRecord()
                microphoneFailure("The microphone stopped giving audio (read returned $readCount).")
            }
            if (readCount > 0) filled += readCount
        }
    }

    private fun openRecord(): AudioRecord? =
        synchronized(lock) {
            if (closed) {
                releaseRecord()
                return null
            }
            record?.let {
                return it
            }
            val minimumBufferBytes =
                AudioRecord.getMinBufferSize(
                    TrackerInput.SAMPLE_RATE_HZ,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            if (minimumBufferBytes <= 0) {
                microphoneFailure("This device cannot record 16 kHz mono audio.")
            }
            val bufferBytes = maxOf(minimumBufferBytes, BYTES_PER_BLOCK * BLOCKS_OF_BUFFER)
            val created = createRecord(bufferBytes)
            if (created.state != AudioRecord.STATE_INITIALIZED) {
                created.release()
                microphoneFailure("The microphone could not be opened.")
            }
            created.startRecording()
            record = created
            created
        }

    private fun createRecord(bufferBytes: Int): AudioRecord {
        if (
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != GRANTED
        ) {
            microphoneFailure("The microphone permission was not granted.")
        }
        return try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                TrackerInput.SAMPLE_RATE_HZ,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferBytes,
            )
        } catch (problem: IllegalArgumentException) {
            microphoneFailure("The microphone rejected 16 kHz mono recording.", problem)
        }
    }

    private fun releaseRecord() {
        synchronized(lock) {
            record?.release()
            record = null
            closed = true
        }
    }

    companion object {
        private const val GRANTED = PackageManager.PERMISSION_GRANTED
        const val BLOCK_MILLISECONDS = 100
        const val SAMPLES_PER_BLOCK = TrackerInput.SAMPLE_RATE_HZ * BLOCK_MILLISECONDS / 1000
        private const val BYTES_PER_SAMPLE = 2
        private const val BYTES_PER_BLOCK = SAMPLES_PER_BLOCK * BYTES_PER_SAMPLE

        /** Room for this many blocks so a slow consumer does not lose audio. */
        private const val BLOCKS_OF_BUFFER = 8

        private const val SHORT_RANGE = 32768f

        /** Scales signed 16-bit samples to -1.0..1.0. */
        internal fun samplesToFloats(samples: ShortArray): FloatArray =
            FloatArray(samples.size) { index -> samples[index] / SHORT_RANGE }
    }
}

/** The microphone could not be opened or stopped giving audio; the message says which step. */
class MicrophoneFailure(message: String, cause: Throwable? = null) : Exception(message, cause)

private fun microphoneFailure(message: String, cause: Throwable? = null): Nothing =
    throw MicrophoneFailure(message, cause)
