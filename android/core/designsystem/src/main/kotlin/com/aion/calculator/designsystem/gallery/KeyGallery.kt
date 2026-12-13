package com.aion.calculator.designsystem.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.aion.calculator.designsystem.components.CalculatorKey
import com.aion.calculator.designsystem.components.KeyRole
import com.aion.calculator.designsystem.components.KeyState
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.token.AionSpacing

/**
 * Five roles against three resting states, in both themes. This is the only view of the key there
 * is, and it has never been rendered.
 *
 * **This gallery is the specification for §4.9's selected treatment, and there is nothing behind it.**
 * Every claim this module makes about a selected key's three cues is settled against a cell no product
 * surface paints: the app has no keypad, this preview is the only place in the repository that composes
 * a `SELECTED` key on a `SOLID` tier, and the most-pressed treatment in the design system is therefore
 * decided here and nowhere else. That is why the checks below are written as things to *look for*
 * rather than as things that have been seen — and it is the reason to render this gallery before
 * arguing further about whether a 2dp accent border reads on an opaque face. Four rounds of review
 * found real defects in this treatment against these cells and no product behind them, the last of
 * them a selected `SOLID` key with no border at all: live, accessibility-relevant code that nothing
 * outside this file would have drawn.
 *
 * The grid is one glance on purpose: a row that goes wrong is a role whose treatment is wrong, and a
 * column that goes wrong is a state whose treatment is wrong, so an inconsistency cannot hide in a
 * cell. Rows are `KeyRole.entries` in order — NUMBER, FUNCTION, OPERATOR, DESTRUCTIVE, EQUALS — and
 * columns are `KeyState.entries` in order: IDLE, SELECTED, DISABLED. There are no labels: this frame
 * gives the grid 384dp to divide three ways, 120.67dp per key, and a label column would come out of
 * that rather than out of space at the edges. The two things worth checking are *across* and *down*,
 * not which row is which.
 *
 * What to look for, in the order the rulings put them:
 *
 * 1. **The `EQUALS` row against the `NUMBER` row.** Only `=` is the accent tier *at rest*, so it is
 *    the only row whose resting cells carry a bloom — the `OPERATOR` row's `SELECTED` cell joins it,
 *    and item 2 is where to look at that. A flat tint and not a falloff is the failure, and the
 *    falloff is contained: `GLOW_REACH_SHARE` is half the shorter side, so the alpha reaches nothing
 *    at or before the nearest edge on either axis. **A hard rim anywhere inside the face is the clip
 *    cutting the bloom** — not the silhouette edge, which is the clip doing its job on the fill with
 *    the 2dp border sitting on it, and which is supposed to be there.
 * 2. **The `SELECTED` column.** All five cells carry all three of §4.9's cues — brighter, 2dp rather
 *    than 1dp, and accent-hued — and the three `SOLID` rows are the ones to look hardest at, because
 *    a `SOLID` tier draws no border of its own and the key has to insist one. **A selected cell with
 *    no visible edge is a defect**, whatever row it is in: that would be a key signalling by
 *    brightness alone, which §4.9 forbids. The `OPERATOR` cell is the only one whose *tier* changes as
 *    well, and it is therefore the one cell here that is both accent-filled and blooming.
 * 3. **The `DISABLED` column.** Everything at 40% with the glow gone, and the two accent cells are the
 *    only ones that had one to lose.
 * 4. **The last row.** `AC` and `=` at `weight(3f)` and `weight(1f)`, which does not land on this
 *    grid's cell boundaries. That misalignment is the honest result of a caller asking for a width
 *    rather than counting cells, and it is the only view of the rule that a key takes its height from
 *    the token and its width entirely from the caller.
 *
 * **There is no `PRESSED` column and there is no way to add one, and that is the gallery's real
 * limitation.** A press is a transient from the interaction source rather than a resting state, so
 * this grid has nothing to put in that cell — which is the right reason for it to be missing and also
 * the reason nothing here can check it. A static preview composes with no finger down, and an
 * `animateFloatAsState` settles on its target at first composition, so every key in here is at rest.
 * Press is verified on a device, or in Android Studio's interactive preview mode; neither has been run
 * here and neither is claimed to work. What the source does pin is that a press is a separate input:
 * the scale and the two brightness levers are the only things a finger reaches, so a key that is held
 * still has the tier, the border weight and the full-white highlight its resting `SELECTED` state
 * gave it.
 *
 * `bg.base` is painted outside [AuroraBackground], as in `GlassGallery`, so the aurora is composited
 * over the theme's own backdrop exactly as it will be on a screen — without that, a `SOLID` key face
 * and every label on it would be read against whatever the preview's own background happened to be.
 */
@Preview(name = "Keys · dark", showBackground = true, widthDp = 420, heightDp = 760)
@Composable
fun KeyGalleryDark() = KeyGallery(ThemeMode.DARK)

@Preview(name = "Keys · light", showBackground = true, widthDp = 420, heightDp = 760)
@Composable
fun KeyGalleryLight() = KeyGallery(ThemeMode.LIGHT)

@Composable
private fun KeyGallery(mode: ThemeMode) {
    AionTheme(mode) {
        Box(Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
                ) {
                    // `KeyRole.entries` / `KeyState.entries` rather than five hand-written rows, so
                    // a sixth role or a fourth resting state cannot be added to the enums and left
                    // out of the one view that exists to catch a state treated two ways.
                    for (role in KeyRole.entries) {
                        Row(horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
                            for (state in KeyState.entries) {
                                Box(Modifier.weight(1f)) {
                                    CalculatorKey(
                                        // One letter per role, because the point of the grid is the
                                        // treatment and not the caption: "F" is the scientific tier's
                                        // 17sp against its neighbours' 22sp, and that is visible.
                                        label = role.name.take(1),
                                        contentDescription = role.name.lowercase(),
                                        role = role,
                                        modifier = Modifier.fillMaxWidth(),
                                        state = state,
                                        onClick = {},
                                    )
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap)) {
                        Box(Modifier.weight(3f)) {
                            CalculatorKey(
                                label = "AC",
                                contentDescription = "all clear",
                                role = KeyRole.DESTRUCTIVE,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {},
                            )
                        }
                        Box(Modifier.weight(1f)) {
                            CalculatorKey(
                                label = "=",
                                contentDescription = "equals",
                                role = KeyRole.EQUALS,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {},
                            )
                        }
                    }
                }
            }
        }
    }
}
