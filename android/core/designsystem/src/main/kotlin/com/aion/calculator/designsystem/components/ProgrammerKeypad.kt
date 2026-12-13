package com.aion.calculator.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * How many columns wide the programmer keypad is, **a named constant because the table and the
 * composable both have to agree about it** — [CONVERTER_COLUMNS]'s arrangement.
 */
internal const val PROGRAMMER_COLUMNS = 4

/**
 * The programmer keypad's table: twenty-four [KeySpec]s in six rows of four (Phase 4, Task 4's
 * table half; the composable that draws it arrives with the sheet slot in Task 8).
 *
 * ## The layout, and the one ruling it needed
 *
 * The logic row stays intact — `AND OR XOR NOT` — below it the shifts with `⌫` at the row's end,
 * then the digit block with hex letters riding the `4/5/6` and `1/2/3` rows (`A` after `6`, `B`
 * after `3`) and `E`/`F` flanking `±` in the last row. `AC` sits at the digit block's top-right
 * corner: the plan's draft put it in the logic row's fourth cell, which is `NOT`'s cell, so the
 * two sentences could not both stand; keeping the logic row whole and isolating the one
 * destructive key away from `0` (the most-pressed key on any keypad) is the layout that survives
 * both readings. Recorded as a ruling in the Phase 4 ledger.
 *
 * Roles are the converter table's judgement restated: digits and hex letters are [KeyRole.NUMBER]
 * (the neutral face), operations, shifts, `±` and `⌫` are [KeyRole.OPERATOR], and `AC` alone is
 * [KeyRole.DESTRUCTIVE]. `Done` is deliberately not here — it is sheet furniture, drawn only by
 * the sheet, exactly as the converter's fifteenth key is.
 */
internal object ProgrammerKeys {

    /** See [PROGRAMMER_COLUMNS]. */
    val ROWS: KeyRows = listOf(
        listOf(
            KeySpec("AND", "bitwise and", KeyRole.OPERATOR),
            KeySpec("OR", "bitwise or", KeyRole.OPERATOR),
            KeySpec("XOR", "bitwise exclusive or", KeyRole.OPERATOR),
            KeySpec("NOT", "bitwise not", KeyRole.OPERATOR),
        ),
        listOf(
            KeySpec("SHL", "shift left", KeyRole.OPERATOR),
            KeySpec("SHR", "shift right, logical", KeyRole.OPERATOR),
            KeySpec("SAR", "shift right, arithmetic", KeyRole.OPERATOR),
            KeySpec(BACKSPACE_GLYPH, "delete the last digit", KeyRole.OPERATOR),
        ),
        listOf(
            KeySpec("7", "seven", KeyRole.NUMBER),
            KeySpec("8", "eight", KeyRole.NUMBER),
            KeySpec("9", "nine", KeyRole.NUMBER),
            KeySpec("AC", "clear the entry", KeyRole.DESTRUCTIVE),
        ),
        listOf(
            KeySpec("4", "four", KeyRole.NUMBER),
            KeySpec("5", "five", KeyRole.NUMBER),
            KeySpec("6", "six", KeyRole.NUMBER),
            KeySpec("A", "digit A", KeyRole.NUMBER),
        ),
        listOf(
            KeySpec("1", "one", KeyRole.NUMBER),
            KeySpec("2", "two", KeyRole.NUMBER),
            KeySpec("3", "three", KeyRole.NUMBER),
            KeySpec("B", "digit B", KeyRole.NUMBER),
        ),
        listOf(
            KeySpec("0", "zero", KeyRole.NUMBER),
            KeySpec("±", "change sign", KeyRole.OPERATOR),
            KeySpec("E", "digit E", KeyRole.NUMBER),
            KeySpec("F", "digit F", KeyRole.NUMBER),
        ),
    )
}

/**
 * The programmer table, published so `:app` can zip its dispatch against it by identity — [ConverterTables]'s
 * arrangement, for the same reason: a table `:app` cannot read is an alignment nothing can check.
 */
object ProgrammerTables {

    /** The programmer rows themselves, handed back rather than copied, as [ConverterTables.converter] is. */
    val programmer: KeyRows get() = ProgrammerKeys.ROWS

    /** How wide the grid is, published beside the rows as [ConverterTables.columns] is. */
    val columns: Int get() = PROGRAMMER_COLUMNS
}

/**
 * The programmer's keypad: twenty-four pill keys in six rows of four, drawn from [ProgrammerKeys.ROWS].
 *
 * **The converter's arrangement a second time** — [AionPillKey] rows with each cell's width from its
 * key's weight, no `KeyBlock` (which draws `CalculatorKey` at the calculator's sizes), the shared
 * press fraction and `indication = null` on every key: the press treatment is [PressFraction]'s one
 * copy, not a seventh hand-copied one. The register captions (`AND … SAR`) are [KeyRole.OPERATOR]
 * pills at `keyLabel`'s size, which is where a three-letter word stays legible at 52dp tall.
 *
 * ## `Done` is sheet furniture, drawn by a seventh row only when asked
 *
 * **`Done` is not in the table** — the twenty-four specs are the dispatch map's whole world in
 * `:app`, and a fifteenth-style entry would break that zip exactly as the converter's KDoc records.
 * Unlike the converter, whose bottom row had a doubled `0` to redraw, every programmer row is four
 * single columns, so there is no spare cell: when the caller passes [onDone] (the sheet does; an
 * inline keypad would not), a full-width `Done` row is appended below the table and a press on it
 * invokes [onDone] and **never reaches [onKey]** — dismissing the sheet is the only thing "Done"
 * can mean on a keypad whose answers are already live.
 */
@Composable
fun ProgrammerKeypad(
    onKey: (KeySpec) -> Unit,
    modifier: Modifier = Modifier,
    rows: KeyRows = ProgrammerKeys.ROWS,
    onDone: (() -> Unit)? = null,
) {
    val shownRows: KeyRows = if (onDone != null) {
        rows + listOf(listOf(PROGRAMMER_DONE_KEY))
    } else {
        rows
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        for (row in shownRows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                for (key in row) {
                    Box(modifier = Modifier.weight(key.columns.toFloat())) {
                        AionPillKey(
                            label = key.label,
                            contentDescription = key.contentDescription,
                            role = key.role,
                            onClick = {
                                if (key == PROGRAMMER_DONE_KEY) onDone?.invoke() else onKey(key)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/** See [ProgrammerKeypad]: the sheet's `Done`, full-width because every table row is already four single columns. */
internal val PROGRAMMER_DONE_KEY: KeySpec = DONE_KEY.copy(columns = PROGRAMMER_COLUMNS)

/**
 * How tall the keypad's table is, and **a named value because the sheet's height budget needs a number.**
 *
 * **Six rows of [PILL_KEY_HEIGHT] plus five [AionSpacing.keyGap]s: 342dp.** Derived rather than
 * written, as [CONVERTER_KEYPAD_HEIGHT] is, so the budget moves with the pill token. The appended
 * `Done` row (when [ProgrammerKeypad] is given an `onDone`) is sheet furniture beyond the table
 * and is not part of this figure — the sheet sizes to its content either way.
 */
internal val PROGRAMMER_KEYPAD_HEIGHT: Dp =
    PILL_KEY_HEIGHT * ProgrammerKeys.ROWS.size + AionSpacing.keyGap * (ProgrammerKeys.ROWS.size - 1)
