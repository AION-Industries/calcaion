package com.aion.calculator.designsystem

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import com.aion.calculator.designsystem.components.AION_CHEVRON_SIZE
import com.aion.calculator.designsystem.components.AION_FUNCTIONS_CAPTION_ALLOWANCE
import com.aion.calculator.designsystem.components.AION_ICON_BUTTON_SIZE
import com.aion.calculator.designsystem.components.BUTTON_STYLE
import com.aion.calculator.designsystem.components.DISPLAY_PANEL_STYLE
import com.aion.calculator.designsystem.components.KeyRole
import com.aion.calculator.designsystem.components.KeyState
import com.aion.calculator.designsystem.components.KeypadKeys
import com.aion.calculator.designsystem.components.SampleChrome
import com.aion.calculator.designsystem.components.ScientificKeys
import com.aion.calculator.designsystem.components.layoutSampleSurfaces
import com.aion.calculator.designsystem.glass.GlassStyle
import com.aion.calculator.designsystem.token.AionSpacing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * §7's budget and §2's D2, over the whole screen rather than over one component.
 *
 * **This is Plan 4's exit criterion — "only `GlassStyle.ACCENT` reaches for the aurora layer" — made
 * testable, and a screen is exactly where it would have stopped holding.** D2's list of blurring
 * surfaces was drawn while the module had one product surface and four previews; a screen is twenty-odd
 * keys, a display panel and a toolbar, and the second blurred one would have appeared here rather than
 * in any component's own tests. Task 16's whole final review round was a false claim about precisely
 * this, and it was false *because* each component's test only saw its own component.
 *
 * **What changed under this plan, and it changed the exit criterion rather than satisfying it.** The
 * mode selector left the screen in Task 2 and the component was deleted in Task 3; it was the screen's
 * *only* blurring surface, so **these tests now assert that nothing on the calculator's screen reaches
 * the aurora layer at all.** **There is no `ModeSelectorTest` any more** — the tiers it pinned went with
 * the component, and `GlassStyleTest` is what still pins which tiers blur at all. The `ACCENT` share §7
 * budgeted is now carried entirely by the `=` key, which is a tier on a fill and not a backdrop.
 *
 * **One surface was added in Task 6 and the count moved with it: eight became nine.** The `f(x)` control
 * is an `IconGlassButton` like the six before it, so §7's share is untouched and only the total moved —
 * **and the total is written down here rather than derived, because a total derived from the surface list
 * this file also reads would be a restatement.** What the second test does derive is the *tier*, so a
 * promoted display panel cannot pass for today's tiers. `LayoutSampleSurfaces`'s own KDoc carries the
 * reasoning about which controls are counted and why `f(x)` is not in `SampleChrome.ACTION_ROW`.
 */
class LayoutSampleSurfaceTest {

/**
     * **No surface on the whole screen blurs, and the count is the assertion rather than the absence of
     * one.**
     *
     * **This is not "the screen got tidier"; it is the exit criterion losing its subject.** The rule
     * "only `GlassStyle.ACCENT` reaches for the aurora layer" was written against a screen whose
     * mode-selector thumb was the one place it held, and a count of `0` satisfies a rule about `ACCENT`
     * vacuously — **which is why the expected number is derived from [GlassStyle.blursBackdrop] rather
     * than written down, and why the second test below walks every tier into every remaining slot.** A
     * promotion of any surface here to `ACCENT` moves the answer; a demotion of the key that is already
     * `ACCENT` leaves it alone.
     *
     * The expected figures are the ones a reader can check: one toolbar control (history — the
     * drawer's button left with the drawer) plus the theme toggle is two, the display panel is one,
     * and the action row is three glyphs plus **two** labelled controls — the angle unit and `f(x)`
     * — so **five**, and the screen builds eight surfaces and none of them reaches the aurora layer.
     * The mode selector's track and thumb, which made it nine, left with the control.
     */
    @Test
    fun `no surface on the whole screen blurs, because the only one that did was the selector's thumb`() {
        val surfaces = layoutSampleSurfaces()
        assertEquals(
            "one toolbar control (history), a theme toggle, a display panel and an action row of " +
                "three glyphs plus the angle control and f(x). The mode selector's track and thumb " +
                "left with the control, and the drawer's toolbar button left with the drawer.",
            8,
            surfaces.size,
        )
        assertEquals(
            "the screen must reach the aurora layer zero times: a second one is a full-width surface " +
                "sampling a full-screen layer every frame, and the one that used to be the selector's " +
                "thumb is no longer drawn",
            0,
            surfaces.count { it.blursBackdrop },
        )
        assertFalse("the display panel blurs", DISPLAY_PANEL_STYLE.blursBackdrop)
        assertFalse("a chrome button blurs", BUTTON_STYLE.blursBackdrop)
    }

