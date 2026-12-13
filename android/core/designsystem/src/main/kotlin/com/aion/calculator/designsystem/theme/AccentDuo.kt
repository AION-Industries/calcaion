package com.aion.calculator.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * The four accent duos the iOS full redesign ships, and the only place their values live.
 *
 * ## A duo is two colours with two jobs, and the jobs are the whole design
 *
 * **Colour 1 (`accent`) is the theme colour**: operator keys, the active tab pill, the switch, the
 * selected row's wash. **Colour 2 (`equals`) is only the `=` key's fill** — the one key on the
 * calculator that is not an operator and must not read as one. The rule is absolute and it is the
 * user's: operators always take colour 1, `=` always takes colour 2, digits and function keys stay
 * neutral. A duo in which the two colours swapped jobs would be a different accent system wearing
 * these names, which is why the pair is one enum entry rather than two independently chosen colours.
 *
 * **Flare is Volt with the jobs exchanged** — the same two hues, `=` in violet instead of orange —
 * and it exists to prove the rule is about the *roles* and not about a favourite colour: pick Flare
 * and every operator on the calculator turns orange while `=` turns violet.
 *
 * ## Every duo carries a dark set and a light set, because one colour cannot serve both fields
 *
 * **The rule every other pair in `AionPalette` already follows**: two surfaces with opposite
 * luminance, so one colour cannot be legible on both. The dark values are the user's own — Volt's
 * `#3A00FF` and `#FF4A1C` verbatim — and the light values are the same hues one step down, derived
 * darker until they clear 4.5:1 as text on `bg.base`, on the flat fill and on their own wash
 * (`AionPaletteTest` measures all three surfaces for all four duos). **The light set is not a
 * second choice of colours; it is the dark set's legible form**, and a light value edited without
 * re-measuring those three surfaces is a duo whose light mode nobody has checked.
 *
 * ## `text` is colour 1 as ink, and it is not always colour 1
 *
 * **Two of the dark colour-1 values cannot be drawn as text on the dark field at all**: Volt's
 * `#3A00FF` on the flat fill measures 2.05:1 and Burgundy's `#A4133C` 2.13:1 — deep colours chosen
 * as fills with a white glyph on them, where the reciprocal measurement (white on the fill) is
 * 8.00:1 and 7.67:1. So the accent as *ink* — the converter's hero figure, the selected row's
 * figure and symbol — is its own pinned value per duo: colour 1 unchanged where it already clears
 * 4.5:1 (Flare and Emerald in the dark theme; every duo in the light one), lightened toward white
 * where it does not (dark Volt `#9B7DFF`, dark Burgundy `#E06691`, each the first step that
 * clears). **`accentText` is the only accent token a composable may draw text in**; `accent` and
 * `equals` are fills. `AionPaletteTest` holds the 4.5:1 claim on all three surfaces a figure
 * actually sits on, for all eight sets.
 *
 * ## `secondary` is colour 1 one step deeper, and `brand` is the logo's gradient
 *
 * **`accentSecondary` predates the duos** and was held to be colour 1's own hue at a deeper step;
 * under the duos it is colour 1 scaled to 80% of itself in the dark theme and 70% in the light
 * one, which preserves the hue exactly and keeps the old same-hue assertion true for the default
 * duo. It has one reader, the token gallery, and it is kept because deleting a published token to
 * change a count is the trade this project has refused before.
 *
 * **`brandA`/`brandB` are the wordmark gradient's two stops**, per mode: in the dark theme the
 * preview's bright pairs; in the light theme the darker member of each pair (and Burgundy's
 * `#8A0E32`, its own light accent) because the bright stops measure under 3:1 against a near-white
 * field and a logo that washes out on its own sheet is not a logo. A gradient is a graphic rather
 * than text, so no 4.5:1 claim is made for it — the pairs are pinned so a future edit is a choice
 * rather than a drift.
 *
 * ## Why the values live here and not in `AionPalette`
 *
 * **The palette is two spelled-out themes; a duo is four-by-two sets of six values.** Spelling
 * forty-eight colours into `AionPalette` would make the base palettes unreadable, and the base
 * palettes are Volt resolved — which `AionPalette.colorsFor` derives by copying the base and
 * replacing exactly the fields this enum names. A reader who wants "what is Volt in the light
 * theme" reads one entry here; a reader who wants the published default palette reads
 * `AionPalette.light`, and `AionPaletteTest` holds the two spellings to each other.
 */
