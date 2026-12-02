package com.orbiter.core.domain.usecase

import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProjectUseCasesTest {
    @Test
    fun `create rename and delete a project`() = runTest {
        val repository = FakeProjectRepository()
        val create = CreateProject(repository, idProvider = { "project-1" }, clock = { 100L })
        val rename = RenameProject(repository, clock = { 200L })
        val delete = DeleteProject(repository)

        val created = create("Project 1", AspectRatio.RATIO_9_16)

        assertEquals("project-1", created.id)
        assertEquals("Project 1", created.name)
        assertEquals(100L, created.createdAt)
        assertEquals(100L, created.updatedAt)
        assertEquals(AspectRatio.RATIO_9_16, created.aspectRatio)
        assertEquals(created, repository.getProject("project-1"))

        val renamed = rename("project-1", "Holiday cut")

        assertEquals("Holiday cut", renamed?.name)
        assertEquals(200L, renamed?.updatedAt)

        delete("project-1")

        assertNull(repository.getProject("project-1"))
    }

    @Test
    fun `add clip appends to the last track and updates the project`() = runTest {
        val repository = FakeProjectRepository()
        val project = CreateProject(repository, idProvider = { "project-1" }, clock = { 100L })("Project 1")
        repository.insertClip(clip(id = "existing", projectId = project.id, trackIndex = 3))
        repository.updateProject(project.copy(clipCount = 1))
        val addClip = AddClip(
            repository,
            idProvider = { "new-clip" },
            clock = { 300L },
            defaultDurationMs = 2_000L,
        )

        val added = addClip(project.id, "content://video/1", atMs = 5_000L)

        assertEquals(3, added?.trackIndex)
        assertEquals(5_000L, added?.startMs)
        assertEquals(2, repository.getProject(project.id)?.clipCount)
        assertEquals(300L, repository.getProject(project.id)?.updatedAt)
    }

    @Test
    fun `split clip preserves trims on both halves`() = runTest {
        val repository = FakeProjectRepository()
        val project = CreateProject(repository, idProvider = { "project-1" }, clock = { 100L })("Project 1")
        val original = Clip(
            id = "clip-1",
            projectId = project.id,
            trackIndex = 0,
            startMs = 1_000L,
            durationMs = 10_000L,
            sourceUri = "content://video/1",
            trimStartMs = 2_000L,
            trimEndMs = 12_000L,
            speed = 1f,
            volumePercent = 100,
        )
        repository.insertClip(original)
        repository.updateProject(project.copy(clipCount = 1))
        val split = SplitClip(repository, idProvider = { "clip-2" }, clock = { 400L })

        val halves = split(original.id, atMs = 5_000L)

        assertEquals(2, halves.size)
        assertEquals(4_000L, halves[0].durationMs)
        assertEquals(6_000L, halves[1].durationMs)
        assertEquals(1_000L, halves[0].startMs)
        assertEquals(5_000L, halves[1].startMs)
        assertEquals(2_000L, halves[0].trimStartMs)
        assertEquals(6_000L, halves[0].trimEndMs)
        assertEquals(6_000L, halves[1].trimStartMs)
        assertEquals(12_000L, halves[1].trimEndMs)
        assertEquals(2, repository.getProject(project.id)?.clipCount)
    }

    @Test
    fun `split clip uses source offsets when the clip is sped up`() = runTest {
        val repository = FakeProjectRepository()
        val project = CreateProject(repository, idProvider = { "project-1" }, clock = { 100L })("Project 1")
        val original = Clip(
            id = "clip-1",
            projectId = project.id,
            trackIndex = 0,
            startMs = 0L,
            durationMs = 10_000L,
            sourceUri = "content://video/1",
            trimStartMs = 0L,
            trimEndMs = 10_000L,
            speed = 2f,
            volumePercent = 100,
        )
        repository.insertClip(original)
        repository.updateProject(project.copy(clipCount = 1))
        val split = SplitClip(repository, idProvider = { "clip-2" }, clock = { 400L })

        val halves = split(original.id, atMs = 2_000L)

        assertEquals(2, halves.size)
        assertEquals(4_000L, halves[0].durationMs)
        assertEquals(6_000L, halves[1].durationMs)
        assertEquals(0L, halves[0].trimStartMs)
        assertEquals(4_000L, halves[0].trimEndMs)
        assertEquals(4_000L, halves[1].trimStartMs)
        assertEquals(10_000L, halves[1].trimEndMs)
        assertEquals(2_000L, halves[0].timelineDurationMs)
        assertEquals(3_000L, halves[1].timelineDurationMs)
    }

    private fun clip(id: String, projectId: String, trackIndex: Int) = Clip(
        id = id,
        projectId = projectId,
        trackIndex = trackIndex,
        startMs = 0L,
        durationMs = 1_000L,
        sourceUri = "content://existing",
        trimStartMs = 0L,
        trimEndMs = 1_000L,
        speed = 1f,
        volumePercent = 100,
    )
}
