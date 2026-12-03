package com.orbiter.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.model.Layer
import com.orbiter.core.ui.theme.OrbiterPalette
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

/**
 * The reference's Layer menu, in its own order: Media, Video, Image, Text, Sticker,
 * Handwriting, Effect, Group. One item opens its panel in place; the row stays visible.
 */
enum class LayerMenuItem(val label: String) {
    MEDIA("Media"),
    VIDEO("Video"),
    IMAGE("Image"),
    TEXT("Text"),
    STICKER("Sticker"),
    HANDWRITING("Handwriting"),
    EFFECT("Effect"),
    GROUP("Group"),
}

/** The eight swatches the reference offers in its text and handwriting tools. */
internal val LayerColorChoices: List<Int> = listOf(
    0xFFFFFFFF.toInt(),
    0xFF111111.toInt(),
    0xFFF95050.toInt(),
    0xFF07A499.toInt(),
    0xFF6843D3.toInt(),
    0xFFFFC145.toInt(),
    0xFF4F8EF7.toInt(),
    0xFF63D471.toInt(),
)

private data class StickerChoice(val label: String, val shape: String)

private val StickerChoices = listOf(
    StickerChoice("Circle", "circle"),
    StickerChoice("Square", "square"),
    StickerChoice("Star", "star"),
    StickerChoice("Arrow", "arrow"),
    StickerChoice("Heart", "heart"),
    StickerChoice("Bubble", "bubble"),
)

@Composable
fun LayerSheet(
    onEvent: (EditorEvent) -> Unit = {},
    onPickImage: () -> Unit = {},
    modifier: Modifier = Modifier,
    initialItem: LayerMenuItem? = null,
) {
    var selectedName by rememberSaveable {
        mutableStateOf(initialItem?.name)
    }
    val selected = LayerMenuItem.entries.firstOrNull { it.name == selectedName }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(EditorStructureTokens.optionBackground)
            .testTag("editor.layerSheet"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LayerMenuItem.entries.forEach { item ->
                LayerMenuItemButton(
                    item = item,
                    selected = item == selected,
                    onClick = {
                        selectedName = item.name
                        if (item == LayerMenuItem.IMAGE) {
                            onPickImage()
                        }
                    },
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            when (selected) {
                LayerMenuItem.TEXT -> TextLayerPanel(onEvent)
                LayerMenuItem.STICKER -> StickerLayerPanel(onEvent)
                LayerMenuItem.HANDWRITING -> HandwritingLayerPanel(onEvent)
                LayerMenuItem.IMAGE -> ImageLayerPanel(onPickImage)
                LayerMenuItem.MEDIA -> LayerStubPanel("Media", "Media layers arrive in a later milestone.")
                LayerMenuItem.VIDEO -> LayerStubPanel("Video", "Video layers arrive in a later milestone.")
                LayerMenuItem.EFFECT -> LayerStubPanel("Effect", "Effect layers arrive in a later milestone.")
                LayerMenuItem.GROUP -> LayerStubPanel("Group", "Grouped layers arrive in a later milestone.")
                null -> Text(
                    text = "Choose a layer type",
                    color = OrbiterPalette.AccentMuted,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@Composable
private fun LayerMenuItemButton(
    item: LayerMenuItem,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (selected) OrbiterPalette.Selected else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .testTag("editor.layer.item")
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LayerItemGlyph(
            item = item,
            tint = if (selected) OrbiterPalette.Accent else OrbiterPalette.AccentMuted,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.label,
            color = if (selected) OrbiterPalette.Accent else OrbiterPalette.OnSurface,
            fontSize = 11.sp,
            lineHeight = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun LayerItemGlyph(item: LayerMenuItem, tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = 1.5.dp.toPx())
        val w = size.width
        val h = size.height
        when (item) {
            LayerMenuItem.MEDIA -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.1f, h * 0.2f),
                    size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.6f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
                drawCircle(tint, w * 0.08f, Offset(w * 0.68f, h * 0.38f))
            }
            LayerMenuItem.VIDEO -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.1f, h * 0.3f),
                    size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.42f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
                val lens = Path().apply {
                    moveTo(w * 0.38f, h * 0.38f)
                    lineTo(w * 0.62f, h * 0.51f)
                    lineTo(w * 0.38f, h * 0.64f)
                    close()
                }
                drawPath(lens, tint)
            }
            LayerMenuItem.IMAGE -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.1f, h * 0.2f),
                    size = androidx.compose.ui.geometry.Size(w * 0.8f, h * 0.6f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
                val mountain = Path().apply {
                    moveTo(w * 0.18f, h * 0.72f)
                    lineTo(w * 0.4f, h * 0.44f)
                    lineTo(w * 0.56f, h * 0.62f)
                    lineTo(w * 0.7f, h * 0.5f)
                    lineTo(w * 0.84f, h * 0.72f)
                }
                drawPath(mountain, tint, style = stroke)
            }
            LayerMenuItem.TEXT -> {
                drawLine(tint, Offset(w * 0.2f, h * 0.24f), Offset(w * 0.8f, h * 0.24f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.5f, h * 0.24f), Offset(w * 0.5f, h * 0.8f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.34f, h * 0.8f), Offset(w * 0.66f, h * 0.8f), 1.5.dp.toPx())
            }
            LayerMenuItem.STICKER -> {
                drawPath(starPath(w, h), tint, style = stroke)
            }
            LayerMenuItem.HANDWRITING -> {
                val brush = Path().apply {
                    moveTo(w * 0.18f, h * 0.7f)
                    cubicTo(w * 0.34f, h * 0.2f, w * 0.58f, h * 0.86f, w * 0.82f, h * 0.3f)
                }
                drawPath(brush, tint, style = stroke)
            }
            LayerMenuItem.EFFECT -> {
                drawCircle(tint, w * 0.22f, Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawLine(tint, Offset(w * 0.5f, h * 0.06f), Offset(w * 0.5f, h * 0.18f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.5f, h * 0.82f), Offset(w * 0.5f, h * 0.94f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.06f, h * 0.5f), Offset(w * 0.18f, h * 0.5f), 1.5.dp.toPx())
                drawLine(tint, Offset(w * 0.82f, h * 0.5f), Offset(w * 0.94f, h * 0.5f), 1.5.dp.toPx())
            }
            LayerMenuItem.GROUP -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.08f, h * 0.22f),
                    size = androidx.compose.ui.geometry.Size(w * 0.5f, h * 0.38f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(w * 0.3f, h * 0.42f),
                    size = androidx.compose.ui.geometry.Size(w * 0.5f, h * 0.38f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()),
                    style = stroke,
                )
            }
        }
    }
}