enum class AccentDuo(
    /** The name the Settings accent row shows. */
    val label: String,
    /** Colour 1 in the dark theme: operators, washes, the switch, the active tab. */
    val darkAccent: Color,
    /** Colour 2 in the dark theme: the `=` key's fill, and nothing else. */
    val darkEquals: Color,
    /** Colour 1 one step deeper in the dark theme. See the class KDoc. */
    val darkSecondary: Color,
    /** Colour 1 as ink in the dark theme. See the class KDoc. */
    val darkText: Color,
    /** The wordmark gradient's bright stop in the dark theme. */
    val darkBrandA: Color,
    /** The wordmark gradient's deep stop in the dark theme. */
    val darkBrandB: Color,
    /** Colour 1 in the light theme: the dark hue one step down. */
    val lightAccent: Color,
    /** Colour 2 in the light theme. */
    val lightEquals: Color,
    /** Colour 1 one step deeper in the light theme. */
    val lightSecondary: Color,
    /** Colour 1 as ink in the light theme — the light accent itself, which already clears 4.5:1. */
    val lightText: Color,
    /** The wordmark gradient's bright stop in the light theme. */
    val lightBrandA: Color,
    /** The wordmark gradient's deep stop in the light theme — the light accent, in every duo. */
    val lightBrandB: Color,
) {
    VOLT(
        label = "Volt",
        darkAccent = Color(0xFF3A00FF),
        darkEquals = Color(0xFFFF4A1C),
        darkSecondary = Color(0xFF2E00CC),
        darkText = Color(0xFF9B7DFF),
        darkBrandA = Color(0xFF7A52FF),
        darkBrandB = Color(0xFF2B00E0),
        lightAccent = Color(0xFF2B00E0),
        lightEquals = Color(0xFFAD3213),
        lightSecondary = Color(0xFF1E009D),
        lightText = Color(0xFF2B00E0),
        lightBrandA = Color(0xFF7A52FF),
        lightBrandB = Color(0xFF2B00E0),
    ),
    FLARE(
        label = "Flare",
        darkAccent = Color(0xFFFF4A1C),
        darkEquals = Color(0xFF3A00FF),
        darkSecondary = Color(0xFFCC3B16),
        darkText = Color(0xFFFF4A1C),
        darkBrandA = Color(0xFFFF8A5C),
        darkBrandB = Color(0xFFE63A0E),
        lightAccent = Color(0xFFAD3213),
        lightEquals = Color(0xFF2B00E0),
        lightSecondary = Color(0xFF79230D),
        lightText = Color(0xFFAD3213),
        lightBrandA = Color(0xFFE63A0E),
        lightBrandB = Color(0xFFAD3213),
    ),
    EMERALD(
        label = "Emerald",
        darkAccent = Color(0xFF0CA678),
        darkEquals = Color(0xFFA4133C),
        darkSecondary = Color(0xFF0A8560),
        darkText = Color(0xFF0CA678),
        darkBrandA = Color(0xFF3ED6A5),
        darkBrandB = Color(0xFF087F5B),
        lightAccent = Color(0xFF06684C),
        lightEquals = Color(0xFF8A0E32),
        lightSecondary = Color(0xFF044935),
        lightText = Color(0xFF06684C),
        lightBrandA = Color(0xFF0CA678),
        lightBrandB = Color(0xFF06684C),
    ),
    BURGUNDY(
        label = "Burgundy",
        darkAccent = Color(0xFFA4133C),
        darkEquals = Color(0xFF0CA678),
        darkSecondary = Color(0xFF830F30),
        darkText = Color(0xFFE06691),
        darkBrandA = Color(0xFFD6336C),
        darkBrandB = Color(0xFF800020),
        lightAccent = Color(0xFF8A0E32),
        lightEquals = Color(0xFF06684C),
        lightSecondary = Color(0xFF610A23),
        lightText = Color(0xFF8A0E32),
        lightBrandA = Color(0xFFD6336C),
        lightBrandB = Color(0xFF8A0E32),
    ),
}
