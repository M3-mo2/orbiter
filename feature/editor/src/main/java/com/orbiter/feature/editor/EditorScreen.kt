@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.feature.editor

import android.app.Activity
import android.content.Context
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbiter.core.ui.theme.OrbiterPalette
import androidx.media3.common.C
import androidx.media3.common.Player
import com.orbiter.core.media.ClipAudioInfo
import com.orbiter.core.media.GainAudioProcessor
import com.orbiter.core.media.TimelinePlaylistFactory
import com.orbiter.core.media.fadeMultiplier
import com.orbiter.core.model.Clip
import com.orbiter.feature.editor.timeline.TimelineCanvas
import java.util.Locale

private val TimelineMinHeight = 240.dp

@Composable
fun EditorRoute(
    projectId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    autoOpenMediaPicker: Boolean = false,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    LaunchedEffect(projectId) {
        viewModel.open(projectId)
    }
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onEvent(EditorEvent.SnackbarShown)
    }

    // The manifest declares the config changes that keep the activity alive across a
    // rotation, so the editor follows the device the way the dashboard does. Forcing
    // SCREEN_ORIENTATION_SENSOR_LANDSCAPE from here re-created the activity while the
    // editor was entering - a crash with no message on some devices.

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onEvent(EditorEvent.AddMedia(uri.toString()))
        }
    }

    var autoPickLaunched by rememberSaveable(projectId) { mutableStateOf(false) }
    LaunchedEffect(projectId, autoOpenMediaPicker) {
        if (autoOpenMediaPicker && !autoPickLaunched) {
            autoPickLaunched = true
            mediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
            )
        }
    }

    EditorScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onPickMedia = {
            mediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
            )
        },
        snackbarHostState = snackbarHostState,
        modifier = modifier,
    )
}

@Composable
fun EditorScreen(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    onBack: () -> Unit,
    onPickMedia: () -> Unit,
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    var activeTool by rememberSaveable { mutableStateOf<EditorTool?>(null) }
    var lastTool by remember { mutableStateOf(EditorTool.MEDIA) }
    activeTool?.let { lastTool = it }

    val context = LocalContext.current
    val gainProcessor = remember { GainAudioProcessor() }
    val player = remember {
        TimelinePlaylistFactory().previewPlayer(context, gainProcessor)
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                onEvent(EditorEvent.PlaybackStateChanged(isPlaying))
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    onEvent(EditorEvent.PlaybackEnded)
                }
            }

            override fun onEvents(player: Player, events: Player.Events) {
                val durationMs = player.duration
                if (durationMs != C.TIME_UNSET && durationMs > 0L) {
                    onEvent(EditorEvent.CompositionDuration(durationMs))
                }
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player, uiState.playlist) {
        // A plain ExoPlayer playlist: each item carries its own clipping range, so the
        // trims are already applied and no transform is needed to preview the timeline.
        player.setMediaItems(uiState.playlist)
        player.prepare()
        player.seekTo(uiState.playheadMs)
        applyPreviewVolume(player, gainProcessor, uiState.playheadMs)
    }

    LaunchedEffect(uiState.seekRequest) {
        val request = uiState.seekRequest ?: return@LaunchedEffect
        player.seekTo(request.positionMs)
        applyPreviewVolume(player, gainProcessor, request.positionMs)
    }

    LaunchedEffect(uiState.isPlaying) {
        if (uiState.isPlaying) {
            player.play()
            while (true) {
                val positionMs = player.currentPosition
                applyPreviewVolume(player, gainProcessor, positionMs)
                onEvent(EditorEvent.PlaybackTick(positionMs))
                withFrameNanos { }
            }
        } else {
            player.pause()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbiterPalette.Background),
    ) {
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp),
        )
        Column(modifier = Modifier.fillMaxSize()) {
            if (!uiState.isFullscreen) {
                EditorTopBar(
                    uiState = uiState,
                    onEvent = onEvent,
                    onBack = onBack,
                )
            }
            if (uiState.isLoading) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = OrbiterPalette.Accent)
                }
            } else {
                PreviewSurface(
                    uiState = uiState,
                    onEvent = onEvent,
                    player = player,
                    modifier = if (uiState.isFullscreen) {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(min = 180.dp)
                    },
                )
                TransportRow(
                    uiState = uiState,
                    onEvent = onEvent,
                )
                if (!uiState.isFullscreen) {
                    TimelineCanvas(
                        uiState = uiState,
                        onEvent = onEvent,
                        onOpenTransition = { clipId ->
                            onEvent(EditorEvent.SelectClip(clipId))
                            activeTool = EditorTool.TRANSITION
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .heightIn(min = TimelineMinHeight),
                    )
                }
                // slide_in_bottom.xml / slide_out_bottom.xml: 350 ms, decelerate.
                AnimatedVisibility(
                    visible = !uiState.isFullscreen,
                    enter = slideInVertically(animationSpec = EditorMotion.barIn()) { it } +
                        fadeIn(animationSpec = EditorMotion.fadeInShort()),
                    exit = slideOutVertically(animationSpec = EditorMotion.barOut()) { it } +
                        fadeOut(animationSpec = EditorMotion.fadeOutShort()),
                ) {
                    ToolTray(
                        onTool = { tool ->
                            if (tool == EditorTool.MEDIA) {
                                onPickMedia()
                            } else {
                                activeTool = if (activeTool == tool) null else tool
                                onEvent(EditorEvent.ToolPressed(tool))
                            }
                        },
                    )
                }
            }
        }

        if (!uiState.isLoading && uiState.tracks.all { it.blocks.isEmpty() }) {
            EmptyEditorOffer(
                onPickMedia = onPickMedia,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
            )
        }

        // The tool tray is the bottom bar; a tool's options are a bottom sheet over it.
        // Both use the reference's 350 ms decelerating bottom motion.
        AnimatedVisibility(
            visible = activeTool != null && !uiState.isFullscreen,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 64.dp),
            enter = slideInVertically(animationSpec = EditorMotion.barIn()) { it } +
                fadeIn(animationSpec = EditorMotion.fadeInShort()),
            exit = slideOutVertically(animationSpec = EditorMotion.barOut()) { it } +
                fadeOut(animationSpec = EditorMotion.fadeOutShort()),
        ) {
            ToolOptionsSheet(
                tool = lastTool,
                uiState = uiState,
                onEvent = onEvent,
                onClose = { activeTool = null },
            )
        }
    }
}

