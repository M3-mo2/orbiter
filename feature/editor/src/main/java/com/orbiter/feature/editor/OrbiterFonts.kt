package com.orbiter.feature.editor

import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily

/**
 * The families this app can actually draw.
 *
 * [CANDIDATES] is the set of Android platform families documented since API 21. That list is not
 * trusted on its own: `Typeface.create` returns the default face for a name it does not know, and
 * a font picker that lists a name which renders as the fallback is worse than no picker, because
 * the user picks it, sees nothing change, and concludes the app is broken.
 *
 * So [available] keeps a candidate only when `Typeface.create` gives back an instance distinct
 * from the default. Typeface instances are cached per (family, style), so two names that both
 * resolve to the default compare equal and the impostor is dropped.
 */
object OrbiterFonts {

    /** The label shown in the list, paired with the platform family name. */
    data class Entry(val label: String, val family: String, val typeface: Typeface) {
        val fontFamily: FontFamily get() = FontFamily(typeface)
    }

    /**
     * Documented platform families. `null` stands for the default face, which is always present
     * and is the value a text layer already has.
     */
    private val CANDIDATES: List<Pair<String, String?>> = listOf(
        "Default" to null,
        "Roboto" to "sans-serif",
        "Roboto Light" to "sans-serif-light",
        "Roboto Thin" to "sans-serif-thin",
        "Roboto Medium" to "sans-serif-medium",
        "Roboto Black" to "sans-serif-black",
        "Roboto Condensed" to "sans-serif-condensed",
        "Roboto Condensed Light" to "sans-serif-condensed-light",
        "Small Caps" to "sans-serif-smallcaps",
        "Serif" to "serif",
        "Serif Monospace" to "serif-monospace",
        "Monospace" to "monospace",
        "Casual" to "casual",
        "Cursive" to "cursive",
    )

    private val cache = LinkedHashMap<String?, Entry>()

    /**
     * Every family that resolves to something other than the default face, plus the default
     * itself, in [CANDIDATES] order. Computed once; Typeface creation is not free.
     */
    @Synchronized
    fun available(): List<Entry> {
        if (cache.isNotEmpty()) return cache.values.toList()
        val default = Typeface.create(null as String?, Typeface.NORMAL)
        CANDIDATES.forEach { (label, family) ->
            val typeface = Typeface.create(family, Typeface.NORMAL)
            val resolves = family == null || typeface != default
            if (resolves) {
                cache[family] = Entry(label = label, family = family ?: "", typeface = typeface)
            }
        }
        return cache.values.toList()
    }

    /** The face for a stored family name, falling back to the default when it is unknown. */
    @Synchronized
    fun typefaceFor(family: String?): Typeface {
        if (family.isNullOrBlank()) return Typeface.create(null as String?, Typeface.NORMAL)
        available()
        return cache[family]?.typeface ?: Typeface.create(family, Typeface.NORMAL)
    }

    /** Test seam: the cache is process-wide, so a test can ask it to start over. */
    @Synchronized
    fun resetForTest() {
        cache.clear()
    }
}
