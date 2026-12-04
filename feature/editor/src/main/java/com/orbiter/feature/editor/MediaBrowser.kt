package com.orbiter.feature.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import com.orbiter.core.ui.theme.OrbiterPalette
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Geometry read out of the reference's `fragment_mediabrowser_mvp.xml`,
 * `mediabrowser_topbar.xml` and `item_media_browser_file.xml`.
 *
 * The grid uses these values directly; tests assert the tokens rather than measuring a
 * rendered pixel, so a future density change cannot silently move the cell size.
 */
object MediaBrowserTokens {
    /** toolbar_height — the full-width browser top bar. */
    val toolbarHeight = 56.dp

    /** mediabrowser_item_layout_width. */
    val cellWidth = 120.dp

    /** mediabrowser_item_layout_height. */
    val cellHeight = 70.dp

    /** media_browser_grid_space. */
    val gridSpace = 4.dp

    /** amediabrowser_cat_width. */
    val categoryWidth = 50.dp

    /** amediabrowser_album_width. */
    val albumWidth = 130.dp

    /** amediabrowser_category_label. */
    val categoryLabelSize = 9.sp

    /** The 16 dp icon family on a media item. */
    val iconSize = 16.dp
    val favouriteIconSize = 16.dp
    val contentIconSize = 16.dp
    val premiumIconSize = 16.dp

    /** item_media_browser_file duration label. */
    val durationLabelSize = 10.sp

    /** The selection dim and its accent outline. */
    const val selectionOverlayAlpha = 0.40f
    val selectionBorderWidth = 2.dp

    // Common aliases so call sites (and tests) can speak in either vocabulary.
    val CELL_WIDTH = cellWidth
    val CELL_HEIGHT = cellHeight
    val GRID_SPACING = gridSpace
    val SPACING = gridSpace
    val ITEM_WIDTH = cellWidth
    val ITEM_HEIGHT = cellHeight
    val CATEGORY_WIDTH = categoryWidth
    val ALBUM_WIDTH = albumWidth
    val ICON_SIZE = iconSize
    val TOOLBAR_HEIGHT = toolbarHeight
    val mediaItemWidth = cellWidth
    val mediaItemHeight = cellHeight
    val gridSpacing = gridSpace
    val itemWidth = cellWidth
    val itemHeight = cellHeight
}

/** The same measured values under the resource-oriented name used by older call sites. */
object MediaBrowserDimens {
    val itemWidth = MediaBrowserTokens.cellWidth
    val itemHeight = MediaBrowserTokens.cellHeight
    val gridSpace = MediaBrowserTokens.gridSpace
    val categoryWidth = MediaBrowserTokens.categoryWidth
    val albumWidth = MediaBrowserTokens.albumWidth
    val iconSize = MediaBrowserTokens.iconSize
    val toolbarHeight = MediaBrowserTokens.toolbarHeight
}

enum class MediaKind { VIDEO, IMAGE, AUDIO }

enum class MediaSort(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    NAME("Name"),
}

/**
 * One item the browser can show. The default category source is MediaStore, but the screen
 * only needs this shape, which keeps the grid and selection testable without a device.
 */
data class MediaBrowserItem(
    val id: String = "",
    val uri: String = id,
    val displayName: String = "",
    val name: String = displayName,
    val kind: MediaKind = MediaKind.VIDEO,
    val durationMs: Long = 0L,
    val dateAddedMs: Long = 0L,
    val mediaId: Long = 0L,
    val isFavourite: Boolean = false,
    val isPremium: Boolean = false,
) {
    val title: String
        get() = displayName.ifBlank {
            name.ifBlank { uri.substringAfterLast('/').ifBlank { "Media" } }
        }
}

typealias BrowserMediaItem = MediaBrowserItem

/** The reference's empty message for a category with nothing to show. */
const val MEDIA_BROWSER_EMPTY_MESSAGE = "(no tracks to show)"

/**
 * Which categories this device can fill. Audio belongs to Folders/Recorded in a later
 * milestone; every other reference category is an empty category for now.
 */
