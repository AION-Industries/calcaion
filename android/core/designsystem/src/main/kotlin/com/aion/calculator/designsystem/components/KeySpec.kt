package com.aion.calculator.designsystem.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionSpacing
import kotlinx.coroutines.delay

/**
 * One key, as four values and nothing else: what it says, what a screen reader calls it, what it does
 * and how wide it is.
 *
 * **A data class rather than a composable that draws, and that is the whole point of the file.** A
 * key composed in place is a caption, a role and a description no JVM test can reach, because reading
 * one would need a composition and this module may not add `ui-test` or Robolectric. As four values a
 * key is readable from a plain JUnit test, which is what lets `LayoutSampleTest` hold the phase-1
 * spec's *shapes* — four rows of four, five rows of four, a `0` that spans two columns, no
 * backspace — rather than holding a comment about them.
 *
 * **The `init` block guards the structural half and deliberately not the design half.** A blank label,
 * a blank description and a span below one are typos that would otherwise reach a screen as an
 * invisible or unnameable control, and refusing them at construction puts the failure on the line that
 * made it. The rule that a description must not *be* the label is **not** enforced here, because that
 * one is a decision about §4.10 rather than a structural impossibility: a test holding it over the
 * whole inventory is what catches a key written as `contentDescription = label`, and a guard in the
 * class would leave that test asserting the guard rather than the inventory.
 */
data class KeySpec(
    val label: String,
    val contentDescription: String,
    val role: KeyRole,
    val columns: Int = 1,
) {
    init {
        require(label.isNotBlank()) { "a key with a blank label is an empty rectangle" }
        require(contentDescription.isNotBlank()) {
            "the key '$label' has no contentDescription; §4.10 requires the action, not the glyph"
        }
        require(columns >= 1) {
            "the key '$label' spans $columns columns, and a key spans at least one"
        }
    }
}

/**
 * A block of keys, as rows.
 *
 * A typealias rather than a class because the two blocks differ in what they *mean* and not in what
 * they are, and a second nominal type would buy a compile error for a mistake the data cannot make. It
 * is here so the two tables below have one shape and every consumer reads them as rows of keys rather
 * than as nested lists.
 */
typealias KeyRows = List<List<KeySpec>>

/**
 * Every column one of a block's rows divides its width between, so a row that is not four wide is a
 * defect rather than a layout that happens to look right.
 *
 * **The keypad's `0` spans two columns and its row still sums to four**, which is the case this exists
 * for: a check on the row's *length* would call that row short, and the sum is the figure that says
 * the row is full. It returns the sum rather than a boolean so a failure message can name it.
 */
internal fun rowWeight(row: List<KeySpec>): Int = row.sumOf { it.columns }

/**
 * The toggled state [key] announces, or `null` when it announces none because it is not a toggle.
 *
 * **This is the whole of `2nd`'s announced state, and it is a function rather than a constant because
 * the state lives in two parameters and the answer is not in either of them.** [shift] is the key the
 * caller names as the shift key — `null` for a block with no `2nd`, which is the keypad's own case —
 * and [shiftActive] is whether it is latched. **Comparison is by value and never by `label == "2nd"`**,
 * which is §4.8's whole rule about dispatch and the reason [ScientificKeys.SHIFT_KEY] is a `KeySpec`
 * rather than a string constant.
 *
 * **`null` for everything else is the answer that matters, and it is not a default.** A block of keys
 * with no shift key passes `shift = null` and every key in it reads `null`; a block with one passes
 * [ScientificKeys.SHIFT_KEY] and every key but that one still reads `null`. **A screen reader that
 * announces a `7` as a switch off, or a `=` as a switch on, is worse than one that announces nothing**,
 * so the absence is modelled rather than defaulted: `ToggleableState.Off` is a positive claim about a
 * control with two positions, and only one control in this project has them.
 *
 * **Deliberately *not* a mirror of [KeyState].** The visible half of the same fact is
 * `SELECTED`/`IDLE`, and those two map onto `On`/`Off` without loss — but [KeyState] also models
 * `DISABLED`, and a disabled key is not a toggle that happens to be off, it is a control that cannot
 * be operated at all. **A key being pressed is a third thing that fits neither type**, which is the
 * reason this takes [shiftActive] and not a `KeyState`: the announced state answers a yes/no question
 * about one key, and nothing about how that key looks at this instant.
 */
