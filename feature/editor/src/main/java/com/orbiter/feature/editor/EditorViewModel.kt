@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.feature.editor

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.domain.usecase.AddClip
import com.orbiter.core.domain.usecase.AddLayer
import com.orbiter.core.domain.usecase.DeleteClip
import com.orbiter.core.domain.usecase.SplitClip
import com.orbiter.core.media.ExportState
import com.orbiter.core.media.MediaDurationReader
import com.orbiter.core.media.ProjectExporter
import com.orbiter.core.media.TimelinePlaylistFactory
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Layer
import com.orbiter.core.model.LayerKind
import com.orbiter.core.model.Project
import com.orbiter.core.model.ImageFit
import com.orbiter.core.model.ProjectGraph
import com.orbiter.core.model.TransitionDurationResult
import com.orbiter.core.model.TransitionSpec
import com.orbiter.core.model.TransitionType
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val repository: ProjectRepository,
    private val savedStateHandle: SavedStateHandle,
    @ApplicationContext appContext: Context,
) : ViewModel() {
    private val addClip = AddClip(repository)
    private val addLayer = AddLayer(repository)
    private val deleteClip = DeleteClip(repository)
    private val splitClip = SplitClip(repository)
    private val playlistFactory = TimelinePlaylistFactory(appContext)
    private val durationReader = MediaDurationReader(appContext)
    private val exporter = ProjectExporter(appContext)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var projectId: String? = null
    private var observeJob: Job? = null
    private var playlistJob: Job? = null
    private var playlistGeneration = 0L
    private var seekGeneration = 0L
    private var resumeAfterScrub = false
    private var scrollGeneration = 0L
    private var currentClips: List<Clip> = emptyList()
    private var currentLayers: List<Layer> = emptyList()
    private var currentAspectRatio: AspectRatio = AspectRatio.RATIO_16_9
    private var currentImageFit: ImageFit = ImageFit.FIT
    private var exportJob: Job? = null
    private val clipOptionOverrides = mutableMapOf<String, ClipOptionOverride>()

    private val undoStack = ArrayDeque<EditorSnapshot>()
    private val redoStack = ArrayDeque<EditorSnapshot>()

    fun open(projectId: String) {
        if (this.projectId == projectId) return
        // A configuration change keeps this ViewModel, but a process death does not.
        // Restore the editor viewport from SavedStateHandle when reopening the same project.
        val restoring = savedStateHandle.get<String>(KEY_PROJECT_ID) == projectId
        this.projectId = projectId
        undoStack.clear()
        redoStack.clear()
        exporter.cancel()
        exportJob = null
        currentClips = emptyList()
        currentLayers = emptyList()
        clipOptionOverrides.clear()
        playlistJob?.cancel()
        playlistGeneration++
        seekGeneration = 0L
        resumeAfterScrub = false
        updateState {
            it.copy(
                projectId = projectId,
                isLoading = true,
                tracks = emptyList(),
                totalDurationMs = 0L,
                compositionDurationMs = 0L,
                playlist = emptyList(),
                playheadMs = if (restoring) {
                    savedStateHandle.get<Long>(KEY_PLAYHEAD_MS) ?: 0L
                } else {
                    0L
                },
                selectedClipId = if (restoring) {
                    savedStateHandle.get<String>(KEY_SELECTED_CLIP_ID)
                } else {
                    null
                },
                pixelsPerSecond = if (restoring) {
                    (savedStateHandle.get<Float>(KEY_PIXELS_PER_SECOND)
                        ?: EditorUiState.DEFAULT_PIXELS_PER_SECOND).coerceIn(
                        EditorUiState.MIN_PIXELS_PER_SECOND,
                        EditorUiState.MAX_PIXELS_PER_SECOND,
                    )
                } else {
                    it.pixelsPerSecond
                },
                scrollRequest = null,
                seekRequest = null,
                snackbarMessage = null,
                canUndo = false,
                canRedo = false,
                exportSheet = null,
            )
        }
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            repository.observeProjectGraph(projectId).collect { graph ->
                if (graph != null) {
                    applyGraph(graph)
                } else {
                    updateState { it.copy(isLoading = false) }
                }
            }
        }
    }

    private fun applyGraph(graph: ProjectGraph) {
        currentClips = graph.clips
        currentLayers = graph.layers
        currentAspectRatio = graph.project.aspectRatio
        currentImageFit = graph.project.imageFit
        clipOptionOverrides.keys.retainAll(graph.clips.mapTo(mutableSetOf()) { it.id })
        val tracks = graph.clips.toTimelineTracks(graph.layers)
            .map { track ->
                track.copy(
                    blocks = track.blocks.map { block ->
                        block.withOverride(clipOptionOverrides[block.id])
                    },
                )
            }
        val total = timelineEnd(graph.clips, graph.layers, graph.project)
        val current = _uiState.value
        val selection = current.selectedClipId?.takeIf { id ->
            graph.clips.any { it.id == id } || graph.layers.any { it.id == id }
        }
        updateState {
            it.copy(
                projectName = graph.project.name,
                isLoading = false,
                tracks = tracks,
                totalDurationMs = total,
                playheadMs = current.playheadMs.coerceIn(0L, total),
                selectedClipId = selection,
                aspectRatio = graph.project.aspectRatio,
            imageFit = graph.project.imageFit,
            )
        }
        updateHistoryFlags()
        rebuildPlaylist(graph.clips)
    }

    private fun rebuildPlaylist(clips: List<Clip>) {
        val generation = ++playlistGeneration
        playlistJob?.cancel()
        playlistJob = viewModelScope.launch {
            val result = withContext(Dispatchers.Default) {
                playlistFactory.buildPlaylist(clips)
            }
            if (generation != playlistGeneration) return@launch
            val message = result.problems
                .takeIf { it.isNotEmpty() }
                ?.joinToString(separator = "\n")
            updateState {
                it.copy(
                    playlist = result.items,
                    compositionDurationMs = result.durationMs,
                    snackbarMessage = message ?: it.snackbarMessage,
                    playheadMs = it.playheadMs.coerceIn(
                        0L,
                        result.durationMs.coerceAtLeast(0L),
                    ),
                )
            }
        }
    }

    fun onEvent(event: EditorEvent) {
        when (event) {
            is EditorEvent.RenameProject -> renameProject(event.name)
            EditorEvent.Undo -> undo()
            EditorEvent.Redo -> redo()
            EditorEvent.Export -> openExportSheet()
            is EditorEvent.SetExportBitrate -> setExportBitrate(event.bitrate)
            EditorEvent.StartExport -> startExport()
            EditorEvent.CancelExport -> cancelExport()
            EditorEvent.DismissExport -> dismissExport()
            EditorEvent.TogglePlayPause -> togglePlayPause()

            EditorEvent.Capture -> updateState {
                it.copy(captureRequest = it.captureRequest + 1)
            }

            EditorEvent.SkipToStart -> updateState {
                it.copy(
                    isPlaying = false,
                    playheadMs = 0L,
                    seekRequest = PlayerSeekRequest(++seekGeneration, 0L),
                )
            }

            EditorEvent.ToggleFullscreen -> updateState {
                it.copy(isFullscreen = !it.isFullscreen)
            }

            EditorEvent.BeginScrub -> beginScrub()
            EditorEvent.EndScrub -> endScrub()
            EditorEvent.SplitAtPlayhead -> splitAtPlayhead()
            EditorEvent.SnackbarShown -> updateState { it.copy(snackbarMessage = null) }
            is ShowMessage -> updateState { it.copy(snackbarMessage = event.text) }
            is EditorEvent.Seek -> seek(event.ms, event.snapWindowMs)
            is EditorEvent.PlaybackTick -> playbackTick(event.positionMs)
            is EditorEvent.PlaybackStateChanged -> updateState {
                it.copy(isPlaying = event.isPlaying)
            }
            is EditorEvent.CompositionDuration -> updateState {
                it.copy(compositionDurationMs = event.durationMs.coerceAtLeast(0L))
            }
            EditorEvent.PlaybackEnded -> updateState { it.copy(isPlaying = false) }
            is EditorEvent.SelectClip -> updateState {
                it.copy(selectedClipId = event.clipId)
            }

            is EditorEvent.AddMedia -> addMedia(event.uri)
            is EditorEvent.AddMediaBatch -> addMediaBatch(event.uris)
            is EditorEvent.AddTextLayer -> addTextLayer(event)
            is EditorEvent.AddStickerLayer -> addStickerLayer(event)
            is EditorEvent.AddHandwritingLayer -> addHandwritingLayer(event)
            is EditorEvent.AddImageLayer -> addImageLayer(event)
            is EditorEvent.SetLayerText -> setLayerText(event)
            is EditorEvent.SetLayerColor -> setLayerColor(event)
            is SetLayerFontSize -> setLayerFontSize(event)
            is SetLayerFontFamily -> setLayerFontFamily(event)
            OpenFontBrowser -> updateState { it.copy(showFontBrowser = true) }
            OpenFullScreenInput -> updateState { it.copy(showFullScreenInput = true) }
            OpenCrop -> updateState { it.copy(showCrop = true) }
            CloseCrop -> updateState { it.copy(showCrop = false) }
            is SetLayerMotion -> setLayerMotion(event)
            is SetClipCrop -> {
                setClipCrop(event)
                updateState { it.copy(showCrop = false) }
            }
            CloseFullScreenInput -> updateState { it.copy(showFullScreenInput = false) }
            CloseFontBrowser -> updateState { it.copy(showFontBrowser = false) }
            is SetLayerFontFamilyAndClose -> {
                setLayerFontFamily(SetLayerFontFamily(event.layerId, event.family))
                updateState { it.copy(showFontBrowser = false) }
            }
            is ApplyTextStyleToAll -> applyTextStyleToAll(event.sourceLayerId)
            is EditorEvent.SetLayerDuration -> setLayerDuration(event)
            is EditorEvent.DeleteLayer -> deleteLayer(event.layerId)
            is EditorEvent.TrimClip -> trimClip(event)
            is EditorEvent.MoveClip -> moveClip(event)
            is EditorEvent.MoveLayer -> moveLayer(event)
            is EditorEvent.MoveClipLayer -> moveClipLayer(event)
            is EditorEvent.MoveLayerStack -> moveLayerStack(event)
            is EditorEvent.DeleteClip -> deleteSelectedClip()
            is EditorEvent.ApplyClipEffect -> applyClipEffect(event)
            is EditorEvent.SetClipBlend -> setClipBlend(event)
            is EditorEvent.SetClipOpacity -> setClipOpacity(event)
            is EditorEvent.SetClipSpeed -> setClipSpeed(event)
            is EditorEvent.SetClipDuration -> setClipDuration(event)
            is EditorEvent.SetClipVolume -> setClipVolume(event)
            is EditorEvent.SetClipFadeIn -> setClipFadeIn(event)
            is EditorEvent.SetClipFadeOut -> setClipFadeOut(event)
            is EditorEvent.SetClipMuted -> setClipMuted(event)
            is EditorEvent.SetClipTransitionDuration -> setClipTransitionDuration(event)
            is EditorEvent.ApplyTransition -> applyTransition(event)
            is EditorEvent.SetAspectRatio -> setAspectRatio(event.aspectRatio)
            is EditorEvent.RotateClip -> rotateClip(event)
            is EditorEvent.FlipClip -> flipClip(event)
            is EditorEvent.SetClipColor -> setClipColor(event)
            is EditorEvent.SetClipTint -> setClipTint(event)
            is EditorEvent.Zoom -> updateState {
                it.copy(
                    pixelsPerSecond = event.pixelsPerSecond.coerceIn(
                        EditorUiState.MIN_PIXELS_PER_SECOND,
                        EditorUiState.MAX_PIXELS_PER_SECOND,
                    ),
                )
            }

            is EditorEvent.ToolPressed -> Unit
        }
    }

    private fun renameProject(name: String) {
        val id = projectId ?: return
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            val project = repository.getProject(id) ?: return@launch
            if (project.name != trimmed) {
                repository.updateProject(project.copy(name = trimmed))
            }
        }
    }

    private fun openExportSheet() {
        if (_uiState.value.exportSheet is ExportSheetState.Running) return
        val clips = currentClips
        val bitrate = (_uiState.value.exportSheet as? ExportSheetState.Configure)
            ?.bitrate
            ?: ExportBitrate.HIGH
        updateState {
            it.copy(
                exportSheet = ExportSheetState.Configure(
                    bitrate = bitrate,
                    estimatedSizeMb = estimateExportSizeMb(clips, bitrate),
                    isEmpty = clips.isEmpty(),
                ),
            )
        }
    }

    private fun setExportBitrate(bitrate: ExportBitrate) {
        val current = _uiState.value.exportSheet as? ExportSheetState.Configure ?: return
        updateState {
            it.copy(
                exportSheet = current.copy(
                    bitrate = bitrate,
                    estimatedSizeMb = estimateExportSizeMb(currentClips, bitrate),
                ),
            )
        }
    }

    private fun startExport() {
        val configure = _uiState.value.exportSheet as? ExportSheetState.Configure ?: return
        if (configure.isEmpty) return
        if (exportJob?.isActive == true) return
        val clips = currentClips
        if (clips.isEmpty()) {
            updateState {
                it.copy(exportSheet = configure.copy(isEmpty = true, estimatedSizeMb = 0.0))
            }
            return
        }
        updateState { it.copy(exportSheet = ExportSheetState.Running(0f)) }
        exportJob = viewModelScope.launch {
            exporter.export(clips, currentLayers, currentAspectRatio, currentImageFit) { exportState ->
                when (exportState) {
                    is ExportState.Progress -> updateExportRunning(exportState.fraction)
                    is ExportState.Done -> updateState { current ->
                        if (current.exportSheet is ExportSheetState.Running) {
                            current.copy(
                                exportSheet = ExportSheetState.Succeeded(exportState.uri),
                            )
                        } else {
                            current
                        }
                    }

                    is ExportState.Failed -> updateState { current ->
                        if (current.exportSheet is ExportSheetState.Running) {
                            current.copy(
                                exportSheet = ExportSheetState.Failed(exportState.reason),
                            )
                        } else {
                            current
                        }
                    }
                }
            }
        }
    }

    private fun updateExportRunning(fraction: Float) {
        updateState { current ->
            if (current.exportSheet is ExportSheetState.Running) {
                current.copy(
                    exportSheet = ExportSheetState.Running(fraction.coerceIn(0f, 1f)),
                )
            } else {
                current
            }
        }
    }

    private fun cancelExport() {
        updateState { it.copy(exportSheet = null) }
        exporter.cancel()
    }

    private fun dismissExport() {
        if (_uiState.value.exportSheet is ExportSheetState.Running) return
        updateState { it.copy(exportSheet = null) }
    }

    private fun estimateExportSizeMb(
        clips: List<Clip>,
        bitrate: ExportBitrate,
    ): Double {
        val totalMs = clips.sumOf { it.timelineDurationMs.coerceAtLeast(0L) }
        val mbps = when (bitrate) {
            ExportBitrate.HIGH -> HIGH_BITRATE_MBPS
            ExportBitrate.LOW -> LOW_BITRATE_MBPS
        }
        return (totalMs / 1_000.0) * mbps / 8.0
    }

    private fun togglePlayPause() {
        val state = _uiState.value
        if (!state.isPlaying) {
            val duration = effectiveDuration(state)
            if (duration > 0L && state.playheadMs >= duration - 1L) {
                updateState {
                    it.copy(
                        playheadMs = 0L,
                        seekRequest = PlayerSeekRequest(++seekGeneration, 0L),
                    )
                }
            }
        }
        updateState { it.copy(isPlaying = !it.isPlaying) }
    }

    private fun beginScrub() {
        val state = _uiState.value
        resumeAfterScrub = state.isPlaying
        if (state.isPlaying) {
            updateState { it.copy(isPlaying = false) }
        }
    }

    private fun endScrub() {
        if (resumeAfterScrub) {
            updateState { it.copy(isPlaying = true) }
        }
        resumeAfterScrub = false
    }

    private fun playbackTick(positionMs: Long) {
        val state = _uiState.value
        if (!state.isPlaying) return
        val total = effectiveDuration(state)
        updateState { it.copy(playheadMs = positionMs.coerceIn(0L, total)) }
    }

    private fun seek(rawMs: Long, snapWindowMs: Long) {
        val state = _uiState.value
        val total = effectiveDuration(state)
        val clamped = rawMs.coerceIn(0L, total)
        val edges = buildList {
            add(0L)
            add(total)
            state.tracks.forEach { track ->
                track.blocks.forEach { block ->
                    add(block.startMs)
                    add(block.startMs + block.durationMs)
                }
            }
        }
        val nearest = edges.minByOrNull { kotlin.math.abs(it - clamped) }
        val snapped = if (
            snapWindowMs > 0L &&
            nearest != null &&
            kotlin.math.abs(nearest - clamped) <= snapWindowMs
        ) {
            nearest
        } else {
            clamped
        }
        val position = snapped.coerceIn(0L, total)
        updateState {
            it.copy(
                playheadMs = position,
                seekRequest = PlayerSeekRequest(++seekGeneration, position),
            )
        }
    }

    private fun effectiveDuration(state: EditorUiState): Long =
        state.compositionDurationMs.takeIf { it > 0L } ?: state.totalDurationMs

    private fun splitAtPlayhead() {
        val id = projectId ?: return
        viewModelScope.launch {
            val state = _uiState.value
            val atMs = state.playheadMs
            val clips = repository.getClips(id)
            val target = state.selectedClipId
                ?.let { selected -> clips.firstOrNull { it.id == selected } }
                ?: clips
                    .filter { clip ->
                        clip.trackIndex <= 0 &&
                            atMs > clip.startMs &&
                            atMs < clip.startMs + clip.timelineDurationMs
                    }
                    .minByOrNull { it.trackIndex }
                ?: return@launch
            if (atMs <= target.startMs || atMs >= target.startMs + target.timelineDurationMs) {
                return@launch
            }
            pushUndo()
            val halves = splitClip(target.id, atMs)
            if (halves.size < 2) {
                undoStack.removeLastOrNull()
                updateHistoryFlags()
                return@launch
            }
            updateState { it.copy(selectedClipId = halves[0].id) }
            recomputeProject(id)
            updateHistoryFlags()
        }
    }

    private fun addMedia(uri: String) {
        val id = projectId ?: return
        viewModelScope.launch {
            val atMs = _uiState.value.playheadMs
            val sourceDurationMs = withContext(Dispatchers.IO) {
                durationReader.readDurationMs(uri)
            }
            pushUndo()
            val clip = addClip(id, uri, atMs, sourceDurationMs) ?: return@launch
            val generation = ++scrollGeneration
            updateState {
                it.copy(
                    selectedClipId = clip.id,
                    scrollRequest = TimelineScrollRequest(generation, clip.startMs),
                )
            }
            updateHistoryFlags()
        }
    }

    /**
     * The browser's Add action: every chosen item starts where the previous one ends,
     * beginning at the playhead. The whole batch is one snapshot, so one Undo removes it.
     */
    private fun addMediaBatch(uris: List<String>) {
        val id = projectId ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val startMs = _uiState.value.playheadMs
            var cursorMs = startMs
            pushUndo()
            var inserted = 0
            var firstClipId: String? = null
            var lastClipId: String? = null
            uris.forEach { uri ->
                val sourceDurationMs = withContext(Dispatchers.IO) {
                    durationReader.readDurationMs(uri)
                }
                val clip = addClip(id, uri, cursorMs, sourceDurationMs) ?: return@forEach
                cursorMs = clip.startMs + clip.timelineDurationMs
                if (firstClipId == null) firstClipId = clip.id
                lastClipId = clip.id
                inserted++
            }
            if (inserted == 0) {
                undoStack.removeLastOrNull()
                updateHistoryFlags()
                return@launch
            }
            val generation = ++scrollGeneration
            updateState {
                it.copy(
                    selectedClipId = lastClipId ?: firstClipId,
                    scrollRequest = TimelineScrollRequest(generation, startMs),
                )
            }
            updateHistoryFlags()
        }
    }

    private fun addTextLayer(event: EditorEvent.AddTextLayer) {
        addNewLayer {
            addLayer(
                projectId = it,
                kind = LayerKind.TEXT,
                atMs = _uiState.value.playheadMs,
                text = event.text,
                colorArgb = event.colorArgb,
                fontSizeSp = event.fontSizeSp.coerceAtLeast(MIN_FONT_SIZE_SP),
            )
        }
    }

    private fun addStickerLayer(event: EditorEvent.AddStickerLayer) {
        addNewLayer {
            addLayer(
                projectId = it,
                kind = LayerKind.STICKER,
                atMs = _uiState.value.playheadMs,
                colorArgb = event.colorArgb,
                stickerShape = event.shape,
            )
        }
    }

    private fun addHandwritingLayer(event: EditorEvent.AddHandwritingLayer) {
        addNewLayer {
            addLayer(
                projectId = it,
                kind = LayerKind.HANDWRITING,
                atMs = _uiState.value.playheadMs,
                contentUri = event.contentUri,
            )
        }
    }

    private fun addImageLayer(event: EditorEvent.AddImageLayer) {
        addNewLayer {
            addLayer(
                projectId = it,
                kind = LayerKind.IMAGE,
                atMs = _uiState.value.playheadMs,
                contentUri = event.uri,
            )
        }
    }

    private fun addNewLayer(insert: suspend (String) -> Layer?) {
        val id = projectId ?: return
        viewModelScope.launch {
            pushUndo()
            val layer = insert(id) ?: run {
                undoStack.removeLastOrNull()
                updateHistoryFlags()
                return@launch
            }
            showNewLayer(layer)
            updateHistoryFlags()
        }
    }

    private fun showNewLayer(layer: Layer) {
        val generation = ++scrollGeneration
        updateState { state ->
            val alreadyVisible = state.tracks.any { track ->
                track.blocks.any { block -> block.id == layer.id }
            }
            state.copy(
                tracks = if (alreadyVisible) {
                    state.tracks
                } else {
                    state.tracks + layer.toLayerTrack()
                },
                totalDurationMs = maxOf(state.totalDurationMs, layer.endMs),
                selectedClipId = layer.id,
                scrollRequest = TimelineScrollRequest(generation, layer.startMs),
            )
        }
    }

    private fun setLayerText(event: EditorEvent.SetLayerText) {
        updateLayer(event.layerId) { it.copy(text = event.text) }
    }

    private fun setLayerColor(event: EditorEvent.SetLayerColor) {
        updateLayer(event.layerId) { it.copy(colorArgb = event.colorArgb) }
    }

    private fun setLayerFontSize(event: SetLayerFontSize) {
        updateLayer(event.layerId) {
            it.copy(fontSizeSp = event.fontSizeSp.coerceAtLeast(MIN_FONT_SIZE_SP))
        }
    }

    /**
     * Stores a crop. The edges are clamped so opposite sides can never meet: a value of 1.0 would
     * leave nothing to draw and the exporter would drop the effect silently, which reads as the
     * crop being ignored.
     */
    private fun setClipCrop(event: SetClipCrop) {
        val left = event.left.coerceIn(0f, MAX_CROP_EDGE)
        val right = event.right.coerceIn(0f, MAX_CROP_EDGE)
        val top = event.top.coerceIn(0f, MAX_CROP_EDGE)
        val bottom = event.bottom.coerceIn(0f, MAX_CROP_EDGE)
        val horizontal = if (left + right > MAX_CROP_EDGE) {
            val scale = MAX_CROP_EDGE / (left + right)
            left * scale to right * scale
        } else {
            left to right
        }
        val vertical = if (top + bottom > MAX_CROP_EDGE) {
            val scale = MAX_CROP_EDGE / (top + bottom)
            top * scale to bottom * scale
        } else {
            top to bottom
        }
        updateBlock(event.clipId) {
            it.copy(
                cropLeft = horizontal.first,
                cropRight = horizontal.second,
                cropTop = vertical.first,
                cropBottom = vertical.second,
            )
        }
    
        // The block is the view; the clip is what the exporter reads, so the same four numbers
        // are written to both. A crop that only reached the block would disappear on reopen and
        // never reach the file.
        val id = projectId ?: return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            repository.updateClip(
                clip.copy(
                    cropLeft = horizontal.first,
                    cropRight = horizontal.second,
                    cropTop = vertical.first,
                    cropBottom = vertical.second,
                ),
            )
            recomputeProject(id)
        }
    }

    /** A motion belongs to a layer and is stored on it, so the exporter draws the frames. */
    private fun setLayerMotion(event: SetLayerMotion) {
        updateLayer(event.layerId) {
            it.copy(motion = event.motion)
        }
        updateBlock(event.layerId) { it.copy(layerMotion = event.motion) }
    }

    private fun setLayerFontFamily(event: SetLayerFontFamily) {
        updateLayer(event.layerId) {
            // Empty is the default face, which the model holds as null.
            it.copy(fontFamily = event.family.ifBlank { null })
        }
    }

    /**
     * The reference's "Apply to All": copy the selected text layer's colour and size to
     * every text layer. The snapshot is taken once, before the loop, so Undo restores all
     * of them in one step. The confirmation is shown whether or not a value changed.
     */
    private fun applyTextStyleToAll(sourceLayerId: String) {
        val id = projectId ?: return
        viewModelScope.launch {
            val layers = repository.getLayers(id)
            val source = layers.firstOrNull {
                it.id == sourceLayerId && it.kind == LayerKind.TEXT
            }
            if (source == null) {
                updateState { it.copy(snackbarMessage = APPLIED_TO_ALL_TEXT_LAYERS) }
                return@launch
            }
            val textLayers = layers.filter { it.kind == LayerKind.TEXT }
            val changed = textLayers.any {
                it.colorArgb != source.colorArgb || it.fontSizeSp != source.fontSizeSp
            }
            if (changed) {
                pushUndo()
                textLayers.forEach { layer ->
                    if (
                        layer.colorArgb != source.colorArgb ||
                        layer.fontSizeSp != source.fontSizeSp
                    ) {
                        repository.updateLayer(
                            layer.copy(
                                colorArgb = source.colorArgb,
                                fontSizeSp = source.fontSizeSp,
                            ),
                        )
                    }
                }
                recomputeProject(id)
                updateHistoryFlags()
            }
            updateState { it.copy(snackbarMessage = APPLIED_TO_ALL_TEXT_LAYERS) }
        }
    }

    private fun setLayerDuration(event: EditorEvent.SetLayerDuration) {
        updateLayer(event.layerId) { layer ->
            val duration = event.durationMs.coerceAtLeast(Layer.MIN_DURATION_MS)
            layer.copy(endMs = layer.startMs + duration)
        }
    }

    private fun updateLayer(
        layerId: String,
        transform: (Layer) -> Layer,
    ) {
        val id = projectId ?: return
        viewModelScope.launch {
            val layer = repository.getLayers(id).firstOrNull { it.id == layerId } ?: return@launch
            val updated = transform(layer)
            if (updated == layer) return@launch
            pushUndo()
            repository.updateLayer(updated)
            recomputeProject(id)
            updateHistoryFlags()
        }
    }

    private fun deleteLayer(layerId: String) {
        val id = projectId ?: return
        viewModelScope.launch {
            val layer = repository.getLayers(id).firstOrNull { it.id == layerId } ?: return@launch
            pushUndo()
            repository.deleteLayer(layer.id)
            updateState {
                it.copy(selectedClipId = it.selectedClipId.takeUnless { selected -> selected == layer.id })
            }
            recomputeProject(id)
            updateHistoryFlags()
        }
    }

    private fun trimClip(event: EditorEvent.TrimClip) {
        val id = projectId ?: return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId)
            if (clip == null) {
                val layer = repository.getLayers(id)
                    .firstOrNull { it.id == event.clipId }
                    ?: return@launch
                val requestedStart = event.startMs.coerceAtLeast(0L)
                val requestedEnd = event.trimEndMs.coerceAtLeast(0L)
                var newStart = requestedStart
                var newEnd = requestedEnd
                if (newEnd - newStart < Layer.MIN_DURATION_MS) {
                    val startMoved = requestedStart != layer.startMs
                    val endMoved = requestedEnd != layer.endMs
                    if (startMoved && !endMoved) {
                        newStart = (newEnd - Layer.MIN_DURATION_MS).coerceAtLeast(0L)
                    } else {
                        newEnd = newStart + Layer.MIN_DURATION_MS
                    }
                }
                if (layer.startMs == newStart && layer.endMs == newEnd) return@launch
                pushUndo()
                repository.updateLayer(
                    layer.copy(startMs = newStart, endMs = newEnd),
                )
                updateState { it.copy(selectedClipId = layer.id) }
                recomputeProject(id)
                updateHistoryFlags()
                return@launch
            }
            val startMs = event.startMs.coerceAtLeast(0L)
            val upperBound = maxOf(clip.durationMs, clip.trimEndMs)
                .coerceAtLeast(Clip.MIN_TRIM_MS)
            val trimEnd = event.trimEndMs.coerceIn(Clip.MIN_TRIM_MS, upperBound)
            val maxTrimStart = (trimEnd - Clip.MIN_TRIM_MS).coerceAtLeast(0L)
            val trimStart = event.trimStartMs.coerceIn(0L, maxTrimStart)
            if (
                clip.startMs == startMs &&
                clip.trimStartMs == trimStart &&
                clip.trimEndMs == trimEnd
            ) {
                return@launch
            }
            pushUndo()
            repository.updateClip(
                clip.copy(
                    startMs = startMs,
                    trimStartMs = trimStart,
                    trimEndMs = trimEnd,
                ),
            )
            recomputeProject(id)
            updateHistoryFlags()
        }
    }

    private fun moveClip(event: EditorEvent.MoveClip) {
        val id = projectId ?: return
        viewModelScope.launch {
            val clips = repository.getClips(id)
            val clip = clips.firstOrNull { it.id == event.clipId } ?: return@launch
            val requestedStart = event.newStartMs.coerceAtLeast(0L)
            val durationMs = clip.timelineDurationMs.coerceAtLeast(0L)

            if (clip.trackIndex > 0) {
                val trackCount = _uiState.value.tracks.size.coerceAtLeast(1)
                val newTrackIndex = event.newTrackIndex.coerceIn(0, trackCount - 1)
                val siblings = clips.filter {
                    it.id != clip.id && it.trackIndex == newTrackIndex
                }
                val resolvedStart = resolveStart(
                    requestedStart = requestedStart,
                    durationMs = durationMs,
                    siblings = siblings,
                ) ?: return@launch
                if (clip.startMs == resolvedStart && clip.trackIndex == newTrackIndex) {
                    return@launch
                }
                pushUndo()
                repository.updateClip(
                    clip.copy(startMs = resolvedStart, trackIndex = newTrackIndex),
                )
                updateState { it.copy(selectedClipId = clip.id) }
                recomputeProject(id)
                updateHistoryFlags()
                return@launch
            }

            val lanes = clips.videoLanes()
            val currentLane = lanes.indexOfFirst { lane -> lane.any { it.id == clip.id } }
            if (currentLane < 0) return@launch
            val targetLane = event.newTrackIndex.coerceIn(
                0,
                (lanes.size - 1).coerceAtLeast(0),
            )
            val siblings = lanes[targetLane].filter { it.id != clip.id }
            val resolvedStart = if (targetLane == currentLane) {
                resolveStart(
                    requestedStart = requestedStart,
                    durationMs = durationMs,
                    siblings = siblings,
                )
            } else {
                val timelineEndMs = clips.maxOfOrNull {
                    it.startMs + it.timelineDurationMs
                } ?: 0L
                val upperBoundMs = maxOf(timelineEndMs, requestedStart + durationMs)
                resolveStartWithin(
                    requestedStart = requestedStart,
                    durationMs = durationMs,
                    siblings = siblings,
                    upperBoundMs = upperBoundMs,
                )
            } ?: return@launch
            if (clip.startMs == resolvedStart) return@launch
            pushUndo()
            repository.updateClip(clip.copy(startMs = resolvedStart))
            updateState { it.copy(selectedClipId = clip.id) }
            recomputeProject(id)
            updateHistoryFlags()
        }
    }

    private fun resolveStart(
        requestedStart: Long,
        durationMs: Long,
        siblings: List<Clip>,
    ): Long? = resolveStartWithin(
        requestedStart = requestedStart,
        durationMs = durationMs,
        siblings = siblings,
        upperBoundMs = Long.MAX_VALUE,
    )

    private fun resolveStartWithin(
        requestedStart: Long,
        durationMs: Long,
        siblings: List<Clip>,
        upperBoundMs: Long,
    ): Long? {
        fun overlaps(start: Long): Boolean {
            val end = start + durationMs
            return siblings.any { other ->
                val otherStart = other.startMs
                val otherEnd = other.startMs + other.timelineDurationMs
                start < otherEnd && otherStart < end
            }
        }
        if (!overlaps(requestedStart)) return requestedStart
        val candidates = buildList {
            add(0L)
            siblings.forEach { sibling ->
                add(sibling.startMs + sibling.timelineDurationMs)
                add(sibling.startMs - durationMs)
            }
        }.filter {
            it >= 0L &&
                it + durationMs <= upperBoundMs &&
                !overlaps(it)
        }
        return candidates.minByOrNull { kotlin.math.abs(it - requestedStart) }
    }

    private fun moveLayer(event: EditorEvent.MoveLayer) {
        val id = projectId ?: return
        viewModelScope.launch {
            val layers = repository.getLayers(id)
            val layer = layers.firstOrNull { it.id == event.layerId } ?: return@launch
            val durationMs = (layer.endMs - layer.startMs).coerceAtLeast(0L)
            val requestedStart = event.newStartMs.coerceAtLeast(0L)
            val tracks = _uiState.value.tracks
            val firstLayerTrack = tracks.indexOfFirst { it.key.startsWith("layer-") }
            val layerTrackCount = tracks.count { it.key.startsWith("layer-") }
            val targetZIndex = if (firstLayerTrack >= 0 && layerTrackCount > 0) {
                (event.newTrackIndex - firstLayerTrack)
                    .coerceIn(0, layerTrackCount - 1)
            } else {
                layer.zIndex
            }
            val newEnd = requestedStart + durationMs
            if (
                layer.startMs == requestedStart &&
                layer.endMs == newEnd &&
                layer.zIndex == targetZIndex
            ) {
                return@launch
            }
            pushUndo()
            repository.updateLayer(
                layer.copy(
                    startMs = requestedStart,
                    endMs = newEnd,
                    zIndex = targetZIndex,
                ),
            )
            updateState { it.copy(selectedClipId = layer.id) }
        }
    }

    private fun moveClipLayer(event: EditorEvent.MoveClipLayer) {
        val id = projectId ?: return
        viewModelScope.launch {
            val clips = repository.getClips(id)
            val clip = clips.firstOrNull { it.id == event.clipId } ?: return@launch
            if (clip.trackIndex > 0) {
                moveAudioClipLayer(clips, clip, event.move)
            } else {
                moveVideoClipLayer(clips, clip, event.move)
            }
        }
    }

    private suspend fun moveAudioClipLayer(
        clips: List<Clip>,
        clip: Clip,
        move: LayerMove,
    ) {
        val id = projectId ?: return
        val tracks = clips.filter { it.trackIndex > 0 }
            .map { it.trackIndex }
            .distinct()
            .sorted()
        if (tracks.isEmpty()) return
        val current = clip.trackIndex
        val start = clip.startMs
        val end = start + clip.timelineDurationMs

        fun overlaps(trackIndex: Int): Boolean = clips.any { other ->
            other.id != clip.id &&
                other.trackIndex == trackIndex &&
                start < other.startMs + other.timelineDurationMs &&
                other.startMs < end
        }

        val target = when (move) {
            LayerMove.RAISE -> current - 1
            LayerMove.LOWER -> current + 1
            LayerMove.TO_FRONT -> tracks.firstOrNull { !overlaps(it) } ?: return
            LayerMove.TO_BACK -> tracks.lastOrNull { !overlaps(it) } ?: return
        }
        if (target !in tracks || target == current || overlaps(target)) return

        pushUndo()
        repository.updateClip(clip.copy(trackIndex = target))
        updateState { it.copy(selectedClipId = clip.id) }
        recomputeProject(id)
        updateHistoryFlags()
    }

    /**
     * Video lanes are derived from overlap, not stored. Try the clip's current start and
     * every clip boundary on the target lane; keep the nearest candidate that the lane
     * rule actually places in that lane. Refuse when the target lane is occupied at the
     * clip's current span or no free slot puts it there.
     */
    private suspend fun moveVideoClipLayer(
        clips: List<Clip>,
        clip: Clip,
        move: LayerMove,
    ) {
        val id = projectId ?: return
        val lanes = clips.videoLanes()
        val currentLane = lanes.indexOfFirst { lane -> lane.any { it.id == clip.id } }
        if (currentLane < 0 || lanes.isEmpty()) return
        val durationMs = clip.timelineDurationMs
        val start = clip.startMs
        val end = start + durationMs

        fun laneFree(lane: List<Clip>): Boolean = lane.none { other ->
            other.id != clip.id &&
                start < other.startMs + other.timelineDurationMs &&
                other.startMs < end
        }

        val target = when (move) {
            LayerMove.RAISE -> currentLane - 1
            LayerMove.LOWER -> currentLane + 1
            LayerMove.TO_FRONT -> lanes.indices.firstOrNull { laneFree(lanes[it]) } ?: return
            LayerMove.TO_BACK -> lanes.indices.lastOrNull { laneFree(lanes[it]) } ?: return
        }
        if (target !in lanes.indices || target == currentLane) return
        val targetLane = lanes[target]
        if (!laneFree(targetLane)) return

        val others = clips.filterNot { it.id == clip.id }
        val candidates = buildSet {
            add(start)
            add(0L)
            others.forEach { other ->
                add(other.startMs)
                add(other.startMs + other.timelineDurationMs)
                add((other.startMs - durationMs).coerceAtLeast(0L))
                add((other.startMs + other.timelineDurationMs - durationMs).coerceAtLeast(0L))
            }
        }
        val placed = candidates
            .asSequence()
            .filter { candidate ->
                candidate >= 0L && targetLane.none { other ->
                    candidate < other.startMs + other.timelineDurationMs &&
                        other.startMs < candidate + durationMs
                }
            }
            .mapNotNull { candidate ->
                val after = others + clip.copy(startMs = candidate)
                val lane = after.videoLanes()
                    .indexOfFirst { current -> current.any { it.id == clip.id } }
                if (lane == target) candidate else null
            }
            .minByOrNull { kotlin.math.abs(it - start) }
            ?: return

        if (placed == clip.startMs) return
        pushUndo()
        repository.updateClip(clip.copy(startMs = placed))
        updateState { it.copy(selectedClipId = clip.id) }
        recomputeProject(id)
        updateHistoryFlags()
    }

    private fun moveLayerStack(event: EditorEvent.MoveLayerStack) {
        val id = projectId ?: return
        viewModelScope.launch {
            val layers = repository.getLayers(id)
            val layer = layers.firstOrNull { it.id == event.layerId } ?: return@launch
            val zIndices = layers.map { it.zIndex }.distinct().sorted()
            if (zIndices.isEmpty()) return@launch
            val current = zIndices.indexOf(layer.zIndex).coerceAtLeast(0)
            val targetIndex = when (event.move) {
                LayerMove.RAISE -> current - 1
                LayerMove.LOWER -> current + 1
                LayerMove.TO_FRONT -> 0
                LayerMove.TO_BACK -> zIndices.lastIndex
            }
            if (targetIndex !in zIndices.indices || targetIndex == current) return@launch
            val target = zIndices[targetIndex]
            pushUndo()
            repository.updateLayer(layer.copy(zIndex = target))
            updateState { it.copy(selectedClipId = layer.id) }
            recomputeProject(id)
            updateHistoryFlags()
        }
    }

    private fun applyClipEffect(event: EditorEvent.ApplyClipEffect) {
        if (projectId == null) return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            val effect = event.effect?.let { spec ->
                spec.copy(intensity = spec.intensity.coerceIn(0f, 1f))
            }
            if (clip.effect == effect) return@launch
            pushUndo()
            repository.updateClip(clip.copy(effect = effect))
            updateHistoryFlags()
        }
    }

    private fun setClipBlend(event: EditorEvent.SetClipBlend) {
        if (projectId == null) return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            if (clip.blend == event.blend) return@launch
            pushUndo()
            repository.updateClip(clip.copy(blend = event.blend))
            updateHistoryFlags()
        }
    }

    private fun setClipOpacity(event: EditorEvent.SetClipOpacity) {
        if (projectId == null) return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            val opacity = event.opacity.coerceIn(0f, 1f)
            if (clip.opacity == opacity) return@launch
            pushUndo()
            repository.updateClip(clip.copy(opacity = opacity))
            updateHistoryFlags()
        }
    }

    private fun setClipSpeed(event: EditorEvent.SetClipSpeed) {
        val id = projectId ?: return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            val speed = event.speed.coerceIn(MIN_CLIP_SPEED, MAX_CLIP_SPEED)
            if (clip.speed == speed) return@launch
            pushUndo()
            repository.updateClip(clip.copy(speed = speed))
            recomputeProject(id)
            updateHistoryFlags()
        }
    }

    /**
     * The duration spinner speaks in timeline milliseconds. The source trim is derived
     * from it, so a value past the source length clamps to the source instead of making
     * the trim range invalid or its timeline duration negative.
     */
    private fun setClipDuration(event: EditorEvent.SetClipDuration) {
        val id = projectId ?: return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            val speed = clip.speed.coerceAtLeast(Clip.MIN_SPEED)
            val sourceEnd = maxOf(clip.durationMs, clip.trimEndMs)
            if (sourceEnd <= clip.trimStartMs) return@launch
            val minEnd = (clip.trimStartMs + Clip.MIN_TRIM_MS).coerceAtMost(sourceEnd)
            val minSource = (minEnd - clip.trimStartMs).coerceAtLeast(0L)
            val maxSource = (sourceEnd - clip.trimStartMs).coerceAtLeast(0L)
            val requestedSource = (
                event.durationMs.coerceAtLeast(0L) * speed
                ).toLong().coerceIn(minSource, maxSource)
            val newTrimEnd = clip.trimStartMs + requestedSource
            if (clip.trimEndMs == newTrimEnd) return@launch
            repository.updateClip(clip.copy(trimEndMs = newTrimEnd))
            val newDurationMs = (
                (newTrimEnd - clip.trimStartMs) / speed
                ).toLong().coerceAtLeast(0L)
            updateState { state ->
                state.copy(
                    tracks = state.tracks.map { track ->
                        track.copy(
                            blocks = track.blocks.map { block ->
                                if (block.id == clip.id) {
                                    block.copy(
                                        trimEndMs = newTrimEnd,
                                        durationMs = newDurationMs,
                                    )
                                } else {
                                    block
                                }
                            },
                        )
                    },
                )
            }
            recomputeProject(id)
        }
    }

    private fun setClipVolume(event: EditorEvent.SetClipVolume) {
        if (projectId == null) return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            val volume = event.volumePercent.coerceIn(0, Clip.MAX_VOLUME_PERCENT)
            if (clip.volumePercent == volume) return@launch
            pushUndo()
            repository.updateClip(clip.copy(volumePercent = volume))
            updateHistoryFlags()
        }
    }

    private fun setClipFadeIn(event: EditorEvent.SetClipFadeIn) {
        if (projectId == null) return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            val fade = event.fadeInMs.coerceIn(0L, Clip.MAX_FADE_MS)
            if (clip.fadeInMs == fade) return@launch
            pushUndo()
            repository.updateClip(clip.copy(fadeInMs = fade))
            updateHistoryFlags()
        }
    }

    private fun setClipFadeOut(event: EditorEvent.SetClipFadeOut) {
        if (projectId == null) return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            val fade = event.fadeOutMs.coerceIn(0L, Clip.MAX_FADE_MS)
            if (clip.fadeOutMs == fade) return@launch
            pushUndo()
            repository.updateClip(clip.copy(fadeOutMs = fade))
            updateHistoryFlags()
        }
    }

    private fun setClipMuted(event: EditorEvent.SetClipMuted) {
        if (projectId == null) return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            if (clip.isMuted == event.isMuted) return@launch
            pushUndo()
            repository.updateClip(clip.copy(isMuted = event.isMuted))
            updateHistoryFlags()
        }
    }

    private fun setClipTransitionDuration(event: EditorEvent.SetClipTransitionDuration) {
        val id = projectId ?: return
        viewModelScope.launch {
            val clips = repository.getClips(id)
            val clip = clips.firstOrNull { it.id == event.clipId } ?: return@launch
            when (val result = resolveTransitionDurationFor(clip, clips, event.durationMs)) {
                is TransitionDurationResult.Refused -> updateState {
                    it.copy(snackbarMessage = result.reason)
                }

                is TransitionDurationResult.Applied -> {
                    val duration = result.durationMs
                    val transition = if (duration <= 0L) {
                        null
                    } else {
                        clip.transition ?: TransitionType.CROSSFADE
                    }
                    if (
                        clip.transitionDurationMs == duration &&
                        clip.transition == transition
                    ) {
                        return@launch
                    }
                    pushUndo()
                    repository.updateClip(
                        clip.copy(
                            transition = transition,
                            transitionDurationMs = duration,
                        ),
                    )
                    updateHistoryFlags()
                }
            }
        }
    }

    private fun applyTransition(event: EditorEvent.ApplyTransition) {
        val id = projectId ?: return
        viewModelScope.launch {
            val clips = repository.getClips(id)
            val clip = clips.firstOrNull { it.id == event.clipId } ?: return@launch
            val durationMs = if (event.transition == null) {
                0L
            } else {
                val requested = repository.getProject(id)?.defaultTransitionMs ?: 0L
                when (val result = resolveTransitionDurationFor(clip, clips, requested)) {
                    is TransitionDurationResult.Refused -> {
                        updateState { it.copy(snackbarMessage = result.reason) }
                        return@launch
                    }

                    is TransitionDurationResult.Applied -> result.durationMs
                }
            }
            if (
                clip.transition == event.transition &&
                clip.transitionDurationMs == durationMs
            ) {
                return@launch
            }
            pushUndo()
            repository.updateClip(
                clip.copy(
                    transition = event.transition,
                    transitionDurationMs = durationMs,
                ),
            )
            updateHistoryFlags()
        }
    }

    /**
     * The nearest clip on the same lane/track. The shorter side decides the ceiling, so
     * a clip with two neighbours resolves against the tighter one.
     */
    private fun transitionNeighbour(clip: Clip, clips: List<Clip>): Clip? {
        val ordered = if (clip.trackIndex > 0) {
            clips.filter { it.trackIndex == clip.trackIndex }
                .sortedWith(compareBy<Clip> { it.startMs }.thenBy { it.id })
        } else {
            clips.videoLanes()
                .firstOrNull { lane -> lane.any { it.id == clip.id } }
                ?.sortedWith(compareBy<Clip> { it.startMs }.thenBy { it.id })
                ?: return null
        }
        val index = ordered.indexOfFirst { it.id == clip.id }
        if (index < 0) return null
        return listOfNotNull(
            ordered.getOrNull(index - 1),
            ordered.getOrNull(index + 1),
        ).minByOrNull { it.timelineDurationMs }
    }

    private fun resolveTransitionDurationFor(
        clip: Clip,
        clips: List<Clip>,
        requestedMs: Long,
    ): TransitionDurationResult {
        if (requestedMs <= 0L) {
            return TransitionDurationResult.Applied(0L)
        }
        val neighbour = transitionNeighbour(clip, clips)
            ?: return TransitionDurationResult.Refused(TransitionSpec.NO_SPACE_REASON)
        return TransitionSpec.resolveDuration(
            requestedMs = requestedMs,
            firstClipDurationMs = clip.timelineDurationMs,
            secondClipDurationMs = neighbour.timelineDurationMs,
        )
    }

    /**
     * Crop and the project-level ratios both drive the output frame. Changing it is one
     * undo step, and the preview reads the same field so its aspect follows at once.
     */
    private fun setAspectRatio(aspectRatio: AspectRatio?) {
        val id = projectId ?: return
        val next = aspectRatio ?: AspectRatio.RATIO_16_9
        viewModelScope.launch {
            val project = repository.getProject(id) ?: return@launch
            if (project.aspectRatio != next) {
                pushUndo()
                repository.updateProject(project.copy(aspectRatio = next))
                updateHistoryFlags()
            }
            currentAspectRatio = next
            updateState { it.copy(aspectRatio = next) }
        }
    }

    private fun rotateClip(event: EditorEvent.RotateClip) {
        updateBlock(event.clipId) { block ->
            block.copy(
                rotationQuarterTurns = (block.rotationQuarterTurns + event.quarterTurnsDelta) and 3,
            )
        }
    }

    private fun flipClip(event: EditorEvent.FlipClip) {
        updateBlock(event.clipId) { block ->
            if (event.horizontal) {
                block.copy(flipHorizontal = !block.flipHorizontal)
            } else {
                block.copy(flipVertical = !block.flipVertical)
            }
        }
    }

    private fun setClipColor(event: EditorEvent.SetClipColor) {
        updateBlock(event.clipId) { block ->
            block.copy(
                brightness = event.brightness.coerceIn(-100, 100),
                contrast = event.contrast.coerceIn(-100, 100),
                saturation = event.saturation.coerceIn(-100, 100),
            )
        }
    }

    private fun setClipTint(event: EditorEvent.SetClipTint) {
        updateBlock(event.clipId) { it.copy(colorTint = event.tint) }
    }

    private fun updateBlock(
        clipId: String,
        transform: (TimelineBlock) -> TimelineBlock,
    ) {
        val current = _uiState.value.tracks
            .asSequence()
            .flatMap { it.blocks.asSequence() }
            .firstOrNull { it.id == clipId }
            ?: return
        val updated = transform(current)
        if (updated == current) return
        viewModelScope.launch {
            pushUndo()
            clipOptionOverrides[clipId] = overrideOf(updated)
            updateState { state ->
                state.copy(
                    tracks = state.tracks.map { track ->
                        if (track.blocks.none { it.id == clipId }) {
                            track
                        } else {
                            track.copy(
                                blocks = track.blocks.map { block ->
                                    if (block.id == clipId) updated else block
                                },
                            )
                        }
                    },
                )
            }
            updateHistoryFlags()
        }
    }

    private fun TimelineBlock.withOverride(override: ClipOptionOverride?): TimelineBlock =
        if (override == null) {
            this
        } else {
            copy(
                rotationQuarterTurns = override.rotationQuarterTurns,
                flipHorizontal = override.flipHorizontal,
                flipVertical = override.flipVertical,
                brightness = override.brightness,
                contrast = override.contrast,
                saturation = override.saturation,
                colorTint = override.colorTint,
            )
        }

    private fun overrideOf(block: TimelineBlock): ClipOptionOverride = ClipOptionOverride(
        rotationQuarterTurns = block.rotationQuarterTurns,
        flipHorizontal = block.flipHorizontal,
        flipVertical = block.flipVertical,
        brightness = block.brightness,
        contrast = block.contrast,
        saturation = block.saturation,
        colorTint = block.colorTint,
        cropLeft = block.cropLeft,
        cropRight = block.cropRight,
        cropTop = block.cropTop,
        cropBottom = block.cropBottom,
    )

    private fun deleteSelectedClip() {
        val selected = _uiState.value.selectedClipId ?: return
        val id = projectId ?: return
        viewModelScope.launch {
            val layer = repository.getLayers(id).firstOrNull { it.id == selected }
            if (layer != null) {
                pushUndo()
                repository.deleteLayer(layer.id)
                updateState { it.copy(selectedClipId = null) }
                recomputeProject(id)
                updateHistoryFlags()
                return@launch
            }
            if (repository.getClip(selected) == null) return@launch
            pushUndo()
            deleteClip(selected)
            updateState { it.copy(selectedClipId = null) }
            recomputeProject(id)
            updateHistoryFlags()
        }
    }

    private fun undo() {
        val snapshot = undoStack.removeLastOrNull() ?: return
        val id = projectId ?: return
        viewModelScope.launch {
            redoStack.addLast(snapshotOf(id))
            applySnapshot(id, snapshot)
            repository.getProjectGraph(id)?.let(::applyGraph)
            updateHistoryFlags()
        }
    }

    private fun redo() {
        val snapshot = redoStack.removeLastOrNull() ?: return
        val id = projectId ?: return
        viewModelScope.launch {
            undoStack.addLast(snapshotOf(id))
            applySnapshot(id, snapshot)
            repository.getProjectGraph(id)?.let(::applyGraph)
            updateHistoryFlags()
        }
    }

    private suspend fun snapshotOf(projectId: String): EditorSnapshot = EditorSnapshot(
        project = repository.getProject(projectId),
        clips = repository.getClips(projectId),
        layers = repository.getLayers(projectId),
        overrides = clipOptionOverrides.toMap(),
    )

    private suspend fun pushUndo() {
        val id = projectId ?: return
        undoStack.addLast(snapshotOf(id))
        if (undoStack.size > HISTORY_LIMIT) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    private suspend fun applySnapshot(projectId: String, snapshot: EditorSnapshot) {
        snapshot.project?.let { repository.updateProject(it) }
        clipOptionOverrides.clear()
        clipOptionOverrides.putAll(snapshot.overrides)
        val currentClips = repository.getClips(projectId)
        val keepClips = snapshot.clips.mapTo(mutableSetOf()) { it.id }
        currentClips.filterNot { it.id in keepClips }.forEach { repository.deleteClip(it.id) }
        snapshot.clips.forEach { repository.insertClip(it) }

        val keepLayers = snapshot.layers.mapTo(mutableSetOf()) { it.id }
        repository.getLayers(projectId)
            .filterNot { it.id in keepLayers }
            .forEach { repository.deleteLayer(it.id) }
        snapshot.layers.forEach { repository.insertLayer(it) }
        recomputeProject(projectId)
    }

    private suspend fun recomputeProject(projectId: String) {
        val project = repository.getProject(projectId) ?: return
        val clips = repository.getClips(projectId)
        val layers = repository.getLayers(projectId)
        val end = maxOf(
            clips.maxOfOrNull { it.startMs + it.timelineDurationMs } ?: 0L,
            layers.maxOfOrNull { it.endMs } ?: 0L,
        )
        repository.updateProject(
            project.copy(
                clipCount = clips.size,
                durationMs = end,
            ),
        )
    }

    private fun updateState(transform: (EditorUiState) -> EditorUiState) {
        val newState = _uiState.updateAndGet(transform)
        savedStateHandle[KEY_PROJECT_ID] = newState.projectId
        savedStateHandle[KEY_PLAYHEAD_MS] = newState.playheadMs
        savedStateHandle[KEY_SELECTED_CLIP_ID] = newState.selectedClipId
        savedStateHandle[KEY_PIXELS_PER_SECOND] = newState.pixelsPerSecond
    }

    private fun updateHistoryFlags() {
        updateState {
            it.copy(
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
            )
        }
    }

    private fun timelineEnd(
        clips: List<Clip>,
        layers: List<Layer>,
        project: Project,
    ): Long {
        val clipEnd = clips.maxOfOrNull { it.startMs + it.timelineDurationMs } ?: 0L
        val layerEnd = layers.maxOfOrNull { it.endMs } ?: 0L
        return maxOf(
            clipEnd,
            layerEnd,
            project.durationMs,
            EditorUiState.MIN_TIMELINE_DURATION_MS,
        )
    }


    override fun onCleared() {
        exporter.cancel()
        super.onCleared()
    }

    private data class EditorSnapshot(
        val project: Project?,
        val clips: List<Clip>,
        val layers: List<Layer>,
        val overrides: Map<String, ClipOptionOverride>,
    )

    private data class ClipOptionOverride(
        val rotationQuarterTurns: Int = 0,
        val flipHorizontal: Boolean = false,
        val flipVertical: Boolean = false,
        val brightness: Int = 0,
        val contrast: Int = 0,
        val saturation: Int = 0,
        val colorTint: String? = null,
        /**
         * The crop. It belongs here because this override is what survives a timeline rebuild,
         * and because the exporter reads the clip: a crop stored only in the block would vanish
         * on the next reopen and never reach the file.
         */
        val cropLeft: Float = 0f,
        val cropRight: Float = 0f,
        val cropTop: Float = 0f,
        val cropBottom: Float = 0f,
    )


    private companion object {
        const val HISTORY_LIMIT = 50
        const val HIGH_BITRATE_MBPS = 12.0
        const val LOW_BITRATE_MBPS = 6.0
        const val MIN_CLIP_SPEED = 0.25f
        const val MAX_CLIP_SPEED = 4f
        const val MIN_FONT_SIZE_SP = 8f
        /** No crop edge may inset more than this; two opposite edges may not sum past it. */
        const val MAX_CROP_EDGE = 0.9f
        const val KEY_PROJECT_ID = "editor.projectId"
        const val KEY_PLAYHEAD_MS = "editor.playheadMs"
        const val KEY_SELECTED_CLIP_ID = "editor.selectedClipId"
        const val KEY_PIXELS_PER_SECOND = "editor.pixelsPerSecond"
    }
}