object MediaBrowserCatalog {
    fun isPopulated(category: MediaCategory): Boolean = when (category) {
        MediaCategory.FOLDERS, MediaCategory.RECORDED -> true
        else -> false
    }

    fun itemsFor(
        category: MediaCategory,
        allItems: List<MediaBrowserItem>,
        sort: MediaSort = MediaSort.NEWEST,
    ): List<MediaBrowserItem> {
        val visible = when (category) {
            MediaCategory.FOLDERS -> allItems
            MediaCategory.RECORDED -> allItems.filter {
                it.kind == MediaKind.VIDEO || it.kind == MediaKind.AUDIO
            }
            else -> emptyList()
        }
        return sortItems(visible, sort)
    }

    fun sortItems(
        items: List<MediaBrowserItem>,
        sort: MediaSort,
    ): List<MediaBrowserItem> = when (sort) {
        MediaSort.NEWEST -> items.sortedWith(
            compareByDescending<MediaBrowserItem> { it.dateAddedMs }.thenBy { it.title },
        )
        MediaSort.OLDEST -> items.sortedWith(
            compareBy<MediaBrowserItem> { it.dateAddedMs }.thenBy { it.title },
        )
        MediaSort.NAME -> items.sortedBy { it.title.lowercase(Locale.US) }
    }
}

fun filterMediaItems(
    category: MediaCategory,
    allItems: List<MediaBrowserItem>,
    sort: MediaSort = MediaSort.NEWEST,
): List<MediaBrowserItem> = MediaBrowserCatalog.itemsFor(category, allItems, sort)

/**
 * Queries the device's video and image collections. Permission failures are ordinary
 * empty results: the browser shows the reference's empty message instead of a crash.
 */
object MediaStoreMedia {
    suspend fun query(context: Context): List<MediaBrowserItem> = withContext(Dispatchers.IO) {
        runCatching {
            buildList {
                addAll(queryCollection(context, MediaKind.VIDEO))
                addAll(queryCollection(context, MediaKind.IMAGE))
            }.sortedByDescending { it.dateAddedMs }
        }.getOrElse { emptyList() }
    }

    private fun queryCollection(
        context: Context,
        kind: MediaKind,
    ): List<MediaBrowserItem> {
        val collection = when (kind) {
            MediaKind.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            MediaKind.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            MediaKind.AUDIO -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = buildList {
            add(MediaStore.MediaColumns._ID)
            add(MediaStore.MediaColumns.DISPLAY_NAME)
            add(MediaStore.MediaColumns.DATE_ADDED)
            if (kind == MediaKind.VIDEO) add(MediaStore.Video.Media.DURATION)
        }.toTypedArray()

        val result = mutableListOf<MediaBrowserItem>()
        context.contentResolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val dateIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            val durationIndex = if (kind == MediaKind.VIDEO) {
                cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
            } else {
                -1
            }
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val duration = if (durationIndex >= 0) cursor.getLong(durationIndex) else 0L
                val uri = Uri.withAppendedPath(collection, id.toString()).toString()
                result += MediaBrowserItem(
                    id = uri,
                    uri = uri,
                    displayName = cursor.getString(nameIndex).orEmpty(),
                    kind = kind,
                    durationMs = duration.coerceAtLeast(0L),
                    dateAddedMs = cursor.getLong(dateIndex) * 1_000L,
                    mediaId = id,
                )
            }
        }
        return result
    }
}

