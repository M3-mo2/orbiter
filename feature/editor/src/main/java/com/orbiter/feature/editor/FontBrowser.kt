package com.orbiter.feature.editor

import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbiter.core.ui.theme.KineMasterColors

/**
 * The font browser.
 *
 * Geometry is measured from the reference, not chosen:
 * `res/layout/activity_font_browser.xml` is a `ConstraintLayout` whose background is `km5_dg6`,
 * with a `Toolbar` of `@dimen/toolbar_height` (45dip) over two `RecyclerView`s separated by a
 * 1dip `Space`: a category rail of `150.0dip` on `km5_dg2`, and the font list filling the rest.
 *
 * So this is a two-column screen and not a sheet. Every row is set in its own face, which is the
 * only reason a font list exists; the categories are the ones the rail can honestly offer, which
 * for bundled assets that do not exist yet is "All" and the two groupings the families fall into.
 */
@Composable
fun FontBrowser(
    selectedFamily: String?,
    onPick: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val entries = remember(context) { OrbiterFonts.available(context) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(FontCategory.ALL) }

    val shown = remember(entries, query, category) {
        entries
            .filter { category.accepts(it) }
            .filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
    }

    Column(modifier.fillMaxSize().background(KineMasterColors.km5_dg6)) {
        FontBrowserToolbar(onClose = onClose)

        Row(Modifier.fillMaxWidth().weight(1f)) {
            // The 150dip rail, on km5_dg2.
            Column(
                modifier = Modifier
                    .width(150.dp)
                    .fillMaxHeight()
                    .background(KineMasterColors.km5_dg2)
                    .testTag("fonts.categories"),
            ) {
                FontCategory.entries.forEach { option ->
                    val isCurrent = option == category
                    Text(
                        text = option.label,
                        color = if (isCurrent) KineMasterColors.km5_w100 else KineMasterColors.km5_dg3_w60,
                        fontSize = 14.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { category = option }
                            .background(
                                if (isCurrent) KineMasterColors.km5_w10 else KineMasterColors.km5_w5,
                            )
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("fonts.category.${option.name.lowercase()}"),
                    )
                }
            }

            // The 1dip Space between the rail and the list.
            Box(
                Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(KineMasterColors.km5_dg1),
            )

            Column(Modifier.weight(1f).fillMaxHeight()) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = KineMasterColors.km5_w100,
                        fontSize = 14.sp,
                    ),
                    cursorBrush = SolidColor(KineMasterColors.km5_w100),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .testTag("fonts.search"),
                    decorationBox = { inner ->
                        Box {
                            if (query.isEmpty()) {
                                Text(
                                    text = "Search fonts",
                                    color = KineMasterColors.km5_dg3_w10_w30,
                                    fontSize = 14.sp,
                                )
                            }
                            inner()
                        }
                    },
                )

                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .testTag("fonts.list"),
                ) {
                    shown.forEach { entry ->
                        val isCurrent =
                            (entry.family.isEmpty() && selectedFamily.isNullOrEmpty()) ||
                                entry.family == selectedFamily
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("fonts.row.${entry.label.lowercase().replace(' ', '-')}")
                                .clickable { onPick(entry.family) }
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            // The name in its own face: the whole point of the screen.
                            Text(
                                text = entry.label,
                                fontFamily = FontFamily(entry.typeface),
                                color = KineMasterColors.km5_w100,
                                fontSize = 20.sp,
                            )
                            if (isCurrent) {
                                Text(
                                    text = "Selected",
                                    color = KineMasterColors.km_red,
                                    fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FontBrowserToolbar(onClose: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // @dimen/toolbar_height is 45dip in the reference.
            .height(45.dp)
            .background(KineMasterColors.toolbar_background_color)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = "Close",
            color = KineMasterColors.km5_w100,
            fontSize = 15.sp,
            modifier = Modifier
                .clickable { onClose() }
                .testTag("fonts.close"),
        )
        Text(
            text = "Fonts",
            color = KineMasterColors.km5_w100,
            fontSize = 17.sp,
        )
        // Balances the row so the title is centred, as the reference's toolbar does.
        Box(Modifier.width(44.dp))
    }
}

/** The rail's groupings. A category is honest only if it can be filled from [available]. */
enum class FontCategory(val label: String) {
    ALL("All"),
    SANS("Sans"),
    SERIF("Serif"),
    ;

    fun accepts(entry: OrbiterFonts.Entry): Boolean {
        val name = entry.family.lowercase()
        return when (this) {
            ALL -> true
            // Matching on a substring is wrong here: "sans-serif-thin" contains "serif" and
            // would land in the Serif rail. The groups are exact names.
            SANS -> name !in SERIF_FAMILIES
            SERIF -> name in SERIF_FAMILIES
        }
    }

    private companion object {
        /**
         * The families whose shapes are not the grotesque the platform calls `sans-serif`.
         * The default face is a sans face, so an empty name belongs with SANS and is absent here.
         */
        val SERIF_FAMILIES = setOf(
            "serif",
            "serif-monospace",
            "monospace",
            "casual",
            "cursive",
        )
    }
}
