package app.awn.quran.player

import app.awn.quran.core.data.AyahAudio
import app.awn.quran.core.data.AyahRef
import app.awn.quran.core.data.fakes.FakeReciterRepository
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Plays the part of the audio server: every file is [FILE_BYTES] long and honours `Range`. */
private class FakeAudioServer : Interceptor {

    val requests = mutableListOf<Pair<String, String?>>()
    var failComHost = false
    var ignoreRange = false
    var truncateBodyTo: Int? = null
    var offline = false

    /** The methods ("GET", "HEAD") whose answers leave out Content-Length. */
    var hideLengthOf: Set<String> = emptySet()

    /** The methods ("GET", "HEAD") whose answers say the file is empty. */
    var zeroLengthOf: Set<String> = emptySet()

    fun contentOf(url: String): ByteArray {
        val seed = url.substringAfterLast('/').filter { it.isDigit() }.toInt()
        return ByteArray(FILE_BYTES) { ((it * 31) + seed).toByte() }
    }

    @Suppress("ReturnCount") // Each branch is one canned server answer.
    override fun intercept(chain: Interceptor.Chain): Response {
        if (offline) throw IOException("offline")
        val request = chain.request()
        val url = request.url.toString()
        val range = request.header("Range")
        requests += url to range
        if (failComHost && request.url.host.endsWith(".quranicaudio.com")) {
            return reply(request, 503, ByteArray(0))
        }
        if (request.method in zeroLengthOf) return reply(request, 200, ByteArray(0))
        val content = contentOf(url)
        val start =
            if (range != null && !ignoreRange)
                range.removePrefix("bytes=").removeSuffix("-").toInt()
            else 0
        if (start >= content.size) {
            return reply(request, 416, ByteArray(0), "bytes */${content.size}")
        }
        val slice = content.copyOfRange(start, content.size)
        return if (start > 0) {
            reply(request, 206, slice, "bytes $start-${content.size - 1}/${content.size}")
        } else {
            reply(request, 200, slice)
        }
    }

    private fun reply(
        request: okhttp3.Request,
        code: Int,
        body: ByteArray,
        contentRange: String? = null,
    ): Response {
        val truncateTo = truncateBodyTo
        val responseBody: ResponseBody =
            if (truncateTo != null && code < 300) {
                val declaredLength = body.size.toLong()
                val shortened = Buffer().write(body, 0, truncateTo)
                object : ResponseBody() {
                    override fun contentType() = "audio/mpeg".toMediaType()

                    override fun contentLength() = declaredLength

                    override fun source() = shortened
                }
            } else {
                body.toResponseBody("audio/mpeg".toMediaType())
            }
        val shownBody =
            if (request.method in hideLengthOf) responseBody.withoutLength() else responseBody
        val builder =
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("fake")
                .body(shownBody)
        if (contentRange != null) builder.header("Content-Range", contentRange)
        return builder.build()
    }

    companion object {
        const val FILE_BYTES = 1_000
    }
}

/** The same body, but the response does not say how long it is. */
private fun ResponseBody.withoutLength(): ResponseBody {
    val original = this
    return object : ResponseBody() {
        override fun contentType() = original.contentType()

        override fun contentLength() = -1L

        override fun source() = original.source()
    }
}

/** Allows the start of a download and its first buffer, then refuses, as losing Wi-Fi does. */
private class WifiLostAfterFirstBuffer : DownloadNetworkPolicy {
    private var checks = 0

    override suspend fun mayDownload(): Boolean = ++checks <= 2
}

private const val AWAIT_MS = 5_000L

class OkHttpAudioDownloadsTest {

    @get:Rule val folder = TemporaryFolder()

    private val server = FakeAudioServer()
    private val client = OkHttpClient.Builder().addInterceptor(server).build()
    private val timedFirstAyahUrl =
        "https://mirrors.quranicaudio.com/everyayah/Timed_64kbps/001001.mp3"

