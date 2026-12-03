@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Applies a per-clip linear gain to decoded PCM.
 *
 * Media3 1.5.1 has no per-item volume on `MediaItem`, so the preview player installs this
 * processor and updates [gain] from the active clip. Fades stay separate: they scale the
 * player's master volume on the playback tick.
 */
class GainAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var gain: Float = 1f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        inputAudioFormat

    override fun isActive(): Boolean = true

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        val output = replaceOutputBuffer(remaining)
        val gainValue = gain
        val encoding = inputAudioFormat.encoding
        val supported = encoding == C.ENCODING_PCM_16BIT || encoding == C.ENCODING_PCM_FLOAT

        if (gainValue == 1f || !supported) {
            output.put(inputBuffer)
        } else if (encoding == C.ENCODING_PCM_16BIT) {
            inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            output.order(ByteOrder.LITTLE_ENDIAN)
            val source = inputBuffer.asShortBuffer()
            val target = output.asShortBuffer()
            while (source.hasRemaining()) {
                val scaled = (source.get() * gainValue)
                    .toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                target.put(scaled.toShort())
            }
            inputBuffer.position(inputBuffer.limit())
        } else {
            inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            output.order(ByteOrder.LITTLE_ENDIAN)
            val source = inputBuffer.asFloatBuffer()
            val target = output.asFloatBuffer()
            while (source.hasRemaining()) {
                target.put((source.get() * gainValue).coerceIn(-1f, 1f))
            }
            inputBuffer.position(inputBuffer.limit())
        }
        output.position(remaining)
    }
}
