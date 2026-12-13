package com.aion.calculator.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aion.calculator.core.GEOMETRY_SHAPES
import com.aion.calculator.core.GeometryAction
import com.aion.calculator.core.GeometryAnswer
import com.aion.calculator.core.GeometryShape
import com.aion.calculator.core.geometryActionFor
import com.aion.calculator.designsystem.components.ConverterKeypadSheet
import com.aion.calculator.designsystem.components.KeySpec
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionShapes
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.di.LocalAppContainer
import com.aion.calculator.settings.AppSettings
import kotlin.math.cos
import kotlin.math.sin

/** The screen's title, which [ScreenHeader] draws and a screen reader speaks first. */
private const val SCREEN_TITLE = "Geometry"

/** The placeholder and accessibility name of the shape search field. */
private const val GEOMETRY_SEARCH_PLACEHOLDER = "Search shapes"

/** The empty-filter sentence, drawn in place of the grid when a query matches nothing. */
private const val GEOMETRY_NO_MATCHES = "No shapes match your search"

/**
 * Shape-card geometry from the matte preview: eighteen-dp corners, twelve-dp grid gaps and a
 * fifty-two-dp drawing above the name. The detail card uses the same radius so the grid and the
 * selected shape read as one family rather than two generations of card.
 */
/** The search field's height: a full touch target with room to spare over one text line. */
private val GEOMETRY_SEARCH_HEIGHT = 56.dp

private val GEOMETRY_CARD_RADIUS = 18.dp
private val GEOMETRY_GRID_GAP = 12.dp
private val GEOMETRY_OUTLINE_SIZE = 52.dp
private val GEOMETRY_DETAIL_VALUE_MIN_WIDTH = 92.dp

/**
 * The geometry screen: searchable shape cards, one selected detail card, and the shared numeric
 * keypad sheet for the numbers (spec D13, D12).
 *
 * ## Matte preview layout
 *
 * **The screen sits on the accent aurora like every other screen**, and its own surfaces are
 * ordinary opaque cards. Tapping a card selects that shape; the selected shape's inputs and live
 * figures are drawn in the detail card below the grid. The search field filters the grid by shape
 * name or output label without changing the selected shape underneath it.
 *
 * ## The keypad is the converter's, and so is the press map's shape
 *
 * **[ConverterKeypadSheet] draws the design system's fourteen-key table, and [geometryActionFor]
 * pairs it with geometry actions by spec** — the same arrangement pinned by `GeometryKeypadTest`.
 * The sheet opens exactly while an input has focus.
 *
 * ## What this screen deliberately does not do
 *
 * **No animation of its own.** The sheets arrive on the motion tokens the converter already uses;
 * selection and filtering are immediate.
 */