    private fun downloads(
        policy: DownloadNetworkPolicy = DownloadNetworkPolicy.Always,
        reciters: FakeReciterRepository = fakeReciters(),
    ): OkHttpAudioDownloads =
        OkHttpAudioDownloads(
            audioRoot = folder.root,
            reciters = reciters,
            quranText = fakeQuranText(),
            freeSpace = FreeSpace.Unlimited,
            client = client,
            networkPolicy = policy,
        )

    private fun audioFile(name: String) = File(folder.root, "alafasy/$name")

    @Test
    fun surahDownloadFetchesEveryAyahFromTheUrlsPlaybackUses() = runBlocking {
        downloads().downloadSurah("alafasy", 1)

        assertEquals(
            listOf(
                timedFirstAyahUrl,
                "https://mirrors.quranicaudio.com/everyayah/Alafasy_128kbps/001002.mp3",
                "https://mirrors.quranicaudio.com/everyayah/Alafasy_128kbps/001003.mp3",
            ),
            server.requests.map { it.first },
        )
        for (name in listOf("001001.mp3", "001002.mp3", "001003.mp3")) {
            assertEquals(FakeAudioServer.FILE_BYTES.toLong(), audioFile(name).length())
        }
        assertEquals(3_000L, downloads().bytesUsed("alafasy"))
    }

    @Test
    fun surahOnlyReciterDownloadsOneSurahFile() = runBlocking {
        downloads().downloadSurah("raad", 2)
        assertEquals(
            listOf("https://download.quranicaudio.com/quran/raad/mp3/002.mp3"),
            server.requests.map { it.first },
        )
        assertTrue(File(folder.root, "raad/002.mp3").isFile)
    }

    @Test
    fun pageDownloadFetchesOnlyThoseAyahs() = runBlocking {
        downloads().downloadPage("alafasy", listOf(AyahRef(1, 2), AyahRef(2, 1)))
        assertTrue(audioFile("001002.mp3").isFile)
        assertTrue(audioFile("002001.mp3").isFile)
        assertFalse(audioFile("001001.mp3").exists())
    }

    @Test
    fun failedPrimaryHostFallsBackToOrgDomain() = runBlocking {
        server.failComHost = true
        downloads().downloadPage("alafasy", listOf(AyahRef(1, 2)))

        assertEquals(
            listOf(
                "https://mirrors.quranicaudio.com/everyayah/Alafasy_128kbps/001002.mp3",
                "https://mirrors.quranicaudio.org/everyayah/Alafasy_128kbps/001002.mp3",
            ),
            server.requests.map { it.first },
        )
        assertTrue(audioFile("001002.mp3").isFile)
    }

    @Test
    fun partialFileIsContinuedWithARangeRequest() = runBlocking {
        val url = "https://mirrors.quranicaudio.com/everyayah/Alafasy_128kbps/001002.mp3"
        val expected = server.contentOf(url)
        audioFile("001002.mp3.part").also {
            it.parentFile!!.mkdirs()
            it.writeBytes(expected.copyOfRange(0, 400))
        }

        downloads().downloadPage("alafasy", listOf(AyahRef(1, 2)))

        assertEquals(listOf(url to "bytes=400-"), server.requests)
        assertArrayEquals(expected, audioFile("001002.mp3").readBytes())
        assertFalse(audioFile("001002.mp3.part").exists())
    }

    @Test
    fun serverThatIgnoresRangeRestartsTheFile() = runBlocking {
        server.ignoreRange = true
        val url = "https://mirrors.quranicaudio.com/everyayah/Alafasy_128kbps/001002.mp3"
        audioFile("001002.mp3.part").also {
            it.parentFile!!.mkdirs()
            it.writeBytes(ByteArray(400) { 9 })
        }

        downloads().downloadPage("alafasy", listOf(AyahRef(1, 2)))

        assertArrayEquals(server.contentOf(url), audioFile("001002.mp3").readBytes())
    }

