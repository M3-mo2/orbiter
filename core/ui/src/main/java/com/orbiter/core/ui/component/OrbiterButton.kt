package com.orbiter.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors
import com.orbiter.core.ui.theme.KineMasterShapes
import com.orbiter.core.ui.theme.KineMasterType

/**
 * The three button fills read from the reference's selector drawables.
 *
 * The secondary grey is not in `colors.xml`, so it cannot be emitted by
 * `tools/gen_theme.py`; it is kept here next to the selector that defines it.
 *
 * TODO(b3-editor): route feature/editor/ExportSheet.kt, LayerSheet.kt,
 * EditorPanels.kt, EditorScreen.kt and AudioSheet.kt through this composable.
 */
enum class OrbiterButtonVariant { Primary, Secondary, Light }

object OrbiterButtonDefaults {
    /**
     * The reference's primary fill is a **gradient**, not a flat red.
     *
     * `rect_gradient_red_round_enabled.xml` is
     * `<gradient startColor="#F8C17E" endColor="#FF5B5B" angle="0"/>` at 10dp corners. This app
     * used a flat `#FF5B5B`, which is the dark end of that gradient — and a flat fill cannot read
     * as a lit surface no matter what colour it is.
     */
    val PrimaryBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFFF8C17E), Color(0xFFFF5B5B)),
    )

    val PrimaryLight = Color(0xFFF8C17E)
    val PrimaryRed = Color(0xFFFF5B5B)

    /** `rect_gradient_red_round_enabled` corners. */
    val RectCornerRadius = 10.dp

    /** selector_button_labeltype_singleline_* — a pill, 100 dp. */
    val CornerRadius = KineMasterShapes.button.dp
    val Shape = RoundedCornerShape(CornerRadius)
    val Height = 48.dp
    val HorizontalPadding = 24.dp

    /** KM6RedEnableButton. */
    val Primary = KineMasterColors.km5_red2

    /** KM6GrayEnableButton — #43454A. */
    val Secondary = Color(0xFF43454A)

    /** KM6WhiteEnableButton. */
    val Light = KineMasterColors.km_white
    val LightContent = KineMasterColors.km_red

    /** The shared disabled fill; the reference drops the border too. */
    val Disabled = KineMasterColors.km5_dg1

    val OnPrimary = KineMasterColors.km_white
    val OnSecondary = KineMasterColors.km_white
}

@Composable
fun OrbiterButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: OrbiterButtonVariant = OrbiterButtonVariant.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: ImageVector? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val restingFill = when (variant) {
        OrbiterButtonVariant.Primary -> OrbiterButtonDefaults.Primary
        OrbiterButtonVariant.Secondary -> OrbiterButtonDefaults.Secondary
        OrbiterButtonVariant.Light -> OrbiterButtonDefaults.Light
    }
    val restingContent = when (variant) {
        OrbiterButtonVariant.Primary -> OrbiterButtonDefaults.OnPrimary
        OrbiterButtonVariant.Secondary -> OrbiterButtonDefaults.OnSecondary
        OrbiterButtonVariant.Light -> OrbiterButtonDefaults.LightContent
    }
    val fill = when {
        !enabled -> OrbiterButtonDefaults.Disabled
        pressed -> darken(restingFill)
        else -> restingFill
    }
    val content = if (!enabled) KineMasterColors.km5_dg3_w10_w30 else restingContent
    val interactiveEnabled = enabled && !loading

    // The gradient is painted on the Button itself: Material3's container colour cannot hold a
    // brush, so the container goes transparent and the brush is the background.
    val usesGradient = variant == OrbiterButtonVariant.Primary && enabled
    Button(
        onClick = onClick,
        modifier = modifier
            .height(OrbiterButtonDefaults.Height)
            .then(
                if (usesGradient) {
                    Modifier.background(OrbiterButtonDefaults.PrimaryBrush, OrbiterButtonDefaults.Shape)
                } else {
                    Modifier
                },
            ),
        enabled = interactiveEnabled,
        shape = OrbiterButtonDefaults.Shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (usesGradient) Color.Transparent else fill,
            contentColor = content,
            disabledContainerColor = fill,
            disabledContentColor = content,
        ),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            disabledElevation = 0.dp,
        ),
        contentPadding = PaddingValues(
            start = OrbiterButtonDefaults.HorizontalPadding,
            end = OrbiterButtonDefaults.HorizontalPadding,
            top = 0.dp,
            bottom = 0.dp,
        ),
        interactionSource = interaction,
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = content,
                strokeWidth = 2.dp,
            )
        } else {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                        tint = content,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    fontSize = KineMasterType.button.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = content,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Pressed is one step darker than the resting colour, as the selector states. */
private fun darken(color: Color): Color = Color(
    red = color.red * 0.85f,
    green = color.green * 0.85f,
    blue = color.blue * 0.85f,
    alpha = color.alpha,
)
