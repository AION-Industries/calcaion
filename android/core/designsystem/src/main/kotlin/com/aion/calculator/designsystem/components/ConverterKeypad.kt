package com.aion.calculator.designsystem.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.text
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * How many columns wide the converter's keypad is, and **a named constant because a composable and a
 * table both have to agree about it.**
 *
 * **Three, and the arithmetic that fixes it is the count of keys.** A converter's keypad is ten digits
 * plus `.`, `⌫`, `AC` and `±` — **fourteen, which is not divisible by four**, and the design spec's §7.2
 * describes a "4-row keypad". Four rows of four is sixteen cells for fourteen keys, **so two of them
 * would have to be fillers or a duplicated key, and this project has removed both shapes from this
 * codebase more than once** (`KeypadKeys`'s own KDoc records that a keypad's *shape* is data precisely
 * because a picture cannot be reviewed).
 *
 * **Three columns by five rows holds the same fourteen keys with every row full**: `AC ± ⌫`, `7 8 9`,
 * `4 5 6`, `1 2 3`, `0 .` — where `0` spans the two cells the row's last key would otherwise have taken,
 * which is the §4.8 "doubled `0`" the calculator's own bottom row already uses. **It is also the layout every
 * phone dialler uses**, and a converter's keypad *is* a dialler.
 *
 * ## `0` is on the **left** of the last row, and it was on the right
 *
 * **The user moved it, and the reason is reach rather than symmetry.** `0` is the most-pressed key on the
 * keypad, and **every phone dialler puts it at the start of the bottom row** where a right thumb lands
 * without the hand shifting. Laid out as `. 0` it sits at the *end* of the row, which is both further from
 * that arc and — the part the user actually reported — **visually off the column its own digits sit in**,
 * so the key reads as belonging to the row above rather than to `1 2 3` above it.
 *
 * **A bottom row is the one row where left-right is not a preference.** `AC` and `⌫` are one press each
 * per conversion; `0` is pressed for every digit of every number.
 *
 * ## Five rows rather than the spec's four, and §7.2's conclusion is unaffected either way
 *
 * **§7.2 budgets the keypad at four rows and 240dp to reach its own conclusion**, which is D11's: fixed
 * chrome plus a keypad on the screen leaves the unit list three of seventeen rows, so the keypad has to
 * be a sheet. **With the keypad lifted into a sheet its row count is the sheet's content and nothing
 * else**, so five rows instead of four changes the sheet's height and not the screen's chrome — and the
 * screen's chrome is the number §7.2 adds up. **A layout that hit four rows only by dropping `AC` or
 * `±` would buy one row at the cost of not being able to clear the field or type a negative**, and
 * `-40 °C → -40 °F` is the spec's own pinned round-trip (§12.1).
 *
 * **`ConverterKeypadTest` holds every row against this constant**, so a row that stopped summing to
 * three is a failing test rather than a hole at the trailing end — the same shape `KeyBlock`'s KDoc
 * arrived at for the four-column blocks.
 */
internal const val CONVERTER_COLUMNS = 3

/**
 * The converter's keypad, as fourteen [KeySpec]s in five rows of three columns.
 *
 * ## There is **no `=`**, and its absence is the feature rather than an omission
 *
 * **Design spec §9.1: "There is no `=` key and none is added: the result is already on screen, so `=`
 * would be a key that does nothing."** Every figure the `=` would produce is already in the target hero
 * and in all seventeen rows, updating as the user types — so a commit key would be a control whose only
 * possible effect is to make the user believe something has been committed when nothing has.
 * **This is the same argument that removes the settling gesture from the history: §9.1 makes "one row per
 * settled conversion" a *rule* about the identity pair rather than something a user performs.**
 *
 * ## Fourteen keys, and each is named by what it does
 *
 * - `AC` clears the source. It is [KeyRole.DESTRUCTIVE] and therefore drawn in `statusDestructive`,
 *   **which is the only destructive key in the app** — and the reason it is one is that a field the user
 *   can clear without any way to undo it is worth marking.
 * - `±` toggles the sign. [KeyRole.OPERATOR], **because it is the converter's only operation and it acts on
 *   the expression rather than inserting a character** — §4.8's "keys are dispatched on their role, never
 *   on their caption", so this key's role is the operation it is even though the calculator's `±` shares
 *   the glyph.
 * - `⌫` deletes. [KeyRole.OPERATOR] for the same reason `KeypadKeys`'s KDoc gives for its absence of a
 *   backspace on the keypad: **backspace is an edit, and the converter's field is a painted surface
 *   rather than a text field, so the key *is* the only way to delete a character.**
 * - `.` and the ten digits are [KeyRole.NUMBER] — the neutral face [keyFaceFor] gives every digit key
 *   in the app, so the digits read the same on this sheet as on the calculator.
 *
 * ## `0` spans two columns, and the row is still full
 *
 * **The sum, not the count, is what says the row is full** — [rowWeight] exists for exactly this case and
 * `KeyBlock`'s KDoc names it. A check on the row's *length* would call `AC ± ⌫` and `. 0` short, and both
 * are three of three.
 *
 * ## The labels are drawn from this table rather than spelled at the call site
 *
 * **`ConverterKeypad` maps a `KeySpec` to a pill [AionPillKey] by hand**, so there is no `KeyBlock`:
 * `KeyBlock` draws `CalculatorKey` at the calculator's own key sizes, and a sheet keypad's pills are a
 * different component rather than a differently-configured one. **[AionDrawnText] walks this
 * table the way it walks the calculator's**, so every caption here is inside the glyph-coverage and the
 * key-width checks without anybody remembering to add them.
 */
