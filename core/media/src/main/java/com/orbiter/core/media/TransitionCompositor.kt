@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import androidx.media3.common.util.Size
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.VideoCompositorSettings
import com.orbiter.core.model.TransitionType

/**
 * One transition between two compositor inputs, in presentation-time microseconds.
 *
 * The incoming input starts at [startUs] and the outgoing input ends at [endUs]. During
 * that window [VideoCompositorSettings.getOverlaySettings] is asked, frame by frame, for
 * the alpha and geometry of both inputs.
 */
internal data class TransitionWindow(
    val outgoingInputId: Int,
    val incomingInputId: Int,
    val type: TransitionType,
    val startUs: Long,
    val endUs: Long,
) {
    init {
        require(endUs >= startUs) { "A transition cannot end before it starts." }
    }

    /** 0 at the first frame of the window, 1 at the first frame after it. */
    fun progress(presentationTimeUs: Long): Float {
        if (endUs <= startUs) {
            return if (presentationTimeUs < startUs) 0f else 1f
        }
        return ((presentationTimeUs - startUs).toFloat() / (endUs - startUs).toFloat())
            .coerceIn(0f, 1f)
    }
}

/**
 * The time-varying composite that makes a transition real.
 *
 * `VideoCompositorSettings.getOverlaySettings(int inputId, long presentationTimeUs)` is
 * the API `AlphaScale` and `OverlayEffect` lack: it is called per frame with the
 * presentation time, so the settings it returns can ramp alpha and geometry. The outgoing
 * input keeps its alpha for a crossfade or slide; the incoming input ramps from fully
 * transparent to fully opaque.
 */
internal class TransitionCompositorSettings(
    private val windows: List<TransitionWindow>,
    private val overlayInputIds: Set<Int> = emptySet(),
) : VideoCompositorSettings {

    private var outputSize: Size? = null
    private var inputSizes: List<Size> = emptyList()

    override fun getOutputSize(inputSizes: List<Size>): Size {
        this.inputSizes = inputSizes
        val size = inputSizes.firstOrNull() ?: Size(1920, 1080)
        outputSize = size
        return size
    }

    override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings {
        var alpha = 1f
        var anchorX = 0f
        var scaleX = 1f
        var scaleY = 1f

        windows.forEach { window ->
            val progress = window.progress(presentationTimeUs)
            if (inputId == window.incomingInputId) {
                when (window.type) {
                    TransitionType.CROSSFADE -> alpha *= progress
                    TransitionType.FADE_TO_BLACK -> alpha *= fadeIn(progress)
                    TransitionType.SLIDE_LEFT -> anchorX += 1f - progress
                    TransitionType.SLIDE_RIGHT -> anchorX += progress - 1f
                    TransitionType.ZOOM_IN -> {
                        val zoom = 0.5f + 0.5f * progress
                        scaleX *= zoom
                        scaleY *= zoom
                    }
                }
            }
            if (inputId == window.outgoingInputId &&
                window.type == TransitionType.FADE_TO_BLACK
            ) {
                alpha *= (1f - 2f * progress).coerceIn(0f, 1f)
            }
        }

        if (inputId in overlayInputIds) {
            val output = outputSize
            val input = inputSizes.getOrNull(inputId)
            if (output != null && input != null && input.width > 0 && input.height > 0) {
                scaleX *= output.width.toFloat() / input.width
                scaleY *= output.height.toFloat() / input.height
            }
        }

        return OverlaySettings.Builder()
            .setAlphaScale(alpha.coerceIn(0f, 1f))
            .setOverlayFrameAnchor(anchorX, 0f)
            .setScale(scaleX, scaleY)
            .build()
    }

    private fun fadeIn(progress: Float): Float =
        (2f * progress - 1f).coerceIn(0f, 1f)
}