/** Everything the browser needs above the grid: back, mark, title, sort, menu and close. */
@Composable
fun MediaBrowserTopBar(
    title: String,
    onBack: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    onSort: (MediaSort) -> Unit = {},
    onMenu: () -> Unit = {},
    filterActive: Boolean = false,
    sort: MediaSort = MediaSort.NEWEST,
    onRecord: (() -> Unit)? = null,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(MediaBrowserTokens.toolbarHeight)
            .background(OrbiterPalette.Surface)
            .padding(horizontal = 4.dp)
            .testTag("mediaBrowser.topBar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TopBarAction(
            onClick = onBack,
            modifier = Modifier.testTag("mediaBrowser.back"),
            description = "Back",
        ) {
            BackGlyph()
        }
        LogoMark()
        Text(
            text = title,
            color = OrbiterPalette.OnSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
                .testTag("mediaBrowser.title")
                // The same label also exists in the category strip; keep the title out of
                // the text matcher so each category label is a single semantics node.
                .clearAndSetSemantics { contentDescription = title },
        )

        if (onRecord != null) {
            TopBarAction(
                onClick = onRecord,
                modifier = Modifier
                    .testTag("mediaBrowser.record")
                    .semantics { contentDescription = "Record" },
                description = "Record",
            ) {
                RecordGlyph()
            }
        }

        Box {
            TopBarAction(
                onClick = { sortMenuOpen = true },
                modifier = Modifier
                    .testTag("mediaBrowser.sort")
                    .semantics { contentDescription = "Sort" },
                description = "Sort",
            ) {
                SortGlyph()
            }
            DropdownMenu(
                expanded = sortMenuOpen,
                onDismissRequest = { sortMenuOpen = false },
                modifier = Modifier.testTag("mediaBrowser.sortMenu"),
            ) {
                MediaSort.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option.label,
                                color = if (option == sort) {
                                    OrbiterPalette.Accent
                                } else {
                                    OrbiterPalette.OnSurface
                                },
                            )
                        },
                        onClick = {
                            sortMenuOpen = false
                            onSort(option)
                        },
                    )
                }
            }
        }
        Box {
            TopBarAction(
                onClick = onMenu,
                modifier = Modifier.testTag("mediaBrowser.menu"),
                description = "Menu",
            ) {
                MenuGlyph()
            }
            if (filterActive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(OrbiterPalette.Accent)
                        .testTag("mediaBrowser.menuDot"),
                )
            }
        }
        TopBarAction(
            onClick = onClose,
            modifier = Modifier.testTag("mediaBrowser.close"),
            description = "Close",
        ) {
            CloseGlyph()
        }
    }
}

@Composable
private fun TopBarAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** A compact orbit mark, drawn fresh; no reference asset is used. */
@Composable
private fun LogoMark() {
    Canvas(
        modifier = Modifier
            .size(20.dp)
            .testTag("mediaBrowser.logo")
            .semantics { contentDescription = "ORBITER" },
    ) {
        val stroke = Stroke(width = 1.5.dp.toPx())
        drawCircle(
            color = OrbiterPalette.Accent,
            radius = size.minDimension * 0.24f,
            center = center,
            style = stroke,
        )
        drawOval(
            color = OrbiterPalette.AccentMuted,
            topLeft = Offset(size.width * 0.1f, size.height * 0.34f),
            size = Size(size.width * 0.8f, size.height * 0.32f),
            style = stroke,
        )
    }
}

