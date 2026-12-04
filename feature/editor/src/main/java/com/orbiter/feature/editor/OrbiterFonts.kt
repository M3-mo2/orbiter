package com.orbiter.feature.editor

import android.content.Context
import android.graphics.Typeface
import androidx.compose.ui.text.font.FontFamily

/**
 * The families this app can actually draw.
 *
 * Two sources, in the order the reference offers them.
 *
 * **Bundled.** The reference ships fifteen faces in `assets/` and its font browser lists those
 * first — Bevan, Creepster, Knewave, Lato Bold and so on. They are now in
 * `core/ui/src/main/assets/fonts` and every one of them is guaranteed to draw, because a face
 * that loads from a file cannot silently resolve to something else.
 *
 * **Platform.** Android's documented families since API 21. These are not trusted on their own:
 * `Typeface.create` returns the default face for a name it does not know, and a picker that lists
 * a name which renders as the fallback is worse than no picker, because the user picks it, sees
 * nothing change, and concludes the app is broken. So a platform candidate is kept only when
 * `Typeface.create` gives back an instance distinct from the default.
 *
 * Before this the picker offered *only* the platform names, which is why a font choice in this
 * app never looked like a font choice in the reference: the reference's own faces were not there.
 */
object OrbiterFonts {

    /** The label shown in the list, paired with the family name that is stored on a layer. */
    data class Entry(
        val label: String,
        val family: String,
        val typeface: Typeface,
        val bundled: Boolean,
    ) {
        val fontFamily: FontFamily get() = FontFamily(typeface)
    }

    /** The reference's fifteen faces, in the order its own `assets/` lists them. */
    private val BUNDLED: List<Pair<String, String>> = listOf(
        "Bevan" to "fonts/bevan.ttf",
        "Creepster" to "fonts/creepster-regular.ttf",
        "Goudy StM Italic" to "fonts/goudy_stm_italic.ttf",
        "Great Vibes" to "fonts/greatvibes-regular.ttf",
        "Junction" to "fonts/junction.ttf",
        "Knewave" to "fonts/knewave.ttf",
        "Lato Bold" to "fonts/lato-bold.ttf",
        "League Gothic" to "fonts/leaguegothic.ttf",
        "League Script" to "fonts/leaguescript.ttf",
        "Linden Hill" to "fonts/lindenhill.ttf",
        "Orbitron Bold" to "fonts/orbitron-bold.ttf",
        "Orbitron Medium" to "fonts/orbitron-medium.ttf",
        "Raleway Thin" to "fonts/raleway_thin.ttf",
        "Redressed" to "fonts/redressed.ttf",
        "Sniglet" to "fonts/sniglet.ttf",
    )

    /**
     * Documented platform families. `null` stands for the default face, which is always present
     * and is the value a text layer already has.
     */
    private val PLATFORM: List<Pair<String, String?>> = listOf(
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
     * The reference's faces, then every platform family that resolves to something other than the
     * default face, then the default itself. Computed once: loading seventeen files is not free.
     */
    @Synchronized
    fun available(context: Context): List<Entry> {
        if (cache.isNotEmpty()) return cache.values.toList()

        BUNDLED.forEach { (label, path) ->
            val typeface = runCatching { Typeface.createFromAsset(context.assets, path) }.getOrNull()
            if (typeface != null) {
                cache[label] = Entry(label = label, family = label, typeface = typeface, bundled = true)
            }
        }

        val default = Typeface.create(null as String?, Typeface.NORMAL)
        cache[null] = Entry(label = "Default", family = "", typeface = default, bundled = false)
        PLATFORM.forEach { (label, family) ->
            if (family == null) return@forEach
            val typeface = Typeface.create(family, Typeface.NORMAL)
            if (typeface != default) {
                cache[family] = Entry(
                    label = label,
                    family = family,
                    typeface = typeface,
                    bundled = false,
                )
            }
        }
        return cache.values.toList()
    }

    /** The face for a stored family name, falling back to the default when it is unknown. */
    @Synchronized
    fun typefaceFor(family: String?, context: Context): Typeface {
        if (family.isNullOrBlank()) return Typeface.create(null as String?, Typeface.NORMAL)
        available(context)
        return cache[family]?.typeface ?: Typeface.create(family, Typeface.NORMAL)
    }

    /** Test seam: the cache is process-wide, so a test can ask it to start over. */
    @Synchronized
    fun resetForTest() {
        cache.clear()
    }
}
