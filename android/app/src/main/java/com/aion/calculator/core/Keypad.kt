package com.aion.calculator.core

import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.KeypadTables

/**
 * **Which tool the calculator is in, and it stopped being a keypad variant in Task 3 of the one-keypad
 * plan.**
 *
 * **The Basic/Scientific toggle is gone, the second keypad is gone, and what survives is the value.**
 * There is one keypad: nineteen keys in five rows, always, and the scientific rows live in a panel
 * over it rather than above it. `mode` therefore no longer chooses a keypad — it names the tool, which
 * is what §2.1's eight-tool roadmap wants a column for, and it is `CommittedResult.mode`'s answer, the
 * history table's `mode` column and the caption `HistoryLabels.displayName` draws.
 *
 * ## The two constants are named for keypads and are kept anyway
 *
 * **`BASIC` and `SCIENTIFIC` are the names already stored in the rotation tier and in every history
 * row, and renaming them is not free.** `CalculatorViewModel` persists `mode.name` into
 * `SavedStateHandle` and `HistoryRow.of` persists it into Room, whose table has **one schema version and
 * no migration** — so `BASIC → CALCULATOR` would make every stored row read back as a refusal, because
 * `calculatorMode()` throws rather than defaulting and that refusal is deliberate. **Renaming is a
 * migration, and a migration is a thing the author of a v1 writes deliberately.** Phase 2's first tool
 * is the moment that becomes worth paying for, and until then the names are a record of what shipped
 * rather than a claim about what a tool is.
 *
* ## The Phase 2 seam: **established, and deliberately not in the direction `phaseOf` moved**
 *
 * **`ToolDestination` in `:app` is a second model of the same thing and this file still does not reconcile
 * them.** `Tool` enumerates the eight tools the drawer offers with the phase each ships in;
 * `CalculatorMode` holds the value the state, the saved bundle and the history column carry.
 * `ToolDestination.live` is `phase == 1` and `CalculatorMode` has no phase at all, **so nothing in this
 * build maps one to the other.**
 *
 * **The invariant this file asked Phase 2 to establish — "a destination is live exactly when it has a
 * `CalculatorMode` value" — is now *violated*, by `Tool.CONVERT`, and the violation is deliberate.** The
 * reasoning:
 *
 * - **A `CalculatorMode` value is the calculator's *state field*, and §9 gives the converter no such field.**
 *   `ConversionRow`'s identity is `(categoryId, fromUnitSymbol)` and its table carries no `mode` column at
 *   all — **so `CalculatorMode.CONVERT` would be a value no commit can ever carry, in a column no conversion
 *   ever writes.** That is the "field with no writer" `CalculatorUiState.mode`'s own KDoc argues about at
 *   length, and it is the same shape `CalculatorAction.SelectMode` was deleted for.
 * - **The converter does not share `CalculatorUiState` at all.** It has `ConvertUiState`, its own core and
 *   its own table, so "a destination is live exactly when the *calculator's* state can name it" was never
 *   the invariant this file can express — the honest statement is that it described the calculator's own
 *   model of tools, and a tool with its own state class is not one of them.
 * - **What the invariant was *for* is satisfied anyway**: `phaseOf` now decides liveness for Convert, exactly
 *   as it does for Calculator and Settings, and `ToolDestinationTest` holds that it is the only thing that
 *   decides it. **One answer to "can this build open Convert" and one place that answers it.**
 *
 * **The cost, stated rather than argued away:** `CalculatorMode` has three values and Phase 2 shipped a third
 * tool, so the two models disagree by one row. **A reader counting tools from the enum will find eight and a
 * calculator that knows three** — and this paragraph is where they find out why. (`MATRIX` arrived with the
 * standalone workbench: its commits land in this table, so the value has a writer — the property `CONVERT`
 * could never offer, above.)
 *
 * **What this enum is *not* is a keypad switch, and nothing dispatches one any more.** The action that
 * set it was `CalculatorAction.SelectMode` and it went with the selector's only caller; see
 * `CalculatorUiState`'s KDoc for what a field with no writer yet is and why this one is not a ghost.
 */
internal enum class CalculatorMode {
    /** The one tool phase 1 ships. The name is what the rotation tier and every stored row hold. */
    BASIC,

    /** **Not drawn, and not reachable.** The second of the two names already in storage; see above. */
    SCIENTIFIC,

    /**
     * **The Matrix workbench, and a value with a writer where `CONVERT` has none.**
     *
     * A settled matrix operation records a `CommittedResult` in *this* table, with this name in
     * its `mode` column — so the value is carried by a real commit, which is exactly what the
     * §9 argument below refused for `CONVERT` (whose rows carry no `mode` column at all). The
     * calculator's own state never holds it: `CalculatorUiState.mode` stays `BASIC`, and the
     * workbench's commits are built in `MatrixScreen`, not reduced through the calculator core.
     * Stored rows written before this value existed still read back as `BASIC`/`SCIENTIFIC`;
     * the name is additive, so no migration is owed.
     */
    MATRIX,
}