internal object ConverterKeys {

    /** See [CONVERTER_COLUMNS]. */
    val ROWS: KeyRows = listOf(
        listOf(
            KeySpec("AC", "clear the source value", KeyRole.DESTRUCTIVE),
            KeySpec("±", "change sign", KeyRole.OPERATOR),
            KeySpec(BACKSPACE_GLYPH, "delete the last character", KeyRole.OPERATOR),
        ),
        listOf(
            KeySpec("7", "seven", KeyRole.NUMBER),
            KeySpec("8", "eight", KeyRole.NUMBER),
            KeySpec("9", "nine", KeyRole.NUMBER),
        ),
        listOf(
            KeySpec("4", "four", KeyRole.NUMBER),
            KeySpec("5", "five", KeyRole.NUMBER),
            KeySpec("6", "six", KeyRole.NUMBER),
        ),
        listOf(
            KeySpec("1", "one", KeyRole.NUMBER),
            KeySpec("2", "two", KeyRole.NUMBER),
            KeySpec("3", "three", KeyRole.NUMBER),
        ),
        listOf(
            KeySpec("0", "zero", KeyRole.NUMBER, columns = 2),
            KeySpec(".", "decimal point", KeyRole.NUMBER),
        ),
    )
}

/**
 * The `⌫` glyph, **and a named constant so `AionDrawnText`'s walk reaches it.**
 *
 * **The same argument as [SWAP_GLYPH]**: a character written at a call site is one no coverage assertion
 * can see, and `AionGlyphFontTest`'s claim is that a caption added with an exotic character is covered
 * *because the walk reached it*. This one is written into [ConverterKeys] rather than at a call site for
 * the stronger reason — it is a table entry, so it is covered by construction.
 *
 * **U+232B rather than the ASCII `⌫`-lookalike there is not**, and the glyph is what a phone dialler
 * shows on every platform this app runs on. **`KeypadKeys.BACKSPACE_LABEL` is the word, and it is a word
 * and not this glyph**: that constant is what `LayoutSampleTest` asserts the *calculator's* keypad does
 * not contain, and the two must not be conflated — the converter's keypad has backspace on purpose where
 * the calculator's has none.
 */
internal const val BACKSPACE_GLYPH = "⌫"

/**
 * The sheet-only closing key, **named so the sheet can recognise it without dispatching on a caption
 * anywhere else**.
 *
 * Matte revision, from the preview: the numeric sheet's bottom row is `0` · `.` · `Done`, one column
 * each. `Done` is deliberately **not** a row of [ConverterKeys.ROWS] — that table is the fourteen
 * numeric keys the converter, geometry and matrix dispatch maps are zipped against, and a fifteenth
 * entry would break every one of those alignments. Instead [ConverterKeypad] draws it only when the
 * caller passes an `onDone` (the sheet does; the matrix's inline keypad does not), and a press on it
 * never reaches `onKey` at all: it dismisses the sheet, which is the only thing "Done" can mean on a
 * keypad whose result is already live.
 */
internal const val DONE_KEY_LABEL = "Done"

/** See [DONE_KEY_LABEL]: the one spec the sheet draws beyond the fourteen-key table. */
internal val DONE_KEY = KeySpec("Done", "finish entering the value", KeyRole.OPERATOR)