    @Test
    fun alreadyCompletePartIsPromotedWithoutRewriting() = runBlocking {
        val url = "https://mirrors.quranicaudio.com/everyayah/Alafasy_128kbps/001002.mp3"
        audioFile("001002.mp3.part").also {
            it.parentFile!!.mkdirs()
            it.writeBytes(server.contentOf(url))
        }

        downloads().downloadPage("alafasy", listOf(AyahRef(1, 2)))

        assertArrayEquals(server.contentOf(url), audioFile("001002.mp3").readBytes())
    }

    @Test
    fun shortBodyFailsTheSizeCheckAndKeepsThePartForResume() {
        server.truncateBodyTo = 300
        assertThrows(IOException::class.java) {
            runBlocking { downloads().downloadPage("alafasy", listOf(AyahRef(1, 2))) }
        }
        assertFalse(audioFile("001002.mp3").exists())
        // The fallback domain resumed the partial file and was cut short again.
        assertEquals(600L, audioFile("001002.mp3.part").length())
    }

    @Test
    fun progressFlowReportsGrowingBytesThenComplete() = runBlocking {
        val downloads = downloads()
        assertEquals(
            DownloadState("alafasy", 1, 0L, null, false),
            downloads.state("alafasy", 1).first(),
        )

        val seen = mutableListOf<DownloadState>()
        val collector =
            launch(Dispatchers.Unconfined) { downloads.state("alafasy", 1).collect { seen += it } }
        downloads.downloadSurah("alafasy", 1)
        collector.cancel()

        val bytes = seen.map { it.downloadedBytes }
        assertEquals(bytes.sorted(), bytes)
        val last = seen.last()
        assertTrue(last.complete)
        assertEquals(3_000L, last.downloadedBytes)
        assertEquals(3_000L, last.totalBytes)
        assertTrue(seen.any { !it.complete && it.downloadedBytes in 1..2_999 })
    }

    @Test
    fun stateOfAnUntouchedSurahIsReadFromDisk() = runBlocking {
        downloads().downloadSurah("alafasy", 1)
        val state = downloads().state("alafasy", 1).first()
        assertTrue(state.complete)
        assertEquals(3_000L, state.downloadedBytes)
    }

    @Test
    fun removeDeletesFilesAndResetsState() = runBlocking {
        val downloads = downloads()
        downloads.downloadSurah("alafasy", 1)
        downloads.remove("alafasy")

        assertEquals(0L, downloads.bytesUsed("alafasy"))
        assertEquals(
            DownloadState("alafasy", 1, 0L, null, false),
            downloads.state("alafasy", 1).first(),
        )
    }

    @Test
    fun policyRefusalThrowsBeforeAnyRequest() {
        assertThrows(DownloadNotAllowedException::class.java) {
            runBlocking {
                downloads(DownloadNetworkPolicy { false }).downloadSurah("alafasy", 1)
            }
        }
        assertTrue(server.requests.isEmpty())
    }

    @Test
    fun downloadReportsGrowingBytesWithAnEstimatedTotal() = runBlocking {
        val reports = mutableListOf<DownloadProgress>()

        downloads().download("alafasy", listOf(AyahRef(1, 1), AyahRef(1, 2), AyahRef(2, 1))) {
            reports += it
        }

        val doneBytes = reports.map { it.doneBytes }
        assertEquals(doneBytes.sorted(), doneBytes)
        assertEquals(DownloadProgress(0L, null), reports.first())
        assertEquals(DownloadProgress(3_000L, 3_000L), reports.last())
        assertTrue(reports.all { it.totalBytes == null || it.totalBytes!! >= it.doneBytes })
    }

