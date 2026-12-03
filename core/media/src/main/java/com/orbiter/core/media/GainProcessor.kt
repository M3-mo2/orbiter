@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import com.orbiter.core.model.Clip
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Applies a clip's volume and fade envelope to decoded PCM during export.
 *
 * The preview applies the base gain through [GainAudioProcessor] and the fade through
 * [fadeMultiplier]; this processor uses the same [fadeMultiplier] so an exported clip
 * reaches the numbers the preview produced. [fadeInMs] and [fadeOutMs] are the requested
 * spans; [gainAt] is the clip-local envelope used by the sample loop.
 */
class GainProcessor(
    val volumePercent: Int = 100,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val durationMs: Long = 0L,
    val isMuted: Boolean = false,
) : BaseAudioProcessor() {

    /** The clip's volume as a linear multiplier; mute makes it zero. */
    val baseGain: Float =
        if (isMuted) {
            0f
        } else {
            volumePercent.coerceIn(0, Clip.MAX_VOLUME_PERCENT) / 100f
        }

    private var framePosition = 0L

    /** The clip-local gain at [positionMs], including the fade envelope. */
    fun gainAt(positionMs: Long): Float =
        baseGain * fadeMultiplier(
            positionMs = positionMs,
            clipStartMs = 0L,
            durationMs = durationMs,
            fadeInMs = fadeInMs,
            fadeOutMs = fadeOutMs,
            isMuted = isMuted,
        )

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        inputAudioFormat

    override fun isActive(): Boolean = true

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        val output = replaceOutputBuffer(remaining)
        val encoding = inputAudioFormat.encoding
        val supported = encoding == C.ENCODING_PCM_16BIT || encoding == C.ENCODING_PCM_FLOAT

        if (!supported) {
            output.put(inputBuffer)
            output.position(remaining)
            return
        }

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        output.order(ByteOrder.LITTLE_ENDIAN)

        if (encoding == C.ENCODING_PCM_16BIT) {
            val source = inputBuffer.asShortBuffer()
            val target = output.asShortBuffer()
            var frame = framePosition
            while (source.hasRemaining()) {
                val gain = gainAt(frame * 1_000L / sampleRate)
                var channel = 0
                while (channel < channels && source.hasRemaining()) {
                    val scaled = (source.get() * gain)
                        .toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    target.put(scaled.toShort())
                    channel++
                }
                frame++
            }
            framePosition = frame
        } else {
            val source = inputBuffer.asFloatBuffer()
            val target = output.asFloatBuffer()
            var frame = framePosition
            while (source.hasRemaining()) {
                val gain = gainAt(frame * 1_000L / sampleRate)
                var channel = 0
                while (channel < channels && source.hasRemaining()) {
                    target.put((source.get() * gain).coerceIn(-1f, 1f))
                    channel++
                }
                frame++
            }
            framePosition = frame
        }
        inputBuffer.position(inputBuffer.limit())
        output.position(remaining)
    }

    override fun onFlush() {
        framePosition = 0L
    }
}
