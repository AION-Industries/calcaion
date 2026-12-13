package com.aion.calculator.designsystem.token

/**
 * The type scale as plain numbers.
 *
 * The styles that render a number that *changes under the user* set [Style.tabular] — `result` and
 * `expression`. The key styles deliberately do not: a calculator's keys are fixed and may be
 * narrow, and the figure on them never moves. Without `tnum` the result's digits change width on
 * each keystroke and it visibly jitters, which on a calculator reads as a bug.
 *
 * ## One face, and [Style.throughDisplayText] is the flag that says so
 *
 * **The whole app is set in Inter, and that is a change rather than a simplification.** For the whole of
 * phases 1 and 2 the app was Space-Gome with a per-run fallback into Inter, and the per-run split was
 * the only way to do it: a [androidx.compose.ui.text.font.FontFamily] is matched by weight and never
 * by glyph, so one family cannot catch a single missing character, and `displayText` segmented each
 * string into runs and gave each run its own `SpanStyle.fontFamily`.
 *
 * **The flag is what is left of that, and it now says the only thing that still needs saying**: that
 * this style's text is drawn through `displayText`, the one function in which the app's face is
 * decided. Every entry sets it, and `AionTypeScaleTest` holds them to it — **because the project's rule
 * is that every `Text` goes through one function, and a rule with no flag in it is a comment.**
 *
 * **The size of Inter's advantage is measured, not asserted.** Inter's figures are 0.5 em where
 * Space-Gome's were 1.118 em, and its lowercase is narrower by a similar factor, which is why the eight
 * long scientific captions that `CalculatorKey` used to have to measure and re-face now fit the same key
 * in the one face. See `AionGlyphFontTest`.
 */
object AionTypeScale {

    data class Style(
        val sizeSp: Float,
        val weight: Int,
        val letterSpacingEm: Float = 0f,
        val tabular: Boolean = false,
        /**
         * `true` for every style: **this style's text is drawn through `displayText`.**
         *
         * **It was "asks for the display face", and it is renamed because the face it named is gone.**
         * A flag whose name does not survive its subject is worse than a flag that means the right
         * thing — a reader finding `display = true` would go looking for a display face in a file that no
         * longer has one. **What the flag still does is the half that matters:** it is the one place the
         * decision "this string goes through the face" is written, and a style that cleared it would be
         * drawn without going through the function at all. `AionTypeScaleTest` holds all six, and
         * `AionGlyphFontTest` holds that a cleared flag draws a plain string with no spans in it.
         */
        val throughDisplayText: Boolean = true,
    )

    /** The result shrinks through these steps and nothing else. No continuous scaling. */
    data class Step(val sizeSp: Float)

    val resultSteps: List<Step> = listOf(
        Step(56f), Step(48f), Step(40f), Step(34f), Step(28f),
    )

    val result = Style(56f, 300, letterSpacingEm = -0.02f, tabular = true)
    val expression = Style(20f, 400, tabular = true)
    val keyLabel = Style(22f, 500)
    val keyLabelFn = Style(17f, 500)
    val caption = Style(12f, 500)
    val drawerItem = Style(15f, 500)

    /**
     * A screen's title: **larger than [keyLabel], and its own entry rather than a key label
     * enlarged at a call site.**
     *
     * **A page title is read once, from across the room, and a key label under a thumb.** The
     * header used to borrow `keyLabel` at 22sp, which made "Convert" the same size as the `7`
     * beside it, and the device answer was that the title was neither big enough nor clear of
     * the status bar. 28sp is the step up the header asks for, at [keyLabel]'s own 500 weight —
     * a weight the bundled Inter files are declared at, so no new face is asked for.
     */
    val pageTitle = Style(28f, 500)

    /**
     * The **unit list's** figure shrinks through these steps and nothing else, and **every step is a size
     * the scale already declares.**
     *
     * ## Why this list exists at all, and the answer is a device screenshot
     *
     * **`0.025 km` rendered as `25 000 000 000` nanometres broke across two lines in the unit list.** A
     * right-aligned figure that wraps puts its second line somewhere else entirely, so the list's one
     * purpose — comparing where the digits end, which is why §7.4 makes right-alignment load-bearing and
     * why `tnum` is on this style — is destroyed by the wrap rather than served by it. Inter fixed most
     * of it: Space-Gome's advances were about 1.1 em per glyph, so a fourteen-figure number was roughly
     * fifteen em wide, and Inter's are 0.5 em for a digit and 0.25 for a space. **What Inter cannot fix
     * is the figure at the top step on a narrow phone**, so the remainder is a decision and not a font:
     * the figure **steps down rather than wrapping**, and the ladder that takes it down is the one
     * already in the module.
     *
     * ## Why it is four sizes the scale already has, and not four new numbers
     *
     * **The steps are `expression`, `keyLabelFn`, `drawerItem` and `caption` — 20, 17, 15 and 12sp — read
     * off those four styles rather than written down**, so a change to any of them moves the ladder with
     * it and there is no second copy of a size that could disagree. **Nothing below 12sp is reachable,
     * which is the floor: `caption` is the smallest size this design system declares, and a figure drawn
     * smaller than that would be a size this design system does not have.**
     *
     * **It is the walk, not the sizes, that is shared.** `resultStepIndex` in `AionAutoShrink.kt` is the
     * only shrink walk in the module and this list is handed to it; **what a caller supplies is the list
     * of styles, and supplying two different lists is not a second ladder.** `AionTypography` builds the
     * matching `TextStyle`s by `expression.copy(sizeSp = …)`, so **every step keeps `expression`'s weight,
     * its `tabular` flag and its tracking** — and `tnum` on every step is what keeps the decimal point in
     * one column down the whole list, which is the thing the wrap fix is protecting.
     */
    val expressionSteps: List<Step> =
        listOf(expression, keyLabelFn, drawerItem, caption).map { Step(it.sizeSp) }

    /**
     * The converter hero's ladder: `resultSteps` **dropped one step at the top**, and the reason is
     * placement rather than taste.
     *
     * **The user saw the figure on a device and asked for it smaller.** [resultSteps] opens at 56sp
     * because that is the calculator's result line — a panel that owns its own width and can afford the
     * biggest step the scale has. **The converter hero is a centred card inside a column that also holds a
     * second hero, a swap key and seventeen rows**, so 56sp is 0.8em too large there and the figure
     * crowds the label under it.
     *
     * **Dropping the top step rather than shifting every step keeps the ladder's bottom half shared.**
     * `resultSteps` is 56/48/40/34/28 and this is its **tail**: 48/40/34/28/24. **The result is that the
     * two ladders agree on four of five steps and differ only in what they can grow into** — the smallest
     * this one adds is 24, a size `expressionSteps` does not reach and that nothing else on this screen
     * draws at.
     *
     * **It is a separate list and not a smaller [resultSteps]**, for the reason §6.5's `displaySignificant`
     * rule gives: **the calculator's result line has not been asked to change, and editing the shared list
     * would resize it silently.** Two lists, one of which is derived from the other, is a smaller cost
     * than one list that lies about what two screens agreed.
     */
    val converterHeroSteps: List<Step> = resultSteps.drop(2) + Step(24f)
}