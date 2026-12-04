package com.orbiter.core.data.mapper

import com.orbiter.core.data.db.entity.AudioSettingsEntity
import com.orbiter.core.data.db.entity.ClipEntity
import com.orbiter.core.data.db.entity.EffectEntity
import com.orbiter.core.data.db.entity.LayerEntity
import com.orbiter.core.data.db.entity.ProjectEntity
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.AudioSettings
import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.Clip
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.EffectType
import com.orbiter.core.model.ImageFit
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerMotion
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.LayerTransform
import com.orbiter.core.model.Project
import com.orbiter.core.model.TransitionType

fun ProjectEntity.toModel(): Project = Project(
    id = id,
    name = name,
    createdAt = createdAt,
    updatedAt = updatedAt,
    durationMs = durationMs,
    aspectRatio = aspectRatio.toAspectRatio(),
    clipCount = clipCount,
    defaultPhotoDurationMs = defaultPhotoDurationMs,
    defaultTransitionMs = defaultTransitionMs,
    imageFit = imageFit.toImageFit(),
    defaultLayerDurationMs = defaultLayerDurationMs,
)

fun Project.toEntity(): ProjectEntity = ProjectEntity(
    id = id,
    name = name,
    createdAt = createdAt,
    updatedAt = updatedAt,
    durationMs = durationMs,
    aspectRatio = aspectRatio.name,
    clipCount = clipCount,
    defaultPhotoDurationMs = defaultPhotoDurationMs,
    defaultTransitionMs = defaultTransitionMs,
    imageFit = imageFit.name,
    defaultLayerDurationMs = defaultLayerDurationMs,
)

fun ClipEntity.toModel(): Clip = Clip(
    id = id,
    projectId = projectId,
    trackIndex = trackIndex,
    startMs = startMs,
    durationMs = durationMs,
    sourceUri = sourceUri,
    trimStartMs = trimStartMs,
    trimEndMs = trimEndMs,
    speed = speed,
    volumePercent = volumePercent,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    isMuted = isMuted,
    effect = effectType?.let { type ->
        EffectSpec(
            type = type.toEffectType(),
            intensity = effectIntensity ?: 1f,
        )
    },
    blend = blendMode.toBlendMode(),
    opacity = opacity,
    transition = transitionType?.toTransitionType(),
    transitionDurationMs = transitionDurationMs,
    cropLeft = cropLeft,
    cropRight = cropRight,
    cropTop = cropTop,
    cropBottom = cropBottom,
)

fun Clip.toEntity(): ClipEntity = ClipEntity(
    id = id,
    projectId = projectId,
    trackIndex = trackIndex,
    startMs = startMs,
    durationMs = durationMs,
    sourceUri = sourceUri,
    trimStartMs = trimStartMs,
    trimEndMs = trimEndMs,
    speed = speed,
    volumePercent = volumePercent,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    isMuted = isMuted,
    effectType = effect?.type?.name,
    effectIntensity = effect?.intensity,
    blendMode = blend.name,
    opacity = opacity,
    transitionType = transition?.name,
    transitionDurationMs = transitionDurationMs,
    cropLeft = cropLeft,
    cropRight = cropRight,
    cropTop = cropTop,
    cropBottom = cropBottom,
)

fun LayerEntity.toModel(): Layer = Layer(
    id = id,
    projectId = projectId.orEmpty(),
    clipId = clipId,
    kind = kind.toLayerKind(),
    transform = LayerTransform(
        x = x,
        y = y,
        scale = scale,
        rotation = rotation,
    ),
    zIndex = zIndex,
    startMs = startMs,
    endMs = endMs,
    text = text,
    colorArgb = colorArgb,
    fontSizeSp = fontSizeSp,
    stickerShape = stickerShape,
    contentUri = contentUri,
    fontFamily = fontFamily,
    motion = LayerMotion.fromName(motion),
    motionDurationMs = motionDurationMs,
)

fun Layer.toEntity(): LayerEntity = LayerEntity(
    id = id,
    projectId = projectId.takeIf { it.isNotBlank() },
    clipId = clipId,
    kind = kind.name,
    x = transform.x,
    y = transform.y,
    scale = transform.scale,
    rotation = transform.rotation,
    zIndex = zIndex,
    startMs = startMs,
    endMs = endMs,
    text = text,
    colorArgb = colorArgb,
    fontSizeSp = fontSizeSp,
    stickerShape = stickerShape,
    contentUri = contentUri,
    fontFamily = fontFamily,
    motion = motion.name,
    motionDurationMs = motionDurationMs,
)

fun AudioSettingsEntity.toModel(): AudioSettings = AudioSettings(
    volume = volume,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    pitchSemitones = pitchSemitones,
    eqPreset = eqPreset,
    reverbPreset = reverbPreset,
)

fun AudioSettings.toEntity(projectId: String): AudioSettingsEntity = AudioSettingsEntity(
    projectId = projectId,
    volume = volume,
    fadeInMs = fadeInMs,
    fadeOutMs = fadeOutMs,
    pitchSemitones = pitchSemitones,
    eqPreset = eqPreset,
    reverbPreset = reverbPreset,
)

fun EffectEntity.toModel(): EffectSpec = EffectSpec(
    type = type.toEffectType(),
    intensity = intensity,
)

fun EffectSpec.toEntity(id: String, clipId: String): EffectEntity = EffectEntity(
    id = id,
    clipId = clipId,
    type = type.name,
    intensity = intensity,
)

private fun String.toAspectRatio(): AspectRatio =
    AspectRatio.entries.firstOrNull { it.name == this } ?: AspectRatio.RATIO_16_9

private fun String.toImageFit(): ImageFit =
    ImageFit.entries.firstOrNull { it.name == this } ?: ImageFit.FIT

private fun String.toLayerKind(): LayerKind =
    LayerKind.entries.firstOrNull { it.name == this } ?: LayerKind.TEXT

private fun String.toEffectType(): EffectType =
    EffectType.entries.firstOrNull { it.name == this } ?: EffectType.BLUR_BOX

private fun String.toBlendMode(): BlendMode =
    BlendMode.entries.firstOrNull { it.name == this } ?: BlendMode.NORMAL

private fun String.toTransitionType(): TransitionType? =
    TransitionType.entries.firstOrNull { it.name == this }
