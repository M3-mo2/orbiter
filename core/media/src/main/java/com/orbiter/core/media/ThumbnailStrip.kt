package com.orbiter.core.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Samples evenly spaced frames from a source for the timeline filmstrip.
 *
 * The retriever is the platform's cheapest sync-frame path: a sync frame is the only
 * frame that can be decoded without walking every intermediate frame. Results are cached
 * by `(uri, count, height)` so scrolling and zooming never re-decode the same strip.
 */
class ThumbnailStrip @JvmOverloads constructor(
    @Suppress("UNUSED_PARAMETER") defaultContext: Context? = null,
) {

    private data class Key(val uri: String, val count: Int, val height: Int)

    private val cache = ConcurrentHashMap<Key, List<Bitmap>>()
    private val decodeLock = Mutex()

    suspend fun frames(
        context: Context,
        sourceUri: String,
        count: Int,
        thumbHeightPx: Int,
    ): List<Bitmap> = frames(
        context = context,
        sourceUri = sourceUri,
        count = count,
        thumbHeightPx = thumbHeightPx,
        startMs = 0L,
        endMs = 0L,
    )

    /**
     * As [frames], but samples only the clip's trimmed range. The cache is still keyed by
     * the documented `(uri, count, height)` tuple.
     */
    suspend fun frames(
        context: Context,
        sourceUri: String,
        count: Int,
        thumbHeightPx: Int,
        startMs: Long,
        endMs: Long,
    ): List<Bitmap> {
        if (sourceUri.isBlank() || count <= 0 || thumbHeightPx <= 0) return emptyList()
        val key = Key(sourceUri, count, thumbHeightPx)
        cache[key]?.let { return it }
        return decodeLock.withLock {
            cache[key]?.let { return@withLock it }
            val frames = withContext(Dispatchers.IO) {
                decode(context, sourceUri, count, thumbHeightPx, startMs, endMs)
            }
            cache[key] = frames
            frames
        }
    }

    private fun decode(
        context: Context,
        sourceUri: String,
        count: Int,
        thumbHeightPx: Int,
        startMs: Long,
        endMs: Long,
    ): List<Bitmap> {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(sourceUri)
            when (uri.scheme?.lowercase()) {
                null -> retriever.setDataSource(sourceUri)
                "file" -> retriever.setDataSource(uri.path ?: sourceUri)
                else -> retriever.setDataSource(context, uri)
            }

            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(0L)
                ?: 0L
            val rangeStart = startMs.coerceAtLeast(0L)
            val rangeEnd = when {
                endMs > rangeStart -> endMs
                durationMs > rangeStart -> durationMs
                else -> rangeStart + 1L
            }
            val spanMs = (rangeEnd - rangeStart).coerceAtLeast(1L)

            val videoWidth = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?.coerceAtLeast(1)
                ?: 16
            val videoHeight = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?.coerceAtLeast(1)
                ?: 9
            val targetHeight = thumbHeightPx.coerceAtLeast(1)
            val targetWidth = (targetHeight.toFloat() * videoWidth / videoHeight)
                .roundToInt()
                .coerceAtLeast(1)

            val frames = ArrayList<Bitmap>(count)
            for (index in 0 until count) {
                val fraction = if (count == 1) {
                    0.5f
                } else {
                    index.toFloat() / (count - 1).toFloat()
                }
                val timeUs = (rangeStart + (spanMs * fraction).toLong()) * 1_000L
                val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    runCatching {
                        retriever.getScaledFrameAtTime(
                            timeUs,
                            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                            targetWidth,
                            targetHeight,
                        )
                    }.getOrNull()
                } else {
                    null
                } ?: retriever.getFrameAtTime(
                    timeUs,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                )?.let { downscale(it, targetWidth, targetHeight) }

                if (frame != null) frames += frame
            }
            frames
        } catch (_: Exception) {
            emptyList()
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun downscale(bitmap: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        if (bitmap.width == targetWidth && bitmap.height == targetHeight) return bitmap
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            targetWidth.coerceAtLeast(1),
            targetHeight.coerceAtLeast(1),
            true,
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}