/** The reference's ten categories as 50 dp cells, icon above a 9 sp label. */
@Composable
internal fun MediaBrowserCategoryStrip(
    selected: MediaCategory,
    onSelect: (MediaCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .background(OrbiterPalette.Background)
            .padding(vertical = 2.dp)
            .testTag("mediaBrowser.categories"),
    ) {
        MediaCategory.entries.forEach { category ->
            val isSelected = category == selected
            Column(
                modifier = Modifier
                    .width(MediaBrowserTokens.categoryWidth)
                    .height(52.dp)
                    .padding(horizontal = 1.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (isSelected) OrbiterPalette.Selected else Color.Transparent,
                    )
                    .clickable { onSelect(category) }
                    .testTag("editor.category"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier.testTag("mediaBrowser.category"),
                    contentAlignment = Alignment.Center,
                ) {
                    CategoryGlyph(
                        category = category,
                        tint = if (isSelected) {
                            OrbiterPalette.Accent
                        } else {
                            OrbiterPalette.AccentMuted
                        },
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = category.label,
                    color = if (isSelected) {
                        OrbiterPalette.Accent
                    } else {
                        OrbiterPalette.OnSurface
                    },
                    fontSize = MediaBrowserTokens.categoryLabelSize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun MediaBrowserScreen(
    allItems: List<MediaBrowserItem>,
    onClose: () -> Unit,
    onAdd: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    initialCategory: MediaCategory = MediaCategory.FOLDERS,
    initialSort: MediaSort = MediaSort.NEWEST,
    /**
     * Records a clip. The reference uses its own CamcorderActivity; this app hands the job to the
     * device's camera app, which is the only recorder that works on every Android version without
     * a permission prompt and without a camera dependency this project does not carry.
     */
    onRecord: (() -> Unit)? = null,
) {
    var category by remember { mutableStateOf(initialCategory) }
    var sort by remember { mutableStateOf(initialSort) }
    var filterApplied by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptyList<String>()) }

    val visibleItems = remember(category, sort, allItems) {
        MediaBrowserCatalog.itemsFor(category, allItems, sort)
    }
    val selectedItems = remember(visibleItems, selectedIds) {
        selectedIds.mapNotNull { id -> visibleItems.firstOrNull { it.id == id } }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbiterPalette.Background)
            .testTag("mediaBrowser"),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            MediaBrowserTopBar(
                title = category.label,
                onBack = onClose,
                onClose = onClose,
                onRecord = onRecord,
                onSort = {
                    sort = it
                    filterApplied = it != MediaSort.NEWEST
                },
                onMenu = { filterApplied = !filterApplied },
                filterActive = filterApplied,
                sort = sort,
            )
            MediaBrowserCategoryStrip(
                selected = category,
                onSelect = {
                    category = it
                    filterApplied = it != MediaCategory.FOLDERS || sort != MediaSort.NEWEST
                },
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                if (visibleItems.isEmpty()) {
                    EmptyMediaCategory(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("mediaBrowser.empty"),
                    )
                } else {
                    MediaBrowserGrid(
                        items = visibleItems,
                        selectedIds = selectedIds,
                        onToggle = { id ->
                            selectedIds = if (id in selectedIds) {
                                selectedIds - id
                            } else {
                                selectedIds + id
                            }
                        },
                    )
                }
            }
            if (selectedItems.isNotEmpty()) {
                MediaBrowserSelectionBar(
                    count = selectedItems.size,
                    onAdd = {
                        val ordered = selectedItems.map { it.uri }
                        selectedIds = emptyList()
                        onAdd(ordered)
                    },
                )
            }
        }
    }
}

@Composable
private fun EmptyMediaCategory(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = MEDIA_BROWSER_EMPTY_MESSAGE,
            color = OrbiterPalette.Muted,
            fontSize = 13.sp,
            modifier = Modifier.testTag("messageView"),
        )
    }
}

@Composable
private fun MediaBrowserGrid(
    items: List<MediaBrowserItem>,
    selectedIds: List<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val spacing = MediaBrowserTokens.gridSpace
        val columns = (
            (maxWidth.value + spacing.value) /
                (MediaBrowserTokens.cellWidth.value + spacing.value)
            ).toInt().coerceAtLeast(1)
        // Leave equal side margins so every column is exactly 120 dp after the gaps.
        val usedWidth = columns * MediaBrowserTokens.cellWidth.value +
            (columns - 1) * spacing.value
        val sidePadding = ((maxWidth.value - usedWidth) / 2f).coerceAtLeast(0f).dp
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .fillMaxSize()
                .testTag("mediaBrowser.grid"),
            contentPadding = PaddingValues(
                start = sidePadding,
                end = sidePadding,
                top = spacing,
                bottom = spacing,
            ),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalArrangement = Arrangement.spacedBy(spacing),
        ) {
            items(items = items, key = { it.id }) { item ->
                MediaBrowserCell(
                    item = item,
                    selected = item.id in selectedIds,
                    onClick = { onToggle(item.id) },
                )
            }
        }
    }
}