    @Test
    fun downloadSkipsFilesAlreadyPresentAndCountsThemAsDone() = runBlocking {
        val downloads = downloads()
        downloads.download("alafasy", listOf(AyahRef(1, 1)))
        server.requests.clear()
        val reports = mutableListOf<DownloadProgress>()

        downloads.download("alafasy", listOf(AyahRef(1, 1), AyahRef(1, 2))) { reports += it }

        assertEquals(1, server.requests.size)
        assertEquals(1_000L, reports.first().doneBytes)
        assertEquals(2_000L, reports.last().doneBytes)
    }

    @Test
    fun statusCountsPresentAyahsAndBytes() = runBlocking {
        val downloads = downloads()
        val ayahs = listOf(AyahRef(1, 1), AyahRef(1, 2), AyahRef(1, 3))
        assertEquals(AudioStatus(0L, 0, 3), downloads.status("alafasy", ayahs))

        downloads.download("alafasy", listOf(AyahRef(1, 2)))
        assertEquals(AudioStatus(1_000L, 1, 3), downloads.status("alafasy", ayahs))
        assertFalse(downloads.status("alafasy", ayahs).complete)

        downloads.download("alafasy", ayahs)
        assertTrue(downloads.status("alafasy", ayahs).complete)
    }

    @Test
    fun statusOfASurahFileReciterIsPerSurah() = runBlocking {
        val downloads = downloads()
        downloads.downloadSurah("raad", 2)

        val status = downloads.status("raad", listOf(AyahRef(1, 1), AyahRef(2, 1), AyahRef(2, 2)))

        assertEquals(AudioStatus(1_000L, 2, 3), status)
    }

    @Test
    fun removeAyahsDeletesOnlyThoseFiles() = runBlocking {
        val downloads = downloads()
        downloads.downloadSurah("alafasy", 1)

        downloads.removeAyahs("alafasy", listOf(AyahRef(1, 2)))

        assertFalse(audioFile("001002.mp3").exists())
        assertTrue(audioFile("001001.mp3").isFile)
        assertEquals(2_000L, downloads.bytesUsed("alafasy"))
        assertFalse(downloads.state("alafasy", 1).first().complete)
    }

    @Test
    fun usedBytesFlowFollowsDownloadsAndDeletes() = runBlocking {
        val downloads = downloads()
        val latest = MutableStateFlow(-1L)
        val collector = launch { downloads.usedBytes("alafasy").collect { latest.value = it } }
        suspend fun awaitUsed(expected: Long) =
            withTimeout(AWAIT_MS) { latest.first { it == expected } }

        awaitUsed(0L)
        downloads.download("alafasy", listOf(AyahRef(1, 1), AyahRef(1, 2)))
        awaitUsed(2_000L)

        downloads.removeAyahs("alafasy", listOf(AyahRef(1, 1)))
        awaitUsed(1_000L)

        downloads.remove("alafasy")
        awaitUsed(0L)
        collector.cancel()
    }

    @Test
    fun estimateScalesTheMeasuredBitRateByTheTimedDurations() = runBlocking {
        // The fixture times ayah 1:1 at 1600 ms and the fake server answers 1000 bytes for it.
        val estimate =
            downloads()
                .estimateBytes("alafasy", listOf(AyahRef(1, 1), AyahRef(1, 2), AyahRef(1, 3)))

        assertEquals(3_000L, estimate)
    }

    @Test
    fun estimateOfASurahFileReciterAveragesTheSurahFiles() = runBlocking {
        val estimate = downloads().estimateBytes("raad", listOf(AyahRef(1, 1), AyahRef(2, 1)))

        assertEquals(2_000L, estimate)
    }

    @Test
    fun estimateIsNullWhenTheServerCannotBeReached() = runBlocking {
        server.offline = true

        assertEquals(null, downloads().estimateBytes("alafasy", listOf(AyahRef(1, 1))))
    }

