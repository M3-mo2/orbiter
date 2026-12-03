@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.orbiter.core.media

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.Clip
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed interface ExportState {
    data class Progress(val fraction: Float) : ExportState
    data class Done(val uri: String) : ExportState
    data class Failed(val reason: String) : ExportState
}

/** The timeline does not carry a gap; clips are joined in start-time order. */
internal data class ExportCompositionPlan(
    val composition: Composition,
    val aspectRatio: AspectRatio,
    val presentation: Presentation,
    val videoEffects: List<Effect>,
)

internal fun buildExportComposition(
    clips: List<Clip>,
    aspectRatio: AspectRatio,
): ExportCompositionPlan {
    val editedItems = clips
        .sortedWith(compareBy<Clip> { it.startMs }.thenBy { it.trackIndex })
        .map { clip ->
            val trimStartMs = clip.trimStartMs.coerceAtLeast(0L)
            val trimEndMs = clip.trimEndMs.coerceAtLeast(0L)
            val mediaItem = MediaItem.Builder()
                .setMediaId(clip.id)
                .setUri(clip.sourceUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(trimStartMs)
                        .setEndPositionMs(trimEndMs)
                        .build(),
                )
                .build()
            EditedMediaItem.Builder(mediaItem).build()
        }
    val sequence = EditedMediaItemSequence(editedItems)
    // Isolated so a future Media3 version can change the presentation spelling once.
    val presentation = presentationFor(aspectRatio)
    val videoEffects = listOf<Effect>(presentation)
    val effects = Effects(emptyList(), videoEffects)
    val composition = Composition.Builder(sequence)
        .setEffects(effects)
        .build()
    return ExportCompositionPlan(
        composition = composition,
        aspectRatio = aspectRatio,
        presentation = presentation,
        videoEffects = videoEffects,
    )
}

internal fun presentationFor(aspectRatio: AspectRatio): Presentation =
    Presentation.createForAspectRatio(aspectRatio.value, Presentation.LAYOUT_SCALE_TO_FIT)

/**
 * Names the temporary export files. The counter is process-wide and monotonic, so two
 * exports that start in the same millisecond still get different names.
 */
internal object ExportFileNames {
    private val lastTimestamp = AtomicLong(Long.MIN_VALUE)

    fun next(directory: File, nowMs: Long): File {
        directory.mkdirs()
        while (true) {
            val previous = lastTimestamp.get()
            val candidate = if (previous == Long.MIN_VALUE) {
                nowMs
            } else {
                maxOf(nowMs, previous + 1L)
            }
            if (lastTimestamp.compareAndSet(previous, candidate)) {
                return File(directory, "export-$candidate.mp4")
            }
        }
    }
}

internal interface ExportCallbacks {
    fun onCompleted()

    fun onError(reason: String)
}

internal interface ExportEngine {
    fun start(composition: Composition, outputPath: String)

    fun cancel()

    fun currentProgress(): Float

    fun release()
}

internal fun interface ExportEngineFactory {
    fun create(context: Context, callbacks: ExportCallbacks): ExportEngine
}

internal object TransformerExportEngineFactory : ExportEngineFactory {
    override fun create(context: Context, callbacks: ExportCallbacks): ExportEngine =
        TransformerExportEngine(context, callbacks)
}

