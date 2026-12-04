package com.orbiter.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The reference's own colours.
 *
 * Every value here is read out of the shipped `res/values/colors.xml` by
 * `tools/gen_theme.py`; the property name is the resource name, so a value can always be
 * traced back to the file it came from. Do not hand-edit: change the generator.
 */
object KineMasterColors {
    // Surfaces
    val km_navy = Color(0xFF14171C)
    val km_slate_dark = Color(0xFF20242C)
    val km_slate_medium = Color(0xFF383E49)
    val km5_dg1 = Color(0xFF2E3036)
    val km5_dg2 = Color(0xFF282B31)
    val km5_dg3 = Color(0xFF1F2126)
    val km5_dg4 = Color(0xFF1B1D21)
    val km5_dg5 = Color(0xFF181A1E)
    val km5_dg6 = Color(0xFF131516)
    val km5_1a1a26 = Color(0xFF1A1A26)
    val km5_2b2937 = Color(0xFF2B2937)
    val km5_323040 = Color(0xFF323040)
    val km5_373544 = Color(0xFF373544)
    val km5_39384a = Color(0xFF39384A)
    val km5_media_default = Color(0xFF2A2C31)
    val pedit_background_color = Color(0xFF14171C)
    val timeline_bg_color = Color(0xFF1F212A)
    val timeline_track_even_bg = Color(0xFF252730)
    val timeline_track_odd_bg = Color(0xFF1E212A)
    val duration_spinner_bg = Color(0xFF1D1C26)
    val toolbar_background_color = Color(0xBF000000)

    // Text
    val km_white = Color(0xFFFFFFFF)
    val km5_white = Color(0xFFFFFFFF)
    val km5_w100 = Color(0xFFFAFAFA)
    val km5_dg3_w60 = Color(0xFFD2D2D3)
    val km5_dg3_w60_dark = Color(0xFFA1A1A2)
    val km5_dg3_w10_w30 = Color(0xFF717376)
    val km5_e4e5e7 = Color(0xFFE4E5E7)
    val km5_d4d7d9 = Color(0xFFD4D7D9)
    val km5_b9c2c7 = Color(0xFFB9C2C7)
    val pedit_text_color = Color(0xFFAFB0B3)
    val grey_white = Color(0xFFB3B1B1)
    val timeline_scale_numbers = Color(0xFF4C4762)

    // Accents
    val km_red = Color(0xFFFF5B5B)
    val km5_red1 = Color(0xFFFF5252)
    val km5_red2 = Color(0xFFFF5B5B)
    val km5_red2_dark = Color(0xFFCC4848)
    val km5_red1_r30 = Color(0x4CFF5252)
    val km5_error = Color(0xFFDA4852)
    val km5_positive = Color(0xFF44D7B6)
    val km5_negative = Color(0xFFF7B500)
    val km5_lightblue = Color(0xFF00A6F7)
    val km5_bluegreen = Color(0xFF07A499)
    val km5_orange = Color(0xFFE07304)
    val km5_purple = Color(0xFF7E57C2)
    val km5_bluegray = Color(0xFF78909C)
    val focus_line_red = Color(0xFFFF5B5B)

    // Timeline
    val timeline_transition_area = Color(0x664A90E2)
    val timeline_transition_area_border = Color(0x33FFFFFF)
    val timeline_scale_marks = Color(0xFF363346)
    val timeline_recording_color = Color(0x3CFF5B5B)

    // Layers

    // Transparency
    val km5_w5 = Color(0x0CFFFFFF)
    val km5_w10 = Color(0x19FFFFFF)
    val km5_w15 = Color(0x26FFFFFF)
    val km5_w20 = Color(0x33FFFFFF)
    val km5_w30 = Color(0x4DFFFFFF)
    val km5_w50 = Color(0x80FFFFFF)
    val km5_black_20 = Color(0x33000000)
    val km5_black_60 = Color(0x99000000)
    val km5_black_75 = Color(0xC0000000)
    val black_alpha_80 = Color(0x80000000)

    // Layer type accents, from the reference's own type constants.
    val layerText = Color(0xFFE4BD1E)
    val layerSticker = Color(0xFFDF4035)
    val layerHandwriting = Color(0xFFE07304)
    val layerEffect = Color(0xFF00A6F7)
    val layerGroup = Color(0xFF88C53F)
    val layerMusic = Color(0xFF07A499)
    val layerVoice = Color(0xFF6843D3)
}

/** Corner radii, from the reference's selector drawables. */
object KineMasterShapes {
    val button = 100.0f
    val editBox = 14.0f
    val timelineItem = 4.0f
    val card = 8.0f
    val dialog = 12.0f
}

/** Text sizes in sp, from the reference's styles. */
object KineMasterType {
    val tab = 15f
    val button = 17f
    val editText = 15f
    val categoryLabel = 9f
    val duration = 10f
    val toolLabel = 8f
    val title = 16f
}
