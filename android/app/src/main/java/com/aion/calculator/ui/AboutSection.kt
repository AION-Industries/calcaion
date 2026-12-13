package com.aion.calculator.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.update.GithubReleaseTransport
import com.aion.calculator.update.SharedPreferencesUpdateStateStore
import com.aion.calculator.update.SystemApkInstaller
import com.aion.calculator.update.UpdateChecker
import com.aion.calculator.update.UpdateController
import com.aion.calculator.update.UpdateUiState
import com.aion.calculator.update.installedVersionName
import com.aion.calculator.update.userText
import java.io.File
import kotlinx.coroutines.launch

/**
 * The footer of Settings: who made calcaion, which build this is, and the manual update check.
 *
 * ## Placement: below the settings it sits under, and self-contained on purpose
 *
 * **This section is slotted after `rows.forEach` in `SettingsScreen`, below the five settings** —
 * it describes the app those settings belong to, so it comes after them rather than heading the
 * screen: a credit block above the controls would answer a question ("whose app is this?") the
 * user has not asked yet on a screen they opened to change something, and would push the first
 * setting down for the sake of a footer. **It is not a sixth row and not a sixth setting**: it
 * has no entry in `settingsRowsFor`, no arm in the row slot's `when`, and nothing in
 * `SettingsRowsTest` — §3.7's five settings are still five rows, and this is the paragraph
 * under them.
 *
 * **The section is drawn as one matte card, because a footer should read as one field rather
 * than as loose lines under the settings.** The recipe is `HistoryRowItem`'s, exactly: clipped
 * to `RoundedCornerShape(AionShapes.key)`, filled with `bgRaised`, bordered with the matte
 * hairline in `bgMatteHairline`, padded by `AionSpacing.sectionGap` inside and arranged at
 * `keyGap` — a second card recipe here would make Settings carry two answers to "what does a
 * raised surface look like", and the two would drift. Inside the card, a hairline divider
 * separates the credit lines from what follows, and [UpdateDialog] still sits below and
 * outside the card, over the same remembered controller (see below).
 *
 * **The section builds its own [UpdateController] rather than receiving one, because `Settings`
 * must not learn updater wiring to slot a footer in.** `SettingsScreen`'s signature is a settings
 * value, a store and a close lambda; threading a controller through it would make the settings
 * screen own a second subject (updates) beside its own (the five settings), and every future
 * reader of that screen would have to hold both. A self-contained section keeps the seam where
 * it belongs: Settings composes `AboutSection()` and knows nothing of checkers, transports or
 * stores. **The controller is remembered here, with `UpdateDialog(controller)` hosted below
 * over that same instance, because a manual check that found a release must be offerable by
 * the dialog that belongs to it** — a dialog wired to a different controller than the button
 * that launched the check would strand the found release with nothing to accept it on. (A
 * separate process-wide controller may exist at the app root for the automatic check; the two
 * then share only the persisted store, never a live controller — this section's manual check
 * is its own remembered object, by the same argument.)
 *
 * ## Why the version is read from the package, and not written anywhere
 *
 * **A version string typed into this file would be a second answer to "which build is this",
 * and second answers drift**: the next release bumps `versionName` in `app/build.gradle.kts`
 * and the drawn line keeps saying the old one, confidently, forever. Reading
 * [installedVersionName] from the package is the one source there is — it is the same build
 * fact the manifest was generated from — and it is also the exact value handed to the
 * controller as `currentVersion`, so **the version the user reads and the version the updater
 * compares against are one remembered value**: the line can never claim to be a build the
 * check judged differently. The `"0.0.0"` fallback inside that function chooses the safe
 * direction (offer rather than crash) for the exotic packaging case where Android reports no
 * name at all.
 *
 * ## The status line, and why the dialog is not asked to speak every state
 *
 * **This section's status line speaks the manual check's answers — `Checking`, `UpToDate` and a
 * check `Failed` through [userText] — because the question was asked here**, on this button, and
 * is answered where it was asked. The dialog hosted below speaks the *download's* half of the
 * story instead, and renders a `Failed` only while a release is still held (the controller's
 * ruling, stated in `UpdateController`'s KDoc): a check failure that also raised a dialog
 * would surface one failure twice, the second time as an interruption over whatever the user
 * opens next. One vocabulary serves both surfaces — [userText] here and in the dialog — so a
 * rewording is one edit in one place. Every other state draws no status text at all: an empty
 * line would still spend a gap in the column's arrangement on saying nothing.
 *
 * **The check action is borderless by design, because inside an already-carded field a filled
 * button would be a second field shouting over the first.** It carries no fill and no shape of
 * its own: the accent ink when enabled and the tertiary ink when disabled are the whole of its
 * look, stated in the control rather than in a second sentence. **The visual weight went, not
 * the target** — the action still stands at the 48dp minimum height every other row here uses,
 * so shedding the fill did not shrink the tap the user aims at.
 *
 * **The check button is disabled while `Checking` or `Downloading`.** A second tap mid-check
 * would launch a second manual check over the first's state, and a tap mid-download would ask
 * for a check while the held release is being fetched; `clickable(enabled = …)` publishes
 * `disabled()` to a screen reader as well as refusing the press, so the refusal is announced
 * rather than merely unresponsive.
 *
 * **The GitHub row hands the maker one tap away, and a missing browser is not this screen's
 * problem to announce.** The row — the tinted [GithubMark], the org name over its handle — is
 * one 48dp-minimum `Role.Button` target whose tap opens the org page in the browser; if no
 * activity resolves that view, the failure is swallowed silently, because a settings footer
 * that crashed (or raised a dialog) for want of a browser would punish the user for opening
 * Settings, and the row simply not answering is the honest amount of signal there is to give.
 *
 * **Everything drawn goes through `displayText` at an `AionTypeScale` style in `AionTheme`
 * colours** — the project rules — and nothing here has been rendered: `:app` has no Compose UI
 * test, so the drawing order and the strings are held by source needles in `MatteScreensTest`
 * and `ScreenWiringTest`, which are the weaker kind of claim, stated as such there.
 */
