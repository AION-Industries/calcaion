package com.aion.calculator.core

import com.aion.calculator.designsystem.components.ConverterTables
import com.aion.calculator.designsystem.components.KeySpec

/**
 * The design system's `KeySpec` turned into a [GeometryAction], **and the whole of it is a
 * positional map** — [ConvertKeypad]'s exact arrangement, at the second caller of the same
 * fourteen-key table.
 *
 * ## The alignment is pinned by a test and not by this file
 *
 * **[GEOMETRY_ACTIONS] and [ConverterTables.converter] must agree in order and in length**, and
 * `GeometryKeypadTest` is what holds it — because the zip below cannot fail loudly on its own. A
 * designer who moved `AC` above `⌫` in the design system's table would leave this map still
 * answering `ClearInput` for the spec now labelled `⌫`, and **the only thing that could notice is
 * a test that reads both lists side by side.**
 *
 * **The actions are the converter's *shape* and not the converter's semantics**: a geometry cell
 * has no history to settle and no source/target to swap, so the list is fourteen keystrokes and
 * nothing else — which is the core's own ruling that geometry writes nothing.
 */
private val GEOMETRY_ACTIONS: List<GeometryAction> = listOf(
    GeometryAction.ClearInput,
    GeometryAction.ToggleSign,
    GeometryAction.Backspace,
    GeometryAction.InsertDigit('7'),
    GeometryAction.InsertDigit('8'),
    GeometryAction.InsertDigit('9'),
    GeometryAction.InsertDigit('4'),
    GeometryAction.InsertDigit('5'),
    GeometryAction.InsertDigit('6'),
    GeometryAction.InsertDigit('1'),
    GeometryAction.InsertDigit('2'),
    GeometryAction.InsertDigit('3'),
    // The table's last row flattens to `0` then `.`, so the actions follow in that order.
    GeometryAction.InsertDigit('0'),
    GeometryAction.Decimal,
)

/**
 * The press map, **`null` for a spec this app cannot name** — [convertActionFor]'s reason restated:
 * the sheet draws a fixed table this map covers in full, so a miss can only come from a caller that
 * has no state to dispatch, and visibly inert is the refusal a gallery earns.
 */
internal fun geometryActionFor(spec: KeySpec): GeometryAction? =
    ConverterTables.converter.flatten().zip(GEOMETRY_ACTIONS).toMap()[spec]

/** The flat list, published for the test that pins the alignment. */
internal fun geometryActions(): List<GeometryAction> = GEOMETRY_ACTIONS
