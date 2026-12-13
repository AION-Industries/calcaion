package com.aion.calculator.designsystem

import com.aion.calculator.designsystem.components.AngleMode
import com.aion.calculator.designsystem.components.BACKSPACE_GLYPH
import com.aion.calculator.designsystem.components.ConverterKeys
import com.aion.calculator.designsystem.components.DISMISS_GLYPH
import com.aion.calculator.designsystem.components.IconAction
import com.aion.calculator.designsystem.components.KeypadKeys
import com.aion.calculator.designsystem.components.SWAP_GLYPH
import com.aion.calculator.designsystem.components.SampleChrome
import com.aion.calculator.designsystem.components.ScientificKeys
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * Every character this app draws, derived from the tables that draw it — **and nothing else.**
 *
 * ## Why it is its own file, and the split is by responsibility
 *
 * **`AionGlyphFontTest` asks the questions; this file is what the questions are asked of.** That is the
 * same split `AionFontFile.kt` was made for — "how do I ask a font a question" beside "which questions
 * are asked and what the answers have to be" — and it is the reason the walks and the named literals from
 * `:app` live here rather than beside the assertions, **because the assertions are the part that decides
 * whether a caption renders.**
 *
 * ## What this file used to hold, and the single sentence for its deletion
 *
 * **It held the per-face bookkeeping: which of the two faces a character belonged to, which printable
 * ASCII the display face could not draw, and the set of key captions that face could not hold in a key.**
 * All three were answers to "where is the boundary between these two faces", **and there is no boundary
 * any more because the app has one face.** Inter maps 2,852 code points where Space-Gome mapped 210 and
 * misses no ASCII character at all, so there is no split to compute and nothing for those three sets to
 * be a statement about. `AionGlyphFontTest` is what replaced them, and its claim is the simpler and
 * stronger one: **Inter covers every code point this app draws.**
 *
 * ## The one thing here that is not derived, and why it cannot be
 *
 * **[APP_LITERALS] is written down because this module cannot read `:app`'s source.** Every other input
 * to [drawnCodePoints] is data in this module — the two key tables, [ConverterKeys], [IconAction]'s
 * descriptions, [SampleChrome]'s caption, [AngleMode]'s four values — and is walked, so a key added with
 * an exotic caption is covered because the walk reached it. **The app's own strings can only be named**,
 * and each is annotated with the file that draws it.
 *
 * ## The converter's four sources of characters, and why all four are walked rather than one
 *
 * **The converter contributes [ConverterKeys]' fourteen captions plus three glyphs — [SWAP_GLYPH],
 * [BACKSPACE_GLYPH] and [DISMISS_GLYPH] — and three of the four are characters this walk has to reach.**
 * They are named constants in the components rather than literals at call sites precisely so this walk
 * can reach them — **a glyph written into a `Text(` is a character nothing in this repository can
 * check**, and each constant's KDoc says so where a reader adding the fourth would see it.
 *
 * **Only the glyphs need naming, not the sheet's prose.** Every other string the converter's chrome draws
 * is ASCII and is covered by [drawnCodePoints]' walk over the printable range, **so adding an ASCII
 * caption needs no edit here** — the same reason `SampleChrome`'s caption is named but `IconAction`'s
 * five ASCII descriptions are walked.
 */

/** Every non-ASCII code point the app draws, walked from the tables and named for `:app`'s own strings. */
internal val drawnCodePoints: Set<Int> by lazy {
    val captions = KeypadKeys.ROWS.flatten().map { it.label } +
        ScientificKeys.PRIMARY_ROWS.flatten().map { it.label } +
        ScientificKeys.SECOND_ROWS.flatten().map { it.label } +
        ConverterKeys.ROWS.flatten().map { it.label } +
        listOf(SWAP_GLYPH, BACKSPACE_GLYPH, DISMISS_GLYPH) +
        IconAction.entries.map { it.contentDescription } +
        listOf(SampleChrome.FUNCTIONS_LABEL) +
        listOf(AngleMode.label(true), AngleMode.label(false)) +
        listOf(AngleMode.actionDescription(true), AngleMode.actionDescription(false)) +
        APP_LITERALS
    codePointsOf(captions.joinToString("")).filterTo(LinkedHashSet()) { it > 0x7F }
}

