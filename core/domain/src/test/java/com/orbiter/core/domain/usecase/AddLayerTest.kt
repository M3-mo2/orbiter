package com.orbiter.core.domain.usecase

import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class AddLayerTest {
    @Test
    fun `a layer uses the project default duration and sits at the playhead`() = runTest {
        val repository = FakeProjectRepository()
        val project = CreateProject(
            repository,
            idProvider = { "project-1" },
            clock = { 100L },
        )("Layers")
        repository.updateProject(project.copy(defaultLayerDurationMs = 3_000L))
        val addLayer = AddLayer(repository, idProvider = { "layer-1" }, clock = { 200L })

        val added = addLayer(
            projectId = project.id,
            kind = LayerKind.TEXT,
            atMs = 2_000L,
            text = "Hello",
        )

        assertNotNull(added)
        assertEquals("layer-1", added?.id)
        assertEquals(project.id, added?.projectId)
        assertEquals(LayerKind.TEXT, added?.kind)
        assertEquals(2_000L, added?.startMs)
        assertEquals(5_000L, added?.endMs)
        assertEquals(listOf(added), repository.getLayers(project.id))
    }

    @Test
    fun `a requested duration never goes below the layer floor`() = runTest {
        val repository = FakeProjectRepository()
        val project = CreateProject(repository, idProvider = { "project-1" })("Layers")
        val addLayer = AddLayer(repository, idProvider = { "layer-1" })

        val added = addLayer(
            projectId = project.id,
            kind = LayerKind.STICKER,
            atMs = 0L,
            durationMs = 10L,
            stickerShape = "heart",
        )

        assertEquals(Layer.MIN_DURATION_MS, added?.endMs)
        assertEquals("heart", added?.stickerShape)
    }
}