@Composable
internal fun GeometryScreen(
    settings: AppSettings,
    onNumericSheetVisibilityChanged: (Boolean) -> Unit = {},
) {
    val geometry = LocalAppContainer.current.geometryCore
    val viewModel: GeometryViewModel = viewModel(
        factory = remember(geometry) { GeometryViewModel.factory(geometry) },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val answers = geometry.answers(state)
    val view = LocalView.current

    var geometryQuery by rememberSaveable { mutableStateOf("") }
    val query = geometryQuery.trim()
    val visibleShapes = if (query.isEmpty()) {
        GEOMETRY_SHAPES
    } else {
        GEOMETRY_SHAPES.filter { shape ->
            shape.name.contains(query, ignoreCase = true) ||
                shape.outputs.any { output -> output.label.contains(query, ignoreCase = true) }
        }
    }
    val selectedShape = GEOMETRY_SHAPES.firstOrNull { it.id == state.shapeId } ?: GEOMETRY_SHAPES.first()

    val onKey: (KeySpec) -> Unit = { spec ->
        if (settings.hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
        // `null` for a spec the sheet's own gallery frame could pass: the sheet draws a fixed
        // table this map covers in full, so a miss can only be dropped rather than dispatched.
        geometryActionFor(spec)?.let(viewModel::onAction)
    }

    // **The tab bar leaves while the keypad sheet is up, reported from the focused input** — the
    // fact that already drives the sheet's `visible` below, so the bar cannot disagree with it.
    // The dispose reset guards against leaving this screen with an input focused.
    LaunchedEffect(state.focused) {
        onNumericSheetVisibilityChanged(state.focused != null)
    }
    DisposableEffect(Unit) {
        onDispose { onNumericSheetVisibilityChanged(false) }
    }

    // **While an input is focused, back closes the keypad sheet first.** Geometry is a tab
    // place, so an unfocused back belongs to the graph; keyed to the same `focused` fact as the
    // sheet and the tab-bar report above, so the three can never disagree about whether it is up.
    BackHandler(enabled = state.focused != null) {
        viewModel.onAction(GeometryAction.DismissInput)
    }

    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(AionTheme.colors.bgBase),
        ) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    ScreenHeader(title = SCREEN_TITLE)
                    GeometrySearchField(
                        query = geometryQuery,
                        onQueryChange = { geometryQuery = it },
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(GEOMETRY_GRID_GAP),
                        verticalArrangement = Arrangement.spacedBy(GEOMETRY_GRID_GAP),
                    ) {
                        if (visibleShapes.isEmpty()) {
                            item(span = { GridItemSpan(2) }) {
                                Text(
                                    text = AionTheme.typography.displayText(
                                        GEOMETRY_NO_MATCHES,
                                        AionTypeScale.drawerItem,
                                    ),
                                    color = AionTheme.colors.textSecondary,
                                    style = AionTheme.typography.drawerItem,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                        items(visibleShapes, key = { it.id }) { shape ->
                            GeometryShapeCard(
                                shape = shape,
                                selected = shape.id == state.shapeId,
                                onSelect = { viewModel.onAction(GeometryAction.SelectShape(shape.id)) },
                            )
                        }
                    }
                    GeometryDetailCard(
                        shape = selectedShape,
                        typed = state.inputs,
                        answers = answers,
                        focused = state.focused,
                        onFocusInput = { viewModel.onAction(GeometryAction.FocusInput(it)) },
                    )
                    if (answers.refusal != null) {
                        Text(
                            text = AionTheme.typography.displayText(answers.refusal, AionTypeScale.caption),
                            color = AionTheme.colors.statusDestructive,
                            style = AionTheme.typography.caption,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        // **Open exactly while an input has focus** — [GeometryAction.FocusInput] toggles it, a
        // second tap on the row closes it, and the sheet's dismissal clears it.
        ConverterKeypadSheet(
            visible = state.focused != null,
            modifier = Modifier.fillMaxSize(),
            onKey = onKey,
            onDismiss = { viewModel.onAction(GeometryAction.DismissInput) },
        )
    }
}

/** The preview's search row: an ordinary raised card with one-line filtering text inside it. */
@Composable
private fun GeometrySearchField(query: String, onQueryChange: (String) -> Unit) {
    val colors = AionTheme.colors
    val type = AionTheme.typography
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GEOMETRY_SEARCH_HEIGHT)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.bgRaised)
            .border(AionShapes.matteHairline, colors.bgMatteHairline, RoundedCornerShape(12.dp))
            .padding(horizontal = AionSpacing.keyGap, vertical = AionSpacing.keyGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Search,
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(24.dp),
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = type.drawerItem.copy(color = colors.textPrimary),
            cursorBrush = SolidColor(colors.accentText),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                capitalization = KeyboardCapitalization.None,
            ),
            modifier = Modifier
                .weight(1f)
                .padding(start = AionSpacing.keyGap)
                .semantics { contentDescription = GEOMETRY_SEARCH_PLACEHOLDER },
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = type.displayText(GEOMETRY_SEARCH_PLACEHOLDER, AionTypeScale.drawerItem),
                            color = colors.textTertiary,
                            style = type.drawerItem,
                        )
                    }
                    inner()
                }
            },
        )
    }
}