/**
 * Every code point the **result** line can draw.
 *
 * **Written down rather than derived, and that is a different kind of honesty than the walk above.** The
 * key tables are data in this module and can be walked; **the expression's and the result's *contents*
 * are `:app`'s** — the expression is the user's own text with the engine's derived brackets, and the
 * result is `NumberFormatter.format(...)` or an `ExpressionError.message`. **The message is the one
 * string on the result line this module cannot enumerate**, it is English prose from the engine, and it
 * is drawn through the same one function every other string is: **a character it can carry that Inter
 * lacked would draw a box, and `AionGlyphFontTest` asserts the whole ASCII range against the font's own
 * `cmap` rather than against this list**, so an ASCII character could not get past it even though the
 * list is the smaller one.
 */
internal val resultCodePoints: Set<Int> = codePointsOf("0123456789.,-E").toSet()

/**
 * Every key caption, as `(caption, size it is drawn at)` — because the face has to hold each one at *its
 * own* size, not at a common one.
 *
 * **`[KeypadKeys]`'s rows carry a role and the role carries the style**, so this is the same walk the
 * coverage test does with the size attached, and joining them here is what lets the width assertion be a
 * fact about the drawing rather than a fact about a table.
 */
internal val everyKeyLabel: List<Pair<String, Float>> by lazy {
    (KeypadKeys.ROWS.flatten() + ScientificKeys.PRIMARY_ROWS.flatten() +
        ScientificKeys.SECOND_ROWS.flatten() + ConverterKeys.ROWS.flatten())
        .map { it.label to it.role.labelStyle.sizeSp }
}

/**
 * The narrowest one-column key on the narrowest viewport this project claims to survive, in dp.
 *
 * **`ControlsTest` derives the same figure** — `(320 - 2 × screenH - 3 × keyGap) / 4` — and this is the
 * second derivation of it rather than a shared one, which is a duplication worth naming: **`ControlsTest`
 * is asserting the layout rule and this is asserting what the rule costs a font**, so the two would
 * disagree visibly if either moved, which is the outcome a shared constant would have hidden.
 */
internal val narrowestKeyDp: Float =
    (NARROWEST_VIEWPORT_DP - 2 * AionSpacing.screenH.value - 3 * AionSpacing.keyGap.value) / 4f

/**
 * Android's own smallest phone width, in dp.
 *
 * **A figure of the platform's rather than one of this project's**, and the same one `ControlsTest`
 * derives its key width from.
 */
internal const val NARROWEST_VIEWPORT_DP = 320f

/**
 * Every character from outside this module that the app draws, **each annotated with the file that draws
 * it, because a named literal without its site is a claim nobody can check.**
 */