@Composable
private fun TextLayerPanel(onEvent: (EditorEvent) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var colorArgb by rememberSaveable { mutableStateOf(Layer.DEFAULT_COLOR_ARGB) }
    var sizeSp by rememberSaveable { mutableStateOf(Layer.DEFAULT_FONT_SIZE_SP) }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.widthIn(min = 180.dp).weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Text layer",
                color = OrbiterPalette.OnSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = false,
                textStyle = TextStyle(
                    color = Color(colorArgb),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                cursorBrush = SolidColor(OrbiterPalette.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(OrbiterPalette.Surface)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("editor.layer.text.field"),
            )
            Text(
                text = "Size ${sizeSp.roundToInt()} sp",
                color = OrbiterPalette.AccentMuted,
                fontSize = 11.sp,
            )
            Slider(
                value = sizeSp,
                valueRange = 8f..96f,
                onValueChange = { sizeSp = it },
                modifier = Modifier.testTag("editor.layer.text.size"),
            )
        }
        Column(
            modifier = Modifier.width(180.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "Colour",
                color = OrbiterPalette.AccentMuted,
                fontSize = 11.sp,
            )
            LayerColorRow(
                selected = colorArgb,
                onSelect = { colorArgb = it },
            )
            Spacer(modifier = Modifier.height(2.dp))
            Button(
                onClick = {
                    onEvent(EditorEvent.AddTextLayer(text, colorArgb, sizeSp))
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = OrbiterPalette.Accent,
                    contentColor = OrbiterPalette.OnAccent,
                ),
                modifier = Modifier.testTag("editor.layer.text.add"),
            ) {
                Text(text = "Add text")
            }
        }
    }
}

