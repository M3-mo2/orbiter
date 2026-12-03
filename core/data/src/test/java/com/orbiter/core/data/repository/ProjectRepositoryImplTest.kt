package com.orbiter.core.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.data.db.OrbiterDatabase
import com.orbiter.core.data.mapper.toEntity
import com.orbiter.core.data.mapper.toModel
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.AudioSettings
import com.orbiter.core.model.Clip
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.EffectType
import com.orbiter.core.model.ImageFit
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.LayerTransform
import com.orbiter.core.model.Project
import com.orbiter.core.model.TransitionType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectRepositoryImplTest {
    private lateinit var database: OrbiterDatabase
    private lateinit var repository: ProjectRepositoryImpl

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, OrbiterDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ProjectRepositoryImpl(
            projectDao = database.projectDao(),
            clipDao = database.clipDao(),
            layerDao = database.layerDao(),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun `project graph round trips through room`() = runBlocking {
        val project = project(id = "p1", name = "Weekend cut", updatedAt = 100L)
        val clip = clip(id = "c1", projectId = project.id)
        val layer = layer(id = "l1", clipId = clip.id)

        repository.insertProject(project)
        repository.insertClip(clip)
        repository.insertLayer(layer)

        assertEquals(project, repository.getProject(project.id))

        val graph = repository.getProjectGraph(project.id)

        assertNotNull(graph)
        assertEquals(project, graph?.project)
        assertEquals(listOf(clip), graph?.clips)
        assertEquals(listOf(layer), graph?.layers)

        val observed = repository.observeProjectGraph(project.id).first()
        assertEquals(project, observed?.project)
        assertEquals(listOf(clip), observed?.clips)
        assertEquals(listOf(layer), observed?.layers)
    }

    @Test
    fun `projects are observed newest first`() = runBlocking {
        val older = project(id = "old", name = "Older", updatedAt = 100L)
        val newer = project(id = "new", name = "Newer", updatedAt = 300L)

        repository.insertProject(older)
        repository.insertProject(newer)

        assertEquals(listOf(newer, older), repository.observeProjects().first())

        repository.updateProject(older.copy(updatedAt = 400L))

        assertEquals(
            listOf(older.copy(updatedAt = 400L), newer),
            repository.observeProjects().first(),
        )
    }

    @Test
    fun `updates persist for clips and layers`() = runBlocking {
        val project = project(id = "p1", name = "Project", updatedAt = 100L)
        val clip = clip(id = "c1", projectId = project.id)
        val layer = layer(id = "l1", clipId = clip.id)
        repository.insertProject(project)
        repository.insertClip(clip)
        repository.insertLayer(layer)

        val movedClip = clip.copy(
            startMs = 2_500L,
            speed = 2f,
            volumePercent = 70,
            fadeInMs = 500L,
            fadeOutMs = 750L,
            isMuted = true,
            transition = TransitionType.CROSSFADE,
            transitionDurationMs = 600L,
        )
        val movedLayer = layer.copy(
            transform = layer.transform.copy(x = 0.4f, scale = 1.5f),
            zIndex = 4,
        )

        repository.updateClip(movedClip)
        repository.updateLayer(movedLayer)

        assertEquals(movedClip, repository.getClip(clip.id))
        val graph = repository.getProjectGraph(project.id)
        assertEquals(listOf(movedClip), graph?.clips)
        assertEquals(listOf(movedLayer), graph?.layers)
    }

    @Test
    fun `deleting a project cascades to clips and layers`() = runBlocking {
        val project = project(id = "p1", name = "Project", updatedAt = 100L)
        val clip = clip(id = "c1", projectId = project.id)
        val layer = layer(id = "l1", clipId = clip.id)
        repository.insertProject(project)
        repository.insertClip(clip)
        repository.insertLayer(layer)

        repository.deleteProject(project.id)

        assertNull(repository.getProject(project.id))
        assertNull(repository.getProjectGraph(project.id))
        assertTrue(repository.getClips(project.id).isEmpty())
        assertTrue(repository.getLayers(project.id).isEmpty())
    }

    @Test
    fun `audio settings and effects round trip and cascade`() = runBlocking {
        val project = project(id = "p1", name = "Project", updatedAt = 100L)
        val clip = clip(id = "c1", projectId = project.id)
        repository.insertProject(project)
        repository.insertClip(clip)

        val audio = AudioSettings(
            volume = 80,
            fadeInMs = 250L,
            fadeOutMs = 750L,
            pitchSemitones = -2,
            eqPreset = "Jazz",
            reverbPreset = "Cave",
        )
        database.audioSettingsDao().upsert(audio.toEntity(project.id))

        assertEquals(audio, database.audioSettingsDao().get(project.id)?.toModel())
        assertEquals(
            audio,
            database.audioSettingsDao().observe(project.id).first()?.toModel(),
        )

        val effect = EffectSpec(type = EffectType.MOSAIC_HEX, intensity = 0.6f)
        database.effectDao().upsert(effect.toEntity(id = "e1", clipId = clip.id))

        assertEquals(
            listOf(effect),
            database.effectDao().getForClip(clip.id).map { it.toModel() },
        )
        assertEquals(
            listOf(effect),
            database.effectDao().observeForClip(clip.id).first().map { it.toModel() },
        )

        repository.deleteProject(project.id)

        assertNull(database.audioSettingsDao().get(project.id))
        assertTrue(database.effectDao().getForClip(clip.id).isEmpty())
    }

    private fun project(id: String, name: String, updatedAt: Long) = Project(
        id = id,
        name = name,
        createdAt = 50L,
        updatedAt = updatedAt,
        durationMs = 9_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 1,
        defaultPhotoDurationMs = 4_200L,
        defaultTransitionMs = 900L,
        imageFit = ImageFit.RANDOM,
    )

    private fun clip(id: String, projectId: String) = Clip(
        id = id,
        projectId = projectId,
        trackIndex = 0,
        startMs = 1_000L,
        durationMs = 3_000L,
        sourceUri = "content://video/$id",
        trimStartMs = 500L,
        trimEndMs = 3_500L,
        speed = 1f,
        volumePercent = 100,
    )

    private fun layer(id: String, clipId: String) = Layer(
        id = id,
        clipId = clipId,
        kind = LayerKind.TEXT,
        transform = LayerTransform(x = 0.25f, y = 0.5f),
        zIndex = 2,
        startMs = 0L,
        endMs = 3_000L,
    )
}
