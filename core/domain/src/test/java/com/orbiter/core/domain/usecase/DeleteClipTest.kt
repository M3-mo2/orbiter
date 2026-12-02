package com.orbiter.core.domain.usecase

import com.orbiter.core.model.Clip
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteClipTest {
    @Test
    fun `deleting a clip ripples later clips left`() = runTest {
        val repository = FakeProjectRepository()
        val project = CreateProject(repository, idProvider = { "project-1" }, clock = { 100L })("Project 1")
        listOf(
            clip("a", project.id, startMs = 0L, durationMs = 4_000L),
            clip("b", project.id, startMs = 4_000L, durationMs = 3_000L),
            clip("c", project.id, startMs = 7_000L, durationMs = 5_000L),
        ).forEach { repository.insertClip(it) }
        repository.updateProject(project.copy(clipCount = 3, durationMs = 12_000L))

        val deleted = DeleteClip(repository, clock = { 500L })(clipId = "b")

        assertTrue(deleted)
        assertNull(repository.getClip("b"))
        assertEquals(4_000L, repository.getClip("c")?.startMs)
        assertEquals(2, repository.getProject(project.id)?.clipCount)
        assertEquals(9_000L, repository.getProject(project.id)?.durationMs)
        assertEquals(500L, repository.getProject(project.id)?.updatedAt)
    }

    @Test
    fun `clips before the deleted clip do not move`() = runTest {
        val repository = FakeProjectRepository()
        val project = CreateProject(repository, idProvider = { "project-1" }, clock = { 100L })("Project 1")
        listOf(
            clip("a", project.id, startMs = 0L, durationMs = 4_000L),
            clip("b", project.id, startMs = 4_000L, durationMs = 3_000L),
        ).forEach { repository.insertClip(it) }
        repository.updateProject(project.copy(clipCount = 2, durationMs = 7_000L))

        DeleteClip(repository)(clipId = "b")

        assertEquals(0L, repository.getClip("a")?.startMs)
        assertEquals(4_000L, repository.getClip("a")?.durationMs)
    }

    @Test
    fun `deleting an unknown clip reports failure`() = runTest {
        val repository = FakeProjectRepository()

        val deleted = DeleteClip(repository)(clipId = "missing")

        assertEquals(false, deleted)
    }

    private fun clip(
        id: String,
        projectId: String,
        startMs: Long,
        durationMs: Long,
    ) = Clip(
        id = id,
        projectId = projectId,
        trackIndex = 0,
        startMs = startMs,
        durationMs = durationMs,
        sourceUri = "content://clip/$id",
        trimStartMs = 0L,
        trimEndMs = durationMs,
        speed = 1f,
        volumePercent = 100,
    )
}
