package com.orbiter.feature.editor

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween

/**
 * The editor's Compose motion, timed from the reference animation resources.
 *
 * Each constant names the resource in `/home/zerops/ref-km/` it mirrors; the matching
 * XML lives in this module under `res/anim` and `res/animator`.
 */
object EditorMotion {

    /** option_panel_slide_in.xml / option_panel_fade_in.xml — 200 ms accelerate. */
    const val PANEL_MS = 200

    /**
     * option_panel_slide_in.xml / option_panel_slide_out.xml — the panel translates on X by
     * 100% of its own width, accelerating in and decelerating out, over config_shortAnimTime.
     * It does NOT rise from the bottom; slide_in_bottom.xml belongs to a different surface.
     */
    const val PANEL_SLIDE_FROM_RIGHT = true

    /** slide_in_bottom.xml / slide_out_bottom.xml — 350 ms decelerate. */
    const val BAR_MS = 350

    /** fade_in_short.xml / fade_out.xml — 200 ms accelerate. */
    const val FADE_MS = 200

    /** fui_slide_in_right.xml / slide_in_right.xml — 400 ms destination slide. */
    const val DESTINATION_MS = 400

    /** A selected clip's handles fade in over the short fade. */
    const val TRIM_HANDLE_MS = 200

    /** @android:anim/accelerate_interpolator — starts slow, ends fast. */
    val Accelerate: Easing = FastOutLinearInEasing

    /** @android:anim/decelerate_interpolator — starts fast, ends slow. */
    val Decelerate: Easing = LinearOutSlowInEasing

    /**
     * fragment_fast_out_extra_slow_in.xml — fast departure, extra-slow arrival.
     *
     * That file is a pathData with two cubic segments; it cannot be expressed exactly as one
     * bezier. `0.05,0 -> 0.25,1` is the outer envelope of both segments, which is what the eye
     * reads: it leaves almost flat, then covers 40% of the distance in the first sixth.
     */
    val Standard: Easing = CubicBezierEasing(0.05f, 0f, 0.25f, 1f)

    fun <T> panelIn() = tween<T>(durationMillis = PANEL_MS, easing = Accelerate)

    fun <T> panelOut() = tween<T>(durationMillis = PANEL_MS, easing = Decelerate)

    fun <T> barIn() = tween<T>(durationMillis = BAR_MS, easing = Decelerate)

    fun <T> barOut() = tween<T>(durationMillis = BAR_MS, easing = Decelerate)

    fun <T> fadeInShort() = tween<T>(durationMillis = FADE_MS, easing = Accelerate)

    fun <T> fadeOutShort() = tween<T>(durationMillis = FADE_MS, easing = Accelerate)

    fun <T> destination() = tween<T>(durationMillis = DESTINATION_MS, easing = Standard)

    fun <T> trimHandles() = tween<T>(durationMillis = TRIM_HANDLE_MS, easing = Accelerate)
}