@Composable
private fun StickerLayerPanel(onEvent: (EditorEvent) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = "Sticker layer",
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        StickerChoices.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { choice ->
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(OrbiterPalette.Surface)
                            .clickable {
                                onEvent(
                                    EditorEvent.AddStickerLayer(
                                        shape = choice.shape,
                                        colorArgb = Layer.DEFAULT_COLOR_ARGB,
                                    ),
                                )
                            }
                            .testTag("editor.layer.sticker.${choice.shape}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            StickerGlyph(
                                shape = choice.shape,
                                color = OrbiterPalette.OnSurface,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = choice.label,
                                color = OrbiterPalette.AccentMuted,
                                fontSize = 8.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerGlyph(
    shape: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        drawStickerShape(shape, color)
    }
}

private fun DrawScope.drawStickerShape(shape: String, color: Color) {
    val w = size.width
    val h = size.height
    when (shape) {
        "circle" -> drawCircle(color, radius = minOf(w, h) * 0.42f)
        "square" -> drawRect(
            color,
            topLeft = Offset(w * 0.12f, h * 0.12f),
            size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.76f),
        )
        "star" -> drawPath(starPath(w, h), color)
        "arrow" -> {
            val path = Path().apply {
                moveTo(w * 0.12f, h * 0.46f)
                lineTo(w * 0.62f, h * 0.46f)
                lineTo(w * 0.62f, h * 0.24f)
                lineTo(w * 0.9f, h * 0.5f)
                lineTo(w * 0.62f, h * 0.76f)
                lineTo(w * 0.62f, h * 0.54f)
                lineTo(w * 0.12f, h * 0.54f)
                close()
            }
            drawPath(path, color)
        }
        "heart" -> {
            val path = Path().apply {
                moveTo(w * 0.5f, h * 0.86f)
                cubicTo(w * 0.08f, h * 0.56f, w * 0.12f, h * 0.14f, w * 0.5f, h * 0.3f)
                cubicTo(w * 0.88f, h * 0.14f, w * 0.92f, h * 0.56f, w * 0.5f, h * 0.86f)
                close()
            }
            drawPath(path, color)
        }
        "bubble" -> {
            val path = Path().apply {
                addRoundRect(
                    androidx.compose.ui.geometry.RoundRect(
                        w * 0.08f,
                        h * 0.12f,
                        w * 0.92f,
                        h * 0.7f,
                        w * 0.12f,
                        w * 0.12f,
                    ),
                )
                moveTo(w * 0.28f, h * 0.7f)
                lineTo(w * 0.22f, h * 0.92f)
                lineTo(w * 0.48f, h * 0.7f)
                close()
            }
            drawPath(path, color)
        }
    }
}

@Composable
private fun HandwritingLayerPanel(onEvent: (EditorEvent) -> Unit) {
    val context = LocalContext.current
    var colorArgb by rememberSaveable { mutableStateOf(Layer.DEFAULT_COLOR_ARGB) }
    var width by rememberSaveable { mutableStateOf(6f) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LayerColorChoices.take(6).forEach { choice ->
                    ColorSwatch(choice, selected = choice == colorArgb) { colorArgb = it }
                }
            }
            Slider(
                value = width,
                valueRange = 2f..24f,
                onValueChange = { width = it },
                modifier = Modifier.height(28.dp),
            )
        }
        Column(
            modifier = Modifier.weight(2f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(OrbiterPalette.Surface)
                    .onSizeChanged { canvasSize = it }
                    .testTag("editor.layer.handwriting.canvas"),
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(width, colorArgb) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    currentStroke = listOf(offset)
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    currentStroke = currentStroke + change.position
                                },
                                onDragEnd = {
                                    if (currentStroke.size > 1) {
                                        strokes.add(currentStroke)
                                    }
                                    currentStroke = emptyList()
                                },
                                onDragCancel = { currentStroke = emptyList() },
                            )
                        },
                ) {
                    val strokeWidth = width
                    strokes.forEach { points ->
                        drawFreehand(points, Color(colorArgb), strokeWidth)
                    }
                    if (currentStroke.isNotEmpty()) {
                        drawFreehand(currentStroke, Color(colorArgb), strokeWidth)
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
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

@Composable
private fun ImageLayerPanel(onPickImage: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "Image layer",
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = "Pick a photo and it is added as its own layer at the playhead.",
            color = OrbiterPalette.AccentMuted,
            fontSize = 12.sp,
        )
        Button(
            onClick = onPickImage,
            colors = ButtonDefaults.buttonColors(
                containerColor = OrbiterPalette.Accent,
                contentColor = OrbiterPalette.OnAccent,
            ),
            modifier = Modifier.testTag("editor.layer.image.pick"),
        ) {
            Text(text = "Choose photo")
        }
    }
}

@Composable
private fun LayerStubPanel(title: String, message: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "$title layer",
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = message,
            color = OrbiterPalette.AccentMuted,
            fontSize = 12.sp,
        )
        TextButton(onClick = { }) {
            Text(text = "Coming soon", color = OrbiterPalette.AccentMuted, fontSize = 11.sp)
        }
    }
}

@Composable
internal fun LayerColorRow(
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LayerColorChoices.forEach { choice ->
            ColorSwatch(choice, selected = choice == selected, onSelect = onSelect)
        }
    }
}

@Composable
private fun ColorSwatch(
    colorArgb: Int,
    selected: Boolean,
    onSelect: (Int) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(if (selected) 26.dp else 22.dp)
            .clip(CircleShape)
            .background(Color(colorArgb))
            .clickable { onSelect(colorArgb) }
            .testTag("editor.layer.color"),
    )
}

private fun starPath(w: Float, h: Float): Path {
    val cx = w / 2f
    val cy = h / 2f
    val outer = minOf(w, h) * 0.46f
    val inner = outer * 0.44f
    return Path().apply {
        for (index in 0 until 10) {
            val radius = if (index % 2 == 0) outer else inner
            val angle = -Math.PI / 2.0 + index * Math.PI / 5.0
            val x = (cx + radius * Math.cos(angle)).toFloat()
            val y = (cy + radius * Math.sin(angle)).toFloat()
            if (index == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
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
