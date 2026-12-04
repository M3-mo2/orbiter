package com.orbiter.core.domain.usecase

import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Project
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The project's own defaults were stored, offered in the create dialog, and never read: a still
 * photo always became five seconds and the transition default never appeared anywhere.
 */
class AddClipDefaultsTest {

    private fun project(
        photoMs: Long = 3_000L,
        transitionMs: Long = 700L,
    ) = Project(
        id = "p1",
        name = "Test",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 0L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 0,
        defaultPhotoDurationMs = photoMs,
        defaultTransitionMs = transitionMs,
    )

    @Test
    fun `a still photo takes the project's photo duration, not a constant`() = runBlocking {
        val repository = FakeProjectRepository()
        repository.insertProject(project(photoMs = 4_000L))

        val clip = AddClip(repository)(
            projectId = "p1",
            uri = "content://photo/1",
            atMs = 0L,
            sourceDurationMs = null,
        )

        assertEquals("a photo is as long as the project says photos are", 4_000L, clip?.durationMs)
    }

    @Test
    fun `a video keeps its own length whatever the project default is`() = runBlocking {
        val repository = FakeProjectRepository()
        repository.insertProject(project(photoMs = 4_000L))

        val clip = AddClip(repository)(
            projectId = "p1",
            uri = "content://video/1",
            atMs = 0L,
            sourceDurationMs = 9_500L,
        )

        assertEquals(9_500L, clip?.durationMs)
    }

    @Test
    fun `appending a clip gives the previous one the project's default transition`() = runBlocking {
        val repository = FakeProjectRepository()
        repository.insertProject(project(transitionMs = 700L))
        val addClip = AddClip(repository)

        val first = addClip("p1", "content://video/1", atMs = 0L, sourceDurationMs = 4_000L)!!
        addClip("p1", "content://video/2", atMs = 4_000L, sourceDurationMs = 4_000L)

        val updated = repository.getClips("p1").first { it.id == first.id }
        assertEquals("the boundary takes the project default", 700L, updated.transitionDurationMs)
    }

    @Test
    fun `the default transition is capped at half the shorter clip`() = runBlocking {
        val repository = FakeProjectRepository()
        repository.insertProject(project(transitionMs = 5_000L))
        val addClip = AddClip(repository)

        addClip("p1", "content://video/1", atMs = 0L, sourceDurationMs = 800L)
        addClip("p1", "content://video/2", atMs = 800L, sourceDurationMs = 4_000L)

        val first = repository.getClips("p1").first { it.sourceUri.endsWith("/1") }
        assertEquals("5s cannot exceed half of an 800ms clip", 400L, first.transitionDurationMs)
    }

    @Test
    fun `a zero default transition leaves the boundary alone`() = runBlocking {
        val repository = FakeProjectRepository()
        repository.insertProject(project(transitionMs = 0L))
        val addClip = AddClip(repository)

        addClip("p1", "content://video/1", atMs = 0L, sourceDurationMs = 4_000L)
        addClip("p1", "content://video/2", atMs = 4_000L, sourceDurationMs = 4_000L)

        assertEquals(0L, repository.getClips("p1").first().transitionDurationMs)
    }

    @Test
    fun `a clip added after a gap gets no transition`() = runBlocking {
        val repository = FakeProjectRepository()
        repository.insertProject(project(transitionMs = 700L))
        val addClip = AddClip(repository)

        addClip("p1", "content://video/1", atMs = 0L, sourceDurationMs = 2_000L)
        addClip("p1", "content://video/2", atMs = 8_000L, sourceDurationMs = 2_000L)

        assertEquals(
            "a gap is not a boundary, so nothing should be transitioned",
            0L,
            repository.getClips("p1").first().transitionDurationMs,
        )
    }

    @Test
    fun `an unknown project adds nothing`() = runBlocking {
        assertNull(AddClip(FakeProjectRepository())("nope", "content://x", atMs = 0L))
    }
}
