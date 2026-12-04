package com.orbiter.feature.editor

import android.content.Context
import android.graphics.Typeface
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The picker offers the reference's own faces, and each one draws differently.
 *
 * The second half is the important one. `Typeface.create` silently returns a fallback for a name
 * it does not know, so a picker can list twenty families that all render identically and no
 * assertion about the *names* would notice. Comparing the loaded faces pairwise does notice: if
 * two entries resolve to the same face, the picker is offering a choice that is not a choice.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OrbiterFontsTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() = OrbiterFonts.resetForTest()

    @Before
    fun tearDown() = OrbiterFonts.resetForTest()

    @Test
    fun `all fifteen of the reference's faces load from assets`() {
        val bundled = OrbiterFonts.available(context).filter { it.bundled }
        assertEquals(
            "the reference ships fifteen faces and every one must load: " +
                OrbiterFonts.available(context).filterNot { it.bundled }.map { it.label },
            15,
            bundled.size,
        )
        listOf("Bevan", "Creepster", "Knewave", "Lato Bold", "League Gothic").forEach { expected ->
            assertTrue(
                "$expected is one of the reference's faces",
                bundled.any { it.label == expected },
            )
        }
    }

    @Test
    fun `every offered face draws differently from the default`() {
        val default = Typeface.create(null as String?, Typeface.NORMAL)
        val same = OrbiterFonts.available(context).filter { entry ->
            entry.typeface == default && entry.family.isNotEmpty()
        }
        assertTrue("these families all render as the default face: ${same.map { it.label }}", same.isEmpty())
    }

    @Test
    fun `no two offered families are the same face`() {
        val entries = OrbiterFonts.available(context).filter { it.family.isNotEmpty() }
        val collisions = mutableListOf<String>()
        entries.forEachIndexed { i, a ->
            entries.drop(i + 1).forEach { b ->
                if (a.typeface == b.typeface) collisions += "${a.label} == ${b.label}"
            }
        }
        assertTrue("the picker offers choices that are not choices: $collisions", collisions.isEmpty())
    }

    @Test
    fun `a bundled family is stored under its own label and resolves back to itself`() {
        OrbiterFonts.available(context).filter { it.bundled }.forEach { entry ->
            assertEquals(entry.label, entry.family)
            assertEquals(
                "storing ${entry.family} and reading it back must give the same face",
                entry.typeface,
                OrbiterFonts.typefaceFor(entry.family, context),
            )
        }
    }

    @Test
    fun `an unknown family falls back to something drawable rather than throwing`() {
        val fallback = OrbiterFonts.typefaceFor("no-such-family-on-any-device", context)
        assertEquals(Typeface.create("no-such-family-on-any-device", Typeface.NORMAL), fallback)
    }

    @Test
    fun `an empty family is the default face`() {
        val default = Typeface.create(null as String?, Typeface.NORMAL)
        assertEquals(default, OrbiterFonts.typefaceFor(null, context))
        assertEquals(default, OrbiterFonts.typefaceFor("", context))
        assertEquals(default, OrbiterFonts.typefaceFor("   ", context))
    }

    @Test
    fun `the default is offered exactly once`() {
        val all = OrbiterFonts.available(context)
        assertEquals(1, all.count { it.family.isEmpty() })
        assertEquals("Default", all.first { it.family.isEmpty() }.label)
    }

    @Test
    fun `bundled faces come before the platform ones`() {
        val all = OrbiterFonts.available(context)
        val lastBundled = all.indexOfLast { it.bundled }
        val firstPlatform = all.indexOfFirst { !it.bundled && it.family.isNotEmpty() }
        assertTrue(
            "the reference's faces belong at the top of the list, as its own browser shows them",
            lastBundled < firstPlatform,
        )
    }

    @Test
    fun `the reference's faces are not all the same face`() {
        val bundled = OrbiterFonts.available(context).filter { it.bundled }
        assertNotEquals(bundled.first().typeface, bundled.last().typeface)
    }
}
