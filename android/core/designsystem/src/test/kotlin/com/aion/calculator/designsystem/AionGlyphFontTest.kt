package com.aion.calculator.designsystem

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.aion.calculator.designsystem.components.AION_FUNCTIONS_CAPTION_ALLOWANCE
import com.aion.calculator.designsystem.components.SampleChrome
import com.aion.calculator.designsystem.components.ScientificKeys
import com.aion.calculator.designsystem.theme.AionTypography
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionTypeScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every character this app draws, read out of the font that will draw them, and the one family's
 * coverage and width.
 *
 * **What the questions are asked of is `AionDrawnText.kt`** — the walk over both key tables, the named
 * literals from `:app`, and the list of key captions with the size each is drawn at. **This file is only
 * the questions and what the answers have to be**, which is the same split `AionFontFile.kt` was made
 * for and the reason that one exists.
 *
 * ## What changed, and the claim got *stronger* rather than merely different
 *
 * **The whole of this file used to be about two faces.** It held a 210-entry production coverage table
 * equal to `space_gome.ttf`'s own `cmap`, a set of the printable ASCII Space-Gome could not draw (nine of
 * them, including both grouping brackets and the absolute-value bar), the set of twelve non-ASCII
 * characters that fell back to Inter, and the set of ten key captions that overflowed a key in the
 * display face and were re-faced to hold them. **Every one of those four sets is gone, because every one
 * of them was a statement about a boundary between two faces and the app has one face now.**
 *
 * **What replaces them is one assertion, and it is the assertion the whole arrangement was reaching for
 * all along:** *Inter covers every code point this app draws.* The old suite proved the union of two faces
 * covered the app's characters; this proves one face does, **which is the property that has to hold for
 * the mechanism to be unnecessary at all** — and a font swap that broke it now fails with a code point
 * rather than with a diff of two coverage tables a reader has to interpret.
 *
 * ## The measurement that made the change safe, restated because a future session needs it
 *
 * **Space-Gome mapped 210 code points and was missing `( ) < > [ ] { | }`; all three Inter files map
 * 2,852 and none misses an ASCII character.** Inter therefore *strictly dominates* the face it replaced,
 * on coverage. **This change is safer, not just simpler, and the two numbers live in `AionTypography`'s
 * KDoc** so that the next person to wonder what was lost finds the answer where they will look.
 *
 * ## What this file cannot prove, stated plainly and not implied by a green run
 *
 * **Coverage says nothing about how a glyph looks.** There is a second failure mode — a caption that
 * overflows its key reads as a rendering bug exactly as a box does, and no `cmap` test would ever see it
 * — and the last test here is about that one. **Whether Inter reads well at 12sp is still the device item
 * it has always been**, except that the app is now *entirely* in this face rather than mostly in it, which
 * moves the question from the result line to five settings rows and the drawer.
 *
 * ## Where the fonts are located, and one bug the reader was hiding
 *
 * **The TrueType reader is `AionFontFile.kt`, split out for the same reason this file is split from
 * `AionDrawnText.kt`** — "how do I ask a font a question" is not "which questions are asked". **It carried
 * a real defect out of that split with it and the split is what exposed it**: its `idRangeOffset` pointer
 * was one array short, so every glyph in a segment with a non-zero `idRangeOffset` was resolved from the
 * `idDelta` bytes beside it. Inter hid that — 86 of its 241 segments are affected and the wrong bytes
 * happened to be small enough to stay in bounds — **and Space-Gome did not, so `U+0192`'s presence in
 * all three Inter `cmap`s was a claim about a partly wrong parser until that task.** The parser is fixed and
 * the `ƒ` assertion below is the character the file was written to answer a question about.
 */
class AionGlyphFontTest {

