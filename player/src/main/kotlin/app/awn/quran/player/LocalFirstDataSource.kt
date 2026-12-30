package app.awn.quran.player

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import java.io.File

private const val RANGE_FRAGMENT = "#bytes="

/**
 * The address the media item carries: the file's own, followed by the part to play when that is not
 * all of it, as in `002.mp3#bytes=1000-1999`.
 */
internal fun mediaUriOf(source: AudioSource): String {
    val range = source.byteRange ?: return source.url
    return "${source.url}$RANGE_FRAGMENT${range.firstByte}-${range.lastByte ?: ""}"
}

/** The part to play that [mediaUriOf] wrote into [mediaUri], or null for the whole file. */
internal fun byteRangeIn(mediaUri: String): ByteRange? {
    val range = mediaUri.substringAfter(RANGE_FRAGMENT, missingDelimiterValue = "")
    if (range.isEmpty()) return null
    return ByteRange(
        firstByte = range.substringBefore('-').toLong(),
        lastByte = range.substringAfter('-').toLongOrNull(),
    )
}

/**
 * Reads a downloaded copy of the audio when there is one and streams otherwise. The media item
 * carries the name of the downloaded copy as its custom cache key, which arrives here as
 * [DataSpec.key]; a key that does not name a file under [store] is streamed. Of a file with a byte
 * range in its address (see [mediaUriOf]) only that part is streamed, as if it were the whole file.
 */
@UnstableApi
class LocalFirstDataSource(
    private val store: LocalAudioStore,
    private val fileDataSource: DataSource,
    private val streamingDataSource: DataSource,
) : DataSource {

    private var activeDataSource: DataSource? = null
    private val transferListeners = mutableListOf<TransferListener>()

    override fun addTransferListener(transferListener: TransferListener) {
        transferListeners += transferListener
        fileDataSource.addTransferListener(transferListener)
        streamingDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val downloadedFile: File? =
            dataSpec.key?.let(store::fileForKey)?.takeIf { it.isFile && it.length() > 0L }
        return if (downloadedFile != null) {
            activeDataSource = fileDataSource
            fileDataSource.open(dataSpec.buildUpon().setUri(Uri.fromFile(downloadedFile)).build())
        } else {
            activeDataSource = streamingDataSource
            streamingDataSource.open(movedIntoRange(dataSpec))
        }
    }

    private fun movedIntoRange(dataSpec: DataSpec): DataSpec {
        val range = byteRangeIn(dataSpec.uri.toString()) ?: return dataSpec
        val fileUri = dataSpec.uri.buildUpon().fragment(null).build()
        val rangeLength = range.length
        val length =
            if (rangeLength != null && dataSpec.length == C.LENGTH_UNSET.toLong()) {
                rangeLength - dataSpec.position
            } else {
                dataSpec.length
            }
        return dataSpec.withUri(fileUri).subrange(range.firstByte, length)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        checkNotNull(activeDataSource) { "read before open" }.read(buffer, offset, length)

    override fun getUri(): Uri? = activeDataSource?.uri

    override fun getResponseHeaders(): Map<String, List<String>> =
        activeDataSource?.responseHeaders.orEmpty()

    override fun close() {
        activeDataSource?.close()
        activeDataSource = null
    }
}
