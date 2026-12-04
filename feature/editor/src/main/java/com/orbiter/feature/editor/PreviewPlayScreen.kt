package com.orbiter.feature.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.common.MediaItem
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.ImageFit
import com.orbiter.core.media.TimelinePlaylistFactory
import com.orbiter.core.ui.theme.KineMasterColors
import kotlinx.coroutines.delay

/**
 * Fullscreen playback of the finished project.
 *
 * The reference calls this `PreviewPlayActivity` and it is a viewer, not an editor: no timeline,
 * no tools, nothing but the video. The chrome fades out after [CHROME_HIDE_MS] of no input and
 * comes back on a tap, because a permanent bar over a video is not what "fullscreen" means.
 *
 * The playlist is built by [TimelinePlaylistFactory], the same function the editor's preview
 * calls, so this screen cannot disagree with the editor about what the project is. It is built
 * once and handed in rather than rebuilt here.
 */
@Composable
fun PreviewPlayScreen(
    items: List<MediaItem>,
    durationMs: Long,
    aspectRatio: AspectRatio,
    imageFit: ImageFit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val player = remember {
        TimelinePlaylistFactory().previewPlayer(
            context = context,
            aspectRatio = aspectRatio,
            imageFit = imageFit,
        )
    }

    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var chromeVisible by remember { mutableStateOf(true) }
    var lastInteraction by remember { mutableLongStateOf(0L) }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    LaunchedEffect(player, items) {
        player.setMediaItems(items)
        player.prepare()
        player.playWhenReady = true
    }

    // The position drives the progress bar, so it has to be read while playing.
    LaunchedEffect(player) {
        while (true) {
            positionMs = player.currentPosition.coerceAtLeast(0L)
            isPlaying = player.isPlaying
            delay(200)
        }
    }

    // Hide the chrome on a timer that restarts on every interaction.
    LaunchedEffect(chromeVisible, lastInteraction) {
        if (!chromeVisible) return@LaunchedEffect
        delay(CHROME_HIDE_MS)
        chromeVisible = false
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                chromeVisible = !chromeVisible
                lastInteraction = System.currentTimeMillis()
            }
            .testTag("previewPlay.surface"),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .aspectRatio(aspectRatio.value),
        ) {
            AndroidView(
                factory = { ctx ->
                    android.view.SurfaceView(ctx).also { view ->
                        player.setVideoSurfaceView(view)
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopStart),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(KineMasterColors.toolbar_background_color)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Close",
                    color = KineMasterColors.km5_w100,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .clickable { onBack() }
                        .testTag("previewPlay.close"),
                )
            }
        }

        AnimatedVisibility(
            visible = chromeVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                PlaybackProgress(
                    positionMs = positionMs,
                    durationMs = durationMs,
                )
                Text(
                    text = "${previewClock(positionMs)} / ${previewClock(durationMs)}",
                    color = KineMasterColors.km5_dg3_w60,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        if (!isPlaying && chromeVisible) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp)
                    .clickable { player.play() }
                    .testTag("previewPlay.play"),
                contentAlignment = Alignment.Center,
            ) {
                PlayGlyph(color = KineMasterColors.km5_w100)
            }
        }
    }
}

@Composable
private fun PlaybackProgress(positionMs: Long, durationMs: Long) {
    val fraction = if (durationMs <= 0L) 0f else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(KineMasterColors.km5_w15)
            .testTag("previewPlay.progress"),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .height(3.dp)
                .background(KineMasterColors.km_red),
        )
    }
}

/** `m:ss`, which is what a phone video player shows and what the reference's own viewer shows. */
internal fun previewClock(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

/** The chrome hides after this long without a tap. */
private const val CHROME_HIDE_MS = 2_000L

/**
 * The route wrapper: it opens the project through the same view model the editor uses, so the
 * playlist it plays is the playlist the editor built. Nothing here rebuilds the timeline.
 */
@Composable
fun PreviewPlayRoute(
    projectId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    LaunchedEffect(projectId) {
        viewModel.open(projectId)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (uiState.isLoading) {
        Box(modifier.fillMaxSize().background(Color.Black))
        return
    }

    PreviewPlayScreen(
        items = uiState.playlist,
        durationMs = uiState.compositionDurationMs,
        aspectRatio = uiState.aspectRatio,
        imageFit = uiState.imageFit,
        onBack = onBack,
        modifier = modifier,
    )
}
