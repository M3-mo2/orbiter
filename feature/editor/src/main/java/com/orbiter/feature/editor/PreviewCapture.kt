package com.orbiter.feature.editor

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import java.io.File
import java.io.FileOutputStream

/**
 * Copies the current preview frame through PixelCopy and writes it into
 * `Pictures/ORBITER`. API 24 is the first release with PixelCopy; older devices are
 * rejected rather than falling back to a screenshot of the whole window.
 */
internal fun capturePreviewFrameToGallery(
    context: Context,
    surfaceView: SurfaceView,
    onResult: (Boolean) -> Unit,
) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
        onResult(false)
        return
    }
    val width = surfaceView.width
    val height = surfaceView.height
    if (width <= 0 || height <= 0) {
        onResult(false)
        return
    }
    val bitmap = try {
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    } catch (_: IllegalArgumentException) {
        onResult(false)
        return
    }
    try {
        PixelCopy.request(
            surfaceView,
            bitmap,
            { result ->
                if (result == PixelCopy.SUCCESS) {
                    val saved = saveBitmap(context, bitmap)
                    bitmap.recycle()
                    onResult(saved)
                } else {
                    bitmap.recycle()
                    onResult(false)
                }
            },
            Handler(Looper.getMainLooper()),
        )
    } catch (_: IllegalArgumentException) {
        bitmap.recycle()
        onResult(false)
    }
}

private fun saveBitmap(context: Context, bitmap: Bitmap): Boolean {
    val name = "ORBITER_${System.currentTimeMillis()}.png"
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        saveThroughMediaStore(context, bitmap, name)
    } else {
        saveToPublicPictures(context, bitmap, name)
    }
}

private fun saveThroughMediaStore(
    context: Context,
    bitmap: Bitmap,
    name: String,
): Boolean {
    val resolver = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(
            MediaStore.Images.Media.RELATIVE_PATH,
            "${Environment.DIRECTORY_PICTURES}/ORBITER",
        )
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: return false
    val wrote = try {
        resolver.openOutputStream(uri)?.use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        } ?: false
    } catch (_: Exception) {
        false
    }
    if (!wrote) {
        resolver.delete(uri, null, null)
        return false
    }
    val ready = ContentValues().apply {
        put(MediaStore.Images.Media.IS_PENDING, 0)
    }
    resolver.update(uri, ready, null, null)
    return true
}

private fun saveToPublicPictures(
    context: Context,
    bitmap: Bitmap,
    name: String,
): Boolean {
    val directory = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
        "ORBITER",
    )
    if (!directory.exists() && !directory.mkdirs()) return false
    val file = File(directory, name)
    val wrote = try {
        FileOutputStream(file).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
    } catch (_: Exception) {
        false
    }
    if (wrote) {
        MediaScannerConnection.scanFile(
            context,
            arrayOf(file.absolutePath),
            arrayOf("image/png"),
            null,
        )
    }
    return wrote
}
