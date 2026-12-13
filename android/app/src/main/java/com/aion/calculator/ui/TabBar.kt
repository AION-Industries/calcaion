package com.aion.calculator.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Pentagon
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.glass.GlassStyle
import com.aion.calculator.designsystem.glass.GlassSurface
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.navigation.AppTab

/**
 * The floating capsule tab bar: five tabs in a glass pill at the foot of the screen.
 *
 * ## A bar in the layout, not over the content
 *
 * **The bar sits below the `NavHost` in `MainActivity`'s column rather than floating over it**, and
 * that placement is a ruling rather than a convenience. The calculator's keypad is a height-budgeted
 * block whose last row must stay reachable — `LayoutRuleTest` and the sample's own bottom-inset
 * compensation exist because a bar drawn *over* content put three keys under the system navigation
 * bar once already. A bar in the layout shrinks every screen's height by its own and covers nothing;
 * a bar over it would cover the bottom key row on the calculator, which is the one screen where
 * "covered" means "untappable". It still reads as floating — a capsule with screen-edge margins on
 * the theme's own base — because what reads as floating is the margin and the radius, not the overlap.
 *
 * ## What lights, and what the wash is tested against
 *
 * **[selected] is [com.aion.calculator.navigation.tabForRoute]'s answer, handed in by the caller** —
 * never a second copy of "where the user is" kept beside the graph, which is the stale-highlight
 * defect `currentToolFor`'s KDoc records and the reason the mapping is a pure function of a route
 * string. **The active pill is `accentWash` — accent at 14% — and the lit tab's label and icon are
 * `accentText`**, the ink variant Task 1 holds at 4.5:1 on that very wash in both themes for all
 * four duos. Colour 1 itself would fail that bar in dark Volt (measured ~2:1 in Task 1), so the pill
 * and its ink are one tested pair, not a wash with whatever colour happened to be nearby. An unlit
 * tab is `textTertiary` — present, quiet, and carrying no contrast claim beyond legibility.
 *
 * ## Hidden while a sheet is up
 *
 * **[visible] is the hook the numeric sheets use**: while Convert's or Geometry's keypad sheet is
 * open the bar leaves with it, because a tab bar floating beside a modal sheet is a second answer to
 * "what can I press right now". The sheet-state plumbing lands with the pill keypads that own those
 * sheets; until then the bar is simply always visible, and the parameter is the seam they consume.
 * Under reduced motion the leave is a swap rather than a fade, like every other transition here.
 */
@Composable
internal fun AppTabBar(
    selected: AppTab?,
    onSelect: (AppTab) -> Unit,
    visible: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val motion = motionEnabled
    AnimatedVisibility(
        visible = visible,
        enter = if (motion) fadeIn(AionMotion.panelFade) else androidx.compose.animation.EnterTransition.None,
        exit = if (motion) fadeOut(AionMotion.panelExit) else androidx.compose.animation.ExitTransition.None,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = AionSpacing.screenH, vertical = AionSpacing.keyGap),
        ) {
            GlassSurface(
                style = GlassStyle.TRANSLUCENT,
                shape = RoundedCornerShape(TAB_BAR_RADIUS),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AionSpacing.keyGap, vertical = AionSpacing.keyGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppTab.entries.forEach { tab ->
                        TabItem(
                            tab = tab,
                            selected = tab == selected,
                            onClick = { onSelect(tab) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * One tab: its glyph, its name, and the accent pill behind both when lit.
 *
 * **The pill is a `Box` wash behind the column rather than a background on it**, ahead of the
 * `clickable` for the same reason the drawer's rows washed ahead of theirs: the wash underlies the
 * padding, so the lit tab reads as a capsule the whole height of the bar rather than a highlight
 * that stops at the label. `Role.Tab` and the "Current" state description are the drawer's own
 * semantics, kept — a screen reader stopping on the bar hears five tabs and which one it is on.
 */
@Composable
private fun TabItem(tab: AppTab, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val ink = if (selected) AionTheme.colors.accentText else AionTheme.colors.textTertiary
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(TAB_BAR_RADIUS))
            .then(
                if (selected) {
                    Modifier.background(AionTheme.colors.accentWash)
                } else {
                    Modifier
                },
            )
            .clickable(role = Role.Tab) { onClick() }
            .semantics {
                if (selected) {
                    stateDescription = CURRENT_NOTE
                }
            }
            .heightIn(min = MINIMUM_TAB_HEIGHT)
            .padding(vertical = AionSpacing.keyGap),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap / 2),
        ) {
            Icon(
                imageVector = tab.glyph,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(TAB_ICON_SIZE),
            )
            Text(
                text = AionTheme.typography.displayText(tab.label, AionTypeScale.caption),
                color = ink,
                style = AionTheme.typography.caption,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The bar's corner radius — the preview's 34px capsule, and a named value beside its only user. */
private val TAB_BAR_RADIUS = 34.dp

/** The glyph size every tab icon draws at; the label beneath it is `caption`, so the pair is one rhythm. */
private val TAB_ICON_SIZE = 24.dp

/** §4.10's floor: a tab is a touch target, so no smaller than any other control in the app. */
private val MINIMUM_TAB_HEIGHT = 48.dp

/** What the lit tab announces, and the drawer's own word for the same state. */
private const val CURRENT_NOTE = "Current"

/** The glyph a tab draws. Exhaustive over [AppTab]: a sixth tab cannot arrive without one. */
private val AppTab.glyph: ImageVector
    get() = when (this) {
        AppTab.CALCULATOR -> Icons.Filled.Calculate
        AppTab.CONVERT -> Icons.Filled.SwapHoriz
        AppTab.MATRIX -> Icons.Filled.GridOn
        AppTab.GEOMETRY -> Icons.Filled.Pentagon
        // **Three dots and not the gear, at the owner's request**: this tab is the hub of the
        // remaining tools, not the settings screen (which is one row inside it), and a gear
        // announced "settings" for a destination that holds fifteen other tools behind
        // `MoreHoriz`'s own name — the overflow glyph every Android user already reads as "more".
        AppTab.MORE -> Icons.Filled.MoreHoriz
    }

/** The name a tab carries under its glyph — the bar's own words, one per tab. */
private val AppTab.label: String
    get() = when (this) {
        AppTab.CALCULATOR -> "Calculator"
        AppTab.CONVERT -> "Convert"
        AppTab.MATRIX -> "Matrix"
        AppTab.GEOMETRY -> "Geometry"
        AppTab.MORE -> "More"
    }
