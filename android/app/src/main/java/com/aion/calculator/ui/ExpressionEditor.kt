package com.aion.calculator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.aion.calculator.designsystem.components.AION_EXPRESSION_TOUCH_TARGET
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionTypeScale
import kotlin.math.roundToInt

/**
 * The expression line while it is being edited: the model's own text, a caret, and no phone keyboard.
 *
 * ## The decision, and the two facts from Compose's own source that forced it
 *
 * **There is no text field in this file, and that is the fix rather than an omission.** A person
 * reported that tapping the display raised the keyboard, and asked for the display to stay tappable
 * while working only with the app's own keypad. Round 1 removed the `FocusRequester` and left the field,
 * which stopped the first-tap keyboard at the cost of a second tap and an editor with no caret until it
 * was tapped. **That is not "never raises the keyboard" — it is "raises it on the second tap" — and the
 * requirement is absolute, so the arrangement had to change rather than the gesture.**
 *
 * **In compose-foundation 1.7.0 a caret and an IME are the same event, and this is read out of the
 * sources rather than remembered:**
 *
 * - `TextFieldCursor.kt:53` — `if (isWindowFocused && state.hasFocus && value.selection.collapsed …)`.
 *   **The cursor is drawn only while the field holds focus**, and `Modifier.cursor` is a no-op modifier
 *   in the `else` branch, so an unfocused field draws no caret at all.
 * - `CoreTextField.kt:614` — `val showCursor = enabled && !readOnly && windowInfo.isWindowFocused && …`.
 *   **So `readOnly = true` is not the answer the brief offers as a legitimate shape:** it draws no caret
 *   either, and worse, `CoreTextField.kt:617-633` still calls `TextFieldDelegate.restartInput` whenever
 *   `state.hasFocus`, and `restartInput` reaches `InputMethodManager.startInput`, which is what puts the
 *   keyboard up. **`readOnly` therefore costs the caret and does not save the keyboard.**
 *
 * **The only shape in which no code path can raise the IME is one with no field in it to raise it, so
 * that is what this is.** `SoftwareKeyboardController.hide()` on every interaction was the rejected
 * alternative and the brief names why: it is a controller that fights the user, and it is one more thing
 * that has to be right on every path rather than an absence that cannot be wrong.
 *
 * ## What is kept, and what each of those cost
 *
 * | The brief asked for | This file |
 * |---|---|
 * | never raises the IME, at any tap count | **structural** — there is no text field to raise it |
 * | still tappable | `detectTapGestures` places the caret at the character under the finger |
 * | focusable | `Modifier.focusable`, so a screen reader can stop on it |
 * | a visible caret | drawn whenever this composable is composed, not on focus |
 * | selection | **given up** — see below |
 * | whatever the copy path needs | **untouched**: `IconAction.COPY` copies `displayExpression()` |
 *
 * **Character selection is the one thing given up, and the reason is that nothing else in this Compose
 * version provides it.** `Modifier.textSelectionEnabled` does not exist in foundation 1.7.0 — the
 * selection composables that do exist (`SelectionContainer`, `TextSelectionDelegate`,
 * `SimpleLayout`) are all `internal` — **so the only public way to select a *range* of a line is a text
 * field, and a focused text field is the thing this file exists to remove.** The caret is the part a
 * calculator actually needs, because the keypad inserts at the caret and nothing here selects.
 * **`Modifier.selectable` is deliberately not used either**: it selects the element, not a range, and a
 * selected-looking display line on a calculator that cannot then cut it is worse than no selection at all.
 *
 * ## The caret, and how its x is found
 *
 * **The caret is a 2dp box offset by a measured character offset, and the measurement is
 * [TextLayoutResult.getBoundingBox] over a layout produced with the same [androidx.compose.ui.text.TextStyle]
 * the line is drawn in.** That is a text-layout fact rather than a rendering one, so it needs no
 * composition and no `Typeface`, which is why it lives here at all.
 *
 * **The arithmetic and the guard that keeps it off an empty line are in [expressionCaretX], not here.**
 * The guard is there because this call has a precondition this file can be in a state of violating: an
 * empty expression has no index to measure a box in, `getBoundingBox` requires one, **and the line is
 * empty when the app opens.** The measurement is handed over as `layout::getBoundingBox`, so the whole
 * of what is asked of it is one number, and `ExpressionCaretTest` holds the empty case and both ends of
 * the clamp without this module being able to compose anything.
 *
 * **The offset is measured from the *end* of the text, because the line is end-aligned and its right edge
 * is the panel's.** A caret drawn from the left would need the laid-out width of the rendered `Text`,
 * which differs from the measured width the moment the line ellipsises; from the right it is
 * `width - (textWidth - offsetInText)`, and `textWidth` is the measurement this file already made.
 *
 * **The limitation, stated rather than hidden: a line long enough to be ellipsised is measured
 * un-ellipsised, so the caret can land in the wrong column on it.** The resting line this replaces has
 * the same exposure and no caret at all, so this is not a regression; **it is a device item on a long
 * expression**, and the clamp below keeps the caret inside the panel either way.
 *
 * ## The line is one `Text` with two faces in it, and that is not a second composition
 *
 * **Round 1 removed the text field, and this file's KDoc above says why; the consequence for the
 * typeface is recorded here because it is the thing a reader checks first.** The line is drawn from
 * `displayText(...)`, an `AnnotatedString` whose runs carry their own `fontFamily` — Space-Gome for
 * every code point its `cmap` has and Inter for the rest, **so `π` is Inter beside a `2+3` that is
 * Space-Gome, on one line, in one `Text`.** `MultiParagraph` resolves a family per styled run, which
 * is the only place in Compose a single `Text` can hold two faces; a `FontFamily` cannot, because it
 * is matched by weight and never by glyph.
 *
 * **"No longer selectable text" is true and it is not why this works.** The mechanism is spans, and it
 * would work identically inside a `BasicTextField`. **What round 1 bought is that there is no
 * `EditableText` whose annotation could be rewritten by the IME**, so nothing on this line can be
 * re-spanned behind the caret's back — and the caret arithmetic below is safe *because* the measurement
 * and the pixels come from one object rather than from two measurements that happen to agree.
 *
 * ## The 48dp touch target, and it is the design system's token
 *
 * **[AION_EXPRESSION_TOUCH_TARGET] is imported and not copied**, and `CalculatorDisplay` derives the
 * panel's height floor from *its* expression line while this widget is composed in its place — **so a
 * local copy that drifted would make the panel jump on the tap that opened the editor**, which is
 * ruling 6's "nothing may move under a finger" arriving through a touch-target fix. The token is public
 * for exactly this caller and `ControlsTest` holds both uses on the design system's side.
 */
