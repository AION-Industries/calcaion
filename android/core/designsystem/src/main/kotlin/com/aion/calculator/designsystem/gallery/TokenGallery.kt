package com.aion.calculator.designsystem.gallery

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.token.AionColors
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import kotlin.math.floor
import kotlin.math.roundToInt

// ---- gallery furniture, deliberately not design tokens ---------------------------------------
// These size the preview's own boxes. They are not part of the design and nothing in `token/` may
// read them; a design value shown here comes from an `Aion*` object and only from there.
private val SwatchSize = 44.dp
private val SwatchRadius = AionShapes.iconButton / 2
private val ShapeBoxSize = 52.dp
private val BarThickness = 8.dp
private val Hairline = 1.dp

private const val HEX_DIGITS = "0123456789ABCDEF"

/**
 * The token gallery, and the first of the five preview groups design spec §9 counts; the other four
 * arrive with the components they show.
 *
 * Colour and type are *drawn* because they are the two things a glance has to settle. Spacing and
 * shape are listed *beside a drawn sample* — a bar at its real width, a corner at its real radius —
 * because a sample says what the number does not. The aurora radii and the motion table are listed
 * bare: a 320dp blob and a spring have nothing to draw that the number does not already say, and a
 * sample beside each of twelve motion specs would be noise.
 *
 * Not `private`, and not to be made so. Previews are the only channel by which this work is judgeable
 * on a machine with no device (spec §1), and that channel is not worth risking on a visibility
 * keyword nobody has confirmed Android Studio's preview index tolerates.
 */
@Preview(name = "Aa tokens · dark", widthDp = 360, heightDp = 820)
@Composable
fun AaTokenGalleryDark() = AaTokenGallery(ThemeMode.DARK)

@Preview(name = "Aa tokens · light", widthDp = 360, heightDp = 820)
@Composable
fun AaTokenGalleryLight() = AaTokenGallery(ThemeMode.LIGHT)

@Composable
private fun AaTokenGallery(mode: ThemeMode) {
    AionTheme(mode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AionTheme.colors.bgBase)
                .verticalScroll(rememberScrollState())
                .padding(AionSpacing.screenH),
            verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
        ) {
            Heading("Colour")
            AionTheme.colors.rows().forEach { (name, token) -> SwatchRow(name, token) }

            Heading("Type")
            val t = AionTheme.typography
            TypeRow("result", AionTypeScale.result, t.result, "123456.78")
            AionTypeScale.resultSteps.forEachIndexed { index, step ->
                val style = AionTypeScale.result.copy(sizeSp = step.sizeSp)
                TypeRow("resultSteps[$index]", style, t.resultSteps[index], "12345678")
            }
            TypeRow("expression", AionTypeScale.expression, t.expression, "12 + 7 × 3 = 33")
            TypeRow("keyLabel", AionTypeScale.keyLabel, t.keyLabel, "7")
            TypeRow("keyLabelFn", AionTypeScale.keyLabelFn, t.keyLabelFn, "sin")
            TypeRow("caption", AionTypeScale.caption, t.caption, "DEG")
            TypeRow("drawerItem", AionTypeScale.drawerItem, t.drawerItem, "History")

            Heading("Spacing")
            SpacingRow("screenH", AionSpacing.screenH)
            SpacingRow("keyGap", AionSpacing.keyGap)
            SpacingRow("sectionGap", AionSpacing.sectionGap)
            SpacingRow("keyHeight (floor)", AionSpacing.keyHeight)

            Heading("Shape")
            ShapeRow("key", AionShapes.key, topOnly = false)
            ShapeRow("display", AionShapes.display, topOnly = false)
            ShapeRow("sheet", AionShapes.sheet, topOnly = true)
            ShapeRow("iconButton", AionShapes.iconButton, topOnly = false)
            ShapeRow("pill", AionShapes.pill, topOnly = false)
            Named("matteHairline", "${AionShapes.matteHairline.value}dp stroke")
            Named("auroraVioletRadius", AionShapes.auroraVioletRadius.describe())
            Named("auroraBlueRadius", AionShapes.auroraBlueRadius.describe())
            Named("auroraDisplayRadius", AionShapes.auroraDisplayRadius.describe())

            Heading("Motion")
            Named("pressTighten", AionMotion.pressTighten.describe())
            Named("pressRelease", AionMotion.pressRelease.describe())
            Named("modeThumb", AionMotion.modeThumb.describe())
            Named("panelExpand", AionMotion.panelExpand.describe())
            Named("panelFade", AionMotion.panelFade.describe())
            Named("panelEnter", AionMotion.panelEnter.describe())
            Named("panelExit", AionMotion.panelExit.describe())
            Named("resultEnter", AionMotion.resultEnter.describe())
            Named("resultExit", AionMotion.resultExit.describe())
            Named("resultSize", AionMotion.resultSize.describe())
            Named("sheet", AionMotion.sheet.describe())
            Named("errorShake", AionMotion.errorShake.describe())
            Named("equalsPulse", AionMotion.equalsPulse.describe())
            Named("auroraDriftMillis", "${AionMotion.auroraDriftMillis}ms, linear loop")
        }
    }
}

// ---- colour -----------------------------------------------------------------------------------

