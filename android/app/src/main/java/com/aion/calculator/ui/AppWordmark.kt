package com.aion.calculator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.R
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * The app's own name and mark, as one lockup: `Calcaion` beside the gradient tile, and nothing else.
 *
 * ## Where it is drawn
 *
 * **Settings and the More hub.** Settings is a leaf the user reaches from More, and carried no app
 * name at all before this lockup; More is the hub the tab bar opens onto, so its compact lockup is
 * the identity moment of the redesigned navigation. **The calculator screen is deliberately not a
 * third caller.** That screen is the only one with a height budget already at its floor:
 * `AionSpacing.keyHeightMax` caps the keys and `LayoutRuleTest` holds the display budget — a lockup
 * above the toolbar would take height off the keypad, and the keypad is the screen. It keeps its own
 * one-line `Calcaion` caption, which says the name in words for the cost of one line — and because
 * that caption is now the name alone, enlarged, the calculator and this lockup claim exactly the
 * same thing, which is the app's name and not a build of its engine.
 *
 * ## The mark: a gradient tile bound to the duo, over a vector sigma
 *
 * **The tile is painted here, in Compose, from the resolved duo's brand pair** — `brandA` into
 * `brandB`, the two stops [AionTheme]'s palette derives from the chosen accent duo per theme. That
 * is what makes the logo follow the accent the way the operators do: switch from Volt to Emerald
 * and the mark recolours with the button beside it, in both themes, with no second asset to keep
 * in step. The sigma glyph drawn on the tile is [R.drawable.ic_app_mark] — a `<vector>` in the
 * drawable namespace, filled white.
 *
 * **A vector and not the old `nodpi` raster**, for the reason `ComposedImageResourceTest` holds:
 * Compose's `painterResource` accepts a fully rasterized image or an xml whose root tag is
 * `<vector>`, and throws for every other xml. The launcher's adaptive mipmap set — correct for
 * `android:icon`, wrong for a composable, because the platform mask is the one thing only the
 * launcher can apply — is untouched and still pinned by that test. The raster retired because a
 * baked metallic gradient cannot follow the duo; the vector carries no colour of its own, so the
 * tile underneath is the only paint that matters.
 *
 * **The glyph is drawn at 62% of the tile.** The tile's corners are the shape; a glyph at full
 * bleed would fight its own edge. 62% is the same optical inset the adaptive icon's safe zone
 * uses, for the same reason: artwork that touches its container's edge reads as clipped.
 *
 * ## The sizes, and they are per context rather than one number
 *
 * **64dp on settings, 40dp as More's compact header.** Settings is a scrolling list whose identity
 * block sits above its rows. More's lockup sits between the hub title and the Settings row, with
 * the history list below it competing for the same screen — there the mark is a header, not a
 * monument. **With the engine line gone the lockup is one line at both sizes**, so what differs
 * between the contexts is the tile alone, and neither site spends height on a second line that
 * said less than the name above it.
 *
 * ## Why the icon carries no content description
 *
 * **`clearAndSetSemantics { contentDescription = … }` on the whole lockup, naming the app.** The one
 * `Text` already announces "Calcaion", and this module's rule everywhere else is that a name is stated
 * once — `IconGlassButton`'s `null`, `ScreenHeader`'s `null`, `CalculatorKey`'s merged description.
 * So one node carries the whole lockup's name and the icon is not a second thing to stop on.
 */
@Composable
internal fun AppWordmark(iconSize: Dp, modifier: Modifier = Modifier) {
    val colors = AionTheme.colors
    Row(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = WORDMARK
        },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Box(
            modifier = Modifier
                .size(iconSize)
                .clip(RoundedCornerShape(iconSize * MARK_CORNER_FRACTION))
                .background(Brush.linearGradient(listOf(colors.brandA, colors.brandB))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_app_mark),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(iconSize * MARK_GLYPH_FRACTION),
            )
        }
        Text(
            text = AionTheme.typography.displayText(WORDMARK, AionTypeScale.drawerItem),
            color = colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            modifier = Modifier.widthIn(max = WORDMARK_TEXT_WIDTH),
        )
    }
}

/**
 * The app's name, as one constant rather than three call sites spelling it.
 *
 * **`Calcaion`, capitalised at the first letter because the launcher's own label reads the same way.**
 * The wordmark's job is to be recognisable as the same thing the user tapped on their home screen, and the
 * launcher's own label is this string in this case — a capital `C` here and a lower-case one on the
 * interface is a wordmark that does not match its own mark.
 */
private const val WORDMARK = "Calcaion"

/**
 * The wordmark's cap, and **why it is a bound rather than nothing.**
 *
 * **`Settings` measures 117.6dp in the display face at this scale's 15sp** — Space-Gome's advances are
 * about 1.1 em, where Inter's average lowercase is about 0.5 — **so a settings screen 320dp wide with
 * `screenH` on each side has 268dp of content and the name takes 44% of it.** The cap is what stops a
 * future longer name pushing the row off the panel: with the engine line gone the lockup is one line,
 * and that line's width is the only thing left that could crowd the tile against the edge.
 */
private val WORDMARK_TEXT_WIDTH = 180.dp

/** The tile's corner radius as a fraction of its own size, so the shape scales with the lockup. */
private const val MARK_CORNER_FRACTION = 0.28f

/** The sigma's size as a fraction of its tile. See the class KDoc. */
private const val MARK_GLYPH_FRACTION = 0.62f