@Composable
private fun EmptyEditorOffer(
    onPickMedia: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(OrbiterPalette.Surface)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Add media to start editing",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = OrbiterPalette.OnSurface,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Photos and videos you add appear on the timeline.",
            fontSize = 12.sp,
            color = OrbiterPalette.Muted,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Button(
            onClick = onPickMedia,
            colors = ButtonDefaults.buttonColors(
                containerColor = OrbiterPalette.Accent,
                contentColor = OrbiterPalette.OnAccent,
            ),
        ) {
            Text(text = "Add media")
        }
    }
}

@Composable
private fun ToolOptionsSheet(
    tool: EditorTool,
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    onClose: () -> Unit,
) {
    when (tool) {
        EditorTool.EFFECTS -> EffectsSheet(
            uiState = uiState,
            onEvent = onEvent,
            initialTab = EffectsTab.EFFECT,
            onClose = onClose,
        )

        EditorTool.TRANSITION -> EffectsSheet(
            uiState = uiState,
            onEvent = onEvent,
            initialTab = EffectsTab.TRANSITION,
            onClose = onClose,
        )

        EditorTool.AUDIO,
        EditorTool.VOLUME -> AudioSheet(
            uiState = uiState,
            onEvent = onEvent,
            onClose = onClose,
        )

        else -> Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(OrbiterPalette.Surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolGlyph(tool = tool, tint = OrbiterPalette.Accent)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "${tool.label} options",
                color = OrbiterPalette.OnSurface,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onClose) {
                Text(text = "Done", color = OrbiterPalette.Accent)
            }
        }
    }
}

