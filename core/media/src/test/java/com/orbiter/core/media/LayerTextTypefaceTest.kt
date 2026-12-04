package com.orbiter.core.media

import android.graphics.Typeface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The exported file must draw a text layer in the family the user chose.
 *
 * Before this, `fontFamily` appeared zero times in `ProjectExporter.kt`: the app showed the
 * chosen face in the editor and the file was drawn in the default one, which is the same defect
 * the audit found in speed, blend, image fit and the project defaults.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class LayerTextTypefaceTest {

    @Test
    fun `no family draws the default face`() {
        assertEquals(Typeface.DEFAULT, layerTextTypeface(null))
        assertEquals(Typeface.DEFAULT, layerTextTypeface(""))
        assertEquals(Typeface.DEFAULT, layerTextTypeface("   "))
    }

    @Test
    fun `a known family draws that face, not the default`() {
        assertNotEquals(
            "serif must not export as the default face",
            Typeface.DEFAULT,
            layerTextTypeface("serif"),
        )
    }

    @Test
    fun `an unknown family falls back rather than throwing`() {
        // Robolectric (like a real device) does not hand back Typeface.DEFAULT here: it resolves
        // an unknown name to a fallback face of its own. What matters is that the export path
        // asks for exactly what the picker would ask for and never throws, so an unknown name
        // cannot lose the layer from the file.
        assertEquals(
            Typeface.create("no-such-family", Typeface.NORMAL),
            layerTextTypeface("no-such-family"),
        )
    }

    @Test
    fun `the exported face matches the one the picker resolves`() {
        assertEquals(
            "the editor and the file must resolve a family the same way",
            Typeface.create("serif", Typeface.NORMAL),
            layerTextTypeface("serif"),
        )
    }
}
