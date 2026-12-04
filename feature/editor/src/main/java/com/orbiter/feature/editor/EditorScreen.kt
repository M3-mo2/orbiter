@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.feature.editor

import android.content.res.Configuration
import android.view.SurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.C
import androidx.media3.common.Player
import com.orbiter.core.media.ClipAudioInfo
import com.orbiter.core.media.GainAudioProcessor
import com.orbiter.core.media.TimelinePlaylistFactory
import com.orbiter.core.media.fadeMultiplier
import com.orbiter.core.model.Clip
import com.orbiter.core.ui.theme.OrbiterPalette
import com.orbiter.core.ui.timeline.TimelineTokens
import com.orbiter.feature.editor.timeline.TimelineCanvas
import java.util.Locale

/**
 * The editor is the reference's stack of separately shown panels: a 16:9 preview, a short
 * 212dp options tray, the 46dp tool bar and the timeline. The tray and the tool bar belong
 * to the same bottom column, so hiding the tray gives its height back to the timeline.
 */
@Composable
fun EditorRoute(
    projectId: String,
    onBack: () -> Unit,
    /** A project just created opens the picker straight away, as the reference does. */
    autoOpenMediaPicker: Boolean = false,
    modifier: Modifier = Modifier,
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

    val context = LocalContext.current

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            viewModel.onEvent(EditorEvent.AddMedia(uri.toString()))
        }
    }

    // Recording: the device's own camera app. The reference ships CamcorderActivity, which needs a
    // camera dependency and a CAMERA permission on a device that may have neither; this hands the
    // job to whatever the phone already has, which is why it works from API 21 upward and needs no
    // permission at all. The app's own parent directory is writable without one, so the clip is
    // recorded straight into a file this app owns.
    val recordTarget = remember { mutableStateOf<android.net.Uri?>(null) }
    val recorder = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val target = recordTarget.value
        recordTarget.value = null
        if (result.resultCode == android.app.Activity.RESULT_OK && target != null) {
            viewModel.onEvent(EditorEvent.AddMedia(target.toString()))
        }
    }

    var pickerOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(autoOpenMediaPicker, uiState.isLoading) {
        if (autoOpenMediaPicker && !uiState.isLoading && !pickerOpened) {
            pickerOpened = true
            mediaPicker.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo),
            )
        }
    }

    EditorScreen(
        onRecord = {
            val intent = recordIntent(context)
            if (intent == null) {
                // The reference's own string: "No camera app was found on this device."
                viewModel.onEvent(ShowMessage("No camera app was found on this device."))
            } else {
                @Suppress("DEPRECATION")
                recordTarget.value = intent.getParcelableExtra(
                    android.provider.MediaStore.EXTRA_OUTPUT,
                )
                recorder.launch(intent)
            }
        },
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
    /** Lets a render test supply items instead of querying the device's MediaStore. */
    mediaBrowserItems: List<MediaBrowserItem>? = null,
    /** Lets a render test open a tool so the panel it drives can be captured. */
    initialTool: EditorTool? = null,
    /**
     * Opens the device's camera app to record a clip. Null hides the affordance — a Record button
     * that cannot record is the defect this project keeps finding, so it is absent rather than
     * inert when the device has no camera app.
     */
    onRecord: (() -> Unit)? = null,
) {
    var activeTool by rememberSaveable { mutableStateOf(initialTool) }
    var handwritingOpen by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val storedBrowserItems by produceState<List<MediaBrowserItem>>(
        initialValue = emptyList(),
        key1 = activeTool,
    ) {
        if (mediaBrowserItems == null && activeTool == EditorTool.MEDIA_BROWSER) {
            value = MediaStoreMedia.query(context)
        }
    }
    val browserItems = mediaBrowserItems ?: storedBrowserItems

    BackHandler(enabled = activeTool == EditorTool.MEDIA_BROWSER) {
        activeTool = null
    }
    val gainProcessor = remember { GainAudioProcessor() }
    val player = remember {
        TimelinePlaylistFactory().previewPlayer(
            context = context,
            gainProcessor = gainProcessor,
            aspectRatio = uiState.aspectRatio,
            imageFit = uiState.imageFit,
        )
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

    val selectedBlock = remember(uiState.selectedClipId, uiState.tracks) {
        uiState.tracks
            .asSequence()
            .flatMap { it.blocks.asSequence() }
            .firstOrNull { it.id == uiState.selectedClipId }
    }
    // The reference always has an options panel: a selected clip fills it with clip rows,
    // and with nothing selected it falls back to the project-level rows. The Layer tool is
    // the exception: it opens its own small popup beside the button instead of the tray.
    val panelVisible = activeTool != EditorTool.MEDIA_BROWSER && activeTool != EditorTool.LAYER
    val closePanel = {
        activeTool = null
        onEvent(EditorEvent.SelectClip(null))
    }
    val timelineAlpha by animateFloatAsState(
        targetValue = if (panelVisible) 0.4f else 1f,
        animationSpec = EditorMotion.fadeInShort(),
        label = "timeline-fade-under-options",
    )

    var previewSurfaceView by remember { mutableStateOf<SurfaceView?>(null) }
    var flashSignal by remember { mutableIntStateOf(0) }
    var wasPlaying by remember { mutableStateOf(false) }

    // A capture writes the frame through PixelCopy and flashes the ShutterView.
    LaunchedEffect(uiState.captureRequest) {
        if (uiState.captureRequest > 0) {
            previewSurfaceView?.let { view ->
                capturePreviewFrameToGallery(context, view) { }
            }
            flashSignal++
        }
    }

    // The reference flashes its ShutterView when playback begins on a transition.
    LaunchedEffect(uiState.isPlaying) {
        if (uiState.isPlaying && !wasPlaying) {
            val startsAtTransition = uiState.tracks.any { track ->
                track.blocks.any { block ->
                    block.transition != null &&
                        uiState.playheadMs >= block.startMs - 50L &&
                        uiState.playheadMs <= block.startMs + 250L
                }
            }
            if (startsAtTransition) flashSignal++
        }
        wasPlaying = uiState.isPlaying
    }

    val selectTool: (EditorTool) -> Unit = { tool ->
        activeTool = if (activeTool == tool) null else tool
        onEvent(EditorEvent.ToolPressed(tool))
    }
    val openTransition: (String) -> Unit = { clipId ->
        onEvent(EditorEvent.SelectClip(clipId))
        activeTool = null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbiterPalette.Background),
    ) {
        // Cropping covers the preview while it is open: it edits the frame the preview shows.
        if (uiState.showCrop) {
            val target = uiState.tracks
                .flatMap { it.blocks }
                .firstOrNull { it.id == uiState.selectedClipId }
            if (target != null) {
                CropOverlay(
                    clip = target,
                    onApply = { left, right, top, bottom ->
                        onEvent(SetClipCrop(target.id, left, right, top, bottom))
                    },
                    onCancel = { onEvent(CloseCrop) },
                )
            }
        }
        // The reference types a text layer on a full screen of its own (fullscreeninput.xml).
        if (uiState.showFullScreenInput) {
            val textLayer = uiState.tracks
                .flatMap { it.blocks }
                .firstOrNull { it.id == uiState.selectedClipId }
            if (textLayer != null) {
                FullScreenInput(
                    initialText = textLayer.layerText,
                    fontFamily = textLayer.layerFontFamily,
                    onConfirm = { text ->
                        onEvent(EditorEvent.SetLayerText(textLayer.id, text))
                        onEvent(CloseFullScreenInput)
                    },
                    onCancel = { onEvent(CloseFullScreenInput) },
                )
            }
        }
        // The reference's FontBrowserActivity is a screen, not a sheet, so it covers the editor.
        if (uiState.showFontBrowser) {
            val textLayer = uiState.tracks
                .flatMap { it.blocks }
                .firstOrNull { it.id == uiState.selectedClipId }
            FontBrowser(
                selectedFamily = textLayer?.layerFontFamily?.ifBlank { null },
                onPick = { family ->
                    textLayer?.let {
                        onEvent(SetLayerFontFamilyAndClose(it.id, family))
                    } ?: onEvent(CloseFontBrowser)
                },
                onClose = { onEvent(CloseFontBrowser) },
                modifier = Modifier.fillMaxSize(),
            )
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp),
        )
        if (uiState.isLoading) {
            Row(modifier = Modifier.fillMaxSize()) {
                ActionBarStrip(
                    uiState = uiState,
                    activeTool = activeTool,
                    onTool = selectTool,
                    onEvent = onEvent,
                    onBack = onBack,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = OrbiterPalette.Accent)
                }
            }
        } else if (uiState.isFullscreen) {
            PreviewSurface(
                uiState = uiState,
                onEvent = onEvent,
                player = player,
                flashSignal = flashSignal,
                selectedBlock = null,
                onSurfaceReady = { previewSurfaceView = it },
                onCapture = { onEvent(EditorEvent.Capture) },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            when (panelPlacement(LocalConfiguration.current.orientation)) {
                PanelPlacement.BELOW -> EditorPortrait(
                    uiState = uiState,
                    activeTool = activeTool,
                    selectedBlock = selectedBlock,
                    panelVisible = panelVisible,
                    timelineAlpha = timelineAlpha,
                    player = player,
                    flashSignal = flashSignal,
                    onEvent = onEvent,
                    onBack = onBack,
                    onPickMedia = onPickMedia,
                    onTool = selectTool,
                    onClosePanel = closePanel,
                    onOpenTransition = openTransition,
                    onSurfaceReady = { previewSurfaceView = it },
                    modifier = Modifier.fillMaxSize(),
                )

                PanelPlacement.RIGHT -> EditorLandscape(
                    uiState = uiState,
                    activeTool = activeTool,
                    selectedBlock = selectedBlock,
                    panelVisible = panelVisible,
                    timelineAlpha = timelineAlpha,
                    player = player,
                    flashSignal = flashSignal,
                    onEvent = onEvent,
                    onBack = onBack,
                    onPickMedia = onPickMedia,
                    onTool = selectTool,
                    onClosePanel = closePanel,
                    onOpenTransition = openTransition,
                    onSurfaceReady = { previewSurfaceView = it },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (activeTool == EditorTool.MEDIA_BROWSER) {
            MediaBrowserScreen(
                allItems = browserItems,
                onClose = { activeTool = null },
                onAdd = { uris ->
                    onEvent(EditorEvent.AddMediaBatch(uris))
                    activeTool = null
                },
                onRecord = onRecord,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (activeTool == EditorTool.LAYER) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.08f))
                    .clickable { activeTool = null },
            ) {
                LayerMenuPopup(
                    onSelect = { item ->
                        when (item) {
                            LayerMenuItem.TEXT -> {
                                onEvent(EditorEvent.AddTextLayer(text = ""))
                                activeTool = null
                            }
                            LayerMenuItem.STICKER -> {
                                onEvent(EditorEvent.AddStickerLayer(shape = "star"))
                                activeTool = null
                            }
                            LayerMenuItem.HANDWRITING -> {
                                activeTool = null
                                handwritingOpen = true
                            }
                            LayerMenuItem.MEDIA,
                            LayerMenuItem.EFFECT -> Unit
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .offset(
                            x = TimelineTokens.actionBarWidth + 6.dp,
                            y = 168.dp,
                        ),
                )
            }
        }
        if (handwritingOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                HandwritingLayerPanel(
                    onEvent = onEvent,
                    onClose = { handwritingOpen = false },
                    modifier = Modifier
                        .width(360.dp)
                        .height(300.dp),
                )
            }
        }
        uiState.exportSheet?.let { sheet ->
            ExportSheet(
                state = sheet,
                onBitrate = { onEvent(EditorEvent.SetExportBitrate(it)) },
                onStart = { onEvent(EditorEvent.StartExport) },
                onCancel = { onEvent(EditorEvent.CancelExport) },
                onDismiss = { onEvent(EditorEvent.DismissExport) },
            )
        }
    }
}

/** Where the reference puts the options panel for a given orientation. */
enum class PanelPlacement {
    BELOW,
    RIGHT;

    companion object {
        val BELOW_PREVIEW: PanelPlacement get() = BELOW
        val RIGHT_OF_PREVIEW: PanelPlacement get() = RIGHT
    }
}

fun panelPlacement(orientation: Int): PanelPlacement =
    if (orientation == Configuration.ORIENTATION_LANDSCAPE) {
        PanelPlacement.RIGHT
    } else {
        PanelPlacement.BELOW
    }

@Composable
internal fun EditorPortrait(
    uiState: EditorUiState,
    activeTool: EditorTool?,
    selectedBlock: TimelineBlock?,
    panelVisible: Boolean,
    timelineAlpha: Float,
    player: Player,
    flashSignal: Int,
    onEvent: (EditorEvent) -> Unit,
    onBack: () -> Unit,
    onPickMedia: () -> Unit,
    onTool: (EditorTool) -> Unit,
    onClosePanel: () -> Unit,
    onOpenTransition: (String) -> Unit,
    onSurfaceReady: (SurfaceView) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxSize()) {
        ActionBarStrip(
            uiState = uiState,
            activeTool = activeTool,
            onTool = onTool,
            onEvent = onEvent,
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            PreviewSurface(
                uiState = uiState,
                onEvent = onEvent,
                player = player,
                flashSignal = flashSignal,
                selectedBlock = selectedBlock,
                onSurfaceReady = onSurfaceReady,
                onCapture = { onEvent(EditorEvent.Capture) },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 160.dp),
            )
            if (selectedBlock?.effect != null) {
                FilterStrengthSlider(block = selectedBlock, onEvent = onEvent)
            }
            AnimatedVisibility(
                visible = panelVisible,
                // option_panel_slide_in.xml translates on X, not Y.
                enter = slideInHorizontally(animationSpec = EditorMotion.panelIn()) { it } +
                    fadeIn(animationSpec = EditorMotion.fadeInShort()),
                exit = slideOutHorizontally(animationSpec = EditorMotion.panelOut()) { it } +
                    fadeOut(animationSpec = EditorMotion.fadeOutShort()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 4.dp),
                ) {
                    EditorOptionsPanel(
                        activeTool = activeTool,
                        selectedBlock = selectedBlock,
                        onEvent = onEvent,
                        onPickMedia = onPickMedia,
                        onClose = onClosePanel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(TimelineTokens.optionHeightPortrait),
                        placement = PanelPlacement.BELOW,
                        aspectRatio = uiState.aspectRatio,
                        playheadMs = uiState.playheadMs,
                    )
                }
            }
            EditorTimeline(
                uiState = uiState,
                onEvent = onEvent,
                onPickMedia = onPickMedia,
                timelineAlpha = timelineAlpha,
                onOpenTransition = onOpenTransition,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 240.dp),
            )
        }
    }
}

