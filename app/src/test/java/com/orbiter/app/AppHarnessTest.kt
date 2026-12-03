package com.orbiter.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.data.db.OrbiterDatabase
import com.orbiter.core.data.repository.ProjectRepositoryImpl
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Project
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Opens the app's harness the way the device does, without Hilt.
 *
 * The dashboard worked on device and the editor did not, so the suspect surface is the
 * editor. This test builds the real database, the real repository and the real media
 * factory in one process and exercises the same calls the editor makes on open: read the
 * project graph, read the clips, build the preview playlist. If any of those throws on a
 * real Room database rather than a fake, it fails here with the line.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AppHarnessTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun database(): OrbiterDatabase =
        Room.inMemoryDatabaseBuilder(context, OrbiterDatabase::class.java)
            .allowMainThreadQueries()
            .build()

    @Test
    fun `a fresh database opens and closes`() {
        val db = database()
        assertNotNull(db.openHelper.writableDatabase)
        db.close()
    }

    @Test
    fun `a project round-trips through the real repository`() = runBlocking {
        val db = database()
        val repository: ProjectRepository = ProjectRepositoryImpl(
            projectDao = db.projectDao(),
            clipDao = db.clipDao(),
            layerDao = db.layerDao(),
        )

        val project = Project(
            id = "p1",
            name = "Untitled",
            createdAt = 0L,
            updatedAt = 0L,
            durationMs = 0L,
            aspectRatio = AspectRatio.RATIO_16_9,
            clipCount = 0,
        )
        repository.insertProject(project)

        val graph = repository.getProjectGraph("p1")
        assertNotNull("the graph the editor reads must exist", graph)
        assertEquals("Untitled", graph!!.project.name)

        db.close()
    }

    @Test
    fun `the editor's open path runs against the real database`() = runBlocking {
        val db = database()
        val repository: ProjectRepository = ProjectRepositoryImpl(
            projectDao = db.projectDao(),
            clipDao = db.clipDao(),
            layerDao = db.layerDao(),
        )
        repository.insertProject(
            Project(
                id = "p2",
                name = "Second",
                createdAt = 0L,
                updatedAt = 0L,
                durationMs = 0L,
                aspectRatio = AspectRatio.RATIO_16_9,
                clipCount = 1,
            ),
        )
        val clip = Clip(
            id = "c1",
            projectId = "p2",
            trackIndex = 0,
            startMs = 0L,
            durationMs = 4_000L,
            sourceUri = "file:///does/not/exist.mp4",
            trimStartMs = 0L,
            trimEndMs = 4_000L,
            speed = 1f,
            volumePercent = 100,
        )
        repository.insertClip(clip)

        // Exactly what EditorViewModel.open does, in order.
        val graph = repository.getProjectGraph("p2")
        assertNotNull(graph)
        val clips = repository.getClips("p2")
        assertEquals(1, clips.size)

        val built = com.orbiter.core.media.TimelinePlaylistFactory(context).buildPlaylist(clips)
        assertEquals("an unreadable clip is skipped", 0, built.items.size)
        assertEquals(1, built.problems.size)

        db.close()
    }

    @Test
    fun `the crash directory is writable`() {
        val dir = File(context.filesDir, "crashes").apply { mkdirs() }
        val file = File(dir, "probe.txt")
        file.writeText("ok")
        assertEquals("ok", file.readText())
    }
}
