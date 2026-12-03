package com.orbiter.core.media

import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import com.orbiter.core.media.gl.BlendShaderProgram
import com.orbiter.core.media.gl.compile
import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.Clip

@OptIn(UnstableApi::class)
fun previewEffectsFor(clip: Clip): List<Effect> = buildList {
    clip.effect?.let { spec -> compile(spec)?.let(::add) }
    if (clip.blend != BlendMode.NORMAL || clip.opacity < 1f) {
        add(BlendShaderProgram(clip.blend, clip.opacity))
    }
}

@OptIn(UnstableApi::class)
fun applyPreviewEffects(item: MediaItem, clip: Clip): MediaItem {
    val effects = previewEffectsFor(clip)
    if (effects.isEmpty()) return item
    // Media3 1.5.1 has no MediaItem.Builder.setEffects. Keep this single seam so the
    // per-item effect can be attached when the pinned version exposes it.
    return item
}
