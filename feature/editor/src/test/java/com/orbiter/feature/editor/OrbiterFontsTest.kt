package com.orbiter.feature.editor

import android.graphics.Typeface
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The font list is only worth having if every row draws in a different face.
 *
 * `Typeface.create` returns the default face for a name it does not recognise, so a naive picker
 * offers names that do nothing: the user taps "Casual", the text does not change, and the app
 * looks broken. These tests are the guard, not decoration.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OrbiterFontsTest {

    @Before
    fun setUp() = OrbiterFonts.resetForTest()

    @After
    fun tearDown() = OrbiterFonts.resetForTest()

    @Test
    fun `the default face is always offered first`() {
        val entries = OrbiterFonts.available()
        assertTrue("the list is never empty", entries.isNotEmpty())
        assertEquals("Default", entries.first().label)
        assertEquals("", entries.first().family)
    }

    @Test
    fun `no offered family renders as the default face`() {
        val default = Typeface.create(null as String?, Typeface.NORMAL)
        val impostors = OrbiterFonts.available()
            .drop(1) // the Default row is the default face by definition
            .filter { it.typeface == default }
        assertEquals(
            "these names were offered but resolve to the default face: " +
                impostors.map { it.label },
            emptyList<OrbiterFonts.Entry>(),
            impostors,
        )
    }

    @Test
    fun `every offered family resolves to the face it was created from`() {
        OrbiterFonts.available().forEach { entry ->
            assertEquals(
                "${entry.label} must resolve back to the same face",
                entry.typeface,
                OrbiterFonts.typefaceFor(entry.family),
            )
        }
    }

    @Test
    fun `an unknown family falls back instead of throwing`() {
        val fallback = OrbiterFonts.typefaceFor("no-such-family-on-any-device")
        assertEquals(Typeface.create(null as String?, Typeface.NORMAL), fallback)
    }

    @Test
    fun `serif and sans are different faces on this platform`() {
        assertNotEquals(
            "if these were equal this device has no real families and the picker should be empty",
            OrbiterFonts.typefaceFor("serif"),
            OrbiterFonts.typefaceFor("sans-serif"),
        )
    }

    @Test
    fun `the categories between them cover every entry`() {
        val all = OrbiterFonts.available()
        val covered = FontCategory.entries
            .filter { it != FontCategory.ALL }
            .flatMap { category -> all.filter { category.accepts(it) } }
            .toSet()
        assertEquals("every font is reachable from a rail category", all.toSet(), covered)
    }
}
