package com.aion.calculator.core

import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.components.ProgrammerTables

/**
 * The design system's `KeySpec` turned into a [ProgrammerAction], **as a positional map** —
 * [ConverterKeypad]'s exact arrangement at a second table.
 *
 * The alignment between [PROGRAMMER_ACTIONS] and [ProgrammerTables.programmer] is pinned by
 * `ProgrammerKeypadTest` reading both lists side by side, because the zip below cannot fail loudly
 * on its own. Dispatch is by spec identity, never by caption (§4.8), and a spec outside the table
 * answers `null` — the sheet draws a fixed table this map covers in full, so a miss is a caller
 * with nothing to dispatch, and visibly inert is the refusal it earns.
 */
private val PROGRAMMER_ACTIONS: List<ProgrammerAction> = listOf(
    ProgrammerAction.ApplyOp(ProgrammerOp.AND),
    ProgrammerAction.ApplyOp(ProgrammerOp.OR),
    ProgrammerAction.ApplyOp(ProgrammerOp.XOR),
    ProgrammerAction.ApplyOp(ProgrammerOp.NOT),
    ProgrammerAction.ApplyOp(ProgrammerOp.SHL),
    ProgrammerAction.ApplyOp(ProgrammerOp.SHR_LOGICAL),
    ProgrammerAction.ApplyOp(ProgrammerOp.SHR_ARITHMETIC),
    ProgrammerAction.Backspace,
    ProgrammerAction.Digit("7"),
    ProgrammerAction.Digit("8"),
    ProgrammerAction.Digit("9"),
    ProgrammerAction.ClearEntry,
    ProgrammerAction.Digit("4"),
    ProgrammerAction.Digit("5"),
    ProgrammerAction.Digit("6"),
    ProgrammerAction.Digit("A"),
    ProgrammerAction.Digit("1"),
    ProgrammerAction.Digit("2"),
    ProgrammerAction.Digit("3"),
    ProgrammerAction.Digit("B"),
    ProgrammerAction.Digit("0"),
    ProgrammerAction.ToggleSign,
    ProgrammerAction.Digit("E"),
    ProgrammerAction.Digit("F"),
)

/** See [convertActionFor]: `null` for a spec this map cannot name. */
private val ACTIONS_BY_SPEC: Map<KeySpec, ProgrammerAction> =
    ProgrammerTables.programmer.flatten().zip(PROGRAMMER_ACTIONS).toMap()

/** The press map. */
internal fun programmerActionFor(spec: KeySpec): ProgrammerAction? = ACTIONS_BY_SPEC[spec]

/** The flat list, published for the test that pins the alignment — a copy, as [converterActions] is. */
internal fun programmerActions(): List<ProgrammerAction> = PROGRAMMER_ACTIONS.toList()
