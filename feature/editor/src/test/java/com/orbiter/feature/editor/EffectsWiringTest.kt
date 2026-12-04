package com.orbiter.feature.editor

import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import com.orbiter.core.media.applyPreviewEffects
import com.orbiter.core.media.previewEffectsFor
import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.Clip
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.EffectType
import com.orbiter.core.model.TransitionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(UnstableApi::class)
class EffectsWiringTest {

    @Test
    fun `a clip with no effect yields an item with no effects`() {
        val clip = clip()
        val item = MediaItem.Builder().setMediaId(clip.id).build()

        assertTrue(previewEffectsFor(clip).isEmpty())
        assertSame(item, applyPreviewEffects(item, clip))
    }

    @Test
    fun `a clip with an effect produces preview effects`() {
        val clip = clip(effect = EffectSpec(EffectType.BLUR_GAUSSIAN, 0.5f))

        assertTrue(previewEffectsFor(clip).isNotEmpty())
    }

    @Test
    fun `every blend mode maps through toGlId without throwing`() {
        val mapper = Class.forName("com.orbiter.core.media.gl.BlendModeGlslKt")
            .getDeclaredMethod("toGlId", BlendMode::class.java)
            .apply { isAccessible = true }

        val ids = BlendMode.entries.map { mode ->
            mapper.invoke(null, mode) as Int
        }

        assertEquals(BlendMode.entries.size, ids.size)
        assertEquals(BlendMode.entries.size, ids.toSet().size)
    }

    @Test
    fun `the sheet model lists exactly eight effects and no unrenderable blends`() {
        assertEquals(8, EffectsSheetModel.effects.size)
        assertEquals(EffectType.entries.toSet(), EffectsSheetModel.effects.map { it.type }.toSet())
        assertTrue(
            "Media3 1.5.1 cannot composite two frames, so no blend mode may be offered",
            EffectsSheetModel.blends.isEmpty(),
        )
        assertTrue(
            "the sheet may only offer transitions the compositor can draw",
            EffectsSheetModel.transitions.map { it.type }.toSet() ==
                TransitionType.entries.toSet(),
        )
        assertTrue(
            "no transition falls back to Crossfade now that each one has its own ramp",
            EffectsSheetModel.transitions.none { it.usesCrossfade },
        )
    }

    @Test
    fun `every blend the sheet offers is handled by the effect code path`() {
        EffectsSheetModel.blends.forEach { blend ->
            val effects = previewEffectsFor(clip(blend = blend))
            assertTrue(
                "$blend is offered but produces no effect path",
                effects.isNotEmpty() || blend == BlendMode.NORMAL,
            )
        }
    }

    private fun clip(
        effect: EffectSpec? = null,
        blend: BlendMode = BlendMode.NORMAL,
        opacity: Float = 1f,
    ) = Clip(
        id = "c1",
        projectId = "p1",
        trackIndex = 0,
        startMs = 0L,
        durationMs = 4_000L,
        sourceUri = "content://video/c1",
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        speed = 1f,
        volumePercent = 100,
        effect = effect,
        blend = blend,
        opacity = opacity,
    )
}
