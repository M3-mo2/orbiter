@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import android.content.Context
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import java.io.File
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ProjectExporterTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `an empty timeline fails clearly and creates no engine`() = runBlocking {
        var engineCreated = false
        val exporter = ProjectExporter(
            context = context,
            engineFactory = ExportEngineFactory { _, _ ->
                engineCreated = true
                NoopEngine()
            },
            clock = { 1L },
        )
        val states = mutableListOf<ExportState>()

        val result = exporter.export(emptyList(), emptyList(), AspectRatio.RATIO_16_9) { states += it }

        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().isNotBlank())
        val failure = states.single() as ExportState.Failed
        assertTrue(failure.reason.isNotBlank())
        assertFalse("an empty timeline must not start a transformer", engineCreated)
    }

    @Test
    fun `the aspect-ratio effect carries the requested ratio`() {
        val plan = buildExportComposition(
            clips = listOf(clip()),
            aspectRatio = AspectRatio.RATIO_9_16,
        )

        assertEquals(AspectRatio.RATIO_9_16, plan.aspectRatio)
        assertEquals(9f / 16f, plan.aspectRatio.value, 0.0001f)
        assertEquals(1, plan.videoEffects.count { it is Presentation })
        assertSame(
            plan.presentation,
            plan.videoEffects.first { it is Presentation },
        )
    }

    @Test
    fun `two exports in the same millisecond cannot collide on a file name`() {
        val first = ExportFileNames.next(tempFolder.root, 42L)
        val second = ExportFileNames.next(tempFolder.root, 42L)

        assertNotEquals(first.name, second.name)
        assertTrue(first.name.startsWith("export-"))
        assertTrue(first.name.endsWith(".mp4"))
    }

    @Test
    fun `a cancel before completion returns Failed Cancelled`() = runBlocking {
        val started = CountDownLatch(1)
        var cancelCalled = false
        var outputFile: File? = null
        val engine = object : ExportEngine {
            override fun start(composition: Composition, outputPath: String) {
                outputFile = File(outputPath).apply {
                    parentFile?.mkdirs()
                    writeText("partial export")
                }
                started.countDown()
            }

            override fun cancel() {
                cancelCalled = true
            }

            override fun currentProgress(): Float = 0.25f

            override fun release() = Unit
        }
        val exporter = ProjectExporter(
            context = context,
            engineFactory = ExportEngineFactory { _, _ -> engine },
            clock = { 1L },
        )
        val states = Collections.synchronizedList(mutableListOf<ExportState>())

        val job = async(start = CoroutineStart.UNDISPATCHED) {
            exporter.export(listOf(clip()), emptyList(), AspectRatio.RATIO_16_9) { states += it }
        }
        assertTrue("transform did not start", started.await(5, TimeUnit.SECONDS))
        val partial = outputFile ?: error("no output file was created")
        assertTrue(partial.exists())

        exporter.cancel()
        val result = job.await()

        assertTrue(result.isFailure)
        assertEquals("Cancelled", result.exceptionOrNull()?.message)
        assertTrue(
            states.any { it is ExportState.Failed && it.reason == "Cancelled" },
        )
        assertTrue("transformer.cancel() was not called", cancelCalled)
        assertFalse("the partial file must be deleted", partial.exists())
    }

    private fun clip(): Clip = Clip(
        id = "c1",
        projectId = "p1",
        trackIndex = 0,
        startMs = 0L,
        durationMs = 4_000L,
        sourceUri = "file:///tmp/source.mp4",
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        speed = 1f,
        volumePercent = 100,
    )

    private class NoopEngine : ExportEngine {
        override fun start(composition: Composition, outputPath: String) = Unit

        override fun cancel() = Unit

        override fun currentProgress(): Float = 0f

        override fun release() = Unit
    }
}
