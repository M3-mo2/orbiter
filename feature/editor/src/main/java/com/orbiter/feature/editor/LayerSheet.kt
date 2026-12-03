package com.orbiter.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.OrbiterPalette

/**
 * The five rows of the reference's `layer_selection_popup.xml`, in its order and at its
 * measured heights. It is a popup anchored beside the Layer tool, not a screen or a tray.
 */
enum class LayerMenuItem(
    val label: String,
    val height: Dp,
    /** Set for an item the reference offers but whose flow ORBITER has not built yet. */
    val unavailableReason: String? = null,
) {
    MEDIA("Media", 24.dp, "Media layers are not ready yet."),
    EFFECT("Effect", 28.dp, "Effect layers are not ready yet."),
    STICKER("Sticker", 32.dp),
    TEXT("Text", 28.dp),
    HANDWRITING("Handwriting", 24.dp),
}

/** Measurements read from the reference's popup layout. */
object LayerMenuMetrics {
    val width = 160.dp
    val height = 196.dp
    val textColumnWidth = 104.dp
    val separatorHeight = 1.dp
}

/** The reference's sticker guidance, shown until the sticker is first moved. */
val StickerGuideLines: List<String> = listOf(
    "1. Drag to move",
    "2. Pinch to change size(or rotate)",
    "3. Tap to paste",
)

/** The reference's confirmation after applying a text style to every text layer. */
const val APPLIED_TO_ALL_TEXT_LAYERS = "Applied to all text layers."

/** The eight swatches the reference offers in its text tools. */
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

/**
 * The reference masks the popup with an angled panel rather than a rounded rectangle.
 * The text column hugs the left edge and the opposite corner is cut away.
 */
private val LayerPopupShape: Shape = GenericShape { size, _ ->
    val cut = size.height * 0.16f
    moveTo(0f, 0f)
    lineTo(size.width, 0f)
    lineTo(size.width, size.height - cut)
    lineTo(size.width - cut, size.height)
    lineTo(0f, size.height)
    close()
}

/**
 * The Layer tool's popup: 160 x 196 dip with a 104 dip text column, five entries at
 * 24/28/32/28/24 dip and a 1 dip separator between them.
 *
 * Media and Effect carry the reference labels but no flow yet, so choosing one keeps the
 * popup open and reports what is missing; the other rows call [onSelect].
 */
@Composable
fun LayerMenuPopup(
    onSelect: (LayerMenuItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    var message by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .width(LayerMenuMetrics.width)
            .height(LayerMenuMetrics.height)
            .clip(LayerPopupShape)
            .background(OrbiterPalette.Surface)
            .testTag("editor.layerMenu.popup"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 12.dp, top = 16.dp, end = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .width(LayerMenuMetrics.textColumnWidth)
                    .testTag("editor.layerMenu.column"),
            ) {
                LayerMenuItem.entries.forEachIndexed { index, item ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(LayerMenuMetrics.separatorHeight)
                                .background(OrbiterPalette.Selected),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(item.height)
                            .clickable {
                                val reason = item.unavailableReason
                                if (reason != null) {
                                    message = reason
                                } else {
                                    onSelect(item)
                                }
                            }
                            .testTag("editor.layerMenu.row.${item.name.lowercase()}"),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = item.label,
                            color = OrbiterPalette.OnSurface,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
            message?.let { text ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = text,
                    color = OrbiterPalette.AccentMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                    modifier = Modifier.testTag("editor.layerMenu.message"),
                )
            }
        }
    }
}

/**
 * The reference's three sticker lines, in order. They are shown only while the sticker
 * has not been dragged yet.
 */
@Composable
fun StickerGuidePanel(
    moved: Boolean,
    modifier: Modifier = Modifier,
) {
    if (moved) return
    Column(
        modifier = modifier.testTag("editor.sticker.guide"),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        StickerGuideLines.forEach { line ->
            Text(
                text = line,
                color = OrbiterPalette.AccentMuted,
                fontSize = 11.sp,
                maxLines = 1,
            )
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