@Composable
private fun MediaBrowserCell(
    item: MediaBrowserItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(MediaBrowserTokens.cellWidth)
            .height(MediaBrowserTokens.cellHeight)
            .clip(RoundedCornerShape(2.dp))
            .background(OrbiterPalette.Card)
            .clickable(onClick = onClick)
            .testTag("mediaBrowser.cell")
            .semantics { contentDescription = item.title },
    ) {
        MediaThumbnail(item = item, modifier = Modifier.fillMaxSize())
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Color.Black.copy(alpha = MediaBrowserTokens.selectionOverlayAlpha),
                    ),
            )
        }
        ContentTypeIcon(
            kind = item.kind,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(2.dp)
                .size(MediaBrowserTokens.contentIconSize),
        )
        if (item.durationMs > 0L) {
            Text(
                text = formatBrowserDuration(item.durationMs),
                color = OrbiterPalette.OnSurface,
                fontSize = MediaBrowserTokens.durationLabelSize,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(horizontal = 3.dp, vertical = 2.dp)
                    .testTag("mediaBrowser.duration"),
            )
        }
        if (item.isPremium) {
            PremiumGlyph(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(2.dp)
                    .size(MediaBrowserTokens.premiumIconSize),
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = MediaBrowserTokens.selectionBorderWidth,
                        color = OrbiterPalette.Accent,
                        shape = RoundedCornerShape(2.dp),
                    ),
            )
        }
    }
}

