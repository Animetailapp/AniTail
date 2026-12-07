package com.anitail.music.ui.component

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OriginalLyricsPaddingTest {
    @Test
    fun resolveLyricsContentPadding_computesExpectedOffsetsForBoundedHeight() {
        val padding = resolveLyricsContentPadding(
            statusBarTop = 32.dp,
            maxHeight = 600.dp,
            hasBoundedHeight = true,
        )

        assertEquals(232.dp, padding.calculateTopPadding())
        assertEquals(300.dp, padding.calculateBottomPadding())
    }

    @Test
    fun resolveLyricsContentPadding_ignoresInfinityWhenUnbounded() {
        val padding = resolveLyricsContentPadding(
            statusBarTop = 32.dp,
            maxHeight = Dp.Infinity,
            hasBoundedHeight = false,
        )

        assertEquals(32.dp, padding.calculateTopPadding())
        assertEquals(0.dp, padding.calculateBottomPadding())
    }

    @Test
    fun resolveLyricsContentPadding_keepsFiniteNonNegativeValuesWhenBoundedWithInfinityOrUnspecified() {
        val infinityBounded = resolveLyricsContentPadding(
            statusBarTop = 24.dp,
            maxHeight = Dp.Infinity,
            hasBoundedHeight = true,
        )
        val unspecifiedBounded = resolveLyricsContentPadding(
            statusBarTop = Dp.Unspecified,
            maxHeight = Dp.Unspecified,
            hasBoundedHeight = true,
        )

        assertTrue(infinityBounded.calculateTopPadding().value.isFinite())
        assertTrue(infinityBounded.calculateBottomPadding().value.isFinite())
        assertEquals(24.dp, infinityBounded.calculateTopPadding())
        assertEquals(0.dp, infinityBounded.calculateBottomPadding())

        assertEquals(0.dp, unspecifiedBounded.calculateTopPadding())
        assertEquals(0.dp, unspecifiedBounded.calculateBottomPadding())
    }

    @Test
    fun resolveLyricsContentPadding_clampsNegativeStatusBarTop() {
        val padding = resolveLyricsContentPadding(
            statusBarTop = (-10).dp,
            maxHeight = 300.dp,
            hasBoundedHeight = true,
        )

        assertEquals(100.dp, padding.calculateTopPadding())
        assertEquals(150.dp, padding.calculateBottomPadding())
    }
}
