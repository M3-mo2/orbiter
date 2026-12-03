package com.orbiter.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbiter.core.ui.theme.KineMasterColors
import com.orbiter.core.ui.theme.KineMasterShapes
import com.orbiter.core.ui.theme.KineMasterType

/**
 * KMAppDialog: 50% of the screen wide, #14171C, 12 dp radius, a 16 sp #FAFAFA title and a
 * 15 sp #D2D2D3 body, with a 1 dp #2E3036 divider over the bottom button row.
 */
object OrbiterDialogDefaults {
    const val ScreenWidthFraction = 0.5f
    val CornerRadius = KineMasterShapes.dialog.dp
    val Background = KineMasterColors.km_navy
    val Title = KineMasterColors.km5_w100
    val Body = KineMasterColors.km5_dg3_w60
    val Divider = KineMasterColors.km5_dg1
}

@Composable
fun OrbiterDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    body: String? = null,
    buttons: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val screenWidthDp = LocalConfiguration.current.screenWidthDp

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = modifier.width(
                (screenWidthDp * OrbiterDialogDefaults.ScreenWidthFraction).dp,
            ),
            shape = RoundedCornerShape(OrbiterDialogDefaults.CornerRadius),
            color = OrbiterDialogDefaults.Background,
        ) {
            Column(modifier = Modifier.padding(top = 20.dp)) {
                Text(
                    text = title,
                    modifier = Modifier.padding(horizontal = 20.dp),
                    color = OrbiterDialogDefaults.Title,
                    fontSize = KineMasterType.title.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                ) {
                    if (body != null) {
                        Text(
                            text = body,
                            color = OrbiterDialogDefaults.Body,
                            fontSize = KineMasterType.editText.sp,
                            lineHeight = 20.sp,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    content()
                }
                Spacer(modifier = Modifier.height(16.dp))
                if (buttons != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(OrbiterDialogDefaults.Divider),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        buttons()
                    }
                }
            }
        }
    }
}