internal fun toggleStateFor(
    key: KeySpec,
    shift: KeySpec?,
    shiftActive: Boolean,
): ToggleableState? = when {
    key != shift -> null
    shiftActive -> ToggleableState.On
    else -> ToggleableState.Off
}

/**
 * A block of keys, four columns wide, with each key's height held at the token's floor.
 *
 * **The row is a `Row` and the key is in a `Box`, which is how a key gets a weight.**
 * `CalculatorKey` takes its height from `AionSpacing.keyHeight` as a *floor* and its width entirely
 * from the caller, so a `CalculatorKey` placed directly in a `Row` would be weighted as a unit and
 * every key in the row would take the same width. The `Box` carries the weight and the key fills it.
 *
 * **A key does not grow, and the reason is arithmetic rather than taste.** This file first put
 * `fillMaxHeight()` on the cell and `fillMaxSize()` on the key, so a key's height was its
 * parent's rather than the token's, and an unweighted block handed its **first row** the whole
 * remaining column: four keys became several hundred dp tall and three rows plus the entire
 * keypad went off the bottom of the screen. **The first render of this screen is what proved**
 * **it.** A key is `AionSpacing.keyHeight`, which §5.4 calls a *floor* — a floor permits a
 * taller key without asking one to consume the leftover space, and the leftover belongs to
 * whichever section is given `weight(1f)`.
 *
 * ## `2nd`'s persistent indicator, and what it is
 *
 * **[shift] and [shiftActive] are phase-1 §4.6's "a small persistent indicator when active", and the
 * indicator is [KeyState.SELECTED].** The choice is recorded rather than invented: `SELECTED` already
 * carries two non-colour cues this module draws — the border from a hairline to 2dp and the top
 * highlight to full white — so §4.9's "never colour alone" is satisfied by a component that is already
 * built and already pinned by `KeyRoleTest`, rather than by a dot, a caption or a tint added here.
 * Each of those three would have been a *new* signal for a state `KeyState` already models, and one
 * of them would have been colour alone.
 *
 * ## What was still missing, and what closed it
 *
 * **A screen reader used to announce the `2nd` key without a toggled state.** It said "toggle second
 * functions" and nothing about whether it was on right now, so the visible indicator and the announced
 * one did not agree. **Three implementers declined this as needing an app type or `ui-test`, and both
 * reasons were wrong.** What it actually needed was already in this file: [shift] says *which* key is
 * the shift key and [shiftActive] says whether it is on, and both were parameters of this function
 * before this gap had an owner. No app type, no signature change on the tables, no new dependency.
 *
 * **So [toggleStateFor] is the fix, and it is a pure function, which is why it is testable at all.**
 * It answers the only question a JVM test can reach — *which* key is a toggle and *what* does it
 * announce — and [KeyBlock] feeds its answer to both the resting state and
 * [CalculatorKey.toggleableState], so the drawn indicator and the announced one are computed from one
 * value and cannot drift apart. **That is why `toggleStateFor` is not inlined at the call site**: two
 * expressions over the same two flags would agree today and could be edited apart tomorrow, and a
 * screen reader disagreeing with the pixels is the defect this paragraph exists.
 *
 * **One key is a toggle and the rest are not, and the restriction is deliberate in both directions.**
 * Marking all of them would be a screen reader narrating positions that no control has. **The mirror
 * image is refused too, and this is the half the first cut of the fix was going to get wrong:**
 * [KeyState] is *not* mirrored wholesale, because `SELECTED`/`IDLE` are the two ends of one fact while
 * a press is not a position at all — there is no `ToggleableState` for "being pressed", and
 * announcing `Off` to a `=` under a finger would report a state the key is not in.
 *
 * **What remains unverified, stated plainly rather than implied.** No module here can read a semantics
 * tree, so nothing in this repository can confirm that a screen reader hears "on" for a latched `2nd`.
 * The two halves are split along that line and neither is dressed up as the other: [toggleStateFor] is
 * pinned by a JVM test over every key in both blocks, and the *placement* — `Role.Switch` and
 * `toggleableState` set inside [CalculatorKey]'s own `semantics` block, where the description is, and
 * not on an ancestor modifier that would put them on a different semantics node — is held by reading
 * that file's source. **A source-reading test proves the source says so. It does not prove a device
 * hears it, and it is not claimed to.**
 *
 * [onKey] hands back the [KeySpec] rather than a label, so a caller's dispatch is on identity and
 * never on a string. That is the WinForms failure §4.8 records: the old calculator dispatched on
 * `btn.Text` and every theme pass that rewrote a caption broke it. The sample has no state and
 * dispatches nothing, so the default is an empty lambda — a caller that forgets to pass one gets keys
 * that do nothing, which is visibly inert, rather than keys that crash.
 *
 * ## The `columns` parameter this lost, and the `emptyCellsIn` it lost with it
 *
 * **`KeyBlock` used to take a declared grid width and pad every short row out to it with empty
 * cells at the trailing end.** The `f(x)` panel was the one caller and the panel's first row was
 * `2nd` `(` `)` beside an empty cell: weighted by `key.columns`, three one-column cells divide a
 * four-column row three ways and each renders a third wider than every key beneath it, so `Task 5`
 * settled the shape by padding rather than by spanning. **Both are gone, and the reason is a key.**
 * `10ˣ` fills that cell — the panel's fourth row of brackets grew the third key the grid was
 * missing — **so every row of the base layer and of the second layer is four wide and the padding
 * pass had nothing to do in either.**
 *
 * **A parameter with nothing to do is the shape `LayoutRuleTest` calls built and does nothing, and
 * the helper beside it is worse: it was a way for a caller to paper over a short row rather than a
 * way to draw one.** The guard that mattered is still here and is stronger than the padding was:
 * **every row of every block in this module must divide its width into exactly four**, which
 * `LayoutSampleTest`, `KeypadTablesTest` and `KeypadTest` each assert over their own tables and
 * `KeyGridPopupTest` asserts over the panel. **A short row is now a failing test rather than a hole
 * at the trailing end**, which is the better of the two shapes and the one this task settles on.
 */
