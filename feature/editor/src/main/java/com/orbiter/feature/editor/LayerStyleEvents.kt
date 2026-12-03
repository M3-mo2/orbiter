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