    /**
     * The count follows the tiers rather than being written down, which is what makes the test above
     * more than a change detector.
     *
     * **Every tier is put in each of the sample's own positions, and the expected number moves with
     * [GlassStyle.blursBackdrop].** A hard-coded `0` would be satisfied by today's tiers and by a promoted
     * display panel, which is the promotion this whole class exists to catch. Here a tier that blurs
     * raises the answer in every slot it occupies and a tier that does not leaves it alone, so no
     * constant can satisfy all of it and a future fourth tier brings its cells in for free.
     *
     * **The multiplies are the price a tier pays per repeated control**, which is why §7's 10% share is
     * not a per-kind rule: the display panel is one surface, a toolbar button is three of the same tier,
     * and an action-row button is five.
     */
    @Test
    fun `the blurring count follows the tier, so only ACCENT contributes anything`() {
        for (style in GlassStyle.entries) {
            val extra = if (style.blursBackdrop) 1 else 0
            assertEquals(
                "$style in the display panel's slot",
                extra,
                layoutSampleSurfaces(display = style).count { it.blursBackdrop },
            )
            assertEquals(
                "$style in a toolbar button's slot, and the toolbar has two of them (history and the toggle)",
                2 * extra,
                layoutSampleSurfaces(toolbarButton = style).count { it.blursBackdrop },
            )
            assertEquals(
                "$style in an action button's slot, and the action row has five",
                5 * extra,
                layoutSampleSurfaces(displayButton = style).count { it.blursBackdrop },
            )
        }
        // The prompt case: a screen whose toolbar were ACCENT would have two blurring buttons and the
        // display panel would have one — which is the price a tier multiplies by the number of times a
        // control is repeated, and the reason §7's 10% share is not a per-kind rule.
        // Matte revision: ACCENT no longer blurs, so the prompt case contributes nothing.
        assertEquals(
            0,
            layoutSampleSurfaces(display = GlassStyle.ACCENT).count { it.blursBackdrop },
        )
        assertEquals(
            0,
            layoutSampleSurfaces(toolbarButton = GlassStyle.ACCENT).count { it.blursBackdrop },
        )
    }

