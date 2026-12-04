package com.orbiter.feature.editor

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The tool rail draws the reference's icons, not hand-drawn approximations.
 *
 * This test exists because of how the app looked before it: every icon on the rail was a
 * `Canvas` of rounded rectangles and lines, written by someone reading layout XML instead of
 * looking at the app. It compiled, it rendered, and it looked like a wireframe. The only way to
 * notice was to look at it, which is exactly what the tests could not do.
 *
 * So the assertion is not "the icon is pretty" — it is "the resource named here exists and
 * inflates to something with a real size". Rename or drop one of the reference's drawables and
 * this fails, instead of the rail quietly drawing an empty box at runtime.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ToolIconTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private val icons = mapOf(
        EditorTool.MEDIA_BROWSER to com.orbiter.core.ui.R.drawable.ic_action_mediabrowser_enabled,
        EditorTool.LAYER to com.orbiter.core.ui.R.drawable.ic_action_layer_enabled,
        EditorTool.AUDIO to com.orbiter.core.ui.R.drawable.ic_action_audio_enabled,
        EditorTool.REC to com.orbiter.core.ui.R.drawable.ic_action_rec_enabled,
        EditorTool.CAMCORDER to com.orbiter.core.ui.R.drawable.ic_action_camcorder_enabled,
        EditorTool.CAMERA to com.orbiter.core.ui.R.drawable.ic_action_camera_enabled,
    )

    @Test
    fun `every tool has a reference icon that inflates`() {
        EditorTool.entries.forEach { tool ->
            val id = icons[tool]
            assertNotNull("${tool.label} has no icon resource", id)
            val drawable = context.getDrawable(id!!)
            assertNotNull("${tool.label}'s icon does not inflate", drawable)
            assertTrue(
                "${tool.label}'s icon has no intrinsic size",
                (drawable!!.intrinsicWidth > 0 && drawable.intrinsicHeight > 0),
            )
        }
    }

    @Test
    fun `the reference ships these icons at about 26dp`() {
        // The vector declares 26dip. If a replacement arrives at a wildly different size the rail
        // will look wrong before any layout test notices, because Image scales to the box.
        val drawable = context.getDrawable(com.orbiter.core.ui.R.drawable.ic_action_layer_enabled)!!
        val dp = drawable.intrinsicWidth / context.resources.displayMetrics.density
        assertTrue("layer icon is ${dp}dp, expected roughly 26dp", dp in 20f..34f)
    }

    @Test
    fun `the timeline and layer icons the panel uses also inflate`() {
        listOf(
            com.orbiter.core.ui.R.drawable.ic_action_preview_screen,
            com.orbiter.core.ui.R.drawable.ic_action_project_export_enable,
            com.orbiter.core.ui.R.drawable.ic_action_layer_text,
            com.orbiter.core.ui.R.drawable.ic_action_layer_sticker,
            com.orbiter.core.ui.R.drawable.ic_action_layer_handwriting,
            com.orbiter.core.ui.R.drawable.ic_action_timeline_expansion,
        ).forEach { id ->
            assertNotNull(context.getDrawable(id))
        }
    }
}
