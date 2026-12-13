package com.aion.calculator.designsystem.components

import com.aion.calculator.designsystem.glass.GlassStyle

/** [CalculatorDisplay]'s own tier, restated because the component exposes no way to ask. */
internal val DISPLAY_PANEL_STYLE = GlassStyle.TRANSLUCENT

/** `IconGlassButton`'s own tier, restated for the same reason. */
internal val BUTTON_STYLE = GlassStyle.TRANSLUCENT

/**
 * Every glass surface the layout sample puts on screen, in the order the screen stacks them.
 *
 * **What the inventory is for, now that it has caught something.** It exists because "only
 * `GlassStyle.ACCENT` reaches for the aurora layer" is Plan 4's exit criterion and a *screen* is
 * exactly where a second one appears: D2's list of blurring surfaces was drawn while the module had
 * one product surface and four previews, and a screen is twenty-odd keys, a display panel, a selector,
 * two toolbars' worth of chrome and a mode selector's thumb. Task 16's whole final review round was a
 * false claim about precisely this, and it was false *because* each component's test only saw its own
 * component. This is the list that sees all of them at once.
 *
 * **And on its first run it earned its place: it was missing the `ThemeToggle`.** The first version
 * counted `SampleChrome.TOOLBAR.size` toolbar surfaces, and `ThemeToggle` is not an [IconAction] — it
 * changes the theme rather than the expression — so the theme control was simply absent from the
 * inventory that counts the screen's surfaces. `LayoutSampleSurfaceTest` caught it as
 * `expected:<10> but was:<9>`. **A budget that lists surfaces by hand lists the ones somebody
 * remembered**, which is why this one derives its instance counts from the chrome's own data.
 *
 * ## How it is derived, and the two things it cannot know
 *
 * **The instance counts come from [SampleChrome]'s data**, so a fourth toolbar control or a fifth
 * action-row glyph appears here without anyone editing this list. **The tiers come from the components
 * that build them** where they can be read, and are restated for the two that cannot: [CalculatorDisplay]
 * and `IconGlassButton` each hard-code their tier and expose no way to ask, so [DISPLAY_PANEL_STYLE] and
 * [BUTTON_STYLE] are restatements rather than readings.
 *
 * **That restatement is the honest limit of this function.** The constant and the call site are separate,
 * so promoting either surface to `ACCENT` in its own file while this list still says `TRANSLUCENT` would
 * satisfy the function and change the screen. **What the function does hold — and holds without a
 * constant it could have been — is which surfaces the sample builds, how many of each, and that none of
 * them reaches the aurora layer.** `LayoutSampleSurfaceTest` reads it and derives its expectations from
 * [GlassStyle.blursBackdrop] rather than from a written-down count, so a constant of `0` cannot satisfy
 * it.
 *
 * **The keys are absent from this list on purpose and it is worth saying why out loud.**
 * [CalculatorKey] fills through the shared glass body and is not a [GlassSurface], so no key blurs
 * whatever tier its role names — which is why [KeypadKeys] may hand the `=` key the `ACCENT` tier
 * without spending §7's 10% share on a backdrop. **A tier is not a surface**, and a key that *were*
 * one would have to appear here. `LayoutSampleSurfaceTest` asserts the key inventory separately, and
 * asserts the two facts side by side so that neither can be tidied away on its own.
 *
 * ## The mode selector is not in this list any more, and that is a finding rather than an omission
 *
 * **The track and the thumb were the last two entries, and they were the screen's *only* blurring
 * surface.** The mode selector left the layout in Task 2 — 68dp of chrome, returned to the keys — and
 * with it went the one place a full-width surface read the aurora layer, which is the arrangement D2's
 * list was drawn around. **Then in Task 3 the component itself was deleted**, with its two named tiers
 * and its 300 lines, so the two constants this paragraph used to name no longer exist and neither does
 * anything that could put a second blurred surface back on the screen.
 *
 * **So the exit criterion "only `ACCENT` reaches for the aurora layer" now has nothing to police on the
 * calculator's screen at all**, and the 10% share it budgeted is carried entirely by the `=` key — which
 * is a tier on a fill and not a backdrop. **That is worth a decision rather than a shrug**, and it is
 * recorded here because a list of surfaces that silently shrank to none would be the same false claim in
 * a quieter form. **Task 5's matte panel is not a `GlassSurface` and does not read the layer**, so it
 * does not belong on this list either — it is the one surface in the product that is deliberately matte,
 * **and Task 6, which finally draws it, did not put it here either.** It is drawn *over* the keypad by a
 * caller's overlay slot and it is not part of the screen the sample composes on its own; a gallery frame
 * that opened the panel would be a gallery of one state, which is the thing a gallery is for not having.
 *
 * **What Task 6 did change here is a count, and the count is the honest kind.** The `f(x)` control is an
 * `IconGlassButton` like the six before it, so the screen builds **one more** `TRANSLUCENT` surface than
 * it did — nine rather than eight, and `LayoutSampleSurfaceTest`'s `4 * extra` became `5 * extra` for the
 * same reason. **§7's 10% share is untouched**, because a control repeated five times over is still not
 * worth the accent tier, and the `= ` key is still the only thing wearing it.
 */
internal fun layoutSampleSurfaces(
    display: GlassStyle = DISPLAY_PANEL_STYLE,
    toolbarButton: GlassStyle = BUTTON_STYLE,
    displayButton: GlassStyle = BUTTON_STYLE,
): List<GlassStyle> = buildList {
    // `+ 1` for the `ThemeToggle`, which is an `IconGlassButton` and therefore a surface of its own.
    // It is not in [SampleChrome.TOOLBAR] because it is not an [IconAction] — it is a control that
    // changes the theme rather than the expression — and a list of icon actions that happened to be
    // also the list of surfaces would put the two questions in one place. It was missing from here for
    // exactly that reason, once, and the test above is what said so.
    repeat(SampleChrome.TOOLBAR.size + 1) { add(toolbarButton) }
    add(display)
    // `+ 2` for the two controls in the action row that are neither [IconAction]s nor members of a key
    // block: the live angle control, which is a [KeySpec] drawn in an `IconGlassButton`, and `f(x)`, which
    // is a caption and a chevron in one and has no glyph to put in that enum. **Both are surfaces rather
    // than members of either key inventory, and both are counted from the row's own composition rather
    // than from a list**, because the alternative — putting `f(x)` in [SampleChrome.ACTION_ROW] so the
    // count stayed `+ 1` — would mean a list of icon actions holding a control with no icon, and
    // `SampleChrome`'s own KDoc says why it is not one.
    repeat(SampleChrome.ACTION_ROW.size + 2) { add(displayButton) }
}
