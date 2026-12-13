package com.aion.calculator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.update.ReleaseInfo
import com.aion.calculator.update.SnoozeKind
import com.aion.calculator.update.UpdateController
import com.aion.calculator.update.UpdateUiState
import com.aion.calculator.update.userText
import kotlinx.coroutines.launch

/**
 * The update dialog: the surface the [UpdateController]'s visible states draw themselves on.
 *
 * ## When it renders nothing — and the `Failed` ruling
 *
 * **This composable renders only for `Available`, `Snoozing`, `Downloading`, `NeedsPermission`
 * and the one `Failed` that came from a download.** The last of those needs its rule stated
 * plainly, because the state alone cannot carry it: `Failed` is entered both by a manual check
 * that could not complete and by a download/veriﬁcation that failed, and only the second belongs
 * in a dialog. A manual-check failure is already answered where the question was asked — the
 * About section's status line speaks it through the same `userText` — so dialoguing it too
 * would surface one failure twice, the second time as an interruption over whatever the user
 * opened next. The distinguishing fact is the held release: a download can only fail with a
 * release to download, and the controller clears any held release on a check failure while
 * retaining it on a download failure. So the rule here is exactly that fact read back — `Failed`
 * renders **only while `availableRelease != null`** — and `Idle`, `Checking` and `UpToDate`
 * render nothing here at all, because those states are the About line's to speak.
 *
 * ## Why the buttons are full-width rows, and not dialog button slots
 *
 * **The existing dialogs in this module use `AlertDialog`'s confirm/dismiss slots, and this one
 * cannot, because its actions are not a pair**: the offer has two (download, later), the snooze
 * choices have four, and the permission refusal has two of a different kind again. A column of
 * full-width rows — the `VariablesScreen` save/clear pattern, `Role.Button`, the 48dp floor,
 * each row naming itself to a screen reader — carries all three shapes with one control, and
 * keeps the touch floor a row height rather than a slot's discretion. The primary row of each
 * pair is the accent pill; the rest are the neutral matte pill, so the hierarchy reads before
 * the words do.
 *
 * ## Why `Downloading` cannot be waved away, and everything else can
 *
 * **Back-press and outside taps dismiss into [UpdateController.dismiss] — no snooze written,
 * the release retained — for every state but `Downloading`**, where the dismiss request is
 * deliberately a no-op. A download in flight has no cancel path in the controller (the briefed
 * surface has none, and inventing cancellation mid-stream is a transport feature, not a dialog
 * one), so a dialog that vanished under it would strand the user with no surface reporting
 * progress and a state still claiming to download. Refusing the dismiss keeps the one honest
 * surface on screen until the download resolves into `Idle`, `NeedsPermission`-free `Failed`,
 * or the system installer.
 *
 * ## What is drawn, and in what voice
 *
 * **Every line goes through `displayText` at an `AionTypeScale` style and every colour comes
 * from `AionTheme`** — the project rules, held by `TextFaceWiringTest` for the texts. The
 * release body is plain text (never markup: the notes are the publisher's words, and rendering
 * them as HTML would execute formatting the app did not choose) in a bounded scrollable column,
 * because notes are unbounded and a dialog is not. The downloading line shows a percent only
 * when the transport reported a length; otherwise it is the indeterminate sentence alone,
 * because a percentage invented from an unknown length would be a precise-looking lie about
 * progress nobody measured.
 */
