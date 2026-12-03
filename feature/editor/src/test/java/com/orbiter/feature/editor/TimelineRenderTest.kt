package com.orbiter.feature.editor

import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.media3.common.util.UnstableApi
import com.orbiter.core.model.BlendMode
import com.orbiter.core.model.EffectSpec
import com.orbiter.core.model.EffectType
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws the timeline with every visual feature turned on: an effect badge, a non-normal
 * blend, an audio track with fades and a mute, a transition marker, and a selected clip.
 *
 * The single-surface timeline grew by more than 250 lines across the effects and audio
 * milestones, so the draw path is exercised here rather than trusted. A draw-phase crash
 * fails this test with its stack trace instead of closing the app on a device.
 */
@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w800dp-h400dp-land-xhdpi")
class TimelineRenderTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun block(
        id: String,
        style: TimelineStyle,
        startMs: Long = 0L,
        effect: EffectSpec? = null,
        blend: BlendMode = BlendMode.NORMAL,
        muted: Boolean = false,
        fadeIn: Long = 0L,
        fadeOut: Long = 0L,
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
        volumePercent = 100,
        fadeInMs = fadeIn,
        fadeOutMs = fadeOut,
        isMuted = muted,
        effect = effect,
        blend = blend,
        opacity = 0.8f,
    )

    private fun state(blocks: List<TimelineBlock>): EditorUiState = EditorUiState(
        isLoading = false,
        projectName = "Render",
        tracks = listOf(TimelineTrack(key = "v", style = TimelineStyle.VIDEO, blocks = blocks)),
        totalDurationMs = 8_000L,
        playheadMs = 2_000L,
        selectedClipId = blocks.firstOrNull()?.id,
        canUndo = true,
        canRedo = false,
    )

    @Test
    fun `a plain video track draws`() {
        composeRule.setContent {
            EditorScreen(
                uiState = state(listOf(block("a", TimelineStyle.VIDEO))),
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `an effected, blended, muted clip with fades draws`() {
        composeRule.setContent {
            EditorScreen(
                uiState = state(
                    listOf(
                        block(
                            id = "b",
                            style = TimelineStyle.AUDIO_MUSIC,
                            effect = EffectSpec(type = EffectType.BLUR_GAUSSIAN, intensity = 0.6f),
                            blend = BlendMode.SCREEN,
                            muted = true,
                            fadeIn = 1_000L,
                            fadeOut = 1_500L,
                        ),
                    ),
                ),
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `an empty timeline draws`() {
        composeRule.setContent {
            EditorScreen(
                uiState = EditorUiState(isLoading = false),
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `many blocks across a wide zoom draw`() {
        val many = (0 until 24).map { i ->
            block("c$i", TimelineStyle.VIDEO, startMs = i * 4_000L)
        }
        composeRule.setContent {
            EditorScreen(
                uiState = state(many).copy(pixelsPerSecond = 120f),
                onEvent = {},
                onBack = {},
                onPickMedia = {},
                snackbarHostState = SnackbarHostState(),
            )
        }
        composeRule.waitForIdle()
    }
}