@Composable
private fun EditorTopBar(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    onBack: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var editedName by rememberSaveable(uiState.projectName) {
        mutableStateOf(uiState.projectName)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(OrbiterPalette.Surface)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack) {
            Text(
                text = "<",
                color = OrbiterPalette.OnSurface,
                fontSize = 22.sp,
            )
        }
        BasicTextField(
            value = editedName,
            onValueChange = { editedName = it },
            singleLine = true,
            textStyle = TextStyle(
                color = OrbiterPalette.OnSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            cursorBrush = SolidColor(OrbiterPalette.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    onEvent(EditorEvent.RenameProject(editedName))
                    focusManager.clearFocus()
                },
            ),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp)
                .onFocusChanged { focusState ->
                    if (!focusState.isFocused && editedName != uiState.projectName) {
                        onEvent(EditorEvent.RenameProject(editedName))
                    }
                },
        )
        TextButton(
            onClick = { onEvent(EditorEvent.Undo) },
            enabled = uiState.canUndo,
        ) {
            Text(text = "\u21B6", fontSize = 20.sp)
        }
        TextButton(
            onClick = { onEvent(EditorEvent.Redo) },
            enabled = uiState.canRedo,
        ) {
            Text(text = "\u21B7", fontSize = 20.sp)
        }
        TextButton(onClick = { onEvent(EditorEvent.Export) }) {
            Text(
                text = "Export",
                color = OrbiterPalette.Accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun PreviewSurface(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    player: Player,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .heightIn(min = 180.dp)
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).also { player.setVideoSurfaceView(it) }
            },
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(OrbiterPalette.Surface.copy(alpha = 0.72f))
                .clickable { onEvent(EditorEvent.TogglePlayPause) },
            contentAlignment = Alignment.Center,
        ) {
            if (uiState.isPlaying) {
                PauseGlyph(color = OrbiterPalette.OnSurface)
            } else {
                PlayGlyph(color = OrbiterPalette.OnSurface)
            }
        }
        Text(
            text = formatTime(uiState.playheadMs),
            color = OrbiterPalette.AccentMuted,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
        )
    }
}

@Composable
private fun TransportRow(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(OrbiterPalette.Surface)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${formatTime(uiState.playheadMs)} / ${formatTime(uiState.totalDurationMs)}",
            color = OrbiterPalette.OnSurface,
            fontSize = 12.sp,
        )
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = { onEvent(EditorEvent.SkipToStart) }) {
            Text(text = "Start", fontSize = 12.sp)
        }
        TextButton(onClick = { onEvent(EditorEvent.TogglePlayPause) }) {
            Text(
                text = if (uiState.isPlaying) "Pause" else "Play",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (uiState.selectedClipId != null) {
            TextButton(onClick = { onEvent(EditorEvent.DeleteClip(uiState.selectedClipId)) }) {
                Text(
                    text = "Delete",
                    color = OrbiterPalette.Error,
                    fontSize = 12.sp,
                )
            }
        }
        TextButton(onClick = { onEvent(EditorEvent.ToggleFullscreen) }) {
            Text(
                text = if (uiState.isFullscreen) "Exit" else "Full",
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun ToolTray(onTool: (EditorTool) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(OrbiterPalette.Surface)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        EditorTool.entries.forEach { tool ->
            ToolButton(tool = tool, onClick = { onTool(tool) })
        }
    }
}

@Composable
private fun ToolButton(tool: EditorTool, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(70.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ToolGlyph(tool = tool, tint = OrbiterPalette.AccentMuted)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = tool.label,
            color = OrbiterPalette.OnSurface,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PlayGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.34f, size.height * 0.2f)
            lineTo(size.width * 0.8f, size.height * 0.5f)
            lineTo(size.width * 0.34f, size.height * 0.8f)
            close()
        }
        drawPath(path, color)
    }
}

@Composable
private fun PauseGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val barWidth = size.width * 0.16f
        drawRect(
            color = color,
            topLeft = Offset(size.width * 0.3f, size.height * 0.22f),
            size = Size(barWidth, size.height * 0.56f),
        )
        drawRect(
            color = color,
            topLeft = Offset(size.width * 0.54f, size.height * 0.22f),
            size = Size(barWidth, size.height * 0.56f),
        )
    }
}

