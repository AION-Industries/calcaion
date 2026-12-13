package com.aion.calculator.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * What a chip press does, as data — because the strip is a shortcut over actions that
 * already exist, and a chip carrying a new action type would be a second source of
 * truth for behaviour the keypad and the action row already own.
 */
internal sealed interface ChipAction {

    /** Pressing the chip presses this key of the scientific block. */
    data class Key(val spec: KeySpec) : ChipAction
}

/** One chip: what it says, what a screen reader calls it, and what its press does. */
internal data class ScientificChip(
    val label: String,
    val contentDescription: String,
    val action: ChipAction,
)

/**
 * The scientific chip strip's contents, in strip order: the two brackets, then nine of
 * the scientific block's most-used keys. The angle toggle and the `f(x)` panel toggle
 * are **not** here — both already live in the display's action row below the monitor,
 * and duplicating them in the strip was the defect this revision removes.
 *
 * **Every chip is the block's own [KeySpec] object**, found in
 * [ScientificKeys.PRIMARY_ROWS] by label at build time rather than rebuilt here — a
 * rebuilt spec with the same caption would be a second key that happens to look like
 * the block's, and the press handler would have two objects to agree about.
 *
 * A pure function so `ScientificChipStripTest` can hold the strip's contents — and the
 * rule that no chip invents an action — without composing anything.
 */
internal fun scientificChips(): List<ScientificChip> {
    val primary = ScientificKeys.PRIMARY_ROWS.flatten()
    fun blockKey(label: String): ScientificChip {
        val spec = primary.first { it.label == label }
        return ScientificChip(spec.label, spec.contentDescription, ChipAction.Key(spec))
    }
    return listOf(
        blockKey("("),
        blockKey(")"),
        blockKey("sin"),
        blockKey("cos"),
        blockKey("tan"),
        blockKey("ln"),
        blockKey("log"),
        blockKey("√"),
        blockKey("x²"),
        blockKey("π"),
        blockKey("e"),
    )
}

/**
 * The strip's height: **52dp**, raised from 40dp at the owner's request — the chips were the
 * smallest press targets on the calculator screen. Still below a key's 72dp floor: a shortcut
 * row, not a keypad, and `LayoutRuleTest`'s budget spends it before the panel is paid.
 */
internal val CHIP_STRIP_HEIGHT = 52.dp

/**
 * The scientific chip strip: a single horizontally divided row of pill shortcuts above
 * the keypad — the brackets first, then the most-used scientific keys, reachable without
 * opening the `f(x)` panel. The angle toggle and the panel toggle themselves live in the
 * display's action row, so neither is duplicated here.
 *
 * **The strip steals height from the keypad's surplus, never from its floor.** It is
 * offered to `CalculatorLayoutSample` as one more unweighted child of the weighted
 * column, so on a tall screen the keys give up a little of their growth and on a short
 * one the display budget — which is derived from the measured block height, strip
 * included — gives up its own. The 302dp keypad floor `LayoutRuleTest` pins is
 * untouched either way.
 *
 * Dispatch is by the chip's [ChipAction] value, never by caption: a renamed chip
 * cannot silently rewire itself to another key.
 */
@Composable
fun ScientificChipStrip(
    onKey: (KeySpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AionTheme.colors
    val shape = RoundedCornerShape(50)
    Row(
        // Matte revision, like the preview: eleven intrinsic-width chips that scroll
        // sideways instead of squeezing into equal weighted cells.
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (chip in scientificChips()) {
            Row(
                modifier = Modifier
                    .heightIn(min = CHIP_STRIP_HEIGHT)
                    .clip(shape)
                    .background(colors.bgRaised, shape)
                    .clickable(indication = null, interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource()) {
                        when (val action = chip.action) {
                            is ChipAction.Key -> onKey(action.spec)
                        }
                    }
                    .semantics(mergeDescendants = true) {
                        contentDescription = chip.contentDescription
                    }
                    .padding(horizontal = AionSpacing.keyGap),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AionTheme.typography.displayText(chip.label, AionTypeScale.drawerItem),
                    style = AionTheme.typography.drawerItem,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
