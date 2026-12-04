package com.orbiter.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The reference's button surface: three stacked layers, not one fill.
 *
 * Every button in the reference is built the same way — an outer rim inset zero, a body inset 2dp,
 * and a 1dp white hairline between them at 2% alpha. Read out of
 * `bt_surface_rectangle_enabled.xml`:
 *
 * ```
 * layer 1  0.0dp   #15191D           the dark edge
 * layer 2  2.0dp   #2E2C3C / #24222F  body, enabled / pressed
 * layer 3  2.5dp   #FFFFFF @ 2%      1dp stroke — the bevel
 * ```
 *
 * and `bt_surface_circle_enabled.xml`, which is the same idea at radius 17 / 14 / 13.5.
 *
 * This replaced a flat `Box` with a background colour, which is what made every button in this app
 * look like a rectangle rather than like a button. A flat fill is not a simplification of this
 * surface; it is a different surface, and the eye notices at any size.
 */
object KineSurfaceDefaults {

    /** The dark edge that survives when the body is inset. */
    val Rim = Color(0xFF15191D)

    /** The body, by state. Selected is deliberately the same as enabled: the reference shows
     * selection by tinting the icon red, not by changing the surface. */
    val BodyEnabled = Color(0xFF2E2C3C)
    val BodyPressed = Color(0xFF24222F)
    val BodySelected = BodyEnabled
    val BodyDisabled = Color(0xFF1E1C26)

    /** The 1dp hairline at 2% white. This is the detail that reads as a bevel. */
    val Hairline = Color(0x05FFFFFF)

    val RectShapeRadius = 4.dp
    val CircleRadius = 17.dp

    /** The reference's own declared size for the rectangle surface. */
    val RectWidth = 68.dp
    val RectHeight = 36.dp

    /** The reference's own declared size for the circle surface. */
    val CircleSize = 34.dp
}

/** The four states the reference's selectors distinguish. */
enum class KineSurfaceState { Enabled, Pressed, Selected, Disabled }

/** Which of the two surfaces the reference ships. */
enum class KineSurfaceShape { Rectangle, Circle }

/**
 * Paints the reference's surface.
 *
 * [content] is drawn on top of the body layer, inset by the same 2dp the body is, so an icon
 * centred in this box is centred in the reference's box.
 */
@Composable
fun KineSurface(
    modifier: Modifier = Modifier,
    shape: KineSurfaceShape = KineSurfaceShape.Rectangle,
    state: KineSurfaceState = KineSurfaceState.Enabled,
    cornerRadius: Dp = KineSurfaceDefaults.RectShapeRadius,
    rim: Color = KineSurfaceDefaults.Rim,
    body: Color? = null,
    content: @Composable () -> Unit = {},
) {
    val bodyColor = body ?: when (state) {
        KineSurfaceState.Enabled -> KineSurfaceDefaults.BodyEnabled
        KineSurfaceState.Pressed -> KineSurfaceDefaults.BodyPressed
        KineSurfaceState.Selected -> KineSurfaceDefaults.BodySelected
        KineSurfaceState.Disabled -> KineSurfaceDefaults.BodyDisabled
    }
    val outerShape = when (shape) {
        KineSurfaceShape.Circle -> CircleShape
        KineSurfaceShape.Rectangle -> RoundedCornerShape(cornerRadius)
    }
    val bodyShape = when (shape) {
        KineSurfaceShape.Circle -> CircleShape
        KineSurfaceShape.Rectangle -> RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(0.dp))
    }

    Box(modifier = modifier.clip(outerShape).background(rim)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.dp)
                .clip(bodyShape)
                .background(bodyColor),
        ) {
            // The hairline sits inside the body, one step further in than the body's own inset.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(0.5.dp)
                    .clip(bodyShape)
                    .background(KineSurfaceDefaults.Hairline),
            )
            Box(
                modifier = Modifier.fillMaxSize().padding(0.5.dp),
            ) {
                content()
            }
        }
    }
}

/**
 * The reference's primary fill: a gradient, not a red.
 *
 * `rect_gradient_red_round_enabled.xml` is
 * `<gradient startColor="#F8C17E" endColor="#FF5B5B" angle="0"/>` at 10dp corners. Ours was flat
 * `#FF5B5B`, which is the shadow of that gradient, and a flat fill cannot read as a lit surface.
 */
@Composable
fun kinePrimaryBrush(): Brush = Brush.horizontalGradient(
    colors = listOf(Color(0xFFF8C17E), Color(0xFFFF5B5B)),
)