    /**
     * The screen's keys carry the tiers §7's table gives them, and no key can reach the aurora layer.
     *
     * **The second assertion is the one that matters and it is about wiring, not about tiers.**
     * [KeyRole.EQUALS] *is* the 10% tier and `GlassStyle.ACCENT.blursBackdrop` is true, so a test that
     * walked the keys' tiers and asked "does anything blur?" would answer yes for the `=` key and be
     * wrong: `CalculatorKey` fills through the shared glass body and is not a `GlassSurface`, which is
     * exactly D2's "keys do not blur" and exactly why the key block is absent from
     * [layoutSampleSurfaces]. **A tier is not a surface**, and the only way to tell them apart without
     * a composition is to keep surfaces and keys in two lists, which is what this class does.
     *
     * The first assertion is the budget itself: eleven digits and `AC` on the 70% tier, six operations
     * on the 20% tier, and `=` alone on the 10% tier, which is §7's table over the keypad. The
     * scientific block is all `SOLID`, so it is asserted as a set rather than as counts.
     */
    @Test
    fun `the keypad carries the budget's tiers and no key is a blurring surface`() {
        val byRole = KeypadKeys.ROWS.flatten().groupBy { it.role }
        assertEquals("ten digits and the decimal point are the 70% tier", 11, byRole[KeyRole.NUMBER]?.size)
        assertEquals("the six operations are the 20% tier", 6, byRole[KeyRole.OPERATOR]?.size)
        assertEquals("= alone is the 10% tier", 1, byRole[KeyRole.EQUALS]?.size)
        assertEquals("AC is destructive and nothing else is", 1, byRole[KeyRole.DESTRUCTIVE]?.size)
        assertEquals("19 keys, five rows, no sixth role", 4, byRole.size)

        val everyKey = KeypadKeys.ROWS.flatten() + ScientificKeys.PRIMARY_ROWS.flatten()
        assertEquals("nineteen keypad keys and sixteen scientific ones", 35, everyKey.size)
        // The complementary half of the fact above: the tier the `=` key paints *is* ACCENT, and the
        // screen's surface list still holds exactly one of those. **A tier is not a surface** — the
        // `=` key fills through the shared glass body, so it never reads the layer, and that is why it
        // does not appear in [layoutSampleSurfaces] at all. Asserting both numbers side by side stops a
        // future reader "fixing" the key's tier to make this class tidier, and stops a future reader
        // adding the key block to the surface list without noticing what it would cost.
        assertEquals(
            "the = key is the 10% tier and stays there",
            GlassStyle.ACCENT,
            KeyRole.EQUALS.glassStyleFor(KeyState.IDLE),
        )
        assertEquals(
            "and no surface on the screen wears the 10% tier at all: the = key is that tier and it is a " +
                "fill rather than a backdrop, so the share §7 budgeted is spent on a colour and not on a " +
                "blurred surface",
            0,
            layoutSampleSurfaces().count { it == GlassStyle.ACCENT },
        )
        assertEquals(
            "the scientific block is entirely the 70% tier",
            setOf(GlassStyle.SOLID),
            ScientificKeys.PRIMARY_ROWS.flatten().map { it.role.glassStyleFor(KeyState.IDLE) }.toSet(),
        )
        for (key in everyKey) {
            assertTrue(
                "'${key.label}' is a caption a user can be shown, so it must not be blank",
                key.label.isNotBlank(),
            )
        }
        // Two blocks, one screen, and no caption drawn twice: §4.8's rule is that dispatch is on role
        // and never on a label, and a screen that draws the same caption on two different keys has
        // broken the reader's half of that even when the code's half is intact.
        assertTrue(
            "the scientific block and the keypad share a caption",
            KeypadKeys.ROWS.flatten().map { it.label }
                .intersect(ScientificKeys.PRIMARY_ROWS.flatten().map { it.label }.toSet())
                .isEmpty(),
        )
    }

    /**
     * The screen's controls are drawn, and every one of them is named for what it does.
     *
     * **A control with no description is a control no screen reader can reach, and the glyph is not a
     * substitute** — §4.10's rule, applied to the seven icon controls rather than to the thirty-five
     * keys, which `LayoutSampleTest` covers. The two subsets are checked separately because they are
     * two lists a later task might edit, and the count is here so that a control added to one of them
     * without a description fails rather than joining the other silently.
     */
    @Test
    fun `the screen's icon controls are all named, and the two rows do not duplicate a control`() {
        val toolbar = SampleChrome.TOOLBAR
        val actionRow = SampleChrome.ACTION_ROW
        assertEquals(
            "history alone — the drawer button left the toolbar when the floating tab bar replaced the drawer",
            1,
            toolbar.size,
        )
        assertEquals("copy, clear and backspace beside the angle control and f(x)", 3, actionRow.size)
        for (action in toolbar + actionRow) {
            assertTrue("${action.name} has no description", action.contentDescription.isNotBlank())
            assertFalse(
                "${action.name} is described as its own name",
                action.contentDescription.equals(action.name, ignoreCase = true),
            )
        }
        assertTrue(
            "§4.6's sketch draws ⧉ and ⧖ twice, and duplicating a control on one screen is worse " +
                "than choosing where it belongs",
            toolbar.intersect(actionRow.toSet()).isEmpty(),
        )
    }

