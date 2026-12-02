package com.orbiter.core.media.gl

import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.EffectType
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectSpecCompilerTest {

    @Test
    fun zeroIntensityIsTheIdentityForEveryEffectKind() {
        for (type in EffectType.entries) {
            assertNull(
                "expected no effect for $type at zero intensity",
                compile(EffectSpec(type, intensity = 0f)),
            )
        }
    }

    @Test
    fun everyBlurKindCompilesToABlurProgram() {
        val blurTypes = listOf(
            EffectType.BLUR_BOX,
            EffectType.BLUR_GAUSSIAN,
            EffectType.BLUR_MOTION,
            EffectType.BLUR_RADIAL,
            EffectType.BLUR_ZOOM,
        )

        for (type in blurTypes) {
            val effect = compile(EffectSpec(type, intensity = 0.5f))
            assertTrue("$type should compile to BlurProgram", effect is BlurProgram)
        }
    }

    @Test
    fun everyMosaicKindCompilesToAMosaicProgram() {
        val mosaicTypes = listOf(
            EffectType.MOSAIC_SQUARE,
            EffectType.MOSAIC_HEX,
            EffectType.MOSAIC_TRI,
        )

        for (type in mosaicTypes) {
            val effect = compile(EffectSpec(type, intensity = 0.5f))
            assertTrue("$type should compile to MosaicProgram", effect is MosaicProgram)
        }
    }

    @Test
    fun isNoOpIsTrueAtZeroStrengthAndFalseAboveIt() {
        for (kind in BlurKind.entries) {
            assertTrue(BlurProgram(kind, radiusPx = 0f).isNoOp())
            assertTrue(BlurProgram(kind, radiusPx = 0f).isNoOp(1920, 1080))
            assertFalse(BlurProgram(kind, radiusPx = 1f).isNoOp())
        }

        for (kind in MosaicKind.entries) {
            assertTrue(MosaicProgram(kind, cellPx = 0f).isNoOp())
            assertTrue(MosaicProgram(kind, cellPx = 0f).isNoOp(1920, 1080))
            assertFalse(MosaicProgram(kind, cellPx = 1f).isNoOp())
        }

        for (mode in BlendMode.entries) {
            assertTrue(BlendShaderProgram(mode, opacity = 0f).isNoOp())
            assertTrue(BlendShaderProgram(mode, opacity = 0f).isNoOp(1920, 1080))
            assertFalse(BlendShaderProgram(mode, opacity = 0.5f).isNoOp())
        }
    }
}