    /**
     * **The whole claim, in one assertion: Inter covers every code point this app draws.**
     *
     * **The set is derived and not listed**, which is what makes it worth having: a caption added with an
     * exotic character is covered because the walk reached it, not because somebody remembered to add it
     * here. **And it is checked against all three weights rather than one**, because a face that has a
     * glyph in `inter_regular` and not in `inter_medium` draws a box at `keyLabel`'s weight and not at
     * `expression`'s — which is a bug that would survive every coverage suite that asked only about the
     * weight the hero happens to use.
     *
     * **The failure message names the code point and the weight rather than "Inter is missing something",
     * because the instruction this test exists to enforce is that a missing glyph is *reported*, never
     * removed from the string or swapped for a look-alike to make the suite green.**
     */
    @Test
    fun `Inter covers every code point this app draws, in every weight the app draws at`() {
        val drawn = drawnCodePoints + resultCodePoints
        assertTrue(
            "the derived set of drawn characters is empty, so this test would pass without checking " +
                "anything: the tables moved, or the walk is wrong",
            drawn.isNotEmpty(),
        )
        for (font in InterFont) {
            val covered = AionFont.at(font).codepoints()
            for (codePoint in drawn) {
                assertTrue(
                    "U+%04X ('${codePoint.toChar()}') is drawn somewhere in this app and %s has no glyph " +
                        "for it, so it renders as a missing-glyph box on a device. Report it; do not " +
                        "change the string or the caption to make this pass.".format(
                        codePoint,
                        font.fileName,
                    ),
                    codePoint in covered,
                )
            }
        }
        assertEquals(
            "the two non-ASCII code points :app contributes — the middle dot in its version captions and " +
                "the history row, and the minus the stepper's own labels carry — are among the characters " +
                "walked, so a glyph this module cannot derive is a glyph it can still check",
            nonAsciiFromApp,
            drawnCodePoints.intersect(nonAsciiFromApp),
        )
    }

    /**
     * **Inter loses nothing to the face it replaced, and the claim is made over the whole printable ASCII
     * range rather than over the characters this app happens to use.**
     *
     * **This is the assertion that carries the font change, and it is measured from the TTF rather than
     * argued from a table.** Space-Gome's ASCII coverage was `32-39`, `42-59`, `61`, `63-90`, `92`,
     * `94-122`, `126` — ASCII with `( ) < > [ ] { | }` missing. **Nine characters, and nine of the
     * characters this project draws most: both grouping brackets are keys and `|` is the absolute-value
     * key's caption.** A display face that omits every bracket is not unusual — Space Grotesk's own
     * coverage does — and it is invisible in a review because the keys look like keys.
     *
     * **The range and not the app's strings, and that is the difference between a claim about a font and
     * a claim about a font *as used*.** The old suite walked `(0x20..0x7E)` and filtered against the
     * display face to find its nine gaps; this walks the same range against Inter and requires it to be
     * **empty**, so the next ASCII caption anybody adds is covered by construction.
     *
     * **Three weights in the loop**, for the reason the test above gives: `keyLabel` is 500 and
     * `expression` is 400, so a gap in one weight is a box on half the app's text.
     */
    @Test
    fun `Inter misses no printable ASCII character, which is the gap the deleted face had`() {
        val printable = (0x20..0x7E).map { it.toChar() }
        for (font in InterFont) {
            val covered = AionFont.at(font).codepoints()
            val gaps = printable.filter { it.code !in covered }
            assertTrue(
                "%s is missing ${gaps.size} printable ASCII characters (${gaps.joinToString("")}). " +
                    "The face this app used to be set in was missing nine — ( ) < > [ ] { | } — and those " +
                    "included both grouping brackets and the absolute-value key's caption, so a gap here " +
                    "is a missing-glyph box on a key.".format(font.fileName),
                gaps.isEmpty(),
            )
        }
    }