/**
 * The converter's keypad, published so `:app` can hold its own dispatch against it without reflection.
 *
 * ## Why this object exists, and it is [KeypadTables]'s argument a second time
 *
 **`:app` has to turn the `KeySpec` the design system hands back on a press into a
 * [com.aion.calculator.core.ConvertAction], and §4.8's rule is that dispatch is on a semantic role and never
 * on a caption.** So `:app` needs the *table* to build that map from — **and a table it cannot read is a
 * table whose alignment with the app's dispatch nothing can check.** `KeypadTables` was made for exactly
 * this against the calculator's two blocks, and `KeypadTest` is the test that holds the alignment.
 *
 ## Accessors and not a second copy of the rows
 *
 **[converter] hands back [ConverterKeys.ROWS] itself rather than a list written out here**, so this object
 contains no caption, no description and no role of its own. **A copy would agree until somebody edited
 one**, which is the drift every "the block is ..." comment in this module exists to prevent — and
 [CONVERTER_COLUMNS] is a `const val` beside the table rather than a restatement of the table's width.
 *
 ## Read-only, at every level, for [KeypadTables]'s reason
 *
 **A [List] and not a `MutableList`,** so a caller who casts its way to one gets an
 * `UnsupportedOperationException` rather than a keypad edited behind the screen's back. [KeySpec] is a data
 * class of `val`s, so there is no third level to defend either.
 */
object ConverterTables {

    /**
     * The converter's keypad as this module draws it: five rows, [columns] wide.
     *
     * **A `get()` and not a copied `val`,** so this stays the module's own list even if [ConverterKeys.ROWS]
     * ever becomes a function. The read-only promise is easier to keep on a reference than on a copy, and a
     * copy is a second thing that can fall behind.
     */
    val converter: KeyRows get() = ConverterKeys.ROWS

    /**
     * How wide the grid is, **published beside the rows so `:app` can check its own row sums against the
     * same number this module's rows do.**
     *
     * **A `val` and not an `Int` literal in `:app`,** because the failure it prevents is a row that is one
     * column short: **the number is the same one `ConverterScreenTest` walks the table against**, so there
     * is one figure rather than three.
     */
    val columns: Int get() = CONVERTER_COLUMNS
}

/**
 * The converter's keypad: fourteen pill keys in five rows, drawn from [ConverterKeys.ROWS].
 *
 * ## It draws no `KeyBlock`, and the reason is a shape
 *
 * **`KeyBlock` is a four-column grid of [CalculatorKey]s, and a sheet keypad's keys are pills that take
 * their cell's whole width** — the iOS redesign's task 5, which replaced the round 48dp circles this
 * keypad drew until then. **Reusing `KeyBlock` would have meant overriding [CalculatorKey]'s height
 * clamp and its corner shape, and both are its contract rather than its defaults**: the clamp is
 * §4.11's `[54, 76]dp`. **So the row/cell weighting is reproduced here over [AionPillKey] instead** —
 * twelve lines, and [rowWeight] is reused so the "every row divides its width into exactly three"
 * rule is one function rather than two.
 *
 * ## No ripple, no press scale on the grid, and no hints
 *
 * **Every key is an [AionPillKey], which carries the shared press fraction and `indication = null`.** The
 * converter's keys are pressed *faster* than the calculator's — three to ten times a second is the rate
 * §8.1 assumes — **which is exactly the condition under which a forgotten reduced-motion gate in a
 * hand-copied press treatment shows**, and `PressFraction`'s KDoc records six copies of that treatment
 * before it became one function. There is no copy here.
 *
 * ## The rows are a parameter with a default, and the default is what the app draws
 *
 * **[rows] exists so a gallery frame can draw a narrower keypad without inventing a table** — the same
 * reason `KeyBlock` takes `rows` rather than reading `KeypadKeys.ROWS` itself. **A gallery that passed its
 * own table would be a second copy of this one**, which is the drift `KeypadTables`' KDoc exists to
 * prevent.
 */
