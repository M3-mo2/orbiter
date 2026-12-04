@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import android.content.Context
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.test.core.app.ApplicationProvider
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.ImageFit
import com.orbiter.core.model.Project
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ImageFitExportTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Test
    fun `the presentation mode differs between a fit and a fill composition`() {
        val fit = buildExportComposition(
            clips = listOf(photoClip()),
            layers = emptyList(),
            aspectRatio = AspectRatio.RATIO_16_9,
            imageFit = ImageFit.FIT,
        )
        val fill = buildExportComposition(
            clips = listOf(photoClip()),
            layers = emptyList(),
            aspectRatio = AspectRatio.RATIO_16_9,
            imageFit = ImageFit.FILL,
        )

        assertEquals(ImageFit.FIT, fit.imageFit)
        assertEquals(ImageFit.FILL, fill.imageFit)
        assertNotEquals(
            matrixValues(fit.presentation).toList(),
            matrixValues(fill.presentation).toList(),
        )
        assertSame(
            fit.presentation,
            fit.composition.effects.videoEffects.filterIsInstance<Presentation>().single(),
        )
        assertSame(
            fill.presentation,
            fill.composition.effects.videoEffects.filterIsInstance<Presentation>().single(),
        )
    }

    @Test
    fun `a photo project exports twice with the fit stored on the project`() {
        val fitComposition = exportedComposition(project(ImageFit.FIT))
        val fillComposition = exportedComposition(project(ImageFit.FILL))

        assertNotEquals(
            matrixValues(presentationOf(fitComposition)).toList(),
            matrixValues(presentationOf(fillComposition)).toList(),
        )
    }

    @Test
    fun `the preview uses the same fit presentation as the composition`() {
        val fitPreview = previewVideoEffects(AspectRatio.RATIO_16_9, ImageFit.FIT)
            .filterIsInstance<Presentation>()
            .single()
        val fillPreview = previewVideoEffects(AspectRatio.RATIO_16_9, ImageFit.FILL)
            .filterIsInstance<Presentation>()
            .single()

        assertNotEquals(
            matrixValues(fitPreview).toList(),
            matrixValues(fillPreview).toList(),
        )
        assertEquals(
            matrixValues(
                buildExportComposition(
                    clips = listOf(photoClip()),
                    aspectRatio = AspectRatio.RATIO_16_9,
                    imageFit = ImageFit.FILL,
                ).presentation,
            ).toList(),
            matrixValues(fillPreview).toList(),
        )
    }

    private fun exportedComposition(project: Project): Composition {
        var captured: Composition? = null
        val exporter = ProjectExporter(
            context = context,
            engineFactory = ExportEngineFactory { _, callbacks ->
                object : ExportEngine {
                    override fun start(composition: Composition, outputPath: String) {
                        captured = composition
                        callbacks.onError("test stop")
                    }

                    override fun cancel() = Unit

                    override fun currentProgress(): Float = 0f

                    override fun release() = Unit
                }
            },
            clock = { 1L },
        )

        runBlocking {
            exporter.export(
                clips = listOf(photoClip(project.id)),
                layers = emptyList(),
                aspectRatio = project.aspectRatio,
                imageFit = project.imageFit,
            ) { }
        }
        return captured ?: error("the exporter did not build a composition")
    }

    private fun presentationOf(composition: Composition): Presentation =
        composition.effects.videoEffects.filterIsInstance<Presentation>().single()

    /** Two different layouts cannot produce the same transform for a mismatched input. */
    private fun matrixValues(presentation: Presentation): FloatArray {
        presentation.configure(1_000, 1_000)
        return FloatArray(9).also { presentation.getMatrix(0L).getValues(it) }
    }

    private fun project(imageFit: ImageFit): Project = Project(
        id = "p1",
        name = "Image Fit",
        createdAt = 0L,
        updatedAt = 0L,
        durationMs = 3_000L,
        aspectRatio = AspectRatio.RATIO_16_9,
        clipCount = 1,
        imageFit = imageFit,
    )

    private fun photoClip(projectId: String = "p1"): Clip = Clip(
        id = "photo-1",
        projectId = projectId,
        trackIndex = 0,
        startMs = 0L,
        durationMs = 3_000L,
        sourceUri = "file:///tmp/photo.jpg",
        trimStartMs = 0L,
        trimEndMs = 3_000L,
        speed = 1f,
        volumePercent = 100,
    )
}
