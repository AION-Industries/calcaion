package com.aion.calculator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.settings.AppSettings

/**
 * The Settings tab: the hub the fifth tab lands on, named for what it holds.
 *
 * **A tab place, and not a leaf** — so it has no back arrow and claims no system back of its
 * own, exactly as Convert and Geometry stopped doing when the drawer went. `ScreenHeader`
 * without an `onClose` is a title and nothing else, which is the whole of the header a tab
 * screen needs.
 *
 * **Thirteen entries, and nothing else.** The Settings row opens the settings page; the History row
 * opens the history page — the same page the calculator's HISTORY button opens, pushed above
 * whichever screen asked for it; the Programming, Number Theory and Date & Time rows open
 * their tools (Phase 4, D-P4-1: reached from this hub rather than a sixth tab); the Solver,
 * Calculus, Financial and Graphing rows open theirs (Phase 5, D-P5-5, the same arrangement);
 * the Statistics and Probability rows open theirs (Phase 6, D-P6-1, the same arrangement again);
 * the Discrete Mathematics row opens its tool (Phase 7, D-P7-1, the same arrangement once more);
 * and the Variables row opens the variables page, beside History's. The history list itself
 * lives on that page, not here: this hub is a title, a wordmark and thirteen rows over the accent
 * background.
 *
 * **The column scrolls, because thirteen rows do not fit a phone viewport.** Phase 5 took the hub
 * from seven rows to ten, and the unscrollable column that had always fit silently stopped
 * fitting: on the Galaxy A55 Financial was cut by the tab bar and Graphing and Variables sat
 * below the fold with no way to reach them — a live tool with no visible entry. The scroll is
 * the same arrangement every other long screen in the app uses.
 */
@Composable
internal fun MoreScreen(
    settings: AppSettings,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenProgramming: () -> Unit,
    onOpenNumberTheory: () -> Unit,
    onOpenDateTime: () -> Unit,
    onOpenSolver: () -> Unit,
    onOpenCalculus: () -> Unit,
    onOpenFinancial: () -> Unit,
    onOpenGraphing: () -> Unit,
    onOpenStatistics: () -> Unit,
    onOpenProbability: () -> Unit,
    onOpenDiscreteMathematics: () -> Unit,
    onOpenVariables: () -> Unit,
) {
    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        Box(modifier = Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    ScreenHeader(title = MORE_TITLE)
                    AppWordmark(iconSize = MORE_WORDMARK_ICON)
                    MoreEntryRow(label = SETTINGS_LABEL, onClick = onOpenSettings)
                    MoreEntryRow(label = HISTORY_LABEL, onClick = onOpenHistory)
                    MoreEntryRow(label = PROGRAMMING_LABEL, onClick = onOpenProgramming)
                    MoreEntryRow(label = NUMBER_THEORY_LABEL, onClick = onOpenNumberTheory)
                    MoreEntryRow(label = DATE_TIME_LABEL, onClick = onOpenDateTime)
                    MoreEntryRow(label = SOLVER_LABEL, onClick = onOpenSolver)
                    MoreEntryRow(label = CALCULUS_LABEL, onClick = onOpenCalculus)
                    MoreEntryRow(label = FINANCIAL_LABEL, onClick = onOpenFinancial)
                    MoreEntryRow(label = GRAPHING_LABEL, onClick = onOpenGraphing)
                    MoreEntryRow(label = STATISTICS_LABEL, onClick = onOpenStatistics)
                    MoreEntryRow(label = PROBABILITY_LABEL, onClick = onOpenProbability)
                    MoreEntryRow(label = DISCRETE_MATHEMATICS_LABEL, onClick = onOpenDiscreteMathematics)
                    MoreEntryRow(label = VARIABLES_LABEL, onClick = onOpenVariables)
                }
            }
        }
    }
}

/**
 * One hub entry: a label, a trailing chevron, and the press between them.
 *
 * **The row is the touch target** (§4.10's 48dp floor, the same figure the settings rows use) and
 * carries `Role.Tab` because that is what it is in this bar's vocabulary — leaving the hub for a
 * page and returning, with the hub still the lit tab throughout. The chevron is auto-mirrored so
 * it points *into* the app in a right-to-left layout rather than out of it, and it carries no
 * description of its own: the label beside it is the name, stated once.
 */
@Composable
private fun MoreEntryRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_ROW_HEIGHT)
            .clickable(role = Role.Tab) { onClick() }
            .padding(horizontal = AionSpacing.keyGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.drawerItem),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AionTheme.colors.textTertiary,
        )
    }
}

/** The hub's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val MORE_TITLE = "More"

/** The Settings entry's label — the tool's own name. */
private const val SETTINGS_LABEL = "Settings"

/** The History entry's label — the page's own name. */
private const val HISTORY_LABEL = "History"

/** The Programming entry's label — the tool's own name (Phase 4, reached from this hub). */
private const val PROGRAMMING_LABEL = "Programming"

/** The Number Theory entry's label — the tool's own name (Phase 4, reached from this hub). */
private const val NUMBER_THEORY_LABEL = "Number Theory"

/** The Date & Time entry's label — the tool's own name (Phase 4, reached from this hub). */
private const val DATE_TIME_LABEL = "Date & Time"

/** The Solver entry's label — the tool's own name (Phase 5, reached from this hub). */
private const val SOLVER_LABEL = "Solver"

/** The Calculus entry's label — the tool's own name (Phase 5, reached from this hub). */
private const val CALCULUS_LABEL = "Calculus"

/** The Financial entry's label — the tool's own name (Phase 5, reached from this hub). */
private const val FINANCIAL_LABEL = "Financial"

/** The Graphing entry's label — the tool's own name (Phase 5, reached from this hub). */
private const val GRAPHING_LABEL = "Graphing"

/** The Statistics entry's label — the tool's own name (Phase 6, reached from this hub). */
private const val STATISTICS_LABEL = "Statistics"

/** The Probability entry's label — the tool's own name (Phase 6, reached from this hub). */
private const val PROBABILITY_LABEL = "Probability"

/** The Discrete Mathematics entry's label — the tool's own name (Phase 7, reached from this hub). */
private const val DISCRETE_MATHEMATICS_LABEL = "Discrete Mathematics"

/** The Variables entry's label — the page's own name, beside History's (Phase 4). */
private const val VARIABLES_LABEL = "Variables"

/** §4.10's touch floor, the same 48dp `SettingsScreen` and the drawer used before it. */
private val MINIMUM_ROW_HEIGHT = 48.dp

/** The hub lockup's tile size — a header's mark, half again smaller than settings' identity block. */
private val MORE_WORDMARK_ICON = 40.dp