@Composable
internal fun UpdateDialog(controller: UpdateController) {
    // **Read before the early return, on purpose.** Both are hooks; calling them after a
    // conditional return would make this composable's slot order depend on the state it was
    // entered with, for no benefit — the context and scope are needed by whichever branch
    // renders, and neither costs anything when nothing renders.
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val state = controller.state
    val release = controller.availableRelease
    // **The ruling, in one boolean (see the class KDoc): a check failure holds no release and
    // stays dialog-silent; a download failure holds its release and shows here.**
    val failedFromDownload = state == UpdateUiState.Failed && release != null
    if (
        state != UpdateUiState.Available &&
        state != UpdateUiState.Snoozing &&
        state != UpdateUiState.Downloading &&
        state != UpdateUiState.NeedsPermission &&
        !failedFromDownload
    ) {
        return
    }

    Dialog(
        onDismissRequest = {
            if (state != UpdateUiState.Downloading) {
                controller.dismiss()
            }
        },
    ) {
        SurfaceCard {
            Column(
                modifier = Modifier.padding(AionSpacing.sectionGap),
                verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                when (state) {
                    UpdateUiState.Available -> release?.let { held ->
                        UpdateAvailableContent(
                            release = held,
                            onDownload = { scope.launch { controller.downloadAndInstall(context) } },
                            onLater = { controller.showSnoozeOptions() },
                        )
                    }

                    UpdateUiState.Snoozing -> {
                        Text(
                            text = AionTheme.typography.displayText(SNOOZE_TITLE, AionTypeScale.drawerItem),
                            color = AionTheme.colors.textPrimary,
                            style = AionTheme.typography.drawerItem,
                        )
                        UpdateButtonRow(SNOOZE_ONE_DAY_LABEL, primary = false) {
                            controller.snooze(SnoozeKind.ONE_DAY, System.currentTimeMillis())
                        }
                        UpdateButtonRow(SNOOZE_THREE_DAYS_LABEL, primary = false) {
                            controller.snooze(SnoozeKind.THREE_DAYS, System.currentTimeMillis())
                        }
                        UpdateButtonRow(SNOOZE_ONE_WEEK_LABEL, primary = false) {
                            controller.snooze(SnoozeKind.ONE_WEEK, System.currentTimeMillis())
                        }
                        UpdateButtonRow(SNOOZE_NEXT_UPDATE_LABEL, primary = false) {
                            controller.snooze(SnoozeKind.NEXT_UPDATE, System.currentTimeMillis())
                        }
                    }

                    UpdateUiState.Downloading -> {
                        val downloadingText = controller.downloadProgress?.let { progress ->
                            "Downloading… ${(progress * 100).toInt().coerceIn(0, 100)}%"
                        } ?: DOWNLOADING_LABEL
                        Text(
                            text = AionTheme.typography.displayText(downloadingText, AionTypeScale.drawerItem),
                            color = AionTheme.colors.textPrimary,
                            style = AionTheme.typography.drawerItem,
                        )
                    }

                    UpdateUiState.NeedsPermission -> {
                        Text(
                            text = AionTheme.typography.displayText(PERMISSION_TITLE, AionTypeScale.drawerItem),
                            color = AionTheme.colors.textPrimary,
                            style = AionTheme.typography.drawerItem,
                        )
                        Text(
                            text = AionTheme.typography.displayText(PERMISSION_BODY, AionTypeScale.caption),
                            color = AionTheme.colors.textSecondary,
                            style = AionTheme.typography.caption,
                        )
                        UpdateButtonRow(OPEN_SETTINGS_LABEL, primary = true) {
                            controller.openUnknownSourcesSettings(context)
                        }
                        UpdateButtonRow(CLOSE_LABEL, primary = false) { controller.dismiss() }
                    }

                    UpdateUiState.Failed -> {
                        Text(
                            text = AionTheme.typography.displayText(FAILED_TITLE, AionTypeScale.drawerItem),
                            color = AionTheme.colors.textPrimary,
                            style = AionTheme.typography.drawerItem,
                        )
                        controller.failure?.let { reason ->
                            Text(
                                text = AionTheme.typography.displayText(reason.userText(), AionTypeScale.caption),
                                color = AionTheme.colors.textSecondary,
                                style = AionTheme.typography.caption,
                            )
                        }
                        UpdateButtonRow(CLOSE_LABEL, primary = false) { controller.dismiss() }
                    }

                }
            }
        }
    }
}

/**
 * The offer: its title, its version, its notes, and the two answers to it.
 *
 * **The body is bounded and scrollable because release notes are the publisher's to lengthen
 * without limit**, and an unbounded column would push the actions off a small screen — the
 * dialog's own height is the bound, and inside it the notes scroll rather than the buttons
 * leaving. An empty body draws nothing at all (the column's spacing would otherwise leave a
 * blank gap where text was refused): a release with no notes is still the release, and its
 * button row is the next thing the eye needs.
 */
@Composable
private fun UpdateAvailableContent(release: ReleaseInfo, onDownload: () -> Unit, onLater: () -> Unit) {
    Text(
        text = AionTheme.typography.displayText(UPDATE_AVAILABLE_TITLE, AionTypeScale.drawerItem),
        color = AionTheme.colors.textPrimary,
        style = AionTheme.typography.drawerItem,
    )
    Text(
        text = AionTheme.typography.displayText("v${release.version}", AionTypeScale.drawerItem),
        color = AionTheme.colors.textSecondary,
        style = AionTheme.typography.drawerItem,
    )
    if (release.body.isNotEmpty()) {
        Text(
            text = AionTheme.typography.displayText(release.body, AionTypeScale.drawerItem),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.drawerItem,
            modifier = Modifier
                .heightIn(max = UPDATE_BODY_MAX_HEIGHT)
                .verticalScroll(rememberScrollState()),
        )
    }
    UpdateButtonRow(DOWNLOAD_LABEL, primary = true, onClick = onDownload)
    UpdateButtonRow(LATER_LABEL, primary = false, onClick = onLater)
}

