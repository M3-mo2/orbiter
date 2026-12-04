package com.orbiter.feature.editor

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors

/**
 * Typing a text layer over the whole screen.
 *
 * Geometry is measured from `res/layout/fullscreeninput.xml`, not chosen:
 *
 * ```
 * LinearLayout   background pedit_background_color, padding 3dip
 *   EditText     25sp, white, centered, height 105dip, weight 1, transparent background
 *   buttonHolder marginStart 4dip, marginEnd 30dip
 *     OK         18sp, height 40dip, paddingStart/End 20dip, marginTop 6dip, marginBottom 5dip
 *     Cancel     same, plus marginTop 3dip
 * ```
 *
 * The reference uses a whole screen rather than a dialog because a text layer can be long and a
 * dialog's field cannot be read while typing in it. The field takes focus immediately — a
 * full-screen input that opens unfocused has cost the user a tap for nothing.
 */
@Composable
fun FullScreenInput(
    initialText: String,
    fontFamily: String?,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var value by remember {
        mutableStateOf(
            TextFieldValue(
                text = initialText,
                // The caret goes to the end: a field that opens with the caret before existing
                // text types into the wrong place.
                selection = TextRange(initialText.length),
            ),
        )
    }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(KineMasterColors.pedit_background_color)
            .padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = value,
            onValueChange = { value = it },
            textStyle = TextStyle(
                color = KineMasterColors.km5_white,
                fontSize = 25.sp,
                textAlign = TextAlign.Center,
                // The same resolver the font picker and the editor use, so a family that draws
                // in one place draws in all of them.
                fontFamily = FontFamily(OrbiterFonts.typefaceFor(fontFamily, LocalContext.current)),
            ),
            cursorBrush = SolidColor(KineMasterColors.km5_white),
            modifier = Modifier
                .weight(1f)
                // 105dip in the reference, and the field is centred inside it.
                .height(105.dp)
                .focusRequester(focusRequester)
                .testTag("fullscreenInput.field"),
        )

        Column(
            // marginStart 4dip, marginEnd 30dip in the reference.
            modifier = Modifier.padding(start = 4.dp, end = 30.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            InputButton(
                label = "OK",
                tag = "fullscreenInput.ok",
                onClick = { onConfirm(value.text) },
            )
            InputButton(
                label = "Cancel",
                tag = "fullscreenInput.cancel",
                onClick = onCancel,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
private fun InputButton(
    label: String,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(96.dp)
            .height(40.dp)
            .background(KineMasterColors.km_slate_medium, RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = KineMasterColors.km5_white,
            fontSize = 18.sp,
        )
    }
}