/**
 * One selectable shape card: the shape drawn inside the card, its name, and the figures it can
 * answer. The selected card carries the accent border and outline; tapping anywhere selects it.
 */
@Composable
private fun GeometryShapeCard(
    shape: GeometryShape,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GEOMETRY_CARD_RADIUS))
            .background(if (selected) colors.accentWash else colors.bgRaised)
            .border(
                AionShapes.matteHairline,
                if (selected) colors.accentPrimary else colors.bgMatteHairline,
                RoundedCornerShape(GEOMETRY_CARD_RADIUS),
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = AionSpacing.keyGap, vertical = AionSpacing.keyGap),
    ) {
        GeometryShapeOutline(shape = shape, selected = selected)
        Text(
            text = AionTheme.typography.displayText(shape.name, AionTypeScale.keyLabelFn),
            style = AionTheme.typography.keyLabelFn,
            color = if (selected) colors.accentText else colors.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = AionSpacing.keyGap),
        )
        Text(
            text = AionTheme.typography.displayText(shape.outputSummary(), AionTypeScale.caption),
            style = AionTheme.typography.caption,
            color = colors.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = AionSpacing.keyGap),
        )
    }
}

/** The small caption under a shape's name: its outputs, with the ellipse perimeter marked approximate. */
private fun GeometryShape.outputSummary(): String =
    outputs.joinToString(" · ") { output ->
        if (approximates != null && output.label == "perimeter") "≈ ${output.label}" else output.label
    }

/**
 * The selected shape's detail card: pill value fields on the right of each input label, then the
 * live figures. The refusal is intentionally not drawn here; the screen draws it once below.
 */
@Composable
private fun GeometryDetailCard(
    shape: GeometryShape,
    typed: Map<String, String>,
    answers: GeometryAnswer,
    focused: String?,
    onFocusInput: (String) -> Unit,
) {
    val colors = AionTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(GEOMETRY_CARD_RADIUS))
            .background(colors.bgRaised)
            .border(AionShapes.matteHairline, colors.bgMatteHairline, RoundedCornerShape(GEOMETRY_CARD_RADIUS))
            .padding(vertical = AionSpacing.keyGap),
    ) {
        for (input in shape.inputs) {
            val value = typed[input.name] ?: ""
            val isFocused = focused == input.name
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onFocusInput(input.name) }
                    .padding(horizontal = AionSpacing.keyGap, vertical = AionSpacing.keyGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AionTheme.typography.displayText(input.label, AionTypeScale.drawerItem),
                    style = AionTheme.typography.drawerItem,
                    color = if (isFocused) colors.textPrimary else colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Box(
                    modifier = Modifier
                        .widthIn(min = GEOMETRY_DETAIL_VALUE_MIN_WIDTH)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.bgFlatFill)
                        .border(
                            AionShapes.matteHairline,
                            if (isFocused) colors.accentPrimary else colors.bgMatteHairline,
                            RoundedCornerShape(10.dp),
                        )
                        .padding(horizontal = AionSpacing.keyGap, vertical = AionSpacing.keyGap),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Text(
                        text = AionTheme.typography.displayText(
                            if (isFocused) {
                                (value.ifEmpty { "·" }) + "|"
                            } else {
                                value.ifEmpty { "·" }
                            },
                            AionTypeScale.keyLabelFn,
                        ),
                        style = AionTheme.typography.keyLabelFn,
                        color = if (isFocused) colors.accentText else colors.textPrimary,
                        textAlign = TextAlign.End,
                    )
                }
            }
        }
        if (shape.outputs.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = AionSpacing.keyGap)
                    .height(AionShapes.matteHairline)
                    .background(colors.bgFlatRule),
            )
        }
        for (output in shape.outputs) {
            val figure = answers.figures[output.label]
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AionSpacing.keyGap, vertical = AionSpacing.keyGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = AionTheme.typography.displayText(output.label, AionTypeScale.drawerItem),
                    style = AionTheme.typography.drawerItem,
                    color = colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = AionTheme.typography.displayText(figure ?: "—", AionTypeScale.keyLabelFn),
                    style = AionTheme.typography.keyLabelFn,
                    color = colors.textPrimary,
                    textAlign = TextAlign.End,
                )
            }
        }
        if (answers.approximates != null) {
            Text(
                text = AionTheme.typography.displayText(answers.approximates, AionTypeScale.caption),
                style = AionTheme.typography.caption,
                color = colors.textSecondary,
                modifier = Modifier.padding(
                    start = AionSpacing.keyGap,
                    end = AionSpacing.keyGap,
                    top = AionSpacing.keyGap,
                ),
            )
        }
    }
}

