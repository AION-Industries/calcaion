package com.aion.calculator.core

import com.aion.calculator.designsystem.components.ConverterTables
import com.aion.calculator.designsystem.components.KeySpec

/**
 * The design system's `KeySpec` turned into a [ConvertAction], **and the whole of it is a positional map.**
 *
 * ## Why this is a table and not a lookup on a caption
 *
 **§4.8's rule, and the defect it names: "the WinForms app dispatched on `btn.Text` and a theme pass
 * rewrote a caption broke it."** A `when (spec.label) { "AC" -> … }` would be exactly that — **so this reads
 * the design system's *own table* and pairs it with an action list by position.**
 *
 ## The alignment between the two lists is pinned by a test and not by this file
 *
 **[CONVERTER_ACTIONS] and [ConverterTables.converter] must agree in order and in length**, and
 `ConvertKeypadTest` is what holds it — **because this map cannot fail loudly on its own.** A designer who
 moved `AC` above `⌫` in the design system's table would leave this map still answering `AC` for the spec now
 labelled `⌫`, **and the only thing that could notice is a test that reads both lists side by side.** That is
 the same arrangement `KeypadTest` uses against `KeypadTables.basic`, and the reason it exists is the same:
 **a key that is drawn on no row is a key waiting for its panel, and a key on a row that is not in the map is
 a button that tints and does nothing.**
 */
private val CONVERTER_ACTIONS: List<ConvertAction> = listOf(
    ConvertAction.Clear,
    ConvertAction.ToggleSign,
    ConvertAction.Backspace,
    ConvertAction.InsertDigit('7'),
    ConvertAction.InsertDigit('8'),
    ConvertAction.InsertDigit('9'),
    ConvertAction.InsertDigit('4'),
    ConvertAction.InsertDigit('5'),
    ConvertAction.InsertDigit('6'),
    ConvertAction.InsertDigit('1'),
    ConvertAction.InsertDigit('2'),
    ConvertAction.InsertDigit('3'),
    // The table's last row flattens to `0` then `.`, so the actions follow in that order.
    ConvertAction.InsertDigit('0'),
    ConvertAction.Decimal,
)

/**
 * The press map, **and `null` for a spec this app cannot name rather than an exception.**
 *
 * **`null` and not a throw**, and this is the one place in this module where a miss is *not* loud. The
 * converter's keypad is a fixed fourteen-key table that [CONVERTER_ACTIONS] covers in full, **so a miss can
 * only come from a spec a caller built itself** — a gallery frame passing a row of its own. **A gallery has
 * no state and dispatches nothing**, and `KeyBlock`'s KDoc gives that rule: "a caller that forgets to pass
 * one gets keys that do nothing, which is visibly inert, rather than keys that crash." **The refusal for the
 * production path is `ConvertKeypadTest`'s assertion that the map is total over the table**, which is a
 * stronger statement than a throw would be.
 */
internal fun convertActionFor(spec: KeySpec): ConvertAction? = ACTIONS_BY_SPEC[spec]

/** See [convertActionFor]. */
private val ACTIONS_BY_SPEC: Map<KeySpec, ConvertAction> =
    ConverterTables.converter.flatten().zip(CONVERTER_ACTIONS).toMap()

/**
 * The flat list of actions, **published for the test that pins the alignment.**
 *
 * **It is a copy of [CONVERTER_ACTIONS] rather than the same list**, and the reason is that a test which
 * compared the map's key order against it would be comparing a value against itself — **the whole point is
 * that one list came from `:app` and the other came from the design system.** Exposing this list is how the
 * test can read `:app`'s half without reaching into a private.
 */
internal fun converterActions(): List<ConvertAction> = CONVERTER_ACTIONS