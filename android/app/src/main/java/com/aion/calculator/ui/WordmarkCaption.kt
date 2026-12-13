package com.aion.calculator.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * The app's name, drawn at the top of the calculator screen above the toolbar, and again on the
 * settings wait frame while the stored settings are being read.
 *
 * ## Just the name, and larger than it was
 *
 * **The text is exactly `Calcaion` — nothing follows it.** This caption used to carry the engine
 * build after the name, at `caption` size, and that pairing put debugging information where a
 * name belongs: a build number is something a person goes looking for in the audit trail, not
 * something ambient on every screen, and at 12sp it was too small to read as identity anyway.
 * The name alone at [AionTypeScale.pageTitle]'s 28sp costs the line a little height and buys
 * back the thing the line is actually for, which is recognising the app. **That is also why
 * the style steps up rather than the wording staying cautious**: a name drawn at caption size
 * reads as a footnote about the screen, and this line is the screen's heading, not its footnote.
 * The step is the existing screen-title token rather than a size invented for this line, so
 * the name is drawn at the same step a page heading would be — large enough to read as
 * identity from across the screen, which is what device feedback asked for after the smaller
 * step proved too small to do that job.
 *
 * ## Its own file, for the cap and for its second caller
 *
 * **`CalculatorScreen.kt` was at 490 lines when this was split out, and the cap is a cap.** What
 * a line *says* is not how the screen is wired, and a reader arriving at the screen to answer
 * "which control calls what" does not need it. **The settings wait frame in `MainActivity.kt`
 * draws this same caption** — spelling the string in two files is how the two copies drift, and
 * one shared composable is what stops the splash frame and the screen it becomes disagreeing
 * about the app's own name.
 *
 * ## Why it goes through `displayText` at `pageTitle`
 *
 * **A `Text` with no `style` reads `LocalTextStyle`, and this design system deliberately does
 * not bridge `MaterialTheme`** — so a bare caption here would be drawn in the platform's own
 * typeface on the screen where a typeface difference is most visible. `displayText` is the one
 * function every string in the app goes through, and `pageTitle` is the screen-title step: at
 * 28sp and the same 500 weight the keys themselves are drawn at, it puts the name at heading
 * size without asking for a weight the bundled face is not declared at, and without inventing
 * a token only this line would ever read. **There is no middle dot in the string any
 * more**, so the per-run fallback has no gap to cover here; the call stays because the rule is
 * every `Text`, not every `Text` with a character in it that needs one.
 */
@Composable
internal fun WordmarkCaption() {
    Text(
        text = AionTheme.typography.displayText(
            "Calcaion",
            AionTypeScale.pageTitle,
        ),
        color = AionTheme.colors.textPrimary,
        style = AionTheme.typography.pageTitle,
    )
}
