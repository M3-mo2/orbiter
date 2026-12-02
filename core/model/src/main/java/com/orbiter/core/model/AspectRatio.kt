package com.orbiter.core.model

enum class AspectRatio(val width: Int, val height: Int) {
    RATIO_16_9(16, 9),
    RATIO_9_16(9, 16),
    RATIO_1_1(1, 1),
    RATIO_4_3(4, 3);

    val value: Float
        get() = width.toFloat() / height.toFloat()
}