@Composable
internal fun KeyBlock(
    rows: KeyRows,
    modifier: Modifier = Modifier,
    growRows: Boolean = false,
    shift: KeySpec? = null,
    shiftActive: Boolean = false,
    staggerEntrance: Boolean = false,
    onKey: (KeySpec) -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        for ((rowIndex, row) in rows.withIndex()) {
            Row(
                // **A row either shares a bounded height or is exactly the token, and which one is the
                // caller's choice.** `growRows` is what tells the two apart, and it is the whole
                // difference between a keypad whose keys grow with the screen and one whose keys are
                // 58dp. Without it an unbounded block hands its *first* row the entire remaining column,
                // which is what four several-hundred-dp keys and an off-screen keypad were.
                //
                // **`staggerEntrance` goes last, after the weight and the height,** so the cascade's
                // layer rides the row the layout already placed and moves nothing the measure
                // computed — the entrance is a draw-phase event on a row whose bounds the column
                // has already settled, which is what keeps a rising row from pushing the rows
                // under it around while it arrives.
                modifier = (if (growRows) {
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                } else {
                    Modifier
                        .fillMaxWidth()
                        .height(AionSpacing.keyHeight)
                }).staggeredRowEntrance(rowIndex, staggerEntrance),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                for (key in row) {
                    // The cell is the key's width via its weight and the row's height via the fill; the
                    // key then fills the cell in both axes. **Both halves are load-bearing** and they
                    // were once one line: dropping the width half made every key a sliver as wide as its
                    // own label, and dropping the height half made the first row eat the column.
                    //
                    // **One answer, read twice: what this key announces and how it looks.** `toggle` is
                    // computed above the draw and drives both `state` and `toggleableState`, so the
                    // coral 2dp border a user can see and the "on" a screen reader speaks are the same
                    // decision. Writing `if (key == shift && shiftActive)` twice is how those two
                    // would agree today and be edited apart tomorrow — see `toggleStateFor`.
                    val toggle = toggleStateFor(key, shift, shiftActive)
                    Box(
                        modifier = Modifier
                            .weight(key.columns.toFloat())
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CalculatorKey(
                            label = key.label,
                            contentDescription = key.contentDescription,
                            role = key.role,
                            // Matte revision, like the preview: a one-column key is a circle —
                            // the row's height with a 1:1 ratio, centred in its cell (the cell is
                            // wider than tall once rows grow, so the old fill made tall pills).
                            // A wide key (the two-column `0`) stays a stadium pill.
                            modifier = if (key.columns == 1) {
                                Modifier.fillMaxHeight().aspectRatio(1f)
                            } else {
                                Modifier.fillMaxSize()
                            },
                            state = if (toggle == ToggleableState.On) {
                                KeyState.SELECTED
                            } else {
                                KeyState.IDLE
                            },
                            // **Only the shift key gets one; every other key here announces no toggle
                            // state at all.** See `CalculatorKey`'s KDoc for why `null` rather than
                            // `Off`, and `toggleStateFor` for why this is not a mirror of `state`.
                            toggleableState = toggle,
                            onClick = { onKey(key) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * How far a keypad row rises on its entrance: **14dp**.
 *
 * A named measurement in this file rather than a literal in the layer below, for the reason
 * `ConverterScreenTest` records against `AION_SWAP_TRAVEL`: a distance written inline cannot be
 * pinned, and a travel of zero would turn the cascade into a fade that reads as nothing
 * happening. 14dp is inside the one-third-of-screen travel the motion rules allow an entrance
 * and large enough to see against a 58dp row.
 */
internal val ROW_ENTRANCE_RISE = 14.dp

/**
 * One row's share of the keypad cascade, as a modifier: **fade in while rising 14dp, delayed by
 * its place in the block.**
 *
 * ## Opt-in per block, and the `f(x)` panel is the refusal
 *
 * [KeyBlock] defaults this off and the layout sample turns it on for the keypad alone. The panel
 * in `KeyGridPopup` opens and closes at the speed of a toggle the user is working through —
 * keys appearing row by row behind a 180–380ms cascade would be keys a fast typist cannot see
 * to press, and a panel that is *reopened* mid-work is not an entrance anyone is watching. The
 * keypad, by contrast, is composed once per screen, which is the one place a cascade is read
 * as choreography rather than as lag.
 *
 * **The delay is [AionMotion.STAGGER_STEP_MILLIS] a row**, so the whole entrance is that step
 * times the rows behind the first, plus [AionMotion.panelEnter] — 380ms on the five-row
 * keypad, pinned in `AionMotionTest` against the row count itself.
 *
 * ## Reduced motion snaps the row in, and the delay with it
 *
 * With animations off the effect returns the row untouched after snapping its progress to one:
 * the row is simply *there*, on the first frame, with no 45ms-a-row wait for a state that was
 * never going to move. A delay kept under reduced motion would be a slower `snap()`, which is
 * still an animation — the same rule `rememberPressFraction` states for the press.
 *
 * ## What this cannot prove
 *
 * That a device renders the cascade smoothly, or that the rows' layers composite below the
 * panel's own. The claim here is the wiring — one `Animatable` per row, one token, one gate —
 * and the rendering is the device sign-off every batch in this project still owes.
 */
@Composable
private fun Modifier.staggeredRowEntrance(index: Int, enabled: Boolean): Modifier {
    if (!enabled) return this
    val motion = motionEnabled
    val risePx = with(LocalDensity.current) { ROW_ENTRANCE_RISE.toPx() }
    val progress = remember(index) { Animatable(0f) }
    LaunchedEffect(index) {
        if (motion) {
            delay(index * AionMotion.STAGGER_STEP_MILLIS.toLong())
            progress.animateTo(1f, AionMotion.panelEnter)
        } else {
            progress.snapTo(1f)
        }
    }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * risePx
    }
}
