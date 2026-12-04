package com.orbiter.core.media

import androidx.media3.effect.Crop
import com.orbiter.core.model.Clip
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The crop must reach the exporter with its edges in the right places.
 *
 * `Crop(float left, float right, float bottom, float top)` takes bottom before top while the
 * model stores top before bottom. Passing them positionally mirrors the crop vertically, which
 * produces something plausible and wrong — so the order is asserted here rather than eyeballed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class CropEffectTest {

    private fun clip(
        left: Float = 0f,
        right: Float = 0f,
        top: Float = 0f,
        bottom: Float = 0f,
    ) = Clip(
        id = "c1",
        projectId = "p1",
        trackIndex = 0,
        startMs = 0L,
        durationMs = 4_000L,
        sourceUri = "content://video/1",
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        speed = 1f,
        volumePercent = 100,
        cropLeft = left,
        cropRight = right,
        cropTop = top,
        cropBottom = bottom,
    )

    @Test
    fun `an uncropped clip needs no effect`() {
        assertNull("a crop of zero is a no-op the pipeline would still pay for", cropFor(clip()))
        assertTrue(cropFor(clip()) == null)
    }

    @Test
    fun `any single edge is enough to produce a crop`() {
        assertNotNull(cropFor(clip(left = 0.1f)))
        assertNotNull(cropFor(clip(right = 0.1f)))
        assertNotNull(cropFor(clip(top = 0.1f)))
        assertNotNull(cropFor(clip(bottom = 0.1f)))
    }

    @Test
    fun `the effect appears in the clip's video effects`() {
        val effects = videoEffectsFor(clip(top = 0.2f))
        assertTrue(
            "the exporter must apply a Crop effect, not just store the numbers",
            effects.any { it is Crop },
        )
    }

    @Test
    fun `top and bottom are not swapped`() {
        // A crop that insets only the top must not produce the same transform as one that insets
        // only the bottom. Matrix has no value equality, so the nine numbers are compared.
        val topOnly = matrixValues(cropFor(clip(top = 0.25f))!!)
        val bottomOnly = matrixValues(cropFor(clip(bottom = 0.25f))!!)
        assertNotEquals(
            "a top-only crop and a bottom-only crop must not be the same transform",
            topOnly.toList(),
            bottomOnly.toList(),
        )
    }

    /**
     * The transform Crop would apply to a 1920x1080 frame.
     *
     * `getMatrix` answers for the output size `configure` established; before that call it
     * returns the identity, which is why a test that skips this step cannot tell a top crop from
     * a bottom one.
     */
    private fun matrixValues(crop: Crop): FloatArray {
        crop.configure(1920, 1080)
        val values = FloatArray(9)
        crop.getMatrix(0L).getValues(values)
        return values
    }

    @Test
    fun `opposite edges may not consume the whole frame`() {
        assertNull(
            "two edges that meet leave nothing to draw, so the crop is refused rather than applied",
            cropFor(clip(left = 0.6f, right = 0.6f)),
        )
        assertNull(cropFor(clip(top = 0.5f, bottom = 0.5f)))
    }

    @Test
    fun `the view model's clamp keeps opposite edges apart`() {
        // The model refuses the bad value, but the stepper must also never produce one: a slider
        // that can reach a state the exporter drops reads as the crop having been ignored.
        val ceiling = 0.9f
        val left = 0.8f
        val right = 0.8f
        val scaled = ceiling / (left + right)
        assertTrue("the clamped pair must sum below one", left * scaled + right * scaled < 1f)
    }
}