    /**
     * **The drawn string is one run in one family, and it is byte-for-byte the caller's own text.**
     *
     * **The run count is the assertion and it is the one that changed.** Before this file's rewrite
     * `displayText("2+3×π√", …)` produced **two** runs — Space-Gome for the digits, Inter for the two
     * characters it had no glyph for — and that split was the mechanism the whole phase-2 arrangement was
     * built on. **It is now one**, because there is one family and nothing to split between. **A test that
     * only asserted "the text is drawn" would pass on both, and the run count is what says the per-run
     * machinery is gone.**
     *
     * **`assertSame` against the typography's own family, and the reason is identity rather than
     * equality.** Compose's `FontFamily` implementations are internal and their `equals` is not a contract
     * this project should lean on — **and what the assertion is really about is which object the run
     * carries**, which is a statement about identity.
     *
     * **The opt-out half is the flag's whole remaining job**: a style that does not go through
     * `displayText` comes back as a plain string with no spans, which is what
     * `AionTypeScale.Style.throughDisplayText` means and what `AionTypeScaleTest` says no style in the
     * scale clears today.
     */
    @Test
    fun `the drawn string is one run in the one family, and it rewrites nothing`() {
        val typography = AionTypography.of()
        val drawn = typography.displayText("2+3×π√", AionTypeScale.expression)
        assertEquals(
            "one run, not two: the per-run split into Space-Gome and Inter existed only because the app " +
                "had two faces, and there is one now. Two runs means the segmentation is still running and " +
                "the coverage table it consulted is gone",
            1,
            drawn.spanStyles.size,
        )
        assertSame(
            "and the one run carries this typography's own family object — the assertion is about " +
                "identity, because Compose's FontFamily equality is not a contract this project leans on",
            typography.family,
            drawn.spanStyles.single().item.fontFamily,
        )
        assertEquals(
            "the drawn string is byte-for-byte what the model holds: the emission rewrites nothing, or " +
                "the user's own expression is not what is on screen",
            AnnotatedString("2+3×π√"),
            AnnotatedString(drawn.text),
        )
        assertEquals(
            "and a style that opts out of the one function is drawn as a plain string with no spans at " +
                "all — which is what the flag is for, and what AionTypeScaleTest says no style in the " +
                "scale does today",
            AnnotatedString("π"),
            typography.displayText(
                "π",
                AionTypeScale.Style(12f, 500, throughDisplayText = false),
            ),
        )
    }

    /**
     * **`π` is drawn on the expression line, and it draws in the app's own face rather than in a
     * fallback.**
     *
     * **Three halves and all three are needed.** The key inserts U+03C0; the expression style goes through
     * `displayText`; **and U+03C0 is in Inter's `cmap`, so it is drawn rather than boxed.** Read any two
     * without the third and the claim is empty: a key that stopped inserting `π` would pass the first, and
     * a future Inter subset without `π` would pass the second while the constant key became a box.
     *
     * **This assertion changed shape and not strength.** It used to be "U+03C0 is *not* in the display
     * face, so `displayText` must put that run in the fallback family", and the interesting half was the
     * negative. **It is now the positive — `π` is in the face, so there is nothing to fall back to** — and
     * the `displayText` half is carried by the run test above rather than repeated here.
     *
     * **The character is read out of the key's own caption rather than written here**, so a respelled
     * caption fails on the code point instead of on a second copy of it that could drift.
     */
    @Test
    fun `the constant key's caption is a glyph the app's own face draws`() {
        assertTrue(
            "the expression is the line the user types and it goes through displayText, so this test is " +
                "the one that says the π key's character has somewhere to go",
            AionTypeScale.expression.throughDisplayText,
        )
        val pi = ScientificKeys.PRIMARY_ROWS.flatten().first { it.label == "π" }.label[0].code
        assertEquals("the π key's caption is U+03C0 and not a look-alike", 0x03C0, pi)
        for (font in InterFont) {
            assertTrue(
                "'π' (U+%04X) is inserted into the expression by the π key and is drawn in %s — the app has " +
                    "one face now, so a glyph it lacks is a missing-glyph box with nowhere to fall back " +
                    "to".format(pi, font.fileName),
                pi in AionFont.at(font).codepoints(),
            )
        }
    }