/** Draws one shape's outline inside its card, in the accent when selected and secondary ink otherwise. */
@Composable
private fun GeometryShapeOutline(shape: GeometryShape, selected: Boolean) {
    val colors = AionTheme.colors
    val strokeColor = if (selected) colors.accentPrimary else colors.textSecondary
    Canvas(modifier = Modifier.size(GEOMETRY_OUTLINE_SIZE)) {
        val stroke = Stroke(
            width = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        )
        fun point(x: Float, y: Float) = Offset(size.width * x, size.height * y)
        fun outline(points: List<Offset>) = drawGeometryPath(points, strokeColor, stroke)
        val radius = minOf(size.width, size.height) * 0.38f

        when (shape.id) {
            "square" -> drawRect(
                color = strokeColor,
                topLeft = point(0.18f, 0.18f),
                size = Size(size.width * 0.64f, size.height * 0.64f),
                style = stroke,
            )
            "rectangle" -> drawRect(
                color = strokeColor,
                topLeft = point(0.12f, 0.26f),
                size = Size(size.width * 0.76f, size.height * 0.48f),
                style = stroke,
            )
            "triangle" -> outline(
                listOf(point(0.24f, 0.85f), point(0.50f, 0.15f), point(0.76f, 0.85f)),
            )
            "right-triangle" -> outline(
                listOf(point(0.20f, 0.18f), point(0.20f, 0.85f), point(0.82f, 0.85f)),
            )
            "parallelogram" -> outline(
                listOf(
                    point(0.28f, 0.22f), point(0.80f, 0.22f),
                    point(0.68f, 0.80f), point(0.16f, 0.80f),
                ),
            )
            "trapezoid" -> outline(
                listOf(
                    point(0.28f, 0.26f), point(0.68f, 0.26f),
                    point(0.84f, 0.80f), point(0.12f, 0.80f),
                ),
            )
            "circle" -> {
                drawCircle(color = strokeColor, radius = radius, center = center, style = stroke)
                drawCircle(color = strokeColor, radius = 2.5.dp.toPx(), center = center)
            }
            "ellipse" -> drawOval(
                color = strokeColor,
                topLeft = point(0.07f, 0.27f),
                size = Size(size.width * 0.86f, size.height * 0.46f),
                style = stroke,
            )
            "regular-polygon" -> outline(
                listOf(
                    point(0.50f, 0.10f), point(0.85f, 0.30f), point(0.85f, 0.70f),
                    point(0.50f, 0.90f), point(0.15f, 0.70f), point(0.15f, 0.30f),
                ),
            )
            "sector" -> {
                val startAngle = -90f
                val sweepAngle = 115f
                drawArc(
                    color = strokeColor,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = point(0.12f, 0.12f),
                    size = Size(size.width * 0.76f, size.height * 0.76f),
                    style = stroke,
                )
                val endRadians = Math.toRadians((startAngle + sweepAngle).toDouble())
                val arcRadius = size.width * 0.38f
                val end = Offset(
                    x = center.x + arcRadius * cos(endRadians).toFloat(),
                    y = center.y + arcRadius * sin(endRadians).toFloat(),
                )
                drawLine(strokeColor, start = center, end = point(0.50f, 0.12f), strokeWidth = stroke.width, cap = StrokeCap.Round)
                drawLine(strokeColor, start = center, end = end, strokeWidth = stroke.width, cap = StrokeCap.Round)
            }
            "cube" -> {
                val frontTopLeft = point(0.18f, 0.32f)
                val frontSize = Size(size.width * 0.56f, size.height * 0.56f)
                val backTopLeft = point(0.34f, 0.14f)
                drawRect(strokeColor, topLeft = backTopLeft, size = frontSize, style = stroke)
                drawRect(strokeColor, topLeft = frontTopLeft, size = frontSize, style = stroke)
                drawLine(strokeColor, frontTopLeft, backTopLeft, stroke.width, StrokeCap.Round)
                drawLine(
                    strokeColor,
                    Offset(frontTopLeft.x + frontSize.width, frontTopLeft.y),
                    Offset(backTopLeft.x + frontSize.width, backTopLeft.y),
                    stroke.width,
                    StrokeCap.Round,
                )
                drawLine(
                    strokeColor,
                    Offset(frontTopLeft.x, frontTopLeft.y + frontSize.height),
                    Offset(backTopLeft.x, backTopLeft.y + frontSize.height),
                    stroke.width,
                    StrokeCap.Round,
                )
            }
            "box" -> {
                val frontTopLeft = point(0.12f, 0.34f)
                val frontSize = Size(size.width * 0.62f, size.height * 0.48f)
                val backTopLeft = point(0.28f, 0.16f)
                drawRect(strokeColor, topLeft = backTopLeft, size = frontSize, style = stroke)
                drawRect(strokeColor, topLeft = frontTopLeft, size = frontSize, style = stroke)
                drawLine(strokeColor, frontTopLeft, backTopLeft, stroke.width, StrokeCap.Round)
                drawLine(
                    strokeColor,
                    Offset(frontTopLeft.x + frontSize.width, frontTopLeft.y),
                    Offset(backTopLeft.x + frontSize.width, backTopLeft.y),
                    stroke.width,
                    StrokeCap.Round,
                )
                drawLine(
                    strokeColor,
                    Offset(frontTopLeft.x, frontTopLeft.y + frontSize.height),
                    Offset(backTopLeft.x, backTopLeft.y + frontSize.height),
                    stroke.width,
                    StrokeCap.Round,
                )
            }
            "sphere" -> {
                drawCircle(color = strokeColor, radius = radius, center = center, style = stroke)
                drawOval(
                    color = strokeColor,
                    topLeft = point(0.22f, 0.38f),
                    size = Size(size.width * 0.56f, size.height * 0.24f),
                    style = stroke,
                )
            }
            "cylinder" -> {
                drawOval(
                    color = strokeColor,
                    topLeft = point(0.22f, 0.14f),
                    size = Size(size.width * 0.56f, size.height * 0.20f),
                    style = stroke,
                )
                drawLine(
                    strokeColor,
                    start = point(0.22f, 0.24f),
                    end = point(0.22f, 0.68f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    strokeColor,
                    start = point(0.78f, 0.24f),
                    end = point(0.78f, 0.68f),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
                drawArc(
                    color = strokeColor,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = point(0.22f, 0.58f),
                    size = Size(size.width * 0.56f, size.height * 0.20f),
                    style = stroke,
                )
            }
            else -> drawCircle(color = strokeColor, radius = radius, center = center, style = stroke)
        }
    }
}

/** The closed polyline used by the polygonal outlines. */
private fun DrawScope.drawGeometryPath(points: List<Offset>, color: Color, stroke: Stroke) {
    val path = Path()
    points.firstOrNull()?.let { path.moveTo(it.x, it.y) }
    points.drop(1).forEach { path.lineTo(it.x, it.y) }
    path.close()
    drawPath(path = path, color = color, style = stroke)
}
