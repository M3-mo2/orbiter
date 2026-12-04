package com.orbiter.feature.home

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Project
import com.orbiter.core.ui.theme.OrbiterTheme
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper

/**
 * Writes PNGs of the home tab so the layout can be looked at rather than described.
 *
 * `captureToImage` waits for a real window redraw, which Robolectric never performs; composing
 * into a `ComposeView` and drawing it onto a Bitmap goes through real Skia in NATIVE mode. There
 * is no emulator on this host — no /dev/kvm, no binder — so this is the only way to see the UI.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w800dp-h400dp-land-xhdpi")
class HomeScreenshotTest {

    private val outDir = File("build/screenshots").apply { mkdirs() }

    private fun render(name: String, widthPx: Int, heightPx: Int, content: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply { setContent { OrbiterTheme { content() } } }
        activity.setContentView(view)

        repeat(3) {
            ShadowLooper.idleMainLooper()
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(widthPx, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(heightPx, android.view.View.MeasureSpec.EXACTLY),
            )
            view.layout(0, 0, widthPx, heightPx)
        }

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File(outDir, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SCREENSHOT ${file.absolutePath} ${bitmap.width}x${bitmap.height}")
    }

    private fun project(id: String, name: String, ratio: AspectRatio, clips: Int) = Project(
        id = id,
        name = name,
        createdAt = 1_700_000_000_000L,
        updatedAt = 1_700_000_000_000L,
        durationMs = 42_000L,
        aspectRatio = ratio,
        clipCount = clips,
    )

    @Test
    fun `home with projects`() {
        render("home-loaded", 1600, 800) {
            HomeScreen(
                uiState = HomeUiState(
                    isLoading = false,
                    projects = listOf(
                        project("1", "Travel 2026", AspectRatio.RATIO_16_9, 12),
                        project("2", "Birthday", AspectRatio.RATIO_9_16, 34),
                        project("3", "Product demo", AspectRatio.RATIO_1_1, 7),
                        project("4", "Rooftop", AspectRatio.RATIO_4_5, 21),
                    ),
                ),
                onEvent = {},
            )
        }
    }

    @Test
    fun `home with no projects`() {
        render("home-empty", 1600, 800) {
            HomeScreen(uiState = HomeUiState(isLoading = false, projects = emptyList()), onEvent = {})
        }
    }

    @Test
    fun `create project screen`() {
        render("create-project", 1600, 800) {
            CreateProjectScreen(uiState = CreateProjectUiState(), onEvent = {})
        }
    }

    @Test
    fun `the settings screen`() {
        render("settings", 800, 1400) {
            SettingsScreen(
                versionName = "0.9.3",
                projectCount = 4,
                onResetApp = {},
                onBack = {},
            )
        }
    }
}
