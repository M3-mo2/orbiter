package com.orbiter.core.domain.usecase

import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.LayerTransform
import java.util.UUID

/**
 * Inserts an overlay layer at the playhead. Its default length is the project's
 * "Default Duration of a Layer" setting, three seconds unless the project says otherwise.
 */
class AddLayer(
    private val repository: ProjectRepository,
    private val idProvider: () -> String = { UUID.randomUUID().toString() },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    suspend operator fun invoke(
        projectId: String,
        kind: LayerKind,
        atMs: Long,
        durationMs: Long = -1L,
        text: String = "",
        colorArgb: Int = Layer.DEFAULT_COLOR_ARGB,
        fontSizeSp: Float = Layer.DEFAULT_FONT_SIZE_SP,
        stickerShape: String? = null,
        contentUri: String? = null,
    ): Layer? {
        val project = repository.getProject(projectId) ?: return null
        val layers = repository.getLayers(projectId)
        val startMs = atMs.coerceAtLeast(0L)
        val requestedDuration = if (durationMs >= 0L) {
            durationMs
        } else {
            project.defaultLayerDurationMs
        }
        val safeDuration = requestedDuration.coerceAtLeast(Layer.MIN_DURATION_MS)

        val layer = Layer(
            id = idProvider(),
            projectId = projectId,
            clipId = null,
            kind = kind,
            transform = LayerTransform(),
            zIndex = (layers.maxOfOrNull { it.zIndex } ?: -1) + 1,
            startMs = startMs,
            endMs = startMs + safeDuration,
            text = text,
            colorArgb = colorArgb,
            fontSizeSp = fontSizeSp,
            stickerShape = stickerShape,
            contentUri = contentUri,
        )
        repository.insertLayer(layer)

        repository.updateProject(
            project.copy(
                updatedAt = clock(),
                durationMs = maxOf(project.durationMs, layer.endMs),
            ),
        )
        return layer
    }
}