/**
 * One drawn key, as the key it is *and* the values it is drawn from.
 *
 * **Both halves, because either alone is unusable.** The design system draws the [spec] and hands
 * that same [spec] back on click, so an app that kept only the key would have to rebuild a spec to
 * answer a press — and one that kept only the spec would know only that "a one-column `SOLID` key
 * labelled 7" was tapped and not which key that is, which is §4.8's WinForms failure (the old
 * calculator dispatched on `btn.Text` and every theme pass that rewrote a caption broke it).
 *
 * **The two `require`s are a safety net for the hand-written tables below, not decoration.** They
 * check the halves that [KeySpec] cannot: a [KeySpec] built with a label that disagrees with its
 * key compiles, satisfies every guard in `KeySpec` itself, and produces a keypad that shows one
 * thing and does another. Failing at construction puts the error on the line that made it, and the
 * messages name the key.
 *
 * **[inDegrees] is there because one key's drawn values are a function of state, and the guard has to
 * be told which state.** [CalculatorKey.ANGLE_MODE] captions itself with the current unit — `DEG` in
 * one state, `RAD` in the other — and everything else about an entry is state-free, which is why this
 * is a parameter with a default and not a general state.
 */
internal data class KeypadEntry(
    val key: CalculatorKey,
    val spec: KeySpec,
    val inDegrees: Boolean = true,
) {
    init {
        val drawn = key.specFor(inDegrees)
        require(drawn.label == spec.label) {
            "${key.name} is labelled '${drawn.label}' but its spec draws '${spec.label}'"
        }
        require(drawn.contentDescription == spec.contentDescription) {
            "${key.name} is described as '${drawn.contentDescription}' but its spec draws " +
                "'${spec.contentDescription}'"
        }
    }
}

/**
 * The drawn values for [key] while the angle is in the state [inDegrees] names, so no `KeySpec` is
 * written twice.
 *
 * **A function rather than a literal at each of the fifty-one sites**, because the two halves of a
 * [KeypadEntry] must agree and twenty hand-copied label/description pairs are twenty chances not to.
 * Every field comes from the key, including the width — which is what makes [CalculatorKey.DIGIT_0]
 * two columns wide wherever it appears, for the reason its own declaration gives.
 *
 * **[CalculatorKey.ANGLE_MODE] is the one key this is not a straight copy for, and the reason is its
 * caption.** `core:designsystem`'s `AngleMode.kt` is explicit that the drawn caption is the *value*
 * rather than the control's name, so its label and its description both move with the unit: `DEG`
 * announces "switch to radians" and `RAD` announces "switch to degrees". **The degrees half stays on
 * the key**, where the design system's published table can check it, and the radians half is read
 * from [KeypadTables.angleKey] — the design system's own builder, published for exactly this caller.
 * Drawn values that depend on state cannot be two constants on an enum entry, which is why this is a
 * function at all; **and neither string for that key is written in this module**, because the only
 * thing this file holds for it is the *identity*.
 */
internal fun CalculatorKey.specFor(inDegrees: Boolean): KeySpec =
    if (this == CalculatorKey.ANGLE_MODE && !inDegrees) {
        KeypadTables.angleKey(inDegrees)
    } else {
        KeySpec(label, contentDescription, role, columns)
    }

private fun entry(key: CalculatorKey, inDegrees: Boolean = true): KeypadEntry =
    KeypadEntry(key, key.specFor(inDegrees), inDegrees)

/**
 * The scientific block's base layer: four rows of four, drawn with `2nd` off.
 *
 * **These rows are the spec's and not this file's, and `KeypadTest` says so by reading both tables
 * and comparing them row for row.** `ScientificKeys`' own KDoc claims every key in it is either
 * phase-1 §4.6's or one a person asked for, and design spec §2's D9 records the block as
 * `2nd ( ) 10ˣ` · `sin cos tan log` · `ln √ x² π` · `e x^y ! x⁻¹` — the keys *not invented*.
 * An earlier draft of this file drew `sin cos tan sec`, `asin acos atan ln`, `csc log √ ∛` and
 * `x² x³ π e` instead: seven keys the spec never had, and it had dropped `2nd`, both brackets, `!`
 * and `x⁻¹` along with them. **A keypad is a picture and a picture cannot be reviewed**, so this one
 * is data and the design system's table is the authority it is checked against.
 *
 * **There is no angle key here and that is this task's change.** The display's action row owns it —
 * that is where §4.6 puts `DEG`/`RAD` and the only place the live unit can be read without a press —
 * and this block's copy was filtered away on the way to the panel and drawn by nothing. **Its cell is
 * what `10ˣ` fills**, which is what turns the panel's first row from three keys in a four-column grid
 * into four keys in it.
 */