/** The colour tokens in spec order, so the gallery reads as the spec's own table rather than a list. */
private fun AionColors.rows(): List<Pair<String, Color>> = listOf(
    "bg.base" to bgBase,
    "bg.raised" to bgRaised,
    "bg.matte" to bgMatte,
    "bg.scrim" to bgScrim,
    "bg.matte.hairline" to bgMatteHairline,
    // **The flat family, after the matte one because it is its own material rather than a variation of
    // this palette's.** Three rows and one wash: a fill, an edge, a rule and the accent pressed into a
    // surface. **A gallery that printed the first three and not the fourth would make the converter look
    // like it had one colour less than the palette does**, and the wash is the accent's second appearance
    // so it is the row that says where the accent is allowed to be.
    "bg.flat.fill" to bgFlatFill,
    "bg.flat.hairline" to bgFlatHairline,
    "bg.flat.rule" to bgFlatRule,
    "accent.wash" to accentWash,
    "accent.primary" to accentPrimary,
    "accent.secondary" to accentSecondary,
    "status.destructive" to statusDestructive,
    "status.success" to statusSuccess,
    "text.primary" to textPrimary,
    "text.secondary" to textSecondary,
    "text.tertiary" to textTertiary,
    "aurora.violet" to auroraVioletFill,
    "aurora.blue" to auroraBlueFill,
    "aurora.display" to auroraDisplayFill,
)

@Composable
private fun SwatchRow(name: String, token: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        Box(
            modifier = Modifier
                .size(SwatchSize)
                .background(token, RoundedCornerShape(SwatchRadius))
                .border(Hairline, AionTheme.colors.textTertiary, RoundedCornerShape(SwatchRadius)),
        )
        Named(name, token.describe())
    }
}

private fun Color.describe(): String {
    val rgb = toArgb() and 0xFFFFFF
    val hex = buildString(7) {
        append('#')
        for (shift in 20 downTo 0 step 4) append(HEX_DIGITS[(rgb shr shift) and 0xF])
    }
    return if (alpha < 1f) "$hex @ ${(alpha * 100).roundToInt()}%" else hex
}

// ---- type -------------------------------------------------------------------------------------

@Composable
private fun TypeRow(name: String, token: AionTypeScale.Style, style: TextStyle, sample: String) {
    Column {
        Label(name, AionTheme.typography.caption, AionTheme.colors.textSecondary)
        Label(sample, style, AionTheme.colors.textPrimary)
        Label(token.describe(), AionTheme.typography.caption, AionTheme.colors.textTertiary)
    }
}

private fun AionTypeScale.Style.describe(): String {
    val tracking = if (letterSpacingEm != 0f) " / ${plain(letterSpacingEm)}em" else ""
    val figures = if (tabular) " / tnum" else ""
    return "${plain(sizeSp)}sp / $weight$tracking$figures"
}

// ---- spacing and shape ------------------------------------------------------------------------

@Composable
private fun SpacingRow(name: String, space: Dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .height(BarThickness)
                .width(space)
                .background(AionTheme.colors.accentPrimary),
        )
        Named(name, space.describe())
    }
}

@Composable
private fun ShapeRow(name: String, radius: Dp, topOnly: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val shape = RoundedCornerShape(
            topStart = radius,
            topEnd = radius,
            bottomEnd = if (topOnly) 0.dp else radius,
            bottomStart = if (topOnly) 0.dp else radius,
        )
        Box(
            modifier = Modifier
                .size(ShapeBoxSize)
                .clip(shape)
                .background(AionTheme.colors.bgRaised)
                .border(Hairline, AionTheme.colors.textTertiary, shape),
        )
        Named(name, if (topOnly) "${radius.describe()}, top only" else radius.describe())
    }
}

// ---- shared furniture -------------------------------------------------------------------------

/**
 * [BasicText] in one of the theme's styles, painted in one of the theme's colours.
 *
 * Not material3's `Text`: this module has no `MaterialTheme` (spec §10), so nothing here provides a
 * `LocalContentColor` and a material3 `Text` falls back to that local's own default of `Color.Black`
 * — the same trap that made the Plan 1 shell black on black. Demanding both arguments here turns a
 * forgotten colour into a compile error instead of an invisible line of text.
 */
@Composable
private fun Label(text: String, style: TextStyle, color: Color) =
    BasicText(text = text, style = style.copy(color = color), maxLines = 1)

@Composable
private fun Heading(text: String) {
    Label(
        text = text.uppercase(),
        style = AionTheme.typography.caption,
        color = AionTheme.colors.accentPrimary,
    )
}

/**
 * A token's name over its value, taking whatever width the row has left.
 *
 * Callers put this *after* their drawn sample, and the order is load-bearing rather than stylistic:
 * a `Row` measures each unweighted child against the width still unspent, so a `fillMaxWidth()` here
 * placed first would leave the sample behind it a max width of zero, and a fixed size coerced into
 * a zero range is zero.
 */
@Composable
private fun Named(name: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Label(name, AionTheme.typography.drawerItem, AionTheme.colors.textPrimary)
        Label(value, AionTheme.typography.caption, AionTheme.colors.textSecondary)
    }
}

private fun Dp.describe(): String = "${plain(value)}dp"

/** Rounds to three decimals and drops a trailing zero, so a whole token reads `18dp`, not `18.0dp`. */
private fun plain(v: Float): String {
    val rounded = (v * 1000f).roundToInt() / 1000f
    return if (rounded == floor(rounded)) rounded.toInt().toString() else rounded.toString()
}

private fun AnimationSpec<*>.describe(): String = when (this) {
    is TweenSpec<*> -> "${durationMillis}ms tween"
    is SpringSpec<*> -> "spring damping $dampingRatio stiffness $stiffness"
    else -> toString()
}
