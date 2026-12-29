package com.musheer360.swiftslate.ui.theme

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Bell's color choices. Each one is an accent color laid over the normal light or dark
 * background: it paints buttons, links, sliders and the selected tab. Every accent comes in
 * two shades: a bold one that reads on the light background and a lighter one that reads on
 * the dark background. Davi's rainbow, in ROY G BIV order (Gold stands in for yellow).
 *
 * The picker shows only the color itself. [displayName] is never drawn; it is what a screen
 * reader says for each swatch.
 */
enum class BellPalette(
    val id: String,
    val displayName: String,
    /** Accent on the light background, or null to keep the app's own black and white. */
    val lightAccent: Color?,
    /** Accent on the dark background, or null to keep the app's own black and white. */
    val darkAccent: Color?,
    /** Swatch shown in the picker. */
    val swatch: Color
) {
    CLASSIC("classic", "Classic", null, null, Color(0xFF141414)),
    OXBLOOD("oxblood", "Red", Color(0xFFC71028), Color(0xFFFF617D), Color(0xFFFF617D)),
    COPPER("copper", "Orange", Color(0xFFFF5A00), Color(0xFFFF8D54), Color(0xFFFF8D54)),
    BRASS("brass", "Gold", Color(0xFFF4AA00), Color(0xFFFFC95D), Color(0xFFFFC95D)),
    OLIVE("olive", "Green", Color(0xFF00381B), Color(0xFF4B8661), Color(0xFF4B8661)),
    BLUE("blue", "Blue", Color(0xFF0016FF), Color(0xFF3F7BF9), Color(0xFF3F7BF9)),
    PURPLE("purple", "Purple", Color(0xFF7700FF), Color(0xFFC082FF), Color(0xFFC082FF)),
    MAUVE("mauve", "Pink", Color(0xFFFF009C), Color(0xFFFF7CC8), Color(0xFFFF7CC8));

    companion object {
        fun fromId(id: String?): BellPalette = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

/**
 * Holds the chosen palette as Compose state, so picking a color in Settings repaints the whole
 * app at once, and saves it to the same "settings" preferences the rest of the app uses.
 */
object PaletteStore {
    const val PREF_PALETTE = "color_palette"

    /** Set once the user has picked colors, so the first-launch picker never shows again. */
    const val PREF_CHOSEN = "color_palette_chosen"

    var current by mutableStateOf(BellPalette.CLASSIC)
        private set

    /** False until the first-launch picker has been answered. */
    var chosen by mutableStateOf(true)
        private set

    fun load(prefs: SharedPreferences) {
        // A corrupted store must never crash: this runs in the process the accessibility
        // service shares.
        current = try { BellPalette.fromId(prefs.getString(PREF_PALETTE, null)) } catch (_: Exception) { BellPalette.CLASSIC }
        chosen = try { prefs.getBoolean(PREF_CHOSEN, false) } catch (_: Exception) { true }
    }

    fun choose(prefs: SharedPreferences, palette: BellPalette) {
        current = palette
        chosen = true
        prefs.edit().putString(PREF_PALETTE, palette.id).putBoolean(PREF_CHOSEN, true).apply()
    }
}