@Composable
internal fun ExpressionEditor(
    text: String,
    cursor: Int,
    onCaretMoved: (cursor: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = AionTheme.colors
    val style = AionTheme.typography.expression
    // **The drawn string, built once and measured three times, and every one of the three has to be
    // this object rather than `AnnotatedString(text)`.** `displayText` splits the line into runs by what
    // each bundled face can draw, so a line carrying `π` is two `TextStyle`s wide — **and a caret placed
    // against the measurement of a one-face string lands in the wrong column of the two-face line it is
    // drawn on.** One local, three uses, and the caret arithmetic below cannot disagree with the pixels.
    val drawn = AionTheme.typography.displayText(text, AionTypeScale.expression)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val caretWidthPx = with(density) { AION_CARET_WIDTH.toPx() }
    val caretColor = SolidColor(colors.textSecondary)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AION_EXPRESSION_TOUCH_TARGET)
            // **Focusable and never asked for focus, which is the whole of the arrangement.** The
            // modifier gives a screen reader something to stop on and gives this box a focus state; it
            // requests nothing, so nothing appears and nothing raises the IME.
            .focusable()
            .semantics { contentDescription = "Expression, with the caret at ${cursor.coerceAtLeast(0)} of ${text.length}" }
            .pointerInput(drawn) {
                val layout = measurer.measure(
                    drawn,
                    style,
                    density = density,
                )
                detectTapGestures { position ->
                    onCaretMoved(
                        layout.getOffsetForPosition(position)
                            .coerceIn(0, text.length),
                    )
                }
            },
    ) {
        val boxWidthPx = with(density) { maxWidth.toPx() }
        val layout: TextLayoutResult = measurer.measure(drawn, style, density = density)
        // **From the end of the text, because the line is end-aligned and its right edge is the panel's.**
        //
        // **`expressionCaretX` rather than the two lines this used to be, and the reason is a crash.**
        // This read `layout.getBoundingBox(cursor.coerceIn(0, text.length)).right`, and `getBoundingBox`
        // is documented as the box of *a character* and validates its offset with
        // `require(offset in text.indices)` — end-exclusive. **So `text.length` was rejected, and that is
        // the empty line on the first tap after launch *and* the resting caret at the end of any
        // non-empty line.** `getCursorRect` is the API for this question — its parameter is documented as
        // "An character offset of the cursor" and its check is `offset in 0..text.length`, with an
        // explicit branch for `offset == length`. The empty case is answered arithmetically inside
        // `expressionCaretX` rather than delegated, and the whole of what is asked of the layout result is
        // one number. **The wiring below, that this composable hands it `layout::getCursorRect`, is a
        // source claim and not a checked one**, which is a fact about this module having no Compose UI
        // testing and not about the guard.
        val caretX = expressionCaretX(
            boxWidthPx = boxWidthPx,
            textWidthPx = layout.size.width.toFloat(),
            caretWidthPx = caretWidthPx,
            cursor = cursor,
            textLength = text.length,
            measureCursorRightPx = { offset -> layout.getCursorRect(offset).right },
        )

        Text(
            text = drawn,
            style = style,
            color = colors.textSecondary,
            maxLines = 1,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            modifier = Modifier
                // **The caret, drawn whenever this composable is composed** — which is the cost round 1
                // left on the device: an editor nobody had tapped was the same picture as the resting line
                // it replaced. **It does not blink**, and that is deliberate: a blink needs a clock and a
                // decision about reduced motion, and a caret that is always there is the property a user
                // of a calculator needs.
                .offset { IntOffset(caretX.roundToInt(), 0) }
                .width(AION_CARET_WIDTH)
                // **As tall as the measured line, and no taller.** A fill-to-parent height here took
                // the whole `BoxWithConstraints` height — during the edit-mode swap that box is measured
                // against the panel's incoming constraints, so the caret's own height is what grew the
                // panel and the keyboard area came up over the keypad with it. The measured text height
                // is the line the caret sits in, in whatever panel the line turns out to live in, and it
                // cannot grow anything: it is a height the `Text` beside it already asked for.
                .height(with(density) { layout.size.height.toDp() })
                .background(caretColor),
        )
    }
}

/**
 * The caret's width, and it is Compose's own figure.
 *
 * **2dp, and not a token.** `CursorBrush.DefaultWidth` is `internal` in this Compose version, so the
 * number this file would otherwise have borrowed is spelled out — **and it is read out of
 * `TextFieldCursor.kt:65`, where the platform's own text cursor is drawn**
 * (`val cursorWidth = DefaultCursorThickness.toPx()`), so it is the same figure rather than a guess.
 * The design system's `AionSpacing` holds gaps and floors rather than ink widths, and this is the only
 * caret this project draws itself — the other two cursors on this screen belong to the engine and are
 * never composed. **It is named here rather than written at the call site for the reason every other
 * measurement in this project is**: nothing in a composable may name a figure.
 */
private val AION_CARET_WIDTH = 2.dp