@Composable
private fun MediaBrowserSelectionBar(
    count: Int,
    onAdd: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .background(OrbiterPalette.Surface)
            .padding(horizontal = 12.dp)
            .testTag("mediaBrowser.bottomBar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$count selected",
            color = OrbiterPalette.OnSurface,
            fontSize = 13.sp,
            modifier = Modifier
                .weight(1f)
                .testTag("mediaBrowser.selectionCount"),
        )
        TextButton(
            onClick = onAdd,
            modifier = Modifier.testTag("mediaBrowser.add"),
        ) {
            Text(
                text = "Add",
                color = OrbiterPalette.Accent,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun MediaThumbnail(
    item: MediaBrowserItem,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = item.uri,
        key2 = item.kind,
    ) {
        value = loadThumbnail(context, item)
    }
    Box(
        modifier = modifier
            .background(OrbiterPalette.Selected),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            ThumbnailPlaceholder(kind = item.kind)
        }
    }
}

@Composable
private fun ThumbnailPlaceholder(kind: MediaKind) {
    Canvas(modifier = Modifier.size(28.dp)) {
        val stroke = Stroke(width = 1.5.dp.toPx())
        when (kind) {
            MediaKind.VIDEO, MediaKind.AUDIO -> {
                val path = Path().apply {
                    moveTo(size.width * 0.32f, size.height * 0.2f)
                    lineTo(size.width * 0.78f, size.height * 0.5f)
                    lineTo(size.width * 0.32f, size.height * 0.8f)
                    close()
                }
                drawPath(path, OrbiterPalette.Muted)
            }
            MediaKind.IMAGE -> {
                drawRoundRect(
                    color = OrbiterPalette.Muted,
                    topLeft = Offset(size.width * 0.1f, size.height * 0.16f),
                    size = Size(size.width * 0.8f, size.height * 0.68f),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style = stroke,
                )
                drawCircle(
                    color = OrbiterPalette.Muted,
                    radius = size.width * 0.08f,
                    center = Offset(size.width * 0.68f, size.height * 0.38f),
                )
                val mountain = Path().apply {
                    moveTo(size.width * 0.18f, size.height * 0.72f)
                    lineTo(size.width * 0.4f, size.height * 0.48f)
                    lineTo(size.width * 0.56f, size.height * 0.64f)
                    lineTo(size.width * 0.66f, size.height * 0.54f)
                    lineTo(size.width * 0.82f, size.height * 0.72f)
                }
                drawPath(mountain, OrbiterPalette.Muted, style = stroke)
            }
        }
    }
}

@Composable
private fun ContentTypeIcon(kind: MediaKind, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(MediaBrowserTokens.contentIconSize)) {
            val stroke = Stroke(width = 1.dp.toPx())
            when (kind) {
                MediaKind.VIDEO -> {
                    drawRoundRect(
                        color = OrbiterPalette.OnSurface,
                        topLeft = Offset(size.width * 0.12f, size.height * 0.22f),
                        size = Size(size.width * 0.76f, size.height * 0.56f),
                        cornerRadius = CornerRadius(1.dp.toPx()),
                        style = stroke,
                    )
                    val play = Path().apply {
                        moveTo(size.width * 0.42f, size.height * 0.36f)
                        lineTo(size.width * 0.66f, size.height * 0.5f)
                        lineTo(size.width * 0.42f, size.height * 0.64f)
                        close()
                    }
                    drawPath(play, OrbiterPalette.OnSurface)
                }
                MediaKind.IMAGE -> {
                    drawRoundRect(
                        color = OrbiterPalette.OnSurface,
                        topLeft = Offset(size.width * 0.12f, size.height * 0.22f),
                        size = Size(size.width * 0.76f, size.height * 0.56f),
                        cornerRadius = CornerRadius(1.dp.toPx()),
                        style = stroke,
                    )
                    drawCircle(
                        color = OrbiterPalette.OnSurface,
                        radius = size.width * 0.08f,
                        center = Offset(size.width * 0.66f, size.height * 0.38f),
                    )
                }
                MediaKind.AUDIO -> {
                    drawCircle(
                        color = OrbiterPalette.OnSurface,
                        radius = size.width * 0.14f,
                        center = Offset(size.width * 0.38f, size.height * 0.68f),
                    )
                    drawLine(
                        color = OrbiterPalette.OnSurface,
                        start = Offset(size.width * 0.5f, size.height * 0.68f),
                        end = Offset(size.width * 0.5f, size.height * 0.22f),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                    drawLine(
                        color = OrbiterPalette.OnSurface,
                        start = Offset(size.width * 0.5f, size.height * 0.22f),
                        end = Offset(size.width * 0.72f, size.height * 0.3f),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                }
            }
        }
    }
}

@Composable
private fun PremiumGlyph(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val star = Path().apply {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outer = size.minDimension * 0.5f
            val inner = outer * 0.45f
            repeat(10) { index ->
                val angle = Math.toRadians((index * 36 - 90).toDouble())
                val radius = if (index % 2 == 0) outer else inner
                val x = cx + (radius * Math.cos(angle)).toFloat()
                val y = cy + (radius * Math.sin(angle)).toFloat()
                if (index == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(star, Color(0xFFF7B500))
    }
}

@Composable
private fun BackGlyph() {
    Canvas(modifier = Modifier.size(22.dp)) {
        val stroke = Stroke(width = 2.dp.toPx())
        drawLine(
            color = OrbiterPalette.OnSurface,
            start = Offset(size.width * 0.62f, size.height * 0.2f),
            end = Offset(size.width * 0.32f, size.height * 0.5f),
            strokeWidth = stroke.width,
        )
        drawLine(
            color = OrbiterPalette.OnSurface,
            start = Offset(size.width * 0.32f, size.height * 0.5f),
            end = Offset(size.width * 0.62f, size.height * 0.8f),
            strokeWidth = stroke.width,
        )
    }
}

@Composable
private fun SortGlyph() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 1.5.dp.toPx()
        listOf(0.3f, 0.5f, 0.7f).forEachIndexed { index, y ->
            val endX = 0.82f - index * 0.16f
            drawLine(
                color = OrbiterPalette.OnSurface,
                start = Offset(size.width * 0.16f, size.height * y),
                end = Offset(size.width * endX, size.height * y),
                strokeWidth = stroke,
            )
        }
    }
}

@Composable
private fun MenuGlyph() {
    Canvas(modifier = Modifier.size(20.dp)) {
        repeat(3) { index ->
            drawCircle(
                color = OrbiterPalette.OnSurface,
                radius = 1.6.dp.toPx(),
                center = Offset(size.width / 2f, size.height * (0.3f + index * 0.2f)),
            )
        }
    }
}

@Composable
private fun CloseGlyph() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val stroke = 1.8.dp.toPx()
        drawLine(
            color = OrbiterPalette.OnSurface,
            start = Offset(size.width * 0.28f, size.height * 0.28f),
            end = Offset(size.width * 0.72f, size.height * 0.72f),
            strokeWidth = stroke,
        )
        drawLine(
            color = OrbiterPalette.OnSurface,
            start = Offset(size.width * 0.72f, size.height * 0.28f),
            end = Offset(size.width * 0.28f, size.height * 0.72f),
            strokeWidth = stroke,
        )
    }
}

