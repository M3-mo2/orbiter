package com.orbiter.core.ui.component

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors
import com.orbiter.core.ui.theme.KineMasterType

/**
 * KMTabLayout: 15 sp labels with no uppercase transform, selected in #D2D2D3 and the rest in
 * #717376, over a 2 dp #FF5B5B indicator that slides for 220 ms.
 *
 * TODO(b3-editor): route feature/editor/EffectsSheet.kt and the media browser's category strip
 * through this tab row.
 */
object OrbiterTabRowDefaults {
    val Height = 48.dp
    val IndicatorHeight = 2.dp
    val IndicatorColor = KineMasterColors.km5_red2
    val SelectedLabel = KineMasterColors.km5_dg3_w60
    val UnselectedLabel = KineMasterColors.km5_dg3_w10_w30
    const val IndicatorAnimationMs = 220
}

@Composable
fun OrbiterTabRow(
    tabs: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (tabs.isEmpty()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tabWidth = maxWidth / tabs.size
        val safeIndex = selectedIndex.coerceIn(0, tabs.lastIndex)
        val indicatorOffset by animateDpAsState(
            targetValue = tabWidth * safeIndex,
            animationSpec = tween(durationMillis = OrbiterTabRowDefaults.IndicatorAnimationMs),
            label = "orbiter-tab-indicator",
        )

        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(OrbiterTabRowDefaults.Height),
            ) {
                tabs.forEachIndexed { index, label ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(OrbiterTabRowDefaults.Height)
                            .selectable(
                                selected = index == safeIndex,
                                role = Role.Tab,
                                onClick = { onSelected(index) },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = KineMasterType.tab.sp,
                            color = if (index == safeIndex) {
                                OrbiterTabRowDefaults.SelectedLabel
                            } else {
                                OrbiterTabRowDefaults.UnselectedLabel
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = indicatorOffset)
                    .width(tabWidth)
                    .height(OrbiterTabRowDefaults.IndicatorHeight)
                    .background(OrbiterTabRowDefaults.IndicatorColor),
            )
        }
    }
}