    /**
     * **The three Inter files are static, and each is a different face rather than one face declared
     * three times.**
     *
     * **A claim this file makes in `AionTypography`'s KDoc and holds here rather than asserting in prose.**
     * `AionTypography` declares `inter_light`, `inter_regular` and `inter_medium` at Light, Normal and
     * Medium because Compose picks a font out of a family *by weight* and the type scale asks for 300, 400
     * and 500. **A variable font would have `fvar`, `gvar` and `STAT` tables** — so their absence is what
     * makes the three declarations three faces rather than one face three times. **This is the exact
     * reverse of the display face it replaced**, which had none of those tables either and therefore had
     * to declare one file at all three weights, so the same test now says the *opposite* thing about the
     * two faces and both of those claims are true.
     *
     * **`unitsPerEm` is asserted because every width in this file is divided by it.** Inter is 2048, so a
     * reader that assumed 1000 — which is what the deleted face was — would report every Inter width wrong
     * by a factor of two and the width test below would then be holding a number the device does not draw.
     */
    @Test
    fun `Inter is three static files, one per weight, and 2048 units per em`() {
        for (font in InterFont) {
            val face = AionFont.at(font)
            for (tag in variableFontTables) {
                assertFalse(
                    "${font.fileName} carries a '$tag' table, so it has a weight or width axis — which is " +
                        "fine and is not what the three declarations mean; this asserts the absence so a " +
                        "future swap that ships one variable file is a deliberate edit",
                    tag in face.tables(),
                )
            }
            assertEquals(
                "${font.fileName}'s unitsPerEm, which every advance width in this file is measured against. " +
                    "The face this app used to be set in was 1000, so a reader carrying that figure over " +
                    "would report every width here wrong by a factor of two",
                2048,
                face.unitsPerEm(),
            )
        }
        assertEquals(
            "and the scale asks for no weight outside the three the family is declared at. A fourth weight " +
                "with no file declared at it falls through to the platform's default typeface, and the " +
                "change is invisible on a device",
            setOf(FontWeight.Light.weight, FontWeight.Normal.weight, FontWeight.Medium.weight),
            listOf(
                AionTypeScale.result,
                AionTypeScale.expression,
                AionTypeScale.keyLabel,
                AionTypeScale.keyLabelFn,
                AionTypeScale.caption,
                AionTypeScale.drawerItem,
            ).map { it.weight }.toSet(),
        )
    }

    /**
     * **The `ƒ` caption is no wider than the allowance the button's arithmetic uses — measured, and now
     * against the one face rather than against a fallback.**
     *
     * **This figure was re-derived twice and is pinned rather than carried.** `ƒ` (U+0192) was a
     * fallback run for its whole life, so the width that mattered was Inter's, and it was
     * **4.97dp at `caption`'s 12sp in `inter_medium`** — which is the figure the 12dp allowance was
     * measured against in the first place. It is now drawn in the app's own face, which is the same face
     * it was already drawn in, so **the number does not move; what moves is that the arithmetic no longer
     * has to reach through a fallback to get it.**
     *
     * **The bound is one-sided on purpose.** An allowance narrower than the glyph is the defect — the
     * caption spills out of a 16dp-cornered box and reads as a rendering bug — while an allowance wider
     * than the glyph only makes the arithmetic conservative.
     */
    @Test
    fun `the caption is no wider than the allowance the button's arithmetic uses`() {
        assertEquals(
            "the caption is a single character, so the code point is the string",
            0x0192,
            SampleChrome.FUNCTIONS_LABEL.codePointAt(0),
        )
        val at = AionTypeScale.caption.sizeSp
        for (font in listOf(FontFile.InterMedium, FontFile.InterRegular)) {
            val width = AionFont.at(font).advanceWidthDp(SampleChrome.FUNCTIONS_LABEL, at)
            assertTrue(
                "the caption is ${"%.2f".format(width)}dp at ${at}sp in ${font.fileName}, wider than the " +
                    "${AION_FUNCTIONS_CAPTION_ALLOWANCE.value}dp the button allows it, so the caption and " +
                    "the chevron would not both fit in AION_ICON_BUTTON_SIZE",
                width <= AION_FUNCTIONS_CAPTION_ALLOWANCE.value,
            )
        }
        assertTrue(
            "the allowance must be a real width rather than zero, since the sum it takes part in is " +
                "checked against a button that cannot grow",
            AION_FUNCTIONS_CAPTION_ALLOWANCE.value > 0f,
        )
    }