@Composable
internal fun AboutSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current

    // **Read once and remembered, because the drawn version and the compared version are one
    // value (see the KDoc).** Unremembered, a recomposition could in principle re-ask the
    // package manager mid-check and the line and the controller would be judged by two reads.
    val currentVersion = remember { installedVersionName(context) }

    // **One store and one transport, shared by the checker and the controller built over them** —
    // the manual check reads the same persisted throttle/dismissal state the store holds, and a
    // checker built over a second store instance would be a second answer to what was dismissed.
    // Built over `context.applicationContext`, because a controller remembered for this section's
    // life must not hold an activity hostage past its own.
    val controller = remember {
        val store = SharedPreferencesUpdateStateStore(context.applicationContext)
        val transport = GithubReleaseTransport()
        UpdateController(
            checker = UpdateChecker(transport, store),
            store = store,
            transport = transport,
            installer = SystemApkInstaller,
            updatesDir = File(context.cacheDir, "updates"),
            currentVersion = currentVersion,
        )
    }
    val scope = rememberCoroutineScope()

    // **Disabled exactly while an operation this button launches is already running** — a check
    // in flight (`Checking`) or the held release downloading (`Downloading`, reached through the
    // dialog this section hosts). Every other state, including `Failed`, leaves the button live:
    // a failed check's remedy is to ask again.
    val checkEnabled =
        controller.state != UpdateUiState.Checking && controller.state != UpdateUiState.Downloading

    // **The manual check's answers, in the one vocabulary both surfaces speak.** `Checking…`
    // while the question is in flight; "You are up to date." for a completed check that found
    // nothing newer; the failure's own `userText()` sentence for a check that could not complete.
    // Anything else — `Idle` before the first tap, `Available`/`Snoozing`/`Downloading`/
    // `NeedsPermission`, which are the dialog's to show — is empty here, and draws nothing below.
    val statusText = when (controller.state) {
        UpdateUiState.Checking -> CHECKING_LABEL
        UpdateUiState.UpToDate -> UP_TO_DATE_LABEL
        UpdateUiState.Failed -> controller.failure?.userText().orEmpty()
        else -> ""
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(AionShapes.key))
            .background(AionTheme.colors.bgRaised)
            .border(AionShapes.matteHairline, AionTheme.colors.bgMatteHairline, RoundedCornerShape(AionShapes.key))
            .padding(AionSpacing.sectionGap)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Text(
            text = AionTheme.typography.displayText(ABOUT_HEADING, AionTypeScale.drawerItem),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
        )
        Text(
            text = AionTheme.typography.displayText(ABOUT_DESCRIPTION, AionTypeScale.drawerItem),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.drawerItem,
        )
        Text(
            text = AionTheme.typography.displayText("Version $currentVersion", AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(MADE_BY_LABEL, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Text(
            text = AionTheme.typography.displayText(COPYRIGHT_LABEL, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(AionShapes.matteHairline)
                .background(AionTheme.colors.bgMatteHairline),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MINIMUM_TARGET_HEIGHT)
                .clickable(role = Role.Button) {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(GITHUB_ORG_URL)))
                    } catch (e: ActivityNotFoundException) {
                        // No browser resolved the view: the row simply does not answer.
                    }
                }
                .semantics { contentDescription = GITHUB_ORG_DESCRIPTION },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
        ) {
            Icon(
                GithubMark,
                contentDescription = null,
                tint = AionTheme.colors.textPrimary,
                modifier = Modifier.size(GITHUB_MARK_SIZE),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = AionTheme.typography.displayText(GITHUB_ORG_NAME_LABEL, AionTypeScale.drawerItem),
                    color = AionTheme.colors.textPrimary,
                    style = AionTheme.typography.drawerItem,
                )
                Text(
                    text = AionTheme.typography.displayText(GITHUB_ORG_HANDLE_LABEL, AionTypeScale.caption),
                    color = AionTheme.colors.textSecondary,
                    style = AionTheme.typography.caption,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MINIMUM_TARGET_HEIGHT)
                .clickable(role = Role.Button, enabled = checkEnabled) {
                    scope.launch { controller.checkNow() }
                }
                .semantics { contentDescription = CHECK_FOR_UPDATES_LABEL },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = AionTheme.typography.displayText(CHECK_FOR_UPDATES_LABEL, AionTypeScale.drawerItem),
                style = AionTheme.typography.drawerItem,
                color = if (checkEnabled) AionTheme.colors.accentPrimary else AionTheme.colors.textTertiary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
        if (statusText.isNotEmpty()) {
            Text(
                text = AionTheme.typography.displayText(statusText, AionTypeScale.caption),
                color = AionTheme.colors.textSecondary,
                style = AionTheme.typography.caption,
            )
        }
    }

    // **Below the section, over the same remembered controller the button launched on** — the
    // check above and the offer it may find are one operation, and the dialog is that
    // operation's second surface (see the KDoc's status-line ruling).
    UpdateDialog(controller)
}