    @Test
    fun aZeroDurationIsNoDurationSoTheEstimateMeasuresTheFiles() = runBlocking {
        val reciters = fakeReciters()
        reciters.audio["alafasy" to AyahRef(1, 1)] =
            AyahAudio(
                ayah = AyahRef(1, 1),
                url = timedFirstAyahUrl,
                durationMs = 0,
                words = emptyList(),
            )

        val estimate =
            downloads(reciters = reciters)
                .estimateBytes("alafasy", listOf(AyahRef(1, 1), AyahRef(1, 2), AyahRef(1, 3)))

        assertEquals(3_000L, estimate)
    }

    @Test
    fun aZeroLengthAnswerIsNoSizeSoTheEstimateIsUnknown() = runBlocking {
        server.zeroLengthOf = setOf("HEAD")

        assertEquals(null, downloads().estimateBytes("alafasy", listOf(AyahRef(1, 1))))
    }

    @Test
    fun losingWifiMidwayKeepsThePartAndDoesNotTryTheOtherDomain() {
        assertThrows(DownloadNotAllowedException::class.java) {
            runBlocking {
                downloads(WifiLostAfterFirstBuffer()).downloadPage("alafasy", listOf(AyahRef(1, 2)))
            }
        }

        assertEquals(1, server.requests.size)
        assertEquals(FakeAudioServer.FILE_BYTES.toLong(), audioFile("001002.mp3.part").length())
        assertFalse(audioFile("001002.mp3").exists())
    }

    @Test
    fun aFullDiskWhileWritingIsNamedAsNotEnoughSpace() {
        val full =
            spaceFailureOf(
                IOException("write failed: ENOSPC (No space left on device)"),
                neededBytes = 500L,
                freeSpace = FreeSpace { 120L },
            )
        assertTrue(full is InsufficientSpaceException)
        assertEquals(500L, (full as InsufficientSpaceException).neededBytes)
        assertEquals(120L, full.freeBytes)

        val dropped = IOException("connection reset")
        assertSame(
            dropped,
            spaceFailureOf(dropped, neededBytes = 500L, freeSpace = FreeSpace.Unlimited),
        )
    }

    @Test
    fun fileWithoutContentLengthIsKeptWhenAHeadRequestConfirmsItsSize() = runBlocking {
        val url = "https://mirrors.quranicaudio.com/everyayah/Alafasy_128kbps/001002.mp3"
        server.hideLengthOf = setOf("GET")

        downloads().downloadPage("alafasy", listOf(AyahRef(1, 2)))

        assertArrayEquals(server.contentOf(url), audioFile("001002.mp3").readBytes())
    }

    @Test
    fun fileWhoseSizeNoAnswerConfirmsIsNotPromoted() {
        server.hideLengthOf = setOf("GET", "HEAD")

        assertThrows(IOException::class.java) {
            runBlocking { downloads().downloadPage("alafasy", listOf(AyahRef(1, 2))) }
        }

        // The size is asked for before the body is read, so nothing is written either.
        assertFalse(audioFile("001002.mp3").exists())
        assertEquals(0L, audioFile("001002.mp3.part").length())
    }

    @Test
    fun completePartFileIsNotPromotedWhenItsSizeIsNotConfirmed() {
        val url = "https://mirrors.quranicaudio.com/everyayah/Alafasy_128kbps/001002.mp3"
        audioFile("001002.mp3.part").also {
            it.parentFile!!.mkdirs()
            it.writeBytes(server.contentOf(url))
        }
        server.hideLengthOf = setOf("HEAD")

        assertThrows(IOException::class.java) {
            runBlocking { downloads().downloadPage("alafasy", listOf(AyahRef(1, 2))) }
        }

        assertFalse(audioFile("001002.mp3").exists())
    }

    @Test
    fun storageUsedCountsFinishedFilesNotUnfinishedOnes() = runBlocking {
        val downloads = downloads()
        downloads.download("alafasy", listOf(AyahRef(1, 1)))
        audioFile("001002.mp3.part").writeBytes(ByteArray(400))

        assertEquals(1_000L, downloads.bytesUsed("alafasy"))
    }
}
