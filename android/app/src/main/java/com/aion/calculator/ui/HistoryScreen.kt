package com.aion.calculator.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.history.HistoryStore
import com.aion.calculator.settings.AppSettings
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The history page: the calculator's HISTORY button pushed above it, as its own page.
 *
 * **The merged two tables under day-section headings, newest first**, capped by [mergeHistory] at
 * the newest 200 rows across both tables. The cards are ordinary matte cards — raised fill,
 * hairline edge — with managed single-line fonts: the expression at drawer-item size and the
 * result at expression size, so a row is a compact record rather than a second calculator
 * display. Clear confirms before it deletes both tables in the store's one transaction, launched
 * in [clearScope] so a tab switch cannot cancel a clear the dialog already promised.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HistoryScreen(
    settings: AppSettings,
    history: HistoryStore,
    clearScope: CoroutineScope,
    onClose: () -> Unit,
) {
    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        val rows by history.recent().collectAsStateWithLifecycle(initialValue = emptyList())
        val conversions by history.conversions().recent()
            .collectAsStateWithLifecycle(initialValue = emptyList())
        val now = System.currentTimeMillis()
        val entries = mergeHistory(rows, conversions)
        val groups = groupHistoryByDay(entries, now, ZoneId.systemDefault())
        var clearConfirm by remember { mutableStateOf(false) }
        val motion = motionEnabled
        val fadeInSpec: FiniteAnimationSpec<Float> = if (motion) AionMotion.panelFade else snap()
        val fadeOutSpec: FiniteAnimationSpec<Float> = if (motion) AionMotion.panelExit else snap()
        val placementSpec: FiniteAnimationSpec<IntOffset> =
            if (motion) AionMotion.resultEnter else snap()

        Box(modifier = Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    ScreenHeader(title = HISTORY_TITLE, onClose = onClose)
                    HistoryHeading(showClear = entries.isNotEmpty()) { clearConfirm = true }
                    if (entries.isEmpty()) {
                        EmptyHistory()
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
                        ) {
                            groups.forEach { group ->
                                item(key = "group-${group.date}") {
                                    HistoryGroupHeader(group.title)
                                }
                                items(
                                    group.entries,
                                    key = { "${it.at}-${it.expression}-${it.result}-${it.caption}" },
                                ) { row ->
                                    HistoryRowItem(
                                        row,
                                        now,
                                        Modifier.animateItem(
                                            fadeInSpec = fadeInSpec,
                                            placementSpec = placementSpec,
                                            fadeOutSpec = fadeOutSpec,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                if (clearConfirm) {
                    AlertDialog(
                        onDismissRequest = { clearConfirm = false },
                        containerColor = AionTheme.colors.bgRaised,
                        titleContentColor = AionTheme.colors.textPrimary,
                        textContentColor = AionTheme.colors.textSecondary,
                        title = {
                            Text(
                                text = AionTheme.typography.displayText(CLEAR_CONFIRM_TITLE, AionTypeScale.drawerItem),
                                color = AionTheme.colors.textPrimary,
                                style = AionTheme.typography.drawerItem,
                            )
                        },
                        text = {
                            Text(
                                text = AionTheme.typography.displayText(CLEAR_CONFIRM_BODY, AionTypeScale.caption),
                                color = AionTheme.colors.textSecondary,
                                style = AionTheme.typography.caption,
                            )
                        },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    clearScope.launch { history.clearHistory() }
                                    clearConfirm = false
                                },
                                modifier = Modifier.heightIn(min = MINIMUM_ROW_HEIGHT),
                            ) {
                                Text(
                                    text = AionTheme.typography.displayText(CONFIRM_LABEL, AionTypeScale.caption),
                                    color = AionTheme.colors.statusDestructive,
                                    style = AionTheme.typography.caption,
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = { clearConfirm = false },
                                modifier = Modifier.heightIn(min = MINIMUM_ROW_HEIGHT),
                            ) {
                                Text(
                                    text = AionTheme.typography.displayText(CANCEL_LABEL, AionTypeScale.caption),
                                    color = AionTheme.colors.textPrimary,
                                    style = AionTheme.typography.caption,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/** The page's heading row: its name, and Clear when there is anything to clear. */
@Composable
private fun HistoryHeading(showClear: Boolean, onClear: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = AionTheme.typography.displayText(HISTORY_LABEL, AionTypeScale.drawerItem),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            modifier = Modifier.weight(1f),
        )
        if (showClear) {
            TextButton(
                onClick = onClear,
                modifier = Modifier.heightIn(min = MINIMUM_ROW_HEIGHT),
            ) {
                Text(
                    text = AionTheme.typography.displayText(CLEAR_LABEL, AionTypeScale.caption),
                    color = AionTheme.colors.statusDestructive,
                    style = AionTheme.typography.caption,
                )
            }
        }
    }
}

/** One day-section's title: `Today`, `Yesterday`, or a date — [HistoryGroup.title]'s own string. */
@Composable
private fun HistoryGroupHeader(title: String) {
    Text(
        text = AionTheme.typography.displayText(title, AionTypeScale.caption),
        color = AionTheme.colors.textSecondary,
        style = AionTheme.typography.caption,
        modifier = Modifier.padding(top = AionSpacing.keyGap),
    )
}

/**
 * One history row: an ordinary opaque matte card with managed single-line fonts — the expression
 * at drawer-item size, the result at expression size, the time-and-tool caption at caption size —
 * on the accent background, with no glass anywhere.
 */
@Composable
private fun HistoryRowItem(row: HistoryEntry, now: Long, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AionShapes.key))
            .background(AionTheme.colors.bgRaised)
            .border(AionShapes.matteHairline, AionTheme.colors.bgMatteHairline, RoundedCornerShape(AionShapes.key))
            .padding(
                horizontal = AionSpacing.keyGap,
                vertical = AionSpacing.keyGap,
            ),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(row.expression, AionTypeScale.drawerItem),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = AionTheme.typography.displayText(row.result, AionTypeScale.expression),
                color = AionTheme.colors.textPrimary,
                style = AionTheme.typography.expression,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = AionTheme.typography.displayText(
                    "${historyTimeLabel(row.at, now)} · ${row.caption}",
                    AionTypeScale.caption,
                ),
                color = AionTheme.colors.textTertiary,
                style = AionTheme.typography.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** The list with nothing in it: a sentence that is true rather than a shrug. */
@Composable
private fun EmptyHistory() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = EMPTY_TEXT_WIDTH)
            .padding(top = AionSpacing.sectionGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(EMPTY_TITLE, AionTypeScale.drawerItem),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.drawerItem,
            textAlign = TextAlign.Center,
        )
        Text(
            text = AionTheme.typography.displayText(EMPTY_BODY, AionTypeScale.caption),
            color = AionTheme.colors.textTertiary,
            style = AionTheme.typography.caption,
            textAlign = TextAlign.Center,
        )
    }
}

/** The page's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val HISTORY_TITLE = "History"

/** The history section's heading. */
private const val HISTORY_LABEL = "History"

/** The clear action's label, on the heading row and in the dialog's confirm button alike. */
private const val CLEAR_LABEL = "Clear history"

/** The heading row's dialog: the question the confirm answers. */
private const val CLEAR_CONFIRM_TITLE = "Clear all history?"

/** See [CLEAR_CONFIRM_TITLE]. Two tables are named because both are what the clear deletes. */
private const val CLEAR_CONFIRM_BODY =
    "Every calculation and conversion in your history will be deleted. This cannot be undone."

/** The dialog confirm's label — the deletion's own verb, short enough for a button. */
private const val CONFIRM_LABEL = "Clear"

/** The dialog dismiss's label. */
private const val CANCEL_LABEL = "Cancel"

/** See [EmptyHistory]. A `Dp` inline value class, so a `val` and not a `const val`. */
private val EMPTY_TEXT_WIDTH = 280.dp

/** See [EmptyHistory]. Two named strings, because a `displayText` call reads better with a name in it. */
private const val EMPTY_TITLE = "Nothing here yet"

/** See [EmptyHistory]. */
private const val EMPTY_BODY = "Every calculation you commit with = is recorded here, newest first."

/** §4.10's touch floor, the same 48dp `SettingsScreen` uses. */
private val MINIMUM_ROW_HEIGHT = 48.dp
