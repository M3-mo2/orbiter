package com.orbiter.core.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

/**
 * An icon from the reference's own drawable set.
 *
 * Every icon in this app used to be drawn with `Canvas` primitives — a rounded rectangle with a
 * circle for a photo, two bars for a pause. It looked like what it was: approximations of icons
 * by someone who could not see them. The reference ships its icons as vector drawables and they
 * are now in `core/ui/src/main/res`, so the app draws the same shapes the reference draws.
 *
 * [tint] is applied as a colour filter. The reference's icons are already `#fafafa`, and the
 * selected state is the reference's red, so a filter is what changes one to the other without a
 * second copy of every asset.
 */
@Composable
fun KineIcon(
    @DrawableRes id: Int,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    Image(
        painter = painterResource(id),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Fit,
        colorFilter = tint?.let { ColorFilter.tint(it) },
    )
}
