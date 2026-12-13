package com.aion.calculator.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.IconGlassButton
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * The title and the way back, **and one of the two screens that reach for it.**
 *
 * ## Why it is its own file, and this is a decision with a cost on both sides
 *
 * **Settings and History are the only two screens in this app that are not the calculator**, and both
 * arrived with the same twenty lines of header: a 48dp glass back button, an auto-mirrored arrow, a
 * title in the design system's `pageTitle` style, `textSecondary` on the icon to match the
 * calculator's toolbar. **Two copies of that is two places to forget the arrow's deprecation, its
 * 48dp floor or its mirrored direction**, and the second copy would be written by a reader who had not
 * been told any of it — the failure `IconGlassButton`'s KDoc records as "a second copy of a contract
 * this module does not own". So it is one function and both screens call it.
 *
 * **What it does not decide: the title.** The caller passes the string, because "Settings" and
 * "History" are the screens' own words and a header that knew both of them would be a switch in a
 * file whose job is a row of controls.
 *
 * **`Icons.AutoMirrored.Filled.ArrowBack` and not the deprecated `Icons.Filled.ArrowBack`,** and
 * `contentDescription = null` on the icon inside a named button, for the two reasons
 * `SettingsScreen`'s header gave when it held these lines: a fixed left-pointing arrow is a back button
 * that goes *forward* in a right-to-left locale, and an icon repeating the button's name makes a screen
 * reader say it twice.
 *
 * ## The button is named "Go back", and Part B's was not
 *
 * **Settings' header used to read `contentDescription = "Back to the calculator"`, and that became a
 * lie the moment the drawer arrived.** The drawer is on every screen, so Settings is reachable from the
 * History screen as well as from the calculator, and pressing back from there returns to *History* — a
 * screen-reader user would have been told where they were going and then been somewhere else. **The name
 * is the action, which is what §4.10 asks a control's accessible name to be, and the action here is
 * one word and always true.** No test changed: `:app` has no Compose UI testing, which is exactly the
 * class of claim this KDoc is, and it is recorded as one.
 */
@Composable
internal fun ScreenHeader(title: String, onClose: (() -> Unit)? = null) {
    // **The top pad is half a section gap, on top of the caller's `systemBars` inset.** The inset
    // alone puts the title's cap-height flush under the status bar, which on a device reads as the
    // title living inside the phone's top panel. Half of `sectionGap` (10dp at the current token)
    // is the "a little lower" the user asked for — visible, and not a hole.
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = AionSpacing.sectionGap / 2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // **The back button is there only when the caller has somewhere to go back to.** A tab screen
        // (Convert, Geometry) is a place in the bar, not a leaf pushed over something else, so drawing
        // a back arrow on it would offer a journey to a screen the tab bar already reaches in one tap
        // — and until this redesign the same arrow *opened the drawer*, which no longer exists. A
        // leaf under a tab (Settings under More, History) passes its `popBackStack` and keeps the
        // button, because popping really is where that screen came from.
        if (onClose != null) {
            IconGlassButton(contentDescription = "Go back", onClick = onClose) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    // `null` and not the button's own name: see the file KDoc.
                    contentDescription = null,
                    tint = AionTheme.colors.textSecondary,
                )
            }
        }
        Text(
            text = AionTheme.typography.displayText(title, AionTypeScale.pageTitle),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.pageTitle,
            modifier = Modifier.padding(start = if (onClose != null) AionSpacing.keyGap else 0.dp),
        )
    }
}
