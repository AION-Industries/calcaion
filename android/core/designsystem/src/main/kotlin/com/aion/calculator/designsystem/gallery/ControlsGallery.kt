package com.aion.calculator.designsystem.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import com.aion.calculator.designsystem.components.IconGlassButton
import com.aion.calculator.designsystem.components.ThemeToggle
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * The two toolbar controls, in both themes, and the first gallery that is mostly about behaviour rather
 * than glass. It has never been rendered.
 *
 * One row, and it answers one question:
 *
 * 1. **The enabled and disabled buttons, beside each other.** The disabled one is 40% for the
 *    *whole* control — fill, border, top highlight and glyph together. **A button whose glass is
 *    still at full strength with a faded glyph inside it is the defect this row exists to catch**,
 *    and it is the mistake an alpha placed on the content box makes; the alpha belongs on the
 *    surface's own chain, ahead of its clip, or the glass never dims. The `=` key in `KeyGallery` is
 *    the other half of the comparison: same 40%, from the same constant.
 *
 * ## What this gallery used to show, and why it does not any more
 *
 * **It drew two `ModeSelector`s, and the component is deleted.** One-keypad Task 3 removed the
 * segmented control with the argument the whole plan makes: an unused component kept "for later" is the
 * same waste this project has removed four times, and the gallery previews the calculator rather than a
 * control the calculator does not have. **The two rows it drew were also the only way to see the
 * aurora's blur *move*** — the thumb slid, and `GlassGallery`'s `ACCENT` sample is static and alone in
 * its row, so this gallery existed partly to show a blurring surface next to a non-blurring one a few
 * dozen pixels away. **That capability is gone with the control and it is recorded rather than left for
 * a reader to discover:** `GlassGallery` is now the only place in the module that shows a blur at all,
 * and no product surface blurs — see `LayoutSampleSurfaces`, which holds that count.
 *
 * **What this gallery cannot show, stated rather than left to be discovered.** There is no `PRESSED`
 * cell and there is no way to add one, for the reason `KeyGallery` gives: a press is a transient from
 * the interaction source rather than a resting state, and a static preview composes with no finger down.
 * Press is verified in interactive preview mode or on a device, and neither has been run here.
 * **Neither this gallery nor `GlassGallery` has ever been rendered.** Nothing in this file is a claim
 * about how it looks.
 *
 * The theme toggle is one control shown twice across the two previews rather than twice in each, so
 * each theme shows the one glyph that offers the *other* theme. Its 24dp glyph is the same size in
 * both directions — `ControlsTest` pins that, and it is what makes the swap's layout provably
 * unchanged rather than merely intended — while the two glyphs are different artwork, so the optical
 * weight across a change is a thing to look at and is not measured or equalised. `ContentCopy` and
 * `Share` stand in for the display's action row; only their names are the point.
 *
 * `bg.base` is painted outside [AuroraBackground], as in `GlassGallery` and `KeyGallery`, so the
 * aurora is composited over the theme's own backdrop exactly as it will be on a screen.
 */
@Preview(name = "Controls · dark", showBackground = true, widthDp = 400, heightDp = 720)
@Composable
fun ControlsGalleryDark() = ControlsGallery(ThemeMode.DARK)

@Preview(name = "Controls · light", showBackground = true, widthDp = 400, heightDp = 720)
@Composable
fun ControlsGalleryLight() = ControlsGallery(ThemeMode.LIGHT)

@Composable
private fun ControlsGallery(mode: ThemeMode) {
    AionTheme(mode) {
        Box(Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
                        // `null` descriptions on both glyphs: `IconGlassButton` has already named the
                        // action, and a second name is a second thing for a screen reader to read.
                        IconGlassButton(contentDescription = "copy the result", onClick = {}) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = null,
                                tint = AionTheme.colors.textSecondary,
                            )
                        }
                        IconGlassButton(
                            contentDescription = "share the result",
                            onClick = {},
                            enabled = false,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = null,
                                tint = AionTheme.colors.textSecondary,
                            )
                        }
                        Box(Modifier.weight(1f))
                        ThemeToggle(mode = mode, onToggle = {})
                    }

                    Label(
                        "48dp square · enabled beside disabled, and nothing else moves",
                        AionTheme.typography.caption,
                        AionTheme.colors.textTertiary,
                    )
                }
            }
        }
    }
}

/**
 * `BasicText` in one of the theme's styles rather than a material3 `Text`, for the reason
 * `GlassGallery` gives: this module has no `MaterialTheme`, so an uncoloured material `Text` would
 * fall back to `LocalContentColor`'s own default of `Color.Black`.
 */
@Composable
private fun Label(text: String, style: TextStyle, color: Color) =
    BasicText(text = text, style = style.copy(color = color))