@Composable
fun ConverterKeypad(
    onKey: (KeySpec) -> Unit,
    modifier: Modifier = Modifier,
    rows: KeyRows = ConverterKeys.ROWS,
    onDone: (() -> Unit)? = null,
) {
    // The sheet's bottom row, matte revision: `0` · `.` · `Done`, one column each, where the
    // fourteen-key table's doubled `0` is a two-column key. The table itself is untouched — the
    // dispatch maps in `:app` are zipped against it by spec equality, spans included — so the
    // redrawn `0` is dispatched as the table's own spec below, and `Done` never reaches `onKey`.
    val lastRow = rows.lastOrNull().orEmpty()
    val tableZero = lastRow.firstOrNull { it.label == "0" }
    val tableDecimal = lastRow.firstOrNull { it.label == "." }
    val sheetMode = onDone != null && tableZero != null && tableDecimal != null
    val shownRows: KeyRows = if (sheetMode) {
        rows.dropLast(1) + listOf(
            listOf(tableZero!!.copy(columns = 1), tableDecimal!!, DONE_KEY),
        )
    } else {
        rows
    }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        for (row in shownRows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
            ) {
                for (key in row) {
                    // The cell is the key's width via its weight, and a pill key takes the
                    // whole cell: the iOS redesign (task 5) replaced the centred 48dp
                    // circles with stadium pills, so a row reads as three keys rather than
                    // three circles with the row's slack around them. Height is the pill's
                    // own pinned [PILL_KEY_HEIGHT]; the keypad's total is
                    // [CONVERTER_KEYPAD_HEIGHT], which `ConverterScreenTest` pins.
                    Box(modifier = Modifier.weight(key.columns.toFloat())) {
                        ConverterKey(
                            label = key.label,
                            contentDescription = key.contentDescription,
                            role = key.role,
                            onClick = {
                                when {
                                    key == DONE_KEY -> onDone?.invoke()
                                    // The sheet's one-column `0` is the table's two-column spec
                                    // redrawn; dispatch the spec the maps were zipped against.
                                    sheetMode && key.label == "0" -> onKey(tableZero!!)
                                    else -> onKey(key)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

/**
 * How tall the keypad is, and **a named value because the sheet's height budget needs a number.**
 *
 * **Five rows of [PILL_KEY_HEIGHT] plus four [AionSpacing.keyGap]s: 284dp.** Derived rather
 * than written so the budget moves with the pill token — a hard-coded 284dp would be a
 * second copy of the sum that nothing could fail on. `ConverterScreenTest` pins the
 * derivation and the literal both.
 *
 * This replaces the round-keypad era's width ceiling. Pills take their cell's width by
 * design, so there is no maximum width to state: on a wider sheet the pills are wider
 * stadiums, which is what a pill is for, where three 128dp circles would have been a
 * different component wearing the round key's name.
 */
internal val CONVERTER_KEYPAD_HEIGHT: Dp =
    PILL_KEY_HEIGHT * ConverterKeys.ROWS.size + AionSpacing.keyGap * (ConverterKeys.ROWS.size - 1)

/**
 * A pill key drawn from a [KeySpec], so the converter's grid and this module's own caption walk read
 * the same four values the way `CalculatorKey` does.
 *
 * **The face is [keyFaceFor]'s, exactly as `CalculatorKey`'s is** — `OPERATOR` pills take colour one,
 * digits stay neutral, and `DESTRUCTIVE` keeps the neutral face with the destructive label, because
 * `AC` on the converter clears a field and a key that destroys what the user typed should not look
 * like a key that operates on it.
 *
 * **`±` and `⌫` are `OPERATOR` and not `FUNCTION`**, so they draw at `keyLabel`'s 22sp rather than
 * `keyLabelFn`'s 17sp — **the same judgement `KeypadKeys` makes about its own `±`, for the same reason:
 * these keys are in the rows a thumb lands on first and 17sp is too small there.** §4.10's own width
 * check (`AionGlyphFontTest`'s key-label test) is what says neither glyph overflows its pill.
 */
@Composable
private fun ConverterKey(
    label: String,
    contentDescription: String,
    role: KeyRole,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A pill key ([AionPillKey]) since the iOS redesign's task 5: the face, the press
    // and the label colour are `keyFaceFor`'s — the calculator keys' mapping, so the
    // accent rule holds on this keypad too — and `±`/`⌫` remain `OPERATOR` at
    // `keyLabel`'s 22sp for the reason this function's KDoc above has always given.
    AionPillKey(
        label = label,
        contentDescription = contentDescription,
        role = role,
        onClick = onClick,
        modifier = modifier,
    )
}

/**
 * A small centred caption above a block of keys, and **the one place a design-system key grid says
 * something in words.**
 *
 * **It exists for the search sheet's empty result and for nothing else**, and it is a caption rather
 * than an error treatment deliberately: a query matching nothing is a *fact about the query*, not a
 * failure, so it is `textTertiary` and not `statusDestructive`. **A destructive colour on "nothing
 * matches" would teach the reader that red means something is broken, and this app has one meaning for
 * red.**
 *
 * **`maxLines = 2` rather than one, because a query is arbitrary text** and a single-line `Text` in a
 * `Column` that is not scrollable either ellipsises or overflows depending on the caller's arrangement —
 * and this caption is the only thing in a sheet that can be long. **Two lines is a bound, not a
 * prediction.**
 */
@Composable
internal fun ConverterCaption(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = AionTheme.typography.displayText(text, AionTypeScale.caption),
        color = AionTheme.colors.textTertiary,
        style = AionTheme.typography.caption,
        textAlign = TextAlign.Center,
        maxLines = CAPTION_MAX_LINES,
        modifier = modifier.padding(horizontal = AionSpacing.keyGap),
    )
}

/** See [ConverterCaption]: two lines, because a search query is arbitrary text. */
private const val CAPTION_MAX_LINES = 2