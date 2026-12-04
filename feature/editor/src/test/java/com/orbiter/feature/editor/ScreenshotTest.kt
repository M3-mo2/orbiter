package com.orbiter.feature.editor

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.media3.common.util.UnstableApi
import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.EffectType
import com.orbiter.core.model.TransitionType
import com.orbiter.core.ui.theme.OrbiterTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Writes PNGs of the editor so the UI can be looked at rather than described.
 *
 * `captureToImage` does not work here: it waits for a real window redraw, which Robolectric
 * never performs. So the Compose tree is composed into a `ComposeView`, measured and laid out
 * at a phone's landscape size, and drawn onto a Bitmap with `View.draw(Canvas)`. In
 * `GraphicsMode.NATIVE` that goes through real Skia, so the pixels are the real ones.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w800dp-h400dp-land-xhdpi")
class ScreenshotTest {

    private val outDir = File("build/screenshots").apply { mkdirs() }


    private fun render(
        name: String,
        widthPx: Int = 1600,
        heightPx: Int = 800,
        content: @androidx.compose.runtime.Composable () -> Unit,
    ) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val view = ComposeView(activity).apply { setContent { OrbiterTheme { content() } } }
        activity.setContentView(view)

        view.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(widthPx, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(heightPx, android.view.View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, widthPx, heightPx)
        // One composition pass is not enough for a screen with animations and lazy content.
        repeat(3) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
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

    private fun clip(
        id: String,
        style: TimelineStyle,
        startMs: Long = 0L,
        effect: EffectSpec? = null,
        blend: BlendMode = BlendMode.NORMAL,
        transition: TransitionType? = null,
        transitionDurationMs: Long = 0L,
    ) = TimelineBlock(
        id = id,
        startMs = startMs,
        durationMs = 4_000L,
        trimStartMs = 0L,
        trimEndMs = 4_000L,
        sourceDurationMs = 4_000L,
        speed = 1f,
        title = id,
        style = style,
        editable = true,
        sourceUri = "file:///$id.mp4",
        effect = effect,
        blend = blend,
        transition = transition,
        transitionDurationMs = transitionDurationMs,
    )

    @Test
    fun `editor with a project loaded`() {
        val state = EditorUiState(
            isLoading = false,
            projectName = "Travel 2026",
            tracks = listOf(
                TimelineTrack(
                    key = "video",
                    style = TimelineStyle.VIDEO,
                    blocks = listOf(
                        clip("a", TimelineStyle.VIDEO, 0L, effect = EffectSpec(EffectType.BLUR_GAUSSIAN, 0.5f)),
                        clip("b", TimelineStyle.VIDEO, 4_000L, blend = BlendMode.SCREEN, transition = TransitionType.CROSSFADE, transitionDurationMs = 500L),
                        clip("c", TimelineStyle.VIDEO, 8_000L),
                    ),
                ),
                TimelineTrack(
                    key = "audio-1",
                    style = TimelineStyle.AUDIO_MUSIC,
                    blocks = listOf(clip("music", TimelineStyle.AUDIO_MUSIC, 0L)),
                ),
                TimelineTrack(
                    key = "layer",
                    style = TimelineStyle.TEXT,
                    blocks = listOf(clip("title", TimelineStyle.TEXT, 1_000L)),
                ),
            ),
            totalDurationMs = 12_000L,
            compositionDurationMs = 12_000L,
            playheadMs = 5_000L,
            selectedClipId = "b",
        )
        render("editor-loaded", 1600, 800) {
            EditorScreen(
                uiState = state,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
    }

    @Test
    fun `editor when empty`() {
        render("editor-empty", 1600, 800) {
            EditorScreen(
                uiState = EditorUiState(isLoading = false, projectName = "Untitled"),
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
    }

    @Test
    @Config(sdk = [33], qualifiers = "w400dp-h800dp-port-xhdpi")
    fun `editor portrait with a project loaded`() {
        val state = EditorUiState(
            isLoading = false,
            projectName = "Travel 2026",
            tracks = listOf(
                TimelineTrack(
                    key = "video",
                    style = TimelineStyle.VIDEO,
                    blocks = listOf(
                        clip("a", TimelineStyle.VIDEO, 0L, effect = EffectSpec(EffectType.BLUR_GAUSSIAN, 0.5f)),
                        clip("b", TimelineStyle.VIDEO, 4_000L, blend = BlendMode.SCREEN, transition = TransitionType.CROSSFADE, transitionDurationMs = 500L),
                        clip("c", TimelineStyle.VIDEO, 8_000L),
                    ),
                ),
                TimelineTrack(
                    key = "layer",
                    style = TimelineStyle.TEXT,
                    blocks = listOf(clip("title", TimelineStyle.TEXT, 1_000L)),
                ),
            ),
            totalDurationMs = 12_000L,
            compositionDurationMs = 12_000L,
            playheadMs = 5_000L,
            selectedClipId = "b",
        )
        render("editor-portrait", 800, 1600) {
            EditorScreen(
                uiState = state,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
    }

    private fun browserItem(id: String, name: String, kind: MediaKind, durationMs: Long) =
        MediaBrowserItem(
            id = id,
            uri = "content://media/$id",
            displayName = name,
            kind = kind,
            durationMs = durationMs,
            dateAddedMs = 1_700_000_000_000L + id.hashCode(),
        )

    @Test
    fun `media browser with items`() {
        render("browser-loaded", 1600, 800) {
            MediaBrowserScreen(
                allItems = listOf(
                    browserItem("1", "clip-one.mp4", MediaKind.VIDEO, 12_000L),
                    browserItem("2", "clip-two.mp4", MediaKind.VIDEO, 45_000L),
                    browserItem("3", "photo-one.jpg", MediaKind.IMAGE, 0L),
                    browserItem("4", "clip-three.mp4", MediaKind.VIDEO, 7_000L),
                    browserItem("5", "clip-four.mp4", MediaKind.VIDEO, 31_000L),
                ),
                onClose = {},
                // A recorder is supplied so the render shows the Record action, which is what the
                // browser looks like on a device that has a camera app.
                onRecord = {},
                onAdd = {},
            )
        }
    }

    @Test
    fun `media browser on an empty category`() {
        render("browser-empty", 1600, 800) {
            MediaBrowserScreen(
                allItems = emptyList(),
                onClose = {},
                onAdd = {},
            )
        }
    }

    @Test
    @Config(sdk = [33], qualifiers = "w800dp-h400dp-land-xhdpi")
    fun `editor with overlapping video clips on two lanes`() {
        // Three clips at 0-4s, 2-6s and 5-9s: by interval partitioning that is two lanes, with
        // the first and third sharing lane 0. This render is how the lanes are counted.
        val state = EditorUiState(
            isLoading = false,
            projectName = "Two lanes",
            tracks = listOf(
                TimelineTrack(
                    key = "video-0",
                    style = TimelineStyle.VIDEO,
                    blocks = listOf(
                        clip("a", TimelineStyle.VIDEO, 0L),
                        clip("c", TimelineStyle.VIDEO, 5_000L),
                    ),
                ),
                TimelineTrack(
                    key = "video-1",
                    style = TimelineStyle.VIDEO,
                    blocks = listOf(clip("b", TimelineStyle.VIDEO, 2_000L)),
                ),
            ),
            totalDurationMs = 9_000L,
            compositionDurationMs = 9_000L,
            playheadMs = 3_000L,
            selectedClipId = null,
        )
        render("editor-lanes", 1600, 800) {
            EditorScreen(
                uiState = state,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
    }

    @Test
    @Config(sdk = [33], qualifiers = "w800dp-h400dp-land-xhdpi")
    fun `layer popup open`() {
        val state = EditorUiState(
            isLoading = false,
            projectName = "Layer menu",
            tracks = listOf(
                TimelineTrack(
                    key = "video-0",
                    style = TimelineStyle.VIDEO,
                    blocks = listOf(clip("a", TimelineStyle.VIDEO, 0L)),
                ),
            ),
            totalDurationMs = 4_000L,
            compositionDurationMs = 4_000L,
            playheadMs = 1_000L,
        )
        render("layer-popup", 1600, 800) {
            EditorScreen(
                uiState = state,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
                initialTool = EditorTool.LAYER,
            )
        }
    }

    @Test
    @Config(sdk = [33], qualifiers = "w800dp-h400dp-land-xhdpi")
    fun `a selected text layer shows its in place editor`() {
        val text = TimelineBlock(
            id = "title",
            startMs = 1_000L,
            durationMs = 4_000L,
            trimStartMs = 1_000L,
            trimEndMs = 5_000L,
            sourceDurationMs = 5_000L,
            speed = 1f,
            title = "Travel 2026",
            style = TimelineStyle.TEXT,
            editable = true,
            isLayer = true,
            layerText = "Travel 2026",
            layerColorArgb = 0xFFE4BD1E.toInt(),
            layerFontSizeSp = 28f,
        )
        val state = EditorUiState(
            isLoading = false,
            projectName = "Text layer",
            tracks = listOf(
                TimelineTrack(key = "video-0", style = TimelineStyle.VIDEO, blocks = listOf(clip("a", TimelineStyle.VIDEO, 0L))),
                TimelineTrack(key = "layer-title", style = TimelineStyle.TEXT, blocks = listOf(text)),
            ),
            totalDurationMs = 5_000L,
            compositionDurationMs = 5_000L,
            playheadMs = 2_500L,
            selectedClipId = "title",
        )
        render("layer-text-editor", 1600, 800) {
            EditorScreen(
                uiState = state,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
    }

    @Test
    fun `the clip options panel with a clip selected`() {
        val state = EditorUiState(
            isLoading = false,
            projectName = "Clip options",
            tracks = listOf(
                TimelineTrack(
                    key = "video-0",
                    style = TimelineStyle.VIDEO,
                    blocks = listOf(clip("a", TimelineStyle.VIDEO, 0L)),
                ),
            ),
            totalDurationMs = 4_000L,
            compositionDurationMs = 4_000L,
            playheadMs = 1_500L,
            selectedClipId = "a",
        )
        render("clip-options", 1600, 800) {
            EditorScreen(
                uiState = state,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
    }

    @Test
    fun `a transition marker whose width follows its duration`() {
        val a = clip("a", TimelineStyle.VIDEO, 0L, transition = TransitionType.CROSSFADE, transitionDurationMs = 500L)
        val b = clip("b", TimelineStyle.VIDEO, 2_000L)
        val state = EditorUiState(
            isLoading = false,
            projectName = "Transition",
            tracks = listOf(TimelineTrack(key = "video-0", style = TimelineStyle.VIDEO, blocks = listOf(a, b))),
            totalDurationMs = 4_000L,
            compositionDurationMs = 4_000L,
            playheadMs = 1_900L,
            selectedClipId = "a",
        )
        render("transition-marker", 1600, 800) {
            EditorScreen(
                uiState = state,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
    }

    @Test
    fun `the font browser, with its measured rail`() {
        render("font-browser", 1600, 800) {
            FontBrowser(
                selectedFamily = "serif",
                onPick = {},
                onClose = {},
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    @Test
    fun `the full-screen text field, with its measured 105dp box`() {
        render("fullscreen-input", 1600, 800) {
            FullScreenInput(
                initialText = "A long caption typed over the whole screen",
                fontFamily = "serif",
                onConfirm = {},
                onCancel = {},
            )
        }
    }

    @Test
    fun `the clip options panel with the motion row enabled`() {
        val a = clip("a", TimelineStyle.VIDEO, 0L)
        val state = EditorUiState(
            isLoading = false,
            projectName = "Motion",
            tracks = listOf(TimelineTrack(key = "video-0", style = TimelineStyle.VIDEO, blocks = listOf(a))),
            totalDurationMs = 4_000L,
            compositionDurationMs = 4_000L,
            playheadMs = 1_000L,
            selectedClipId = "a",
        )
        render("motion-options", 1600, 800) {
            EditorScreen(
                uiState = state,
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
    }
}