@Composable
internal fun EditorLandscape(
    uiState: EditorUiState,
    activeTool: EditorTool?,
    selectedBlock: TimelineBlock?,
    panelVisible: Boolean,
    timelineAlpha: Float,
    player: Player,
    flashSignal: Int,
    onEvent: (EditorEvent) -> Unit,
    onBack: () -> Unit,
    onPickMedia: () -> Unit,
    onTool: (EditorTool) -> Unit,
    onClosePanel: () -> Unit,
    onOpenTransition: (String) -> Unit,
    onSurfaceReady: (SurfaceView) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxSize()) {
        ActionBarStrip(
            uiState = uiState,
            activeTool = activeTool,
            onTool = onTool,
            onEvent = onEvent,
            onBack = onBack,
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    PreviewSurface(
                        uiState = uiState,
                        onEvent = onEvent,
                        player = player,
                        flashSignal = flashSignal,
                        selectedBlock = selectedBlock,
                        onSurfaceReady = onSurfaceReady,
                        onCapture = { onEvent(EditorEvent.Capture) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                    )
                    if (selectedBlock?.effect != null) {
                        FilterStrengthSlider(block = selectedBlock, onEvent = onEvent)
                    }
                }
                val optionsWidth by animateDpAsState(
                    targetValue = if (panelVisible) TimelineTokens.optionWidth else 0.dp,
                    animationSpec = EditorMotion.panelIn(),
                    label = "options-panel-width",
                )
                if (panelVisible || optionsWidth > 0.dp) {
                    EditorOptionsPanel(
                        activeTool = activeTool,
                        selectedBlock = selectedBlock,
                        onEvent = onEvent,
                        onPickMedia = onPickMedia,
                        onClose = onClosePanel,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .width(optionsWidth)
                            .fillMaxHeight(),
                        placement = PanelPlacement.RIGHT,
                        aspectRatio = uiState.aspectRatio,
                        playheadMs = uiState.playheadMs,
                    )
                }
            }
            EditorTimeline(
                uiState = uiState,
                onEvent = onEvent,
                onPickMedia = onPickMedia,
                timelineAlpha = timelineAlpha,
                onOpenTransition = onOpenTransition,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 240.dp),
            )
        }
    }
}

