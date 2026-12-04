package com.orbiter.core.model

/**
 * The transition families the editor can represent.
 *
 * Each one is drawn by the exporter's time-varying `VideoCompositorSettings`: the fade
 * kinds ramp alpha, [SLIDE_LEFT] and [SLIDE_RIGHT] ramp the incoming frame's horizontal
 * anchor, and [ZOOM_IN] ramps the incoming frame's scale. Keeping the names means old
 * projects still round-trip their stored value.
 */
enum class TransitionType {
    CROSSFADE,
    FADE_TO_BLACK,
    SLIDE_LEFT,
    SLIDE_RIGHT,
    ZOOM_IN,
}
