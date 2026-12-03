package com.orbiter.core.ui.timeline

import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Test

class TimelineTokensTest {

    @Test
    fun geometryMatchesTheReferenceResources() {
        assertEquals(40.dp, TimelineTokens.pixelsPerSecond)
        assertEquals(46.dp, TimelineTokens.actionBarWidth)
        assertEquals(190.dp, TimelineTokens.optionWidth)
        assertEquals(212.dp, TimelineTokens.optionHeightPortrait)
        assertEquals(36.dp, TimelineTokens.layerRowHeight)
        assertEquals(20.dp, TimelineTokens.timescaleHeight)
        assertEquals(18.dp, TimelineTokens.playheadContainer)
        assertEquals(4.dp, TimelineTokens.clipCornerRadius)
        assertEquals(2.dp, TimelineTokens.cornerRadius)
        assertEquals(70.dp, TimelineTokens.bookmarkWidth)
        assertEquals(16.dp, TimelineTokens.bookmarkHeight)
        assertEquals(2.dp, TimelineTokens.clipBorderInset)
        assertEquals(9.dp, TimelineTokens.trimHandleWidth)
        assertEquals(3.dp, TimelineTokens.itemPadding)
        assertEquals(0.dp, TimelineTokens.rowGap)
        assertEquals(0.dp, TimelineTokens.clipGap)
        assertEquals(8.dp, TimelineTokens.touchSlop)
        assertEquals(60.dp, TimelineTokens.autoScrollMargin)
        assertEquals(180.dp, TimelineTokens.dragPreviewMaxWidth)
        assertEquals(100.dp, TimelineTokens.thumbMaxWidth)
        assertEquals(18.dp, TimelineTokens.timeReadoutHeight)
        assertEquals(34.dp, TimelineTokens.transitionButtonLarge)
        assertEquals(20.dp, TimelineTokens.transitionButtonSmall)
        assertEquals(6.dp, TimelineTokens.iframeMarkW)
        assertEquals(4.dp, TimelineTokens.iframeMarkH)
        assertEquals(11.sp, TimelineTokens.layerTextSize)
        assertEquals(18.dp, TimelineTokens.layerIconSize)
        assertEquals(12.dp, TimelineTokens.playheadTouchSlop)
        assertEquals(9.dp, TimelineTokens.trimTouchSlop)
        assertEquals(24.dp, TimelineTokens.minClipWidth)
        assertEquals(2.dp, TimelineTokens.bookmarkCornerRadius)
    }

    @Test
    fun coloursMatchTheReferenceResources() {
        assertEquals(0xFF1D1C26.toInt(), TimelineTokens.spinnerBg.toArgb())
        assertEquals(0xFF383E49.toInt(), TimelineTokens.actionBarBg.toArgb())
        assertEquals(0xFF1F212A.toInt(), TimelineTokens.timelineBg.toArgb())
        assertEquals(0xFF252730.toInt(), TimelineTokens.rowEven.toArgb())
        assertEquals(0xFF1E212A.toInt(), TimelineTokens.rowOdd.toArgb())
        assertEquals(0xFF363346.toInt(), TimelineTokens.rulerMarks.toArgb())
        assertEquals(0xFF4C4762.toInt(), TimelineTokens.rulerNumbers.toArgb())
        assertEquals(0x664A90E2, TimelineTokens.transitionArea.toArgb())
        assertEquals(0x33FFFFFF, TimelineTokens.transitionBorder.toArgb())
        assertEquals(0xFFE4BD1E.toInt(), TimelineTokens.textLayer.toArgb())
        assertEquals(0xFFDF4035.toInt(), TimelineTokens.stickerLayer.toArgb())
        assertEquals(0xFFE07304.toInt(), TimelineTokens.handwritingLayer.toArgb())
        assertEquals(0xFF00A6F7.toInt(), TimelineTokens.effectLayer.toArgb())
        assertEquals(0xFF88C53F.toInt(), TimelineTokens.groupLayer.toArgb())
        assertEquals(0xFF07A499.toInt(), TimelineTokens.audioMusic.toArgb())
        assertEquals(0xFF6843D3.toInt(), TimelineTokens.audioVoice.toArgb())
        assertEquals(0xFF929293.toInt(), TimelineTokens.audioOther.toArgb())
    }
}
