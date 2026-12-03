package com.orbiter.core.model

enum class AspectRatio(val width: Int, val height: Int, val label: String) {
    RATIO_16_9(16, 9, "16:9"),
    RATIO_9_16(9, 16, "9:16"),
    RATIO_1_1(1, 1, "1:1"),
    RATIO_4_3(4, 3, "4:3"),
    RATIO_3_4(3, 4, "3:4"),
    RATIO_4_5(4, 5, "4:5"),
    RATIO_2_35_1(235, 100, "2.35:1");

    val value: Float
        get() = width.toFloat() / height.toFloat()
}