/**
 * One full-width action row: the accent pill for the primary answer, the neutral matte pill
 * for the rest.
 *
 * **A `Box` row at the 48dp floor with `Role.Button` and its own label in its semantics** —
 * the `VariablesScreen` save/clear pattern, taken because it is the pattern this module's
 * full-width actions already use, so a screen reader announces this dialog's buttons exactly
 * as it announces the variables screen's. The label is repeated as the content description
 * rather than left to the inner text's merging, because the row — not the glyph run inside
 * it — is the button node, and it is the row that must name itself.
 */
@Composable
private fun UpdateButtonRow(label: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_TARGET_HEIGHT)
            .clip(RoundedCornerShape(AionShapes.pill))
            .background(if (primary) AionTheme.colors.accentPrimary else AionTheme.colors.bgMatte)
            .then(
                if (primary) {
                    Modifier
                } else {
                    Modifier.border(
                        AionShapes.matteHairline,
                        AionTheme.colors.bgMatteHairline,
                        RoundedCornerShape(AionShapes.pill),
                    )
                },
            )
            .clickable(role = Role.Button) { onClick() }
            .semantics { contentDescription = label }
            .padding(horizontal = AionSpacing.screenH),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = AionTheme.typography.displayText(label, AionTypeScale.drawerItem),
            style = AionTheme.typography.drawerItem,
            color = if (primary) AionTheme.colors.textOnAccent else AionTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The raised card the dialog draws on: `bgRaised` under the `key` radius, the same surface the
 * module's other dialogs (`AlertDialog` containers in `HistoryScreen`/`VariablesScreen`) use,
 * so this dialog reads as a sibling rather than a second implementation of "raised panel".
 *
 * **A `Surface` would do, and a plain `Column` in a coloured `Box` would do — the card is
 * spelled out here because the shape and fill are the dialog's identity**, and a reader who
 * wants the other dialogs' surface should find it in one named place rather than reconstruct
 * it from three call sites.
 */
@Composable
private fun SurfaceCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(AionShapes.key))
            .background(AionTheme.colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                AionTheme.colors.bgMatteHairline,
                RoundedCornerShape(AionShapes.key),
            ),
    ) {
        content()
    }
}

/** §4.10's touch floor, the same 48dp every other row in this module uses. A `val`: `Dp` is inline. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/**
 * The release notes' scroll bound: tall enough to read a short note without scrolling, short
 * enough that the actions stay on a small screen beneath a long one. A `val`: `Dp` is inline.
 */
private val UPDATE_BODY_MAX_HEIGHT = 240.dp

/** The offer's title. */
private const val UPDATE_AVAILABLE_TITLE = "Update available"

/** The offer's primary action — the verb phrase, because a download and an install both follow. */
private const val DOWNLOAD_LABEL = "Download and install"

/** The offer's secondary action: not refused, postponed — the snooze choices open from here. */
private const val LATER_LABEL = "Later"

/** The snooze list's heading: the choice being made, named before its four spans. */
private const val SNOOZE_TITLE = "Remind me later"

/** The four spans a snooze may pick, in the order the dialog lists them. */
private const val SNOOZE_ONE_DAY_LABEL = "Remind me in 1 day"

/** See [SNOOZE_ONE_DAY_LABEL]. */
private const val SNOOZE_THREE_DAYS_LABEL = "Remind me in 3 days"

/** See [SNOOZE_ONE_DAY_LABEL]. */
private const val SNOOZE_ONE_WEEK_LABEL = "Remind me in 1 week"

/** See [SNOOZE_ONE_DAY_LABEL]. */
private const val SNOOZE_NEXT_UPDATE_LABEL = "Remind me at the next update"

/** The downloading line when no progress is known — indeterminate, and honestly so. */
private const val DOWNLOADING_LABEL = "Downloading…"

/** The permission refusal's title: the fact, before the remedy below it. */
private const val PERMISSION_TITLE = "Calcaion needs permission to install updates."

/** The permission refusal's remedy: what to switch, and that the update can be tried again after. */
private const val PERMISSION_BODY =
    "Android will not let Calcaion install an update until you allow installs from this app. " +
        "Open settings, switch Calcaion on, then come back and try the update again."

/** The permission dialog's primary action: the settings screen where the switch lives. */
private const val OPEN_SETTINGS_LABEL = "Open settings"

/** The way out of any dialog that needs only acknowledging, never deciding. */
private const val CLOSE_LABEL = "Close"

/** The download-failure dialog's title; its body is the failure's own sentence. */
private const val FAILED_TITLE = "Update failed"