/** §4.10's touch floor, the same 48dp every other row in this module uses. A `val`: `Dp` is inline. */
private val MINIMUM_TARGET_HEIGHT = 48.dp

/** The GitHub mark's own size: the 24dp viewport it was drawn on, no more. */
private val GITHUB_MARK_SIZE = 24.dp

/** The section's heading: the app's own paragraph, named before it is drawn. */
private const val ABOUT_HEADING = "About"

/** What calcaion is, in one sentence a person can act on: the toolkit, and that it stays local. */
private const val ABOUT_DESCRIPTION =
    "Calcaion is a calculator and mathematical toolkit by Aion Technologies — everyday arithmetic, " +
        "scientific functions, unit conversion, matrices, graphing, statistics, probability and more, " +
        "in one fast app that stays entirely on your device."

/** The maker's credit. */
private const val MADE_BY_LABEL = "Made by Aion Technologies"

/** The copyright line, with the year of this release. */
private const val COPYRIGHT_LABEL = "© 2026 Aion Technologies"

/** The org page the GitHub row opens in the browser. */
private const val GITHUB_ORG_URL = "https://github.com/AION-Industries"

/** The GitHub row's primary line: the maker's name, as the org presents it. */
private const val GITHUB_ORG_NAME_LABEL = "Aion Technologies"

/** The GitHub row's secondary line: the org's handle, under its name. */
private const val GITHUB_ORG_HANDLE_LABEL = "AION-Industries"

/** What the GitHub row is, said where its tap target is announced. */
private const val GITHUB_ORG_DESCRIPTION = "Aion Technologies on GitHub"

/** The manual check's button: the question, posed as the action that asks it. */
private const val CHECK_FOR_UPDATES_LABEL = "Check for updates"

/** The status line while a manual check is in flight. */
private const val CHECKING_LABEL = "Checking…"

/** The status line for a completed manual check that found nothing newer. */
private const val UP_TO_DATE_LABEL = "You are up to date."