private val APP_LITERALS = listOf(
    // The history row's stamp and mode, in `HistoryScreen.kt`, beside the middle dot.
    "14:59 · Scientific",
    // The history empty state, in `HistoryScreen.kt`.
    "Nothing here yet",
    "Every calculation you commit with = is recorded here, newest first.",
    // The two screen titles, through `ScreenHeader`, and the two names a screen reader is given.
    "Settings", "History", "Go back", "Current",
    // The drawer's two live rows, from `ToolDestination.kt`, and the settings screen's five labels and
    // their values, from `SettingsRows.kt`.
    "Calculator", "Theme", "Dark", "Light", "Angle mode", "Degrees", "Radians",
    "Haptics", "On", "Off", "Precision", "significant digits", "Exact mode", "Basic",
    // **The converter's own drawer row and the two sentences it announces**, drawn from `ConvertScreen.kt`.
    // `"Convert"` is the third live row now that `phaseOf(Tool.CONVERT)` is 1 — it was a reserved
    // destination before this, which is why its caption used to appear in the *reserved* literal below
    // instead of here.
    "Convert",
    "swap units", "choose a category", "the value you type",
    // **A reserved tool's screen, drawn by `MainActivity.kt` from `ToolDestination.availability` — the one
    // string on this app composed at runtime out of a tool's name and a phase number, so it is the one site
    // nothing could have derived. `TextFaceWiringTest` is what found it.** **The example is phase 3 rather
    // than phase 2 because Convert shipped**: `availability` is now only ever composed for a phase-3 or
    // phase-4 tool, and a literal naming a phase nothing is reserved for would be a sample of a string the
    // app can no longer produce.
    "Matrix is not available yet, arriving in phase 3", "Phase 3",
    // The stepper's `−`, which `SettingsScreen` compares against and never draws as text — the
    // stepper's buttons are icons.
    "−",
    // **The converter's unit symbols, named because they are the one part of the converter this module
    // cannot reach.** `ConvertCore` holds the engine's `Unit` values and the screen draws their `symbol`,
    // **so `:core:designsystem`'s walk has nothing to walk**: the unit table lives in `:core:engine` and
    // this module has no dependency on it. Seven are named and **every non-ASCII character the table
    // carries is reached by one of them**, which is the requirement — the ASCII ones need nothing, because
    // the ASCII claim is now made against the whole printable range rather than against the strings this
    // app happens to use.
    //
    // **`µm` carries U+00B5, `°C` and `°F` carry U+00B0, `m³` carries U+00B3, `m²` carries U+00B2, and the
    // two Angle arc units carry U+2032 and U+2033 — seven symbols carrying six distinct characters.**
    //
    // **Batch 3 added twenty-five more unit symbols and not one new character: Speed, Acceleration,
    // Pressure and Force contribute `m/s` `km/h` `mph` `ft/s` `knot` `mach` `c` `m/s²` `ft/s²` `g` `gal`
    // `Pa` `kPa` `bar` `atm` `psi` `mmHg` `inHg` `torr` `N` `kN` `dyn` `lbf` `kgf` `poundal`, **and
    // twenty-four of them are pure ASCII.** The twenty-fifth, `m/s²`, carries U+00B2 — **which `m²` above
    // already reaches, so no literal is added here.**
    //
    // **Batch 4 added twenty-eight more and still not one new character, and this time all twenty-eight
    // are pure ASCII — which is a stronger result than Batch 3's, because there is no `m/s²`-style
    // exception to check.** Energy contributes `J` `kJ` `cal` `kcal` `Wh` `kWh` `BTU` `eV` `erg`; Power
    // `W` `kW` `hp (mech)` `hp (metric)` `BTU/h`; Frequency `Hz` `kHz` `MHz` `GHz` `rpm`; Fuel economy
    // `km/L` `L/100km` `mpg (US)` `mpg (Imp)`; Typography `mm` `didot` `cicero` `point (1/72 in)`
    // `pica (1/6 in)`. **Every one is a letter, a digit, a bracket or the solidus U+002F** — the last of
    // which is worth naming, because `km/L` and `m/s` and `ft/s²` are the categories whose *symbols* are
    // fractions of other symbols, **and the solidus is the one character in them that a design could easily
    // have drawn as a division sign U+2215.** `mph`, `psi` and `mmHg` were already in the table in that
    // form, so the choice is established rather than new.
    //
    // **Two of the twenty-eight reuse symbols the table already had, which is the second and third
    // cross-category collisions** — `mm` is Length's millimetre as well as Typography's base, after `g` in
    // Batch 3. **Neither adds a character here** because [APP_LITERALS] names `mm²` for U+00B2 already,
    // and `g` needs nothing at all; **the collisions are a `UnitCategory.id` problem, not a glyph
    // problem**, and keeping them apart is what stops this paragraph having to grow a second `mm`.
    //
    // **One symbol per character is enough, and the reason is what this list is for.** It is a list of
    // *characters*, because every assertion above it is a question about a code point; naming `mm²`,
    // `cm²`, `km²`, `in²`, `ft²`, `yd²` and `mi²` as well would add seven repetitions of U+00B2 and no
    // reach at all.
    "µm", "°C", "°F", "m³", "m²", "′", "″",
)

/** The non-ASCII code points [APP_LITERALS] contributes, named so the walk's reach is checkable. */
internal val nonAsciiFromApp: Set<Int> = setOf(0x00B7, 0x2212)

/**
 * Every code point in [text], **walked rather than mapped because `Char.codePoints()` is a Java 8 stream
 * and this module's unit tests run on whatever JVM the platform gives them.**
 *
 * **The walk is by code point and not by `Char`, so a supplementary-plane character would arrive as one
 * code point rather than as two surrogate halves** — which matters because every answer here is compared
 * against a font's `cmap`, and a `cmap` is keyed by code point. Nothing this app draws is outside the BMP
 * today, and this is what makes that a fact rather than an accident.
 */
internal fun codePointsOf(text: String): List<Int> {
    val out = ArrayList<Int>()
    var at = 0
    while (at < text.length) {
        val codePoint = text.codePointAt(at)
        out += codePoint
        at += Character.charCount(codePoint)
    }
    return out
}

/** The tables a variable font carries and a static one does not, named so the message can name them. */
internal val variableFontTables = listOf("fvar", "gvar", "STAT")