package com.aion.calculator.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.glass.pressFillFor
import com.aion.calculator.designsystem.glass.rememberPressFraction
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.text

/**
 * How tall a pill key is: **52dp**, above §4.10's 48dp touch floor and below the
 * calculator key's 54dp token, because a sheet keypad is pressed three to ten times a
 * second and the sheet's height is its content — five rows of these plus four gaps is
 * [CONVERTER_KEYPAD_HEIGHT], the figure the sheet's own KDoc states. A `val` beside
 * its only two readers (the key below and the height sum) so the sheet's budget and
 * the key's height cannot drift apart: `ConverterScreenTest` pins both against 284dp.
 */
internal val PILL_KEY_HEIGHT = 52.dp

/**
 * One pill key: a stadium keycap with the calculator keys' layered face.
 *
 * **Added by the iOS redesign (task 5) beside [AionRoundKey], which it does not
 * replace.** The round key keeps its two remaining jobs — the converter's swap key
 * and the pickers' close button — at their 48dp circle. The numeric keypads (Convert,
 * Geometry, and Matrix, which routes through the converter's table) became pills:
 * a stadium takes the cell's full width, so a sheet row reads as three keys rather
 * than three circles floating in a row's worth of empty cell.
 *
 * ## The face is [keyFaceFor]'s, and that is deliberate
 *
 * **The same mapping the calculator keys wear**: `OPERATOR` pills fill with colour 1,
 * digits stay neutral, `DESTRUCTIVE` keeps the neutral face with the destructive
 * label — so the accent rule the user set ("operators colour one, digits neutral")
 * holds on every keypad in the app rather than being restated per keypad. The press
 * rides the shared [rememberPressFraction] and [pressFillFor], and the shape is the
 * 50% radius a wide cell turns into a stadium, the same figure as [KEY_CIRCLE_PERCENT].
 *
 * Height is pinned here and width is the caller's, for `CalculatorKey`'s reason: a
 * key that sized its own width could not span cells.
 */
@Composable
internal fun AionPillKey(
    label: String,
    contentDescription: String,
    role: KeyRole,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AionTheme.colors
    val typography = AionTheme.typography
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = rememberPressFraction(pressed)
    val travelPx = with(LocalDensity.current) { KEY_PRESS_TRAVEL.toPx() }
    val face = keyFaceFor(role, colors)
    val shape = RoundedCornerShape(KEY_CIRCLE_PERCENT)

    Box(
        modifier = modifier
            // The same shadow both key families cast, from the face's own colour.
            .shadow(
                elevation = KEY_SHADOW_ELEVATION,
                shape = shape,
                ambientColor = face.shadow.copy(alpha = face.shadowAlpha),
                spotColor = face.shadow.copy(alpha = face.shadowAlpha),
            )
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        pressFillFor(face.top, colors.pressTint, press),
                        pressFillFor(face.bottom, colors.pressTint, press),
                    ),
                ),
                shape = shape,
            )
            .height(PILL_KEY_HEIGHT)
            .graphicsLayer {
                translationY = travelPx * press
            }
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = typography.displayText(label, role.labelStyle),
            style = role.labelStyle.text,
            color = face.label,
            textAlign = TextAlign.Center,
        )
    }
}