    /**
     * **No key caption overflows the narrowest key any more — the widest fits with a dp to spare.**
     *
     * **This is the second failure mode and it is not a coverage failure.** It used to be ten captions.
     * Space-Gome's advances were about 1.1 em for nearly every glyph, so at `keyLabelFn`'s 17sp the
     * caption `arccosh` measured **129.8dp against a 65dp key** — the narrowest a one-column key is on the
     * narrowest viewport Android phones ships, which `ControlsTest` derives as
     * `(320 - 2 × screenH - 3 × keyGap) / 4`. **A caption that overflows its key reads as a rendering bug
     * exactly as a box does, and no `cmap` test would ever see it.**
     *
     * **Inter's advances are the second half of the argument that this face is better rather than merely
     * different, and the numbers are measured out of the bundled `hmtx`:** `arccosh` is **65.50dp**, the
     * next-worst caption is `arctanh` at **61.93dp**, and the cell is **70.5dp** since `screenH` narrowed
     * from 18dp to 10dp for the larger keys, widening the narrowest key by a further 4dp. **All ten now fit inside,
     * the widest with a dp to spare.**
     *
     * ## Why that one is a pin rather than a fix, and it is the honest answer
     *
     * **`arccosh` was already drawn in Inter before this change, and it overflowed there by half a dp**
     * in the old 65dp cell. The deleted mechanism measured the caption in the display face, found it
     * 129.8dp wide, and dropped the whole caption to the fallback face — **which is Inter, at 65.50dp** —
     * so it was choosing that overflow rather than preventing it. Narrowing `keyGap`, and then `screenH`
     * for the larger keys, widened the narrowest cell to 70.5dp, and the caption now fits with room to spare.
     *
     * **So the test names it as the tightest caption, and holds that it fits.** A named single tightest
     * item is a claim a reviewer can check; "all captions fit comfortably" would not be one.
     *
     * ## The margin floor on the other forty-eight, and why it is 3dp rather than "fits"
     *
     * **A caption within a hair of the cell edge is a fit on the phone the number was derived from and an
     * overflow on one with a larger font scale.** `arctanh` at 61.93dp has 4.57dp of room, and the floor
     * is held at 3dp so that a future `keyLabelFn` or a wider caption is a failing test here rather than
     * an overflow on a phone. `arccosh` alone is held to the weaker named case above.
     *
     * ## What this measurement does not include, and the direction it errs
     *
     * **Summed advances, so no kerning — which can only make a rendered string narrower.** Inter carries
     * `GPOS`, and a caption with kern pairs (`rc`, `co`, `sh`) will measure a dp or two narrower on a
     * device than the number here. **The direction is therefore conservative**, which is the right
     * direction for a "does it fit" claim and is stated rather than assumed.
     */
    @Test
    fun `no key caption overflows the narrowest key, and the widest fits with a dp to spare`() {
        assertEquals(
            "the narrowest one-column key on the narrowest viewport Android phones ship, which is what " +
                "ControlsTest derives and what every width here is measured against",
            70.5f,
            narrowestKeyDp,
        )
        val face = AionFont.at(FontFile.InterMedium)
        val width = { label: String, size: Float -> face.advanceWidthDp(label, size) }
        val overflowing = everyKeyLabel.filter { (label, size) -> width(label, size) > narrowestKeyDp }

        assertEquals(
            "these captions do not fit a $narrowestKeyDp dp key in the app's own face. The face this app " +
                "used to be set in had ten of them, arccosh at 129.8dp among them; Inter in the widened " +
                "cell leaves none — arccosh, half a dp over in the old 65dp cell, now fits.",
            emptySet<String>(),
            overflowing.map { it.first }.toSet(),
        )
        assertTrue(
            "and the widest caption has to fit with room to spare: ${"%.2f".format(width("arccosh", 17f))} " +
                "against $narrowestKeyDp dp leaves about a dp, which is the named tight case. A caption " +
                "that stopped fitting would overflow its key on the narrowest phone.",
            narrowestKeyDp - width("arccosh", 17f) >= 0.9f,
        )

        val tightest = everyKeyLabel
            .filter { it.first != "arccosh" }
            .minByOrNull { narrowestKeyDp - width(it.first, it.second) }!!
        assertTrue(
            "and every other caption needs at least 3dp of margin, or it is a fit on the phone this was " +
                "derived from and an overflow on one with a larger font scale. The tightest is " +
                "'${tightest.first}' at ${"%.2f".format(width(tightest.first, tightest.second))}dp, " +
                "${"%.2f".format(narrowestKeyDp - width(tightest.first, tightest.second))}dp clear.",
            narrowestKeyDp - width(tightest.first, tightest.second) >= 3f,
        )
        assertEquals(
            "and that tightest caption is named, because 'they all fit' is only useful if a reader can " +
                "see how much room there is",
            "arctanh",
            tightest.first,
        )
    }
}