internal val COG_KEYPAD: List<List<KeypadEntry>> = listOf(
    listOf(
        entry(CalculatorKey.SECOND_FUNCTIONS),
        entry(CalculatorKey.OPEN_PAREN),
        entry(CalculatorKey.CLOSE_PAREN),
        entry(CalculatorKey.TEN_TO_THE_X),
    ),
    listOf(
        entry(CalculatorKey.SINE),
        entry(CalculatorKey.COSINE),
        entry(CalculatorKey.TANGENT),
        entry(CalculatorKey.LOG_BASE_TEN),
    ),
    listOf(
        entry(CalculatorKey.NATURAL_LOG),
        entry(CalculatorKey.SQUARE_ROOT),
        entry(CalculatorKey.POWER_TWO),
        entry(CalculatorKey.PI),
    ),
    listOf(
        entry(CalculatorKey.EULER),
        entry(CalculatorKey.POWER),
        entry(CalculatorKey.FACTORIAL),
        entry(CalculatorKey.RECIPROCAL),
    ),
)

/**
 * The second layer [CalculatorKey.SECOND_FUNCTIONS] swaps in whole: four rows of four, which is
 * [COG_KEYPAD]'s own shape.
 *
 * **A whole block and not a substituted row, and that is this task's change.** `2nd` used to replace
 * row one of four, so this was one list of four entries at a named index and `withRowAt` was the
 * operation. **It now replaces all four rows with four rows of its own**, so there is no index, no
 * `withRowAt`, and no row of [COG_KEYPAD] for a second layer to have replaced. `cogBlock` is a
 * choice between two `val`s and the shape of the two is the only thing a test has to hold.
 *
 * **The second height is what went, and that is the ruling this block now records.** It was three rows
 * where the base layer was four, so pressing `2nd` took a key-row out of the panel under the finger
 * that had pressed it, and every screen that sizes a frame around this block had to know which state
 * it was drawing. **The fourth row holds `log_b` — restored — and the three inverse hyperbolics**, so
 * both layers are four rows of four and `cogBlock`'s parameter cannot change the block's height at all.
 *
 * **The shift control is the very entry from [COG_KEYPAD], and that is not a stylistic choice.**
 * `entry` builds a fresh `KeySpec` on every call, so writing `entry(CalculatorKey.SECOND_FUNCTIONS)`
 * here would give the two layers two equal-but-distinct specs — and the design system's
 * `ScientificKeys.SHIFT_KEY` is written once and placed in both of its tables for exactly this reason.
 * `KeyBlock` compares every drawn key against one `shift` object, so a screen built from equal copies
 * would satisfy every value comparison and be one object apart from what `ShiftAnnouncementTest`'s
 * identity walk holds. **It is row zero of both tables, which is what puts the latch in the same cell
 * above and below the toggle.**
 */
internal val SECOND_BLOCK: List<List<KeypadEntry>> = listOf(
    listOf(
        COG_KEYPAD[0][0],
        entry(CalculatorKey.COTANGENT),
        entry(CalculatorKey.SECANT),
        entry(CalculatorKey.COSECANT),
    ),
    listOf(
        entry(CalculatorKey.SINH),
        entry(CalculatorKey.COSH),
        entry(CalculatorKey.TANH),
        entry(CalculatorKey.ARCSINE),
    ),
    listOf(
        entry(CalculatorKey.ARCCOSINE),
        entry(CalculatorKey.ARCTANGENT),
        entry(CalculatorKey.ARCCOTANGENT),
        entry(CalculatorKey.ABSOLUTE_VALUE),
    ),
    listOf(
        // **The row that makes both layers the same height, and its first cell is a restoration rather
        // than a choice.** `log_b` had this app's own `CalculatorKey.LOG_BASE` and a `KeypadTest` holding
        // its insert text apart from `log`'s, and it went when the layer was made to fit twelve cells.
        entry(CalculatorKey.LOG_BASE),
        // **The three beside it, and the reason is a gap visible in the drawing rather than a
        // preference**: this layer carries `sinh cosh tanh` with nothing beside them while `sin cos tan`
        // has both `cot sec csc` and `arcsin arccos arctan`. They are also the only registered functions
        // in the engine that no key in this app could reach.
        entry(CalculatorKey.ARCSINH),
        entry(CalculatorKey.ARCCOSH),
        entry(CalculatorKey.ARCTANH),
    ),
)

/**
 * The keypad proper: five rows, four columns wide.
 *
 * **The bottom row is the only one in either block that is not four keys long, and it is full.**
 * Three entries — `0`, `.` and `=` — carry `2 + 1 + 1` columns, because §4.8 puts the span on `0`
 * and not on `=`. A check on the row's *length* would call that row short, and the sum is the
 * figure that says it fills the row; `KeypadTest` holds the sum over every row of both this table and
 * [COG_KEYPAD].
 *
 * **There is no backspace here, and the absence is the spec's**: §4.8 records the bottom row as
 * having no room for one, and D10 puts backspace in the display's action row. `AC` is spelled as the
 * design system's own table spells it, which is the string a screen reader will say.
 */
internal val CSC_KEYPAD: List<List<KeypadEntry>> = listOf(
    listOf(
        entry(CalculatorKey.CLEAR),
        entry(CalculatorKey.CHANGE_SIGN),
        entry(CalculatorKey.PERCENT),
        entry(CalculatorKey.DIVIDE),
    ),
    listOf(
        entry(CalculatorKey.DIGIT_7),
        entry(CalculatorKey.DIGIT_8),
        entry(CalculatorKey.DIGIT_9),
        entry(CalculatorKey.MULTIPLY),
    ),
    listOf(
        entry(CalculatorKey.DIGIT_4),
        entry(CalculatorKey.DIGIT_5),
        entry(CalculatorKey.DIGIT_6),
        entry(CalculatorKey.SUBTRACT),
    ),
    listOf(
        entry(CalculatorKey.DIGIT_1),
        entry(CalculatorKey.DIGIT_2),
        entry(CalculatorKey.DIGIT_3),
        entry(CalculatorKey.ADD),
    ),
    // The bottom row: three entries, four columns. `KeypadTest` counts entries and columns apart on
    // purpose, because this is the one row where the two numbers differ.
    listOf(
        entry(CalculatorKey.DIGIT_0),
        entry(CalculatorKey.DECIMAL),
        entry(CalculatorKey.EQUALS),
    ),
)

/**
 * The five rows the screen draws, in drawing order, and **nothing else.**
 *
 * **No parameters, and that is the whole of what Task 3 changed.** It used to take a [CalculatorMode],
 * a `secondActive` and an `inDegrees`, and answer five rows or nine depending on the first. **The mode
 * is the tool now and names no keypad; `2nd` and the angle key belong to the panel over this keypad and
 * not to it; and the five rows contain no angle key to caption, which is why the last two arguments had
 * nothing left to do once the first was gone.**
 *
 * **It survives as a function rather than being replaced by [CSC_KEYPAD], because the name is the
 * contract.** It is what a reader looks for when asking "which rows does the calculator draw", and
 * Task 4 and Task 5 both read it rather than the constant it happens to return today.
 *
 * **The order here is the drawn order, and it is load-bearing.** The design system draws whatever list
 * it is handed and hands the `KeySpec` back on click, while the app re-derives the key identity from
 * its own table — so two lists that disagreed in order would compile, and would send the wrong key to
 * the engine. `KeypadTest` holds this against `KeypadTables.basic` whole, because that equality is the
 * only place a JVM test can see the disagreement.
 */
internal fun keypadFor(): List<List<KeypadEntry>> = CSC_KEYPAD

/**
 * The scientific block in the layer [secondActive] names, **which is the panel's rows.**
 *
 * **This function is the reason the block's tables are still in this file rather than deleted.** It
 * existed as the `SCIENTIFIC` arm of [keypadFor], and [keypadFor] stopped taking a mode in Task 3 —
 * so without it [COG_KEYPAD], [SECOND_BLOCK] and the entry builder would have had no reader at all
 * and Task 5 would have had to rebuild them. **`:app` needs these rows as `KeypadEntry`s, not as
 * `KeySpec`s**, because the app's whole contribution to a key press is naming the `CalculatorKey`
 * behind the spec the design system drew; a panel that drew specs the app could not name would throw
 * `UNKNOWN_SPEC` on the first press.
 *
 * **So `keysFor` reads it, and the lookup it builds is a superset of what is on screen** — the
 * keypad's nineteen rows plus both of the panel's layers plus the action row's angle control. **A
 * superset is the safe direction and a subset is the one this project names as a defect**: a spec in
 * the map that nothing draws is a key waiting for its panel, and a spec on screen that is not in the
 * map is a button that tints and does nothing.
 *
 * **One parameter and not two, and the angle unit's disappearance is the finding rather than a
 * simplification.** `cogBlock` used to take `inDegrees` and rebuild one entry per call because the
 * block's first row carried the angle control; that key has left the block for the display's action
 * row, **so there is nothing in either layer whose drawn values are a function of the unit and a flag
 * that cannot change the answer is the dead-parameter shape `LayoutRuleTest` holds shut in the design
 * system.** `keysFor` still takes the unit, because the action row's entry does.
 */
internal fun cogBlock(secondActive: Boolean = false): List<List<KeypadEntry>> =
    if (secondActive) SECOND_BLOCK else COG_KEYPAD
