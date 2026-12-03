package com.orbiter.core.ui.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors
import com.orbiter.core.ui.theme.KineMasterShapes
import com.orbiter.core.ui.theme.KineMasterType

/**
 * selector_border_editbox: a 14 dp corner and a 2 dp white focus stroke, with the reference's
 * hint animation disabled (`hintAnimationEnabled=false`), so there is never a floating label.
 *
 * TODO(b3-editor): route feature/editor/EditorPanels.kt and LayerSheet.kt through this field.
 */
object OrbiterTextFieldDefaults {
    val CornerRadius = KineMasterShapes.editBox.dp
    val Shape = RoundedCornerShape(CornerRadius)
    val FocusStroke = KineMasterColors.km_white
    val IdleStroke = KineMasterColors.km5_dg1
    val Hint = KineMasterColors.km5_dg3_w10_w30
    val Text = KineMasterColors.km5_e4e5e7
    val Cursor = KineMasterColors.km5_red2
}

@Composable
fun OrbiterTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = true,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        singleLine = singleLine,
        textStyle = TextStyle(
            color = OrbiterTextFieldDefaults.Text,
            fontSize = KineMasterType.editText.sp,
        ),
        placeholder = {
            if (hint.isNotEmpty()) {
                Text(
                    text = hint,
                    color = OrbiterTextFieldDefaults.Hint,
                    fontSize = KineMasterType.editText.sp,
                )
            }
        },
        shape = OrbiterTextFieldDefaults.Shape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = OrbiterTextFieldDefaults.Text,
            unfocusedTextColor = OrbiterTextFieldDefaults.Text,
            disabledTextColor = KineMasterColors.km5_dg3_w10_w30,
            cursorColor = OrbiterTextFieldDefaults.Cursor,
            focusedBorderColor = OrbiterTextFieldDefaults.FocusStroke,
            unfocusedBorderColor = OrbiterTextFieldDefaults.IdleStroke,
            disabledBorderColor = OrbiterTextFieldDefaults.IdleStroke,
            focusedPlaceholderColor = OrbiterTextFieldDefaults.Hint,
            unfocusedPlaceholderColor = OrbiterTextFieldDefaults.Hint,
            disabledPlaceholderColor = OrbiterTextFieldDefaults.Hint,
        ),
    )
}
