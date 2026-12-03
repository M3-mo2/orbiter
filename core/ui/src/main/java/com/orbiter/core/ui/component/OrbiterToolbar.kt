package com.orbiter.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors

/**
 * KM6CreateFragmentToolBar: 44 dp tall with a 12 dp top margin.
 */
object OrbiterToolbarDefaults {
    val Height = 44.dp
    val TopMargin = 12.dp
    val Background = KineMasterColors.km_navy
    val Content = KineMasterColors.km5_e4e5e7
}

@Composable
fun OrbiterToolbar(
    title: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    onLeadingClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = OrbiterToolbarDefaults.TopMargin)
            .height(OrbiterToolbarDefaults.Height)
            .background(OrbiterToolbarDefaults.Background),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null && onLeadingClick != null) {
            IconButton(onClick = onLeadingClick) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = OrbiterToolbarDefaults.Content,
                )
            }
        }
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(start = if (leadingIcon == null) 16.dp else 0.dp),
            color = OrbiterToolbarDefaults.Content,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        actions()
    }
}
