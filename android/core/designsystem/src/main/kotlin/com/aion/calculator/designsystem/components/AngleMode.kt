package com.aion.calculator.designsystem.components

/**
 * The action row's angle control, which is a *different control* from the scientific block's and says
 * so rather than sharing it.
 *
 * **Two controls for one value, and that is phase-1 §4.6's sketch rather than an oversight here.**
 * The sketch puts `DEG` in the display's action row *and* `DEG/RAD` in the scientific block, and both
 * are built. Flagging it is the honest thing to do about a screen that shows the same switch twice:
 * **one of the two is very likely wrong, and which one is a design decision this task does not own.**
 * The two also differ in kind, which is why they are separate keys: the action row's is a *label* that
 * happens to be live, and the scientific block's is a *key* that toggles. If one of them goes, the one
 * to cut is the duplicate, not the value.
 */
internal object AngleMode {

    /**
     * The label drawn on the scientific block's key when the angle is in degrees.
     *
     * **"DEG" and not the pair, and phase 1 §4.6 is the reason: "`DEG`/`RAD` is a toggle key, not a
     * label, and its current value is visible without opening anything."** A key captioned `DEG/RAD`
     * shows the *name* of the control and not the value, so a user cannot tell which unit they are in
     * without pressing it — and pressing it changes that, which is the one thing a control showing the
     * current value must not do. The two labels together remain the key's identity in
     * [ANGLE_MODE_KEY_LABEL] and in the test, so the spec's row is still asserted; only the drawn
     * caption is narrowed.
     */
    const val DEGREES_LABEL = "DEG"

    /** The label drawn when the angle is in radians. See [DEGREES_LABEL]. */
    const val RADIANS_LABEL = "RAD"

    /**
     * The scientific block's `DEG/RAD` key *by name*: what phase-1 §4.6's sketch calls the control,
     * and what `KeySpecTest` asserts as its identity.
     *
     * **The key's name rather than anything this module draws, and it stopped being drawn here.**
     * `ScientificKeys.PRIMARY_ROWS` used to store this as that key's label, so the block drew the pair
     * while `SampleChrome.angleKey` drew the value: one key, two call sites, two different things on
     * screen. **The same failure a copied literal invites, reached from the other direction.** The
     * table now goes through [label], so the two call sites cannot disagree, and this constant is what
     * is left — the identity, which the spec's row is asserted against and which the caption
     * deliberately does not show.
     */
    const val KEY_LABEL = "DEG/RAD"

    /**
     * The drawn caption: the value, never the name of the control.
     *
     * **A function rather than a `when` inside the composable** because the direction is the bug that
     * is available here — the same argument `ThemeToggle`'s `themeGlyphFor` and
     * `themeToggleLabelFor` make. A toggle wired the wrong way round still looks like a toggle and
     * still does the right thing when pressed, and nothing on the screen shows that it is describing
     * the mode it is already in.
     */
    fun label(inDegrees: Boolean): String = if (inDegrees) DEGREES_LABEL else RADIANS_LABEL

    /**
     * The action row's angle control, and the *destination* rather than the current state.
     *
     * **"Switch to radians" and not "Radians"**, for the reason `ThemeToggle` gives: a screen reader
     * user has the name and not the glyph, so a control that named its state would appear to do
     * nothing when pressed. The value is on the caption above it.
     */
    fun actionDescription(inDegrees: Boolean): String =
        if (inDegrees) "switch to radians" else "switch to degrees"

    /**
     * The angle key, as a [KeySpec], in whichever of its two states [inDegrees] names.
     *
     * **The one place this module builds the key, and both of its call sites go through it.** The
     * display's action row draws it inside a glass button and the scientific block draws it inside a
     * [KeyBlock]; they are two controls for one value, and the four values each of them draws are the
     * same four, so a second builder would be a second place for a caption and a description to be
     * built from different states — the one pairing a control showing the current value cannot be
     * allowed to have.
     *
     * **Data and not a `KeySpec` literal at either call site**, which is the whole of what this
     * returns: a control that says "DEG" and announces "switch to degrees" is describing the state it
     * is already in, and a control that says "DEG" and announces "switch to radians" is describing the
     * one it will be in. One call cannot produce either pair.
     *
     * **It lives here and not on the block or on the chrome**, because this is the file that owns the
     * two strings, and a factory anywhere else would be a caller reaching back into a file it should
     * be reading two functions of. See `KeypadTables.angleKey`, which is how `:app` reaches the same
     * spec without either string leaving this file.
     */
    fun specFor(inDegrees: Boolean): KeySpec = KeySpec(
        label = label(inDegrees),
        contentDescription = actionDescription(inDegrees),
        role = KeyRole.FUNCTION,
    )
}