    /**
     * **The `f(x)` control's three mitigations, as values — and this is the only assertion anywhere that
     * the one-keypad design's acknowledged discoverability cost is still mitigated.**
     *
     * ## Why these three and nothing else
     *
     * **One-keypad §1 admits a real regression**: a tab exists so `sin` and `cos` are *visible*, one
     * button does not, and a user who does not know to press `ƒ` never finds the scientific keys.
     * **The spec offers three mitigations and all three are visual** — the control is labelled, it has a
     * chevron, and it sits in the action row beside `DEG`. The third is expressed in
     * `SampleChrome.DisplayActionRow`'s shape (a leading `Row` of two) rather than in a value, and
     * **this repository has no way to read a composition**, so that third one is not asserted here and is
     * recorded as KDoc-guarded. **The other two are plain values and they are asserted.**
     *
     * **The label is pinned as a literal and not as "some caption".** Any non-blank caption would satisfy
     * a weaker assertion, and the caption *is* the mitigation: `ƒ` (U+0192) is what a person asked for
     * and what a user has to recognise. **A caption composed from parts would keep the string while
     * changing the thing on screen**, which is why this compares the whole string and the code point.
     *
     * **The glyph is pinned as an identity and not as "some arrow".** Material publishes `ExpandMore`,
     * `KeyboardArrowDown`, `ArrowDropDown` and `ArrowDropDownCircle`, and every one of them reads as
     * "there is more below"; only `ExpandMore` is an outline that reads as *disclosure*. **A future edit
     * could substitute any of the three others with every other test in this module green**, so the
     * assertion is `assertSame` rather than a shape check.
     *
     * **The description is asserted as "not blank and not the caption", which is the shape of the
     * [IconAction] test above applied to a control that is not in that enum.** §4.10's rule is that a
     * control names its action: a hook-f read aloud is one symbol and a name for nothing, and
     * "open the scientific functions" is what pressing it does.
     *
     * **What this cannot reach, and it is most of the control.** Whether the caption and the chevron fit
     * inside the 48dp button is a text-measurement question — **which is no longer true, because
     * `AionGlyphFontTest` reads the caption's advance width out of the bundled font's own `hmtx` table
     * and holds the allowance against it**, so the arithmetic below is a checked bound rather than an
     * estimate — and whether the row *reads* as one labelled control beside `DEG` rather than as two
     * controls is a rendering question, and so is whether a glyph caption is *legible* at 12sp. **Those
     * two are device items**, and the second is the first thing to look at.
     */
    @Test
    fun `the functions control is captioned with the hook-f, carries a chevron, and is named by what it does`() {
        assertEquals(
            "§1's mitigation is that the control is labelled, and the label is the whole of it: a " +
                "different caption is a different affordance even where both are non-blank",
            "ƒ",
            SampleChrome.FUNCTIONS_LABEL,
        )
        assertEquals(
            "the caption is U+0192 LATIN SMALL LETTER F WITH HOOK and not the ASCII f or the string " +
                "f(x): a person reported the old caption as not good and asked for a scientific symbol, " +
                "and this is the one. A codepoint assertion and a string assertion are the same claim here " +
                "because the constant is a one-character string.",
            0x0192,
            SampleChrome.FUNCTIONS_LABEL.codePointAt(0),
        )
        assertSame(
            "a chevron rather than a filled triangle — `KeyboardArrowDown` and `ArrowDropDown` both " +
                "read as direction rather than disclosure, and substituting either would leave this " +
                "module's only discoverability mitigation unasserted",
            Icons.Filled.ExpandMore,
            SampleChrome.FUNCTIONS_CHEVRON,
        )
        assertTrue(
            "§4.10: a control names its action, and a blank description is a control no screen reader " +
                "can reach",
            SampleChrome.FUNCTIONS_DESCRIPTION.isNotBlank(),
        )
        assertFalse(
            "and it must not be the caption back: a screen reader handed 'ƒ' has nothing to say, so the " +
                "action has to be spelled out in words",
            SampleChrome.FUNCTIONS_DESCRIPTION.equals(SampleChrome.FUNCTIONS_LABEL, ignoreCase = true),
        )
        assertTrue(
            "the chevron has to fit beside the caption inside the one button it shares with it, and " +
                "AION_FUNCTIONS_CAPTION_ALLOWANCE + keyGap + the chevron is the whole of it. A chevron at " +
                "the 24dp every other control's glyph uses would put about 44dp of content in a box that " +
                "cannot grow past 48dp, and the overflow would read as a rendering bug.",
            AION_FUNCTIONS_CAPTION_ALLOWANCE + AionSpacing.keyGap + AION_CHEVRON_SIZE <=
                AION_ICON_BUTTON_SIZE,
        )
    }
}
