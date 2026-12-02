package com.orbiter.core.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri

/** Reads a source's real duration before the timeline gives it a placeholder length. */
class MediaDurationReader(private val context: Context) {

    fun readDurationMs(sourceUri: String): Long? {
        if (sourceUri.isBlank()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(sourceUri)
            if (uri.scheme == null) {
                retriever.setDataSource(sourceUri)
            } else {
                retriever.setDataSource(context, uri)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0L }
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
                // Nothing left to release.
            }
        }
    }
}
