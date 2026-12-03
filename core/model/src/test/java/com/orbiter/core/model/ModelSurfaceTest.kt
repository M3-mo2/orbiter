package com.orbiter.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelSurfaceTest {
    @Test
    fun `blend mode exposes the 25 documented modes`() {
        val expected = setOf(
            "blending_normal",
            "blending_add",
            "blending_average",
            "blending_color_burn",
            "blending_color_dodge",
            "blending_darken",
            "blending_difference",
            "blending_exclusion",
            "blending_glow",
            "blending_hard_light",
            "blending_hardmix",
            "blending_lighten",
            "blending_linear_burn",
            "blending_linear_dodge",
            "blending_linear_light",
            "blending_multiply",
            "blending_negation",
            "blending_overlay",
            "blending_phoenix",
            "blending_pinlight",
            "blending_reflect",
            "blending_screen",
            "blending_soft_light",
            "blending_subtract",
            "blending_vividlight",
        )

        assertEquals(25, BlendMode.entries.size)
        assertEquals(expected, BlendMode.entries.map { it.key }.toSet())
    }

    @Test
    fun `effect and layer families cover the product surface`() {
        assertEquals(
            setOf(
                EffectType.BLUR_BOX,
                EffectType.BLUR_GAUSSIAN,
                EffectType.BLUR_MOTION,
                EffectType.BLUR_RADIAL,
                EffectType.BLUR_ZOOM,
                EffectType.MOSAIC_SQUARE,
                EffectType.MOSAIC_HEX,
                EffectType.MOSAIC_TRI,
            ),
            EffectType.entries.toSet(),
        )
        assertEquals(
            setOf(LayerKind.TEXT, LayerKind.STICKER, LayerKind.HANDWRITING, LayerKind.IMAGE),
            LayerKind.entries.toSet(),
        )
        assertEquals(
            setOf(
                AspectRatio.RATIO_16_9,
                AspectRatio.RATIO_9_16,
                AspectRatio.RATIO_1_1,
                AspectRatio.RATIO_4_3,
                AspectRatio.RATIO_3_4,
                AspectRatio.RATIO_4_5,
                AspectRatio.RATIO_2_35_1,
            ),
            AspectRatio.entries.toSet(),
        )
        assertEquals(
            setOf(ImageFit.FIT, ImageFit.FILL, ImageFit.RANDOM),
            ImageFit.entries.toSet(),
        )
    }
}
