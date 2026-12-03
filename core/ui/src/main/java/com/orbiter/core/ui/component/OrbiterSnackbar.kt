package com.orbiter.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors

/**
 * KMSnackbar: zero margin, full width, 48 dp tall, #2B2937 with #E4E5E7 text at 14 sp.
 *
 * TODO(b3-editor): route feature/editor/EditorScreen.kt's SnackbarHost through this flush bar.
 */
object OrbiterSnackbarDefaults {
    val Height = 48.dp
    val Background = KineMasterColors.km5_2b2937
    val Text = KineMasterColors.km5_e4e5e7
    val Action = KineMasterColors.km5_red2
}

@Composable
fun OrbiterSnackbar(
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(OrbiterSnackbarDefaults.Height)
            .background(OrbiterSnackbarDefaults.Background)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = message,
            modifier = Modifier.weight(1f),
            color = OrbiterSnackbarDefaults.Text,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .clickable(onClick = onAction),
                color = OrbiterSnackbarDefaults.Action,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
