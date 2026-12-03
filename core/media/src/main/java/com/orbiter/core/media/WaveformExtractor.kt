package com.orbiter.core.media

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Decodes a source's audio track once and reduces it to [buckets] normalised peaks.
 *
 * Results are cached by (uri, buckets) in memory, so scrolling the timeline never
 * re-decodes a source. A source without an audio track yields an empty list.
 */
class WaveformExtractor(private val context: Context) {

    private data class Key(val uri: String, val buckets: Int)

    private val cache = ConcurrentHashMap<Key, List<Float>>()
    private val decodeLock = Mutex()

    suspend fun extract(sourceUri: String, buckets: Int): List<Float> {
        if (sourceUri.isBlank() || buckets <= 0) return emptyList()
        val key = Key(sourceUri, buckets)
        cache[key]?.let { return it }
        return decodeLock.withLock {
            cache[key]?.let { return@withLock it }
            val peaks = withContext(Dispatchers.IO) { decode(sourceUri, buckets) }
            cache[key] = peaks
            peaks
        }
    }

    private fun decode(sourceUri: String, buckets: Int): List<Float> {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            val uri = Uri.parse(sourceUri)
            when {
                uri.scheme == null -> extractor.setDataSource(sourceUri)
                uri.scheme == "file" -> extractor.setDataSource(uri.path ?: sourceUri)
                else -> extractor.setDataSource(context, uri, null)
            }

            var trackIndex = -1
            var mime: String? = null
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val candidate = format.getString(MediaFormat.KEY_MIME)
                if (candidate?.startsWith("audio/") == true) {
                    trackIndex = index
                    mime = candidate
                    break
                }
            }
            if (trackIndex < 0 || mime == null) return emptyList()

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            try {
                format.setInteger(
                    MediaFormat.KEY_PCM_ENCODING,
                    AudioFormat.ENCODING_PCM_16BIT,
                )
            } catch (_: Exception) {
                // Not every decoder advertises the key; 16-bit is still the default.
            }

            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            val samples = SampleAccumulator()
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var encoding = AudioFormat.ENCODING_PCM_16BIT

            while (!outputDone) {
                if (!inputDone) {
                    val inputIndex = decoder.dequeueInputBuffer(TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val input = decoder.getInputBuffer(inputIndex)
                        if (input == null) {
                            inputDone = true
                        } else {
                            val size = extractor.readSampleData(input, 0)
                            if (size < 0) {
                                decoder.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                                )
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(
                                    inputIndex,
                                    0,
                                    size,
                                    extractor.sampleTime,
                                    0,
                                )
                                extractor.advance()
                            }
                        }
                    }
                }

                when (val outputIndex = decoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)) {
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        encoding = try {
                            decoder.outputFormat.getInteger(
                                MediaFormat.KEY_PCM_ENCODING,
                                AudioFormat.ENCODING_PCM_16BIT,
                            )
                        } catch (_: Exception) {
                            AudioFormat.ENCODING_PCM_16BIT
                        }
                    }

                    MediaCodec.INFO_TRY_AGAIN_LATER,
                    MediaCodec.INFO_OUTPUT_BUFFERS_CHANGED -> Unit

                    else -> if (outputIndex >= 0) {
                        val output = decoder.getOutputBuffer(outputIndex)
                        if (output != null && bufferInfo.size > 0) {
                            output.position(bufferInfo.offset)
                            output.limit(bufferInfo.offset + bufferInfo.size)
                            output.order(ByteOrder.LITTLE_ENDIAN)
                            if (encoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                val floats = output.asFloatBuffer()
                                while (floats.hasRemaining()) {
                                    samples.add(
                                        (floats.get() * Short.MAX_VALUE)
                                            .toInt()
                                            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                                            .toShort(),
                                    )
                                }
                            } else {
                                samples.addFrom(output.asShortBuffer())
                            }
                        }
                        decoder.releaseOutputBuffer(outputIndex, false)
                        if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            bucketPeaks(samples.toShortArray(), buckets)
        } catch (_: Exception) {
            emptyList()
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
                // Already stopped.
            }
            try {
                codec?.release()
            } catch (_: Exception) {
                // Nothing left to release.
            }
            try {
                extractor.release()
            } catch (_: Exception) {
                // Nothing left to release.
            }
        }
    }

    private companion object {
        const val TIMEOUT_US = 10_000L
    }
}

private class SampleAccumulator {
    private var data = ShortArray(8_192)
    private var size = 0

    fun add(value: Short) {
        if (size == data.size) data = data.copyOf(data.size * 2)
        data[size++] = value
    }

    fun addFrom(buffer: ShortBuffer) {
        while (buffer.hasRemaining()) add(buffer.get())
    }

    fun toShortArray(): ShortArray = data.copyOf(size)
}
