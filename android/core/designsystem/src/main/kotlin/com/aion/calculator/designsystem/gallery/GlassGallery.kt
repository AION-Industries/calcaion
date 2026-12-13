package com.aion.calculator.designsystem.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.glass.GlassStyle
import com.aion.calculator.designsystem.glass.GlassSurface
import com.aion.calculator.designsystem.glass.canBlurBackdrop
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * The glass gallery: the three tiers of the 70/20/10 budget, side by side on a live aurora, in both
 * themes. This is the only view of the glass system there is, and it has never been rendered.
 *
 * The aurora is a soft falloff, not a flat disc, and that is what gives the ACCENT tier's blur
 * something to act on: blurring a flat region returns that region, so a hard-edged blob could only
 * have differed from its surroundings within a blur radius of its rim. Whether the result reads as
 * glass is this preview's question and it has not been answered. So:
 *
 * 1. **The `ACCENT` sample against its two neighbours.** Inside it the aurora should read visibly
 *    softer and more diffuse than the same aurora just outside its edges, seen through an accent
 *    fill, with a brighter accent bloom at the middle. The bloom is the glow and it is always
 *    there; the softness is the backdrop blur, and the difference it makes grows towards a blob's
 *    middle, so look for it there rather than at an edge.
 * 2. **The top edge of each sample.** `aionTopHighlight` is one arc; it should be on the top edge
 *    and not the bottom. If it is at the bottom the arc angles are the wrong way round.
 * 3. **The `pill` sample** in the second row. Its corner radius is larger than its surface, so the
 *    highlight is clamped to half the shorter side; if the pill's highlight is a band arching across
 *    its middle, that clamp is not being applied.
 *
 * The blur caption reports what the platform can do. **It cannot prove the blur drew** — a preview
 * reports the compile SDK, and `drawLayer` into a software canvas throws, which `drawAuroraBackdrop`
 * catches and turns into a plain fill. So a clean preview is consistent with a working blur and with
 * a missing one, and the softness in item 1 is a thing to look for rather than a proof.
 *
 * `bg.base` is painted outside [AuroraBackground] rather than inside it, so the aurora is composited
 * over the theme's own backdrop exactly as it will be on a screen.
 */
@Preview(name = "Glass · dark", widthDp = 360, heightDp = 640)
@Composable
fun GlassGalleryDark() = GlassGallery(ThemeMode.DARK)

@Preview(name = "Glass · light", widthDp = 360, heightDp = 640)
@Composable
fun GlassGalleryLight() = GlassGallery(ThemeMode.LIGHT)

@Composable
private fun GlassGallery(mode: ThemeMode) {
    AionTheme(mode) {
        Box(Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    Column {
                        Label(
                            "Glass · the 70/20/10 budget",
                            AionTheme.typography.drawerItem,
                            AionTheme.colors.textPrimary,
                        )
                        // Two lines: the string is long, and a one-line label risks ellipsizing
                        // away the one word that says whether the blur is on.
                        Label(
                            blurLine(),
                            AionTheme.typography.caption,
                            AionTheme.colors.textSecondary,
                            maxLines = 2,
                        )
                    }

                    // Equal thirds, so the three tiers cover the same three patches of aurora and the
                    // only thing that differs between them is the tier itself.
                    Row(horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
                        Tier(GlassStyle.SOLID, "SOLID", "70%")
                        Tier(GlassStyle.TRANSLUCENT, "TRANSLUCENT", "20%")
                        Tier(GlassStyle.ACCENT, "ACCENT", "10%")
                    }

                    Label(
                        "Top highlight follows the shape",
                        AionTheme.typography.drawerItem,
                        AionTheme.colors.textPrimary,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
                        Shaped(RoundedCornerShape(AionShapes.display), "display")
                        Shaped(RoundedCornerShape(AionShapes.pill), "pill")
                    }
                }
            }
        }
    }
}

/**
 * One tier, in a third of the row, with its name inside the surface so the glass is judged from
 * the inside rather than from the edge.
 *
 * A [RowScope] receiver so that [Modifier.weight] is in scope: a `fillMaxWidth()` child placed
 * first in a `Row` would take the whole row and leave the samples after it a max width of zero,
 * which is how `TokenGallery` shipped nine invisible samples.
 */
@Composable
private fun RowScope.Tier(style: GlassStyle, name: String, share: String) {
    Column(modifier = Modifier.weight(1f)) {
        GlassSurface(
            style = style,
            modifier = Modifier.fillMaxWidth().height(AionSpacing.keyHeight),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Label(name, AionTheme.typography.caption, AionTheme.colors.textPrimary)
                    Label(share, AionTheme.typography.caption, AionTheme.colors.textTertiary)
                }
            }
        }
    }
}

@Composable
private fun RowScope.Shaped(shape: Shape, name: String) {
    Column(modifier = Modifier.weight(1f)) {
        GlassSurface(
            style = GlassStyle.TRANSLUCENT,
            modifier = Modifier.fillMaxWidth().height(AionSpacing.keyHeight),
            shape = shape,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Label(name, AionTheme.typography.caption, AionTheme.colors.textPrimary)
            }
        }
    }
}

/**
 * `BasicText` in one of the theme's styles, painted in one of the theme's colours, for the same
 * reason `TokenGallery` uses it: this module has no `MaterialTheme`, so a material3 `Text` would
 * fall back to `LocalContentColor`'s own default of `Color.Black`.
 */
@Composable
private fun Label(text: String, style: TextStyle, color: Color, maxLines: Int = 1) =
    BasicText(text = text, style = style.copy(color = color), maxLines = maxLines)

/**
 * The live half of the caption is [canBlurBackdrop] read now rather than stored, so it cannot claim
 * a blur the device will not do. The below-API-31 half of it is in **both** branches on purpose: a
 * preview reports the compile SDK, so the "off" wording is a statement about a path a preview
 * cannot take, and leaving it only in the unreachable branch would make this caption look
 * conditional when it is really documentation.
 */
private fun blurLine(): String =
    if (canBlurBackdrop) {
        "backdrop blur on — ACCENT blurs the aurora; below API 31 its fill is raised instead"
    } else {
        "backdrop blur off — below API 31 every translucent fill is raised instead"
    }
