package com.aion.calculator.ui

import com.aion.calculator.core.CalculatorKey
import com.aion.calculator.core.KeypadEntry
import com.aion.calculator.core.cogBlock
import com.aion.calculator.core.keypadFor
import com.aion.calculator.core.specFor
import com.aion.calculator.designsystem.components.KeySpec

/**
 * The screen's `spec` to `key` lookup, and the two tables it is built from.
 *
 * **This file exists because `CalculatorScreen.kt` was 463 lines and one-keypad Task 6 had to edit it.**
 * The project's hard cap is 500 and its working ceiling is 450, so a task that *adds* to that file has to
 * take something out of it first — **and the split is by responsibility rather than by line count**, which
 * is the reason the cap moved from 300 to 500 in the first place. What is here is one question: *which
 * `CalculatorKey` is behind the `KeySpec` the design system drew?* What stayed in `CalculatorScreen.kt`
 * is *what the screen does*: the state it reads, the callbacks it wires, and the composition.
 *
 * **A third file was available and was not taken.** The angle control could have gone to `Keypad.kt`,
 * which owns `KeypadEntry` and `specFor` — **and that is the wrong side of the module boundary for this
 * function**, because `keyBySpec` reads the *design system's* published rows and asserts nothing about the
 * app's own tables. Moving half of it next to the app's tables would put two different questions in one
 * file: "what keys does this app have" and "can this app name what the design system drew".
 */
internal fun keyBySpec(rows: List<List<KeypadEntry>>): Map<KeySpec, CalculatorKey> =
    rows.flatten().associate { it.spec to it.key }

/**
 * The screen's whole lookup in one call: **both** of the panel's layers, the keypad's five rows, and the
 * display action row's angle control.
 *
 * ## Why both layers, and why that is Task 6's change
 *
 * **It used to take a `secondActive` and answer twenty specs for the state it was given.** That parameter
 * existed because the state carried the latch: the screen knew which row the panel was drawing and built
 * the lookup for that row. **The latch is `KeyGridPopup`'s now** — it is a `remember` inside the panel, it
 * is gone when the panel closes, and `CalculatorUiState` no longer has a field for it — **so the app no
 * longer knows which layer the panel will be in, and a lookup built for one state would leave the other
 * layer's eleven keys unnameable.**
 *
 * **So both states go in, and `associate` collapses the specs they share.** `2nd` is drawn identically
 * either way, so the union is `16 + 16 - 1 = 31` block specs rather than `32`: four rows of the base
 * layer plus four rows of the second layer, with the one key they share counted once. **A press resolves
 * in whichever layer the panel is actually in, which is the whole requirement** — and a superset is the
 * safe direction, `KeyBySpecTest`'s own argument: a spec in the map that nothing draws is a key waiting
 * for its panel, and a spec on screen that is not in the map is a button that tints and does nothing.
 *
 * **The parameter that went is the interesting half.** `keysFor(secondActive, inDegrees)` could not be
 * called correctly by a screen that does not hold the latch, so the alternative was to keep the field, and
 * the field was the thing one-keypad's design removes. **[inDegrees] is the only thing that varies now**,
 * and it reaches exactly one key: the display action row's angle control, which is the only place the
 * angle unit is drawn.
 *
 * **A row of one for the action row, and not a bare list, because [keyBySpec] takes the rows the app draws
 * and the action row is a row.** The shape is the design system's own `KeyRows`, and flattening it is the
 * only difference between the two kinds of row.
 */
internal fun keysFor(inDegrees: Boolean): Map<KeySpec, CalculatorKey> = keyBySpec(
    cogBlock() +
        cogBlock(secondActive = true) +
        keypadFor() +
        listOf(listOf(angleEntry(inDegrees))),
)

/**
 * The angle control the display's action row draws, as the entry every other drawn key is.
 *
 * **Built through the key's own `specFor` rather than a written-out `KeySpec`, and that is the reason
 * this exists at all**: `DEG` and `RAD` are two captions for one identity, so a literal here would be a
 * second copy of a pair the design system publishes through `KeypadTables.angleKey`. Constructing it as a
 * `KeypadEntry` also puts it through the entry's own two `require`s, so a spec that disagreed with its key
 * would fail here rather than dispatch the wrong one.
 */
private fun angleEntry(inDegrees: Boolean): KeypadEntry = KeypadEntry(
    CalculatorKey.ANGLE_MODE,
    CalculatorKey.ANGLE_MODE.specFor(inDegrees),
    inDegrees,
)
