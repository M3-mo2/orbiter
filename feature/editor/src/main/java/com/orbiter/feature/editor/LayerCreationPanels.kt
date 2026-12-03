package com.orbiter.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.Layer
import com.orbiter.core.ui.theme.OrbiterPalette
import java.io.File
import java.io.FileOutputStream

/**
 * The handwriting surface the Layer popup opens when its Handwriting row is chosen.
 * It stays a panel over the editor; there is no separate handwriting screen.
 */
@Composable
internal fun HandwritingLayerPanel(
    onEvent: (EditorEvent) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var colorArgb by remember { mutableStateOf(Layer.DEFAULT_COLOR_ARGB) }
    var width by remember { mutableStateOf(6f) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Column(
        modifier = modifier
            .background(OrbiterPalette.Surface)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Handwriting",
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
        )
        LayerColorRow(
            selected = colorArgb,
            onSelect = { colorArgb = it },
        )
        Slider(
            value = width,
            valueRange = 2f..24f,
            onValueChange = { width = it },
            modifier = Modifier.height(28.dp),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(OrbiterPalette.Background)
                .onSizeChanged { canvasSize = it }
                .testTag("editor.layer.handwriting.canvas"),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(width, colorArgb) {
                        detectDragGestures(
                            onDragStart = { offset -> currentStroke = listOf(offset) },
                            onDrag = { change, _ ->
                                change.consume()
                                currentStroke = currentStroke + change.position
                            },
                            onDragEnd = {
                                if (currentStroke.size > 1) strokes.add(currentStroke)
                                currentStroke = emptyList()
                            },
                            onDragCancel = { currentStroke = emptyList() },
                        )
                    },
            ) {
                strokes.forEach { points ->
                    drawFreehand(points, Color(colorArgb), width)
                }
                if (currentStroke.isNotEmpty()) {
                    drawFreehand(currentStroke, Color(colorArgb), width)
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onClose) {
                Text(text = "Cancel", color = OrbiterPalette.AccentMuted, fontSize = 11.sp)
            }
            TextButton(
                onClick = {
                    strokes.clear()
                    currentStroke = emptyList()
                },
            ) {
                Text(text = "Clear", color = OrbiterPalette.AccentMuted, fontSize = 11.sp)
            }
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    val size = canvasSize
                    val uri = rasteriseHandwriting(
                        context = context,
                        strokes = strokes.toList(),
                        colorArgb = colorArgb,
                        strokeWidthPx = width,
                        widthPx = size.width.coerceAtLeast(1),
                        heightPx = size.height.coerceAtLeast(1),
                    )
                    if (uri != null) {
                        onEvent(EditorEvent.AddHandwritingLayer(uri))
                        onClose()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = OrbiterPalette.Accent,
                    contentColor = OrbiterPalette.OnAccent,
                ),
                modifier = Modifier.testTag("editor.layer.handwriting.done"),
            ) {
                Text(text = "Done", fontSize = 12.sp)
            }
        }
    }
}

private fun DrawScope.drawFreehand(
    points: List<Offset>,
    color: Color,
    strokeWidth: Float,
) {
    if (points.isEmpty()) return
    if (points.size == 1) {
        drawCircle(color, radius = strokeWidth / 2f, center = points.first())
        return
    }
    val path = Path().apply {
        moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { point -> lineTo(point.x, point.y) }
    }
    drawPath(path, color, style = Stroke(width = strokeWidth))
}

private fun rasteriseHandwriting(
    context: Context,
    strokes: List<List<Offset>>,
    colorArgb: Int,
    strokeWidthPx: Float,
    widthPx: Int,
    heightPx: Int,
): String? {
    if (strokes.isEmpty() || widthPx <= 0 || heightPx <= 0) return null
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bitmap)
    val paint = AndroidPaint().apply {
        color = colorArgb
        style = AndroidPaint.Style.STROKE
        strokeWidth = strokeWidthPx
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
        isAntiAlias = true
    }
    strokes.forEach { points ->
        if (points.size == 1) {
            val point = points.first()
            canvas.drawCircle(point.x, point.y, strokeWidthPx / 2f, paint)
        } else {
            val path = AndroidPath().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { point -> lineTo(point.x, point.y) }
            }
            canvas.drawPath(path, paint)
        }
    }
    val file = File(context.cacheDir, "orbiter-handwriting-${System.currentTimeMillis()}.png")
    FileOutputStream(file).use { output ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
    }
    bitmap.recycle()
    return Uri.fromFile(file).toString()
}
