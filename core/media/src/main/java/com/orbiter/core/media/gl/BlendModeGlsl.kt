package com.orbiter.core.media.gl

import com.orbiter.core.model.BlendMode

/**
 * Stable shader contract.
 *
 * These integers are hard-coded in [BLEND_FRAGMENT_SHADER_SOURCE] and must never be
 * renumbered or reused. Adding a mode in the future means reserving a new id and adding a
 * matching branch to the shader; it must not shift any existing value.
 *
 * | id | mode        | id | mode         | id | mode        |
 * |----|-------------|----|--------------|----|-------------|
 * | 0  | NORMAL      | 9  | HARD_LIGHT   | 18 | PHOENIX     |
 * | 1  | ADD         | 10 | HARDMIX      | 19 | PINLIGHT    |
 * | 2  | AVERAGE     | 11 | LIGHTEN      | 20 | REFLECT     |
 * | 3  | COLOR_BURN  | 12 | LINEAR_BURN  | 21 | SCREEN      |
 * | 4  | COLOR_DODGE | 13 | LINEAR_DODGE | 22 | SOFT_LIGHT  |
 * | 5  | DARKEN      | 14 | LINEAR_LIGHT | 23 | SUBTRACT    |
 * | 6  | DIFFERENCE  | 15 | MULTIPLY     | 24 | VIVIDLIGHT  |
 * | 7  | EXCLUSION   | 16 | NEGATION     |    |             |
 * | 8  | GLOW        | 17 | OVERLAY      |    |             |
 */
internal fun BlendMode.toGlId(): Int = when (this) {
    BlendMode.NORMAL -> 0
    BlendMode.ADD -> 1
    BlendMode.AVERAGE -> 2
    BlendMode.COLOR_BURN -> 3
    BlendMode.COLOR_DODGE -> 4
    BlendMode.DARKEN -> 5
    BlendMode.DIFFERENCE -> 6
    BlendMode.EXCLUSION -> 7
    BlendMode.GLOW -> 8
    BlendMode.HARD_LIGHT -> 9
    BlendMode.HARDMIX -> 10
    BlendMode.LIGHTEN -> 11
    BlendMode.LINEAR_BURN -> 12
    BlendMode.LINEAR_DODGE -> 13
    BlendMode.LINEAR_LIGHT -> 14
    BlendMode.MULTIPLY -> 15
    BlendMode.NEGATION -> 16
    BlendMode.OVERLAY -> 17
    BlendMode.PHOENIX -> 18
    BlendMode.PINLIGHT -> 19
    BlendMode.REFLECT -> 20
    BlendMode.SCREEN -> 21
    BlendMode.SOFT_LIGHT -> 22
    BlendMode.SUBTRACT -> 23
    BlendMode.VIVIDLIGHT -> 24
}
