@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.feature.editor

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.domain.usecase.AddClip
import com.orbiter.core.domain.usecase.DeleteClip
import com.orbiter.core.domain.usecase.SplitClip
import com.orbiter.core.media.ExportState
import com.orbiter.core.media.MediaDurationReader
import com.orbiter.core.media.ProjectExporter
import com.orbiter.core.media.TimelinePlaylistFactory
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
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
    private var currentAspectRatio: AspectRatio = AspectRatio.RATIO_16_9
    private var exportJob: Job? = null

    private val undoStack = ArrayDeque<List<Clip>>()
    private val redoStack = ArrayDeque<List<Clip>>()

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
        currentAspectRatio = graph.project.aspectRatio
        val tracks = graph.clips.toTimelineTracks(graph.layers)
        val total = timelineEnd(graph.clips, graph.project)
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
            is EditorEvent.TrimClip -> trimClip(event)
            is EditorEvent.MoveClip -> moveClip(event)
            is EditorEvent.MoveLayer -> moveLayer(event)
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
            is EditorEvent.ApplyTransition -> applyTransition(event)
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
            exporter.export(clips, currentAspectRatio) { exportState ->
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
            } ?: AddClip.DEFAULT_CLIP_DURATION_MS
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

    private fun trimClip(event: EditorEvent.TrimClip) {
        val id = projectId ?: return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId)
            if (clip == null) {
                val layer = repository.getLayers(id)
                    .firstOrNull { it.id == event.clipId }
                    ?: return@launch
                val newStart = event.startMs.coerceAtLeast(0L)
                val newEnd = event.trimEndMs.coerceAtLeast(newStart)
                if (layer.startMs == newStart && layer.endMs == newEnd) return@launch
                repository.updateLayer(layer.copy(startMs = newStart, endMs = newEnd))
                updateState { it.copy(selectedClipId = layer.id) }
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
            val clip = repository.getClip(event.clipId) ?: return@launch
            val trackCount = _uiState.value.tracks.size.coerceAtLeast(1)
            val newTrackIndex = event.newTrackIndex.coerceIn(0, trackCount - 1)
            val requestedStart = event.newStartMs.coerceAtLeast(0L)
            val siblings = repository.getClips(id)
                .filter { it.id != clip.id && it.trackIndex == newTrackIndex }
            val resolvedStart = resolveStart(
                requestedStart = requestedStart,
                durationMs = clip.timelineDurationMs.coerceAtLeast(0L),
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
        }
    }

    private fun resolveStart(
        requestedStart: Long,
        durationMs: Long,
        siblings: List<Clip>,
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
        }.filter { it >= 0L && !overlaps(it) }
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

    private fun applyTransition(event: EditorEvent.ApplyTransition) {
        if (projectId == null) return
        viewModelScope.launch {
            val clip = repository.getClip(event.clipId) ?: return@launch
            if (clip.transition == event.transition) return@launch
            pushUndo()
            repository.updateClip(clip.copy(transition = event.transition))
            updateHistoryFlags()
        }
    }

    private fun deleteSelectedClip() {
        val selected = _uiState.value.selectedClipId ?: return
        val id = projectId ?: return
        viewModelScope.launch {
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
            redoStack.addLast(repository.getClips(id))
            applySnapshot(id, snapshot)
            updateHistoryFlags()
        }
    }

    private fun redo() {
        val snapshot = redoStack.removeLastOrNull() ?: return
        val id = projectId ?: return
        viewModelScope.launch {
            undoStack.addLast(repository.getClips(id))
            applySnapshot(id, snapshot)
            updateHistoryFlags()
        }
    }

    private suspend fun pushUndo() {
        val id = projectId ?: return
        undoStack.addLast(repository.getClips(id))
        if (undoStack.size > HISTORY_LIMIT) {
            undoStack.removeFirst()
        }
        redoStack.clear()
    }

    private suspend fun applySnapshot(projectId: String, snapshot: List<Clip>) {
        val current = repository.getClips(projectId)
        val keep = snapshot.mapTo(mutableSetOf()) { it.id }
        current.filterNot { it.id in keep }.forEach { repository.deleteClip(it.id) }
        snapshot.forEach { repository.insertClip(it) }
        recomputeProject(projectId)
    }

    private suspend fun recomputeProject(projectId: String) {
        val project = repository.getProject(projectId) ?: return
        val clips = repository.getClips(projectId)
        val end = clips.maxOfOrNull { it.startMs + it.timelineDurationMs } ?: 0L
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

    private fun timelineEnd(clips: List<Clip>, project: Project): Long {
        val clipEnd = clips.maxOfOrNull { it.startMs + it.timelineDurationMs } ?: 0L
        return maxOf(clipEnd, project.durationMs, EditorUiState.MIN_TIMELINE_DURATION_MS)
    }

    override fun onCleared() {
        exporter.cancel()
        super.onCleared()
    }

    private companion object {
        const val HISTORY_LIMIT = 50
        const val HIGH_BITRATE_MBPS = 12.0
        const val LOW_BITRATE_MBPS = 6.0
        const val MIN_CLIP_SPEED = 0.25f
        const val MAX_CLIP_SPEED = 4f
        const val KEY_PROJECT_ID = "editor.projectId"
        const val KEY_PLAYHEAD_MS = "editor.playheadMs"
        const val KEY_SELECTED_CLIP_ID = "editor.selectedClipId"
        const val KEY_PIXELS_PER_SECOND = "editor.pixelsPerSecond"
    }
}