@Composable
private fun EditorTimeline(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    onPickMedia: () -> Unit,
    timelineAlpha: Float,
    onOpenTransition: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .testTag("editor.timeline")
            .graphicsLayer { alpha = timelineAlpha },
    ) {
        if (uiState.tracks.all { it.blocks.isEmpty() }) {
            EmptyEditorOffer(
                onPickMedia = onPickMedia,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        TimelineCanvas(
            uiState = uiState,
            onEvent = onEvent,
            onOpenTransition = onOpenTransition,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun ActionBarStrip(
    uiState: EditorUiState,
    activeTool: EditorTool?,
    onTool: (EditorTool) -> Unit,
    onEvent: (EditorEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(TimelineTokens.actionBarWidth)
            .fillMaxHeight()
            .background(TimelineTokens.actionBarBg)
            .verticalScroll(rememberScrollState())
            .testTag("editor.actionBar"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EditorProjectActions(
            uiState = uiState,
            onEvent = onEvent,
            onBack = onBack,
        )
        EditorBarDivider()
        EditorTool.entries.forEachIndexed { index, tool ->
            if (index > 0) EditorBarDivider()
            ActionBarTool(
                tool = tool,
                selected = activeTool == tool,
                onClick = { onTool(tool) },
            )
        }
    }
}

@Composable
private fun EditorProjectActions(
    uiState: EditorUiState,
    onEvent: (EditorEvent) -> Unit,
    onBack: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var editedName by rememberSaveable(uiState.projectName) {
        mutableStateOf(uiState.projectName)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 3.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CompactActionButton(
            label = "<",
            onClick = onBack,
            modifier = Modifier.testTag("editor.back"),
        )
        BasicTextField(
            value = editedName,
            onValueChange = { editedName = it },
            singleLine = true,
            textStyle = TextStyle(
                color = OrbiterPalette.OnSurface,
                fontSize = 8.sp,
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
                .fillMaxWidth()
                .height(22.dp)
                .padding(horizontal = 2.dp)
                .onFocusChanged { focusState ->
                    if (!focusState.isFocused && editedName != uiState.projectName) {
                        onEvent(EditorEvent.RenameProject(editedName))
                    }
                }
                .testTag("editor.projectName"),
        )
        Row(modifier = Modifier.fillMaxWidth()) {
            CompactActionButton(
                label = "\u21B6",
                enabled = uiState.canUndo,
                onClick = { onEvent(EditorEvent.Undo) },
                modifier = Modifier.weight(1f),
            )
            CompactActionButton(
                label = "\u21B7",
                enabled = uiState.canRedo,
                onClick = { onEvent(EditorEvent.Redo) },
                modifier = Modifier.weight(1f),
            )
        }
        CompactActionButton(
            label = "Export",
            enabled = true,
            onClick = { onEvent(EditorEvent.Export) },
        )
    }
}

@Composable
private fun CompactActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .height(22.dp)
            .clip(RoundedCornerShape(3.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (enabled) OrbiterPalette.OnSurface else OrbiterPalette.Muted,
            fontSize = 8.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EditorBarDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(OrbiterPalette.Surface),
    )
}

@Composable
private fun ActionBarTool(
    tool: EditorTool,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("editor.tool")
            .background(
                if (selected) OrbiterPalette.Selected else Color.Transparent,
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ToolGlyph(
            tool = tool,
            tint = if (selected) OrbiterPalette.Accent else OrbiterPalette.OnSurface,
            modifier = Modifier.size(24.dp),
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tool.label,
            color = if (selected) OrbiterPalette.Accent else OrbiterPalette.OnSurface,
            fontSize = 8.sp,
            lineHeight = 9.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun EditorToolRow(
    activeTool: EditorTool?,
    onTool: (EditorTool) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .background(OrbiterPalette.Surface)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditorTool.entries.forEach { tool ->
            ToolButton(
                tool = tool,
                selected = activeTool == tool,
                onClick = { onTool(tool) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun ToolButton(
    tool: EditorTool,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .testTag("editor.tool")
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) OrbiterPalette.Selected else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ToolGlyph(
            tool = tool,
            tint = if (selected) OrbiterPalette.Accent else OrbiterPalette.AccentMuted,
        )
        Spacer(modifier = Modifier.height(1.dp))
        Text(
            text = tool.label,
            color = if (selected) OrbiterPalette.Accent else OrbiterPalette.OnSurface,
            fontSize = 11.sp,
            lineHeight = 11.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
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
    flashSignal: Int,
    selectedBlock: TimelineBlock?,
    onSurfaceReady: (SurfaceView) -> Unit,
    onCapture: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(
        modifier = modifier
            .testTag("editor.preview")
            .padding(
                horizontal = if (uiState.isFullscreen) 0.dp else 12.dp,
                vertical = if (uiState.isFullscreen) 0.dp else 8.dp,
            )
            .animateContentSize(tween(PreviewChromeTokens.previewBoundsMs))
            .clip(RoundedCornerShape(8.dp))
            .background(EditorStructureTokens.previewBackground),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                val ratio = uiState.aspectRatio.value.coerceAtLeast(0.01f)
                val width = when {
                    maxHeight.value <= 0f -> maxWidth
                    maxWidth.value / maxHeight.value > ratio -> maxHeight * ratio
                    else -> maxWidth
                }
                val height = width / ratio
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .width(width)
                        .height(height)
                        .testTag("editor.previewFrame"),
                ) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceView(ctx).also { view ->
                                player.setVideoSurfaceView(view)
                                onSurfaceReady(view)
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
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
                    PreviewWatermark(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp),
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.34f))
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { onEvent(EditorEvent.SkipToStart) }) {
                            Text(text = "|<", color = OrbiterPalette.OnSurface, fontSize = 13.sp)
                        }
                        TextButton(onClick = { onEvent(EditorEvent.TogglePlayPause) }) {
                            Text(
                                text = if (uiState.isPlaying) "Pause" else "Play",
                                color = OrbiterPalette.OnSurface,
                                fontSize = 13.sp,
                            )
                        }
                        TextButton(
                            onClick = onCapture,
                            modifier = Modifier.testTag("editor.capture"),
                        ) {
                            Text(
                                text = "Capture",
                                color = OrbiterPalette.OnSurface,
                                fontSize = 13.sp,
                            )
                        }
                        Text(
                            text = "${formatTime(uiState.playheadMs)} / " +
                                formatTime(uiState.compositionDurationMs),
                            color = OrbiterPalette.AccentMuted,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
            if (selectedBlock != null) {
                DurationSpinner(
                    block = selectedBlock,
                    onDurationChange = { durationMs ->
                        onEvent(EditorEvent.SetClipDuration(selectedBlock.id, durationMs))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        PreviewExpandButton(
            isFullscreen = uiState.isFullscreen,
            onClick = { onEvent(EditorEvent.ToggleFullscreen) },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
        )
        ShutterOverlay(
            flashSignal = flashSignal,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
internal fun PlayGlyph(color: Color) {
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
private fun ToolGlyph(tool: EditorTool, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(24.dp)) {
        val stroke = Stroke(width = 1.5.dp.toPx())
        val w = size.width
        val h = size.height
        when (tool) {
            EditorTool.MEDIA_BROWSER -> {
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
                    strokeWidth = 1.5.dp.toPx(),
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.48f, h * 0.24f),
                    end = Offset(w * 0.72f, h * 0.32f),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }

            EditorTool.REC -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.36f, h * 0.12f),
                    size = Size(w * 0.28f, h * 0.42f),
                    cornerRadius = CornerRadius(w * 0.14f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.26f, h * 0.3f),
                    size = Size(w * 0.48f, h * 0.36f),
                    style = stroke,
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.5f, h * 0.68f),
                    end = Offset(w * 0.5f, h * 0.84f),
                    strokeWidth = 1.5.dp.toPx(),
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.34f, h * 0.86f),
                    end = Offset(w * 0.66f, h * 0.86f),
                    strokeWidth = 1.5.dp.toPx(),
                )
            }

            EditorTool.CAMCORDER -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.1f, h * 0.32f),
                    size = Size(w * 0.54f, h * 0.4f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
                val lens = Path().apply {
                    moveTo(w * 0.64f, h * 0.38f)
                    lineTo(w * 0.9f, h * 0.26f)
                    lineTo(w * 0.9f, h * 0.74f)
                    lineTo(w * 0.64f, h * 0.62f)
                    close()
                }
                drawPath(lens, tint, style = stroke)
            }

            EditorTool.CAMERA -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.1f, h * 0.3f),
                    size = Size(w * 0.8f, h * 0.46f),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.36f, h * 0.18f),
                    size = Size(w * 0.28f, h * 0.12f),
                    cornerRadius = CornerRadius(1.dp.toPx()),
                    style = stroke,
                )
                drawCircle(
                    color = tint,
                    radius = w * 0.16f,
                    center = Offset(w * 0.5f, h * 0.53f),
                    style = stroke,
                )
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

/** Shown when a project has no clips yet: an invitation, not a blank timeline. */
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

/**
 * The camera app's capture intent, aimed at a file this app owns.
 *
 * `FileProvider` is not needed: the target lives under `getExternalFilesDir`, which the app can
 * write and the camera app can write to through the grant in the intent. Returns null when the
 * device has no camera app, which is the case the reference has a string for
 * (`camera_no_photo_app` = "No camera app was found on this device.").
 */
internal fun recordIntent(context: android.content.Context): android.content.Intent? {
    val directory = context.getExternalFilesDir("recordings") ?: context.filesDir
    directory.mkdirs()
    val file = java.io.File(directory, "record-${System.currentTimeMillis()}.mp4")
    val intent = android.content.Intent(android.provider.MediaStore.ACTION_VIDEO_CAPTURE).apply {
        putExtra(android.provider.MediaStore.EXTRA_OUTPUT, android.net.Uri.fromFile(file))
        putExtra(android.provider.MediaStore.EXTRA_VIDEO_QUALITY, 1)
    }
    return if (intent.resolveActivity(context.packageManager) != null) intent else null
}