@Composable
private fun ToolGlyph(tool: EditorTool, tint: Color) {
    val density = LocalDensity.current
    Canvas(modifier = Modifier.size(24.dp)) {
        val stroke = Stroke(width = 1.7.dp.toPx())
        val w = size.width
        val h = size.height
        when (tool) {
            EditorTool.MEDIA -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.12f, h * 0.2f),
                    size = Size(w * 0.76f, h * 0.6f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = stroke,
                )
                drawCircle(
                    color = tint,
                    radius = w * 0.08f,
                    center = Offset(w * 0.68f, h * 0.38f),
                )
                val mountain = Path().apply {
                    moveTo(w * 0.18f, h * 0.72f)
                    lineTo(w * 0.4f, h * 0.46f)
                    lineTo(w * 0.55f, h * 0.62f)
                    lineTo(w * 0.66f, h * 0.52f)
                    lineTo(w * 0.82f, h * 0.72f)
                }
                drawPath(mountain, tint, style = stroke)
            }

            EditorTool.LAYER -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.16f, h * 0.24f),
                    size = Size(w * 0.6f, h * 0.4f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.26f, h * 0.4f),
                    size = Size(w * 0.6f, h * 0.4f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
            }

            EditorTool.TEXT -> {
                val paint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = tint.toArgb()
                    textSize = 18.sp.toPx()
                    textAlign = android.graphics.Paint.Align.CENTER
                }
                drawContext.canvas.nativeCanvas.drawText(
                    "T",
                    w / 2f,
                    h * 0.74f,
                    paint,
                )
            }

            EditorTool.AUDIO -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.12f,
                    center = Offset(w * 0.36f, h * 0.68f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.48f, h * 0.68f),
                    end = Offset(w * 0.48f, h * 0.24f),
                    strokeWidth = 1.7.dp.toPx(),
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.48f, h * 0.24f),
                    end = Offset(w * 0.72f, h * 0.32f),
                    strokeWidth = 1.7.dp.toPx(),
                )
            }

            EditorTool.EFFECTS -> {
                val center = Offset(w * 0.5f, h * 0.5f)
                drawLine(tint, Offset(center.x, h * 0.14f), Offset(center.x, h * 0.86f), 1.6.dp.toPx())
                drawLine(tint, Offset(w * 0.14f, center.y), Offset(w * 0.86f, center.y), 1.6.dp.toPx())
                drawLine(tint, Offset(w * 0.26f, h * 0.26f), Offset(w * 0.74f, h * 0.74f), 1.2.dp.toPx())
                drawLine(tint, Offset(w * 0.74f, h * 0.26f), Offset(w * 0.26f, h * 0.74f), 1.2.dp.toPx())
            }

            EditorTool.TRANSITION -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.14f, h * 0.28f),
                    size = Size(w * 0.44f, h * 0.44f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.42f, h * 0.28f),
                    size = Size(w * 0.44f, h * 0.44f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
            }

            EditorTool.SPEED -> {
                drawArc(
                    color = tint,
                    startAngle = 160f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(w * 0.18f, h * 0.3f),
                    size = Size(w * 0.64f, h * 0.64f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.5f, h * 0.58f),
                    end = Offset(w * 0.68f, h * 0.34f),
                    strokeWidth = 1.8.dp.toPx(),
                )
            }

            EditorTool.VOLUME -> {
                val speaker = Path().apply {
                    moveTo(w * 0.16f, h * 0.4f)
                    lineTo(w * 0.32f, h * 0.4f)
                    lineTo(w * 0.48f, h * 0.24f)
                    lineTo(w * 0.48f, h * 0.76f)
                    lineTo(w * 0.32f, h * 0.6f)
                    lineTo(w * 0.16f, h * 0.6f)
                    close()
                }
                drawPath(speaker, tint)
                drawArc(
                    color = tint,
                    startAngle = -50f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(w * 0.4f, h * 0.28f),
                    size = Size(w * 0.42f, h * 0.44f),
                    style = stroke,
                )
            }

            EditorTool.CROP -> {
                drawLine(tint, Offset(w * 0.28f, h * 0.14f), Offset(w * 0.28f, h * 0.72f), 1.7.dp.toPx())
                drawLine(tint, Offset(w * 0.28f, h * 0.72f), Offset(w * 0.86f, h * 0.72f), 1.7.dp.toPx())
                drawLine(tint, Offset(w * 0.14f, h * 0.28f), Offset(w * 0.72f, h * 0.28f), 1.7.dp.toPx())
                drawLine(tint, Offset(w * 0.72f, h * 0.28f), Offset(w * 0.72f, h * 0.86f), 1.7.dp.toPx())
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val safe = ms.coerceAtLeast(0L)
    val minutes = safe / 60_000L
    val seconds = (safe % 60_000L) / 1_000L
    val centis = (safe % 1_000L) / 10L
    return String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
}

/**
 * Base gain goes through the audio processor (Media3 1.5.1 has no per-item volume);
 * the fade envelope is a ramp on the player's master volume from the same tick.
 */
private fun applyPreviewVolume(
    player: Player,
    gainProcessor: GainAudioProcessor,
    positionMs: Long,
) {
    val info = player.currentMediaItem?.localConfiguration?.tag as? ClipAudioInfo
    if (info == null) {
        gainProcessor.gain = 1f
        player.volume = 1f
        return
    }
    gainProcessor.gain =
        info.volumePercent.coerceIn(0, Clip.MAX_VOLUME_PERCENT) / 100f
    player.volume = fadeMultiplier(
        positionMs = positionMs,
        // ExoPlayer reports the position within the current item, so the fade window is
        // local to the clip rather than the project timeline.
        clipStartMs = 0L,
        durationMs = info.durationMs,
        fadeInMs = info.fadeInMs,
        fadeOutMs = info.fadeOutMs,
        isMuted = info.isMuted,
    )
}
