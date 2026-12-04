package com.orbiter.feature.editor

/** Sets a text layer's size while keeping every other property. One undo entry. */
data class SetLayerFontSize(
    val layerId: String,
    val fontSizeSp: Float,
) : EditorEvent

/**
 * Copies the selected text layer's colour and size onto every text layer, as a single
 * undo entry, then reports [APPLIED_TO_ALL_TEXT_LAYERS].
 */
data class ApplyTextStyleToAll(
    val sourceLayerId: String,
) : EditorEvent

/**
 * Sets a text layer's platform family. `family` is empty for the default face, which is what
 * a null in the model means — the picker's first row passes "".
 */
data class SetLayerFontFamily(
    val layerId: String,
    val family: String,
) : EditorEvent

/** Shows the font browser over the editor. */
data object OpenFontBrowser : EditorEvent

/** Dismisses the font browser without choosing. */
data object CloseFontBrowser : EditorEvent

/** Applies a family and closes the browser: one undo step, one tap. */
data class SetLayerFontFamilyAndClose(
    val layerId: String,
    val family: String,
) : EditorEvent

/** Opens the full-screen text field for the selected text layer. */
data object OpenFullScreenInput : EditorEvent

/** Closes it without changing the layer. */
data object CloseFullScreenInput : EditorEvent

/** Shows a one-line message in the editor's snackbar. */
data class ShowMessage(val text: String) : EditorEvent

/** Applies a crop, as fractions inset from each edge of the source frame. */
data class SetClipCrop(
    val clipId: String,
    val left: Float,
    val right: Float,
    val top: Float,
    val bottom: Float,
) : EditorEvent

/** Opens the crop overlay for the selected clip. */
data object OpenCrop : EditorEvent

/** Closes it without changing anything. */
data object CloseCrop : EditorEvent

/** Sets a layer's opening motion. */
data class SetLayerMotion(
    val layerId: String,
    val motion: com.orbiter.core.model.LayerMotion,
) : EditorEvent