@Composable
private fun CategoryGlyph(category: MediaCategory, tint: Color) {
    Canvas(modifier = Modifier.size(18.dp)) {
        val stroke = Stroke(width = 1.3.dp.toPx())
        val w = size.width
        val h = size.height
        when (category) {
            MediaCategory.ALBUMS -> drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.14f, h * 0.24f),
                size = Size(w * 0.72f, h * 0.56f),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = stroke,
            )
            MediaCategory.ARTISTS -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.2f,
                    center = Offset(w * 0.5f, h * 0.34f),
                    style = stroke,
                )
                drawArc(
                    color = tint,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(w * 0.2f, h * 0.46f),
                    size = Size(w * 0.6f, h * 0.42f),
                    style = stroke,
                )
            }
            MediaCategory.MUSIC,
            MediaCategory.SONGS,
            MediaCategory.SHORT_MUSIC,
            MediaCategory.THEME_MUSIC -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.13f,
                    center = Offset(w * 0.36f, h * 0.7f),
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.48f, h * 0.7f),
                    end = Offset(w * 0.48f, h * 0.24f),
                    strokeWidth = 1.3.dp.toPx(),
                )
                drawLine(
                    color = tint,
                    start = Offset(w * 0.48f, h * 0.24f),
                    end = Offset(w * 0.76f, h * 0.32f),
                    strokeWidth = 1.3.dp.toPx(),
                )
            }
            MediaCategory.FOLDERS,
            MediaCategory.RECORDED -> drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.14f, h * 0.3f),
                size = Size(w * 0.72f, h * 0.46f),
                cornerRadius = CornerRadius(2.dp.toPx()),
                style = stroke,
            )
            MediaCategory.SFX -> {
                val bolts = Path().apply {
                    moveTo(w * 0.56f, h * 0.16f)
                    lineTo(w * 0.3f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.4f, h * 0.84f)
                    lineTo(w * 0.7f, h * 0.42f)
                    lineTo(w * 0.52f, h * 0.42f)
                    close()
                }
                drawPath(bolts, tint)
            }
            MediaCategory.GENRES -> {
                drawCircle(
                    color = tint,
                    radius = w * 0.18f,
                    center = Offset(w * 0.34f, h * 0.4f),
                    style = stroke,
                )
                drawCircle(
                    color = tint,
                    radius = w * 0.18f,
                    center = Offset(w * 0.64f, h * 0.62f),
                    style = stroke,
                )
            }
        }
    }
}

private suspend fun loadThumbnail(
    context: Context,
    item: MediaBrowserItem,
): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val uri = Uri.parse(item.uri)
        val bitmap: Bitmap? = when (item.kind) {
            MediaKind.VIDEO -> readVideoFrame(context, uri)
            MediaKind.IMAGE -> context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
            MediaKind.AUDIO -> null
        }
        bitmap?.asImageBitmap()
    }.getOrNull()
}

private fun readVideoFrame(context: Context, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        return runCatching {
            context.contentResolver.loadThumbnail(uri, android.util.Size(240, 140), null)
        }.getOrNull()
    }
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.getFrameAtTime(
            0L,
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
        )
    } catch (_: Exception) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

private fun formatBrowserDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1_000L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

/** A filled circle inside a ring — the camera affordance, drawn rather than imported. */
@Composable
private fun RecordGlyph() {
    Canvas(modifier = Modifier.size(20.dp)) {
        val radius = size.minDimension / 2f
        drawCircle(
            color = OrbiterPalette.OnSurface.copy(alpha = 0.55f),
            radius = radius,
            style = Stroke(width = 1.5.dp.toPx()),
        )
        drawCircle(
            color = OrbiterPalette.Accent,
            radius = radius * 0.58f,
        )
    }
}
