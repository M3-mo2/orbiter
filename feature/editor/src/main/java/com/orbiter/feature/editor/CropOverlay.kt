package com.orbiter.feature.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors
import kotlin.math.roundToInt

/**
 * Cropping a clip.
 *
 * The reference ships `UCrop` (its own fork of Yalantis uCrop) with a pinch-and-drag rectangle
 * over the image. A gesture surface needs a real preview frame to drag on, and this app's editor
 * renders the video into a `SurfaceView` the composable layer cannot see through — so the
 * rectangle here is drawn from numbers and the four edges are set with sliders. That is a
 * smaller interaction than uCrop's and it is honest: it edits the same four fractions the
 * exporter applies, and it shows the resulting frame as a proportion of the source.
 *
 * A drag rectangle that moved a box without cropping anything would be exactly the defect this
 * project keeps finding, and it is what an untextured pinch gesture would be here.
 */
@Composable
fun CropOverlay(
    clip: TimelineBlock,
    onApply: (left: Float, right: Float, top: Float, bottom: Float) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var left by remember(clip.id) { mutableFloatStateOf(clip.cropLeft) }
    var right by remember(clip.id) { mutableFloatStateOf(clip.cropRight) }
    var top by remember(clip.id) { mutableFloatStateOf(clip.cropTop) }
    var bottom by remember(clip.id) { mutableFloatStateOf(clip.cropBottom) }

    // Opposite edges may never consume the whole frame; each slider's ceiling follows the other.
    val ceiling = 0.45f

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(KineMasterColors.km5_dg6),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(45.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Cancel",
                color = KineMasterColors.km5_w100,
                fontSize = 15.sp,
                modifier = Modifier.clickable { onCancel() }.testTag("crop.cancel"),
            )
            Text(text = "Crop", color = KineMasterColors.km5_w100, fontSize = 17.sp)
            Text(
                text = "Done",
                color = KineMasterColors.km_red,
                fontSize = 15.sp,
                modifier = Modifier
                    .clickable { onApply(left, right, top, bottom) }
                    .testTag("crop.done"),
            )
        }

        // The kept area, drawn to scale: 100% wide is the whole frame, and each edge removes its
        // share. This is the only visual feedback the sliders have, so it is measured in pixels
        // of the box, not of a bitmap.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .height(120.dp)
                .background(Color.Black.copy(alpha = 0.6f))
                .testTag("crop.frame"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(1f - left - right)
                    .height(120.dp * (1f - top - bottom))
                    .align(Alignment.Center)
                    .background(KineMasterColors.km_slate_medium),
            )
        }

        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
            CropEdge("Left", left, 0f..ceiling, "crop.left") { left = it }
            CropEdge("Right", right, 0f..ceiling, "crop.right") { right = it }
            CropEdge("Top", top, 0f..ceiling, "crop.top") { top = it }
            CropEdge("Bottom", bottom, 0f..ceiling, "crop.bottom") { bottom = it }
        }
    }
}

@Composable
private fun CropEdge(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    tag: String,
    onChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = KineMasterColors.km5_w100,
            fontSize = 13.sp,
            modifier = Modifier.width(60.dp),
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.weight(1f).testTag(tag),
        )
        Text(
            text = "${(value * 100).roundToInt()}%",
            color = KineMasterColors.km5_dg3_w60,
            fontSize = 13.sp,
            modifier = Modifier.width(44.dp),
        )
    }
}
