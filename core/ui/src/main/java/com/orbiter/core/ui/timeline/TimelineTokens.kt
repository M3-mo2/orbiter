package com.orbiter.core.ui.timeline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Timeline geometry and colour values measured from the reference build's
 * `res/values/dimens.xml` and `res/values/colors.xml`.
 *
 * Keep every timeline number here so the screen and its primitives cannot drift apart.
 */
object TimelineTokens {

    // Geometry — dimens.xml

    /** timeline3_pixelsPerSecond, the default zoom. */
    val pixelsPerSecond = 40.dp

    /** project_editor_action_bars — the vertical action strip on the left edge. */
    val actionBarWidth = 46.dp

    /** editor_option_width — one tool column in the options panel. */
    val optionWidth = 190.dp

    /** editor_option_height — the options band under the preview in portrait. */
    val optionHeightPortrait = 212.dp

    /** timeline_layer_item_height. */
    /** `timeline_clip_item_height` — a video/image/audio lane is 56dip in the reference. */
    val clipRowHeight = 56.dp
    val clipRowMinHeight = 34.dp

    /** `timeline_layer_item_height` — a text/sticker/effect lane is 36dip. */
    val layerRowHeight = 36.dp

    /** timeline_timescale_height. */
    val timescaleHeight = 20.dp

    /** timeline_play_head_container_height. */
    val playheadContainer = 18.dp

    /** timeline3_itemCornerRadius. */
    val clipCornerRadius = 4.dp

    /**
     * The whole timeline is wrapped in a RoundedFrameLayout with rfCornerRadius=2dip.
     * Source: project_editor_timeline.xml.
     */
    val cornerRadius = 2.dp

    /**
     * The bookmark strip is 16dp high with a 70dp-wide marker centred in it.
     * Source: project_editor_timeline.xml.
     */
    val bookmarkWidth = 70.dp
    val bookmarkHeight = 16.dp

    /** timeline3_itemBorderInset. */
    val clipBorderInset = 2.dp

    /** timeline_item_trimming_handle_width. */
    val trimHandleWidth = 9.dp

    /** timeline_item_padding. */
    val itemPadding = 3.dp

    /** timeline_item_v_spacing. */
    val rowGap = 0.dp

    /** timeline_item_h_spacing. */
    val clipGap = 0.dp

    /** timeline3_touchSlop. */
    val touchSlop = 8.dp

    /** timeline3_autoScrollMarginLeft / timeline3_autoScrollMarginRight. */
    val autoScrollMargin = 60.dp

    /** timeline3_dragItemMaxWidth. */
    val dragPreviewMaxWidth = 180.dp

    /** timeline3_primaryMaxThumbWidth. */
    val thumbMaxWidth = 100.dp

    /** timeline_view_time_area_height. */
    val timeReadoutHeight = 18.dp

    /** timeline_transition_button_large_size. */
    val transitionButtonLarge = 34.dp

    /** timeline_transition_button_small_size. */
    val transitionButtonSmall = 20.dp

    /** timeline_iframe_mark_width. */
    val iframeMarkW = 6.dp

    /** timeline_iframe_mark_height. */
    val iframeMarkH = 4.dp

    /** timeline_layer_display_text_size. */
    val layerTextSize = 11.sp

    /** timeline_layer_icon_size. */
    val layerIconSize = 18.dp

    /** Timescale labels are set at 9 sp by the reference timescale. */
    val rulerLabelSize = 9.sp

    // Interaction and drawing geometry derived from the same reference surface.

    /** A drag closer than this to the playhead moves the playhead. */
    val playheadTouchSlop = 12.dp

    /** A drag closer than this to a selected clip edge trims. */
    val trimTouchSlop = 9.dp

    /** A clip never shrinks below this width while trimming. */
    val minClipWidth = 24.dp

    val playheadLineWidth = 2.dp
    val playheadHeadHalfWidth = 6.dp

    val rulerLabelledTickHeight = 8.dp
    val rulerShortTickHeight = 4.dp
    val rulerLabelPadX = 4.dp
    val rulerLabelPadY = 2.dp

    val selectionBorderWidth = 2.dp
    val trimHandleAccentWidth = 3.dp

    val thumbnailFrameWidth = 18.dp
    val waveformBarWidth = 4.dp

    val emptyHintMargin = 16.dp
    val bookmarkCornerRadius = 2.dp

    // Colours — colors.xml

    /** duration_spinner_bg — the duration strip inside the preview. */
    val spinnerBg = Color(0xFF1D1C26)

    /** km_slate_medium — the vertical action strip background. */
    val actionBarBg = Color(0xFF383E49)

    /** timeline_bg_color. */
    val timelineBg = Color(0xFF1F212A)

    /** timeline_track_even_bg. */
    val rowEven = Color(0xFF252730)

    /** timeline_track_odd_bg. */
    val rowOdd = Color(0xFF1E212A)

    /** timeline_scale_marks. */
    val rulerMarks = Color(0xFF363346)

    /** timeline_scale_numbers. */
    val rulerNumbers = Color(0xFF4C4762)

    /** timeline_transition_area — translucent blue. */
    val transitionArea = Color(0x664A90E2)

    /** timeline_transition_area_border. */
    val transitionBorder = Color(0x33FFFFFF)

    /** layer_text. */
    val textLayer = Color(0xFFE4BD1E)

    /** layer_sticker. */
    val stickerLayer = Color(0xFFDF4035)

    /** layer_handwriting. */
    val handwritingLayer = Color(0xFFE07304)

    /** layer_effect. */
    val effectLayer = Color(0xFF00A6F7)

    /** layer_group. */
    val groupLayer = Color(0xFF88C53F)

    /** audioclip_music_bg. */
    val audioMusic = Color(0xFF07A499)

    /** audioclip_voicerec_bg. */
    val audioVoice = Color(0xFF6843D3)

    /** audioclip_other_bg. */
    val audioOther = Color(0xFF929293)

    /**
     * The main video track reads as the primary row: the even-row background lifted by 8%.
     */
    val videoClip = lighten(rowEven, 0.08f)

    private fun lighten(color: Color, fraction: Float): Color = Color(
        red = color.red + (1f - color.red) * fraction,
        green = color.green + (1f - color.green) * fraction,
        blue = color.blue + (1f - color.blue) * fraction,
        alpha = color.alpha,
    )
}
