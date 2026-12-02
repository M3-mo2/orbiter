package com.orbiter.feature.editor

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbiter.core.domain.repository.ProjectRepository
import com.orbiter.core.domain.usecase.AddClip
import com.orbiter.core.domain.usecase.DeleteClip
import com.orbiter.core.model.Clip
import com.orbiter.core.model.Project
import com.orbiter.core.model.ProjectGraph
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val repository: ProjectRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val addClip = AddClip(repository)
    private val deleteClip = DeleteClip(repository)

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private var projectId: String? = null
    private var observeJob: Job? = null
    private var scrollGeneration = 0L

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
        updateState {
            it.copy(
                projectId = projectId,
                isLoading = true,
                tracks = emptyList(),
                totalDurationMs = 0L,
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
                canUndo = false,
                canRedo = false,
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
            )
        }
        updateHistoryFlags()
    }

    fun onEvent(event: EditorEvent) {
        when (event) {
            is EditorEvent.RenameProject -> renameProject(event.name)
            EditorEvent.Undo -> undo()
            EditorEvent.Redo -> redo()
            EditorEvent.Export -> Unit
            EditorEvent.TogglePlayPause -> updateState {
                it.copy(isPlaying = !it.isPlaying)
            }

            EditorEvent.SkipToStart -> updateState {
                it.copy(isPlaying = false, playheadMs = 0L)
            }

            EditorEvent.ToggleFullscreen -> updateState {
                it.copy(isFullscreen = !it.isFullscreen)
            }

            is EditorEvent.Seek -> seek(event.ms, event.snapWindowMs)
            is EditorEvent.SelectClip -> updateState {
                it.copy(selectedClipId = event.clipId)
            }

            is EditorEvent.AddMedia -> addMedia(event.uri)
            is EditorEvent.TrimClip -> trimClip(event)
            is EditorEvent.MoveClip -> moveClip(event)
            is EditorEvent.DeleteClip -> deleteSelectedClip()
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

    private fun seek(rawMs: Long, snapWindowMs: Long) {
        val state = _uiState.value
        val total = state.totalDurationMs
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
        updateState { it.copy(playheadMs = snapped.coerceIn(0L, total)) }
    }

    private fun addMedia(uri: String) {
        val id = projectId ?: return
        viewModelScope.launch {
            val atMs = _uiState.value.playheadMs
            pushUndo()
            val clip = addClip(id, uri, atMs) ?: return@launch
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
            val clip = repository.getClip(event.clipId) ?: return@launch
            val startMs = event.startMs.coerceAtLeast(0L)
            val trimStart = event.trimStartMs.coerceAtLeast(0L)
            val trimEnd = event.trimEndMs.coerceAtLeast(trimStart + 1L)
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

    private companion object {
        const val HISTORY_LIMIT = 50
        const val KEY_PROJECT_ID = "editor.projectId"
        const val KEY_PLAYHEAD_MS = "editor.playheadMs"
        const val KEY_SELECTED_CLIP_ID = "editor.selectedClipId"
        const val KEY_PIXELS_PER_SECOND = "editor.pixelsPerSecond"
    }
}