private class TransformerExportEngine(
    context: Context,
    private val callbacks: ExportCallbacks,
) : ExportEngine {
    private val progressHolder = ProgressHolder()
    private val transformer = Transformer.Builder(context)
        .setListener(
            object : Transformer.Listener {
                override fun onCompleted(
                    composition: Composition,
                    exportResult: ExportResult,
                ) {
                    callbacks.onCompleted()
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    callbacks.onError(exportException.message ?: "Export failed")
                }
            },
        )
        .build()

    override fun start(composition: Composition, outputPath: String) {
        transformer.start(composition, outputPath)
    }

    override fun cancel() {
        transformer.cancel()
    }

    override fun currentProgress(): Float {
        val state = transformer.getProgress(progressHolder)
        return if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
            (progressHolder.progress / 100f).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    override fun release() {
        transformer.cancel()
    }
}

/**
 * Exports the timeline through Media3's Transformer and copies the result into the
 * gallery. The transform itself needs a device; the JVM tests cover the failure, names,
 * aspect effect and cancellation seams.
 */
class ProjectExporter internal constructor(
    private val context: Context,
    private val engineFactory: ExportEngineFactory,
    private val clock: () -> Long,
) {
    constructor(context: Context) : this(
        context = context,
        engineFactory = TransformerExportEngineFactory,
        clock = System::currentTimeMillis,
    )

    private val lock = Any()
    private var activeExport: ActiveExport? = null

    suspend fun export(
        clips: List<Clip>,
        aspectRatio: AspectRatio,
        onState: (ExportState) -> Unit,
    ): Result<String> {
        if (clips.isEmpty()) {
            val reason = "The timeline has no clips to export."
            onState(ExportState.Failed(reason))
            return Result.failure(IllegalStateException(reason))
        }

        val tempFile = ExportFileNames.next(context.cacheDir, clock())
        val run = ActiveExport(tempFile)
        synchronized(lock) {
            if (activeExport != null) {
                val reason = "An export is already running."
                onState(ExportState.Failed(reason))
                return Result.failure(IllegalStateException(reason))
            }
            activeExport = run
        }

        val handler = Handler(Looper.getMainLooper())
        var progressRunnable: Runnable? = null
        var engine: ExportEngine? = null
        try {
            val plan = buildExportComposition(clips, aspectRatio)
            engine = engineFactory.create(
                context,
                object : ExportCallbacks {
                    override fun onCompleted() {
                        run.finish(ExportOutcome.Completed)
                    }

                    override fun onError(reason: String) {
                        run.finish(ExportOutcome.Error(reason))
                    }
                },
            )
            run.engine = engine
            if (!run.finished.get()) {
                val progress = object : Runnable {
                    override fun run() {
                        val runningEngine = run.engine
                        if (run.finished.get() || runningEngine == null) return
                        onState(ExportState.Progress(runningEngine.currentProgress()))
                        if (!run.finished.get()) handler.postDelayed(this, PROGRESS_INTERVAL_MS)
                    }
                }
                progressRunnable = progress
                handler.postDelayed(progress, PROGRESS_INTERVAL_MS)
                engine.start(plan.composition, tempFile.absolutePath)
            }

            val outcome = run.completion.await()
            return when (outcome) {
                ExportOutcome.Completed -> {
                    val uri = try {
                        withContext(Dispatchers.IO) { copyToGallery(tempFile) }
                    } catch (error: Throwable) {
                        val reason = error.message ?: STORAGE_ERROR
                        onState(ExportState.Failed(reason))
                        return Result.failure(IOException(reason, error))
                    }
                    onState(ExportState.Done(uri))
                    Result.success(uri)
                }

                is ExportOutcome.Error -> {
                    onState(ExportState.Failed(outcome.reason))
                    Result.failure(IllegalStateException(outcome.reason))
                }

                ExportOutcome.Cancelled -> {
                    onState(ExportState.Failed(CANCELLED))
                    Result.failure(IllegalStateException(CANCELLED))
                }
            }
        } catch (cancelled: CancellationException) {
            run.finish(ExportOutcome.Cancelled)
            throw cancelled
        } catch (error: Throwable) {
            val reason = error.message ?: "Cannot export project."
            run.finish(ExportOutcome.Error(reason))
            onState(ExportState.Failed(reason))
            return Result.failure(error)
        } finally {
            progressRunnable?.let(handler::removeCallbacks)
            engine?.release()
            tempFile.delete()
            synchronized(lock) {
                if (activeExport === run) activeExport = null
            }
        }
    }

    fun cancel() {
        val run = synchronized(lock) { activeExport } ?: return
        if (run.finished.get()) return
        run.engine?.cancel()
        run.finish(ExportOutcome.Cancelled)
        run.file.delete()
    }

    private fun copyToGallery(tempFile: File): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            copyToGalleryQ(tempFile)
        } else {
            copyToGalleryLegacy(tempFile)
        }
    }

    private fun copyToGalleryQ(tempFile: File): String {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, tempFile.name)
            put(MediaStore.Video.Media.MIME_TYPE, MIME_TYPE)
            put(MediaStore.Video.Media.RELATIVE_PATH, GALLERY_FOLDER)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Video.Media.getContentUri(
            MediaStore.VOLUME_EXTERNAL_PRIMARY,
        )
        val uri = resolver.insert(collection, values)
            ?: throw IOException(STORAGE_ERROR)
        return try {
            resolver.openOutputStream(uri)?.use { output ->
                tempFile.inputStream().use { input -> input.copyTo(output) }
            } ?: throw IOException(STORAGE_ERROR)
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
    }

    @Suppress("DEPRECATION")
    private fun copyToGalleryLegacy(tempFile: File): String {
        val movies = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        val folder = File(movies, "ORBITER")
        if (!folder.exists() && !folder.mkdirs()) {
            throw IOException(STORAGE_ERROR)
        }
        val target = File(folder, tempFile.name)
        tempFile.copyTo(target, overwrite = true)
        MediaScannerConnection.scanFile(
            context,
            arrayOf(target.absolutePath),
            arrayOf(MIME_TYPE),
            null,
        )
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.TITLE, target.nameWithoutExtension)
            put(MediaStore.Video.Media.DISPLAY_NAME, target.name)
            put(MediaStore.Video.Media.MIME_TYPE, MIME_TYPE)
            put(MediaStore.Video.Media.DATA, target.absolutePath)
        }
        val uri = context.contentResolver.insert(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            values,
        ) ?: throw IOException(STORAGE_ERROR)
        return uri.toString()
    }

    private class ActiveExport(
        val file: File,
    ) {
        val completion = CompletableDeferred<ExportOutcome>()
        val finished = AtomicBoolean(false)

        @Volatile
        var engine: ExportEngine? = null

        fun finish(outcome: ExportOutcome) {
            if (finished.compareAndSet(false, true)) {
                completion.complete(outcome)
            }
        }
    }

    private sealed interface ExportOutcome {
        data object Completed : ExportOutcome
        data class Error(val reason: String) : ExportOutcome
        data object Cancelled : ExportOutcome
    }

    private companion object {
        const val PROGRESS_INTERVAL_MS = 200L
        const val MIME_TYPE = "video/mp4"
        const val GALLERY_FOLDER = "Movies/ORBITER"
        const val STORAGE_ERROR =
            "Cannot save because there is not enough storage"
        const val CANCELLED = "Cancelled"
    }
}
