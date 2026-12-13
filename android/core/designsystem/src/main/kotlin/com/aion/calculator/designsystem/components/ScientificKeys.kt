package com.aion.calculator.designsystem.components

/**
 * The scientific block: the base layer and the second layer behind `2nd`, as two tables of four rows
 * of four.
 *
 * **The block is two whole layers and not one layer plus a shifted row, and the reason is that `2nd`
 * reveals a different set rather than rewriting one line of the same one.** Until this task `2nd`
 * substituted a single row — `sin cos tan log` became `sinh cosh tanh log_b` and the other three
 * rows were untouched — so the block was one table with an edit inside it. **The second layer is
 * `2nd cot sec csc` · `sinh cosh tanh arcsin` · `arccos arctan arccot |x|` · `log_b arcsinh arccosh
 * arctanh`: four rows of four against the base layer's four, and fifteen of its sixteen keys are keys
 * the base layer does not carry.** A substitution cannot express that, because there is no row of the
 * base layer for a whole second layer to have replaced.
 *
 * **So [PRIMARY_ROWS] and [SECOND_ROWS] are two tables and [scientificRows] chooses between them,
 * and every table in this file is now reachable by a name.** There is no transform to get wrong, no
 * index to point at the wrong row, and no "the shifted labels are not derivable" argument to make:
 * the shift *is* a different block, and the KDoc that argued for two tables over one transform in
 * Task 4 now covers all sixteen keys of both layers rather than four.
 *
 * ## Both layers are four rows, and that is a ruling rather than a coincidence
 *
 * **The second layer was three rows until this task, and pressing `2nd` made the panel lose a row
 * under the finger that pressed it.** `KeyBlock` lays out one `Row` per row of the list it is handed,
 * every row is `AionSpacing.keyHeight`, and the gaps are `Arrangement.spacedBy(AionSpacing.keyGap)` —
 * so a block of three rows is exactly one `keyHeight + keyGap` shorter than a block of four, and
 * **the panel's height moved every time the latch was toggled.** There is no `ui-test` in this module,
 * so nothing in this repository ever composed that panel and saw it; the count is what the model says.
 *
 * **The base layer already had four rows and the fourth was full** — `e x^y ! x⁻¹` — so the shape the
 * second layer now has is not a compromise between two heights, it is the base layer's own shape.
 * **Four cells and four functions went into it, and one of them is a restoration rather than a
 * choice**: `log_b` had a key, `KeypadTest` held its insert text apart from `log`'s, and it went when
 * the layer was squeezed into twelve cells. **That was the one deletion in this block a person did not
 * ask for**, and it is the first cell of the restored row.
 *
 * ## The three cells beside `log_b`, and why they are the inverse hyperbolics
 *
 * **The layer's own shape asks for them.** It carries `sin cos tan` on the base layer, then `cot sec
 * csc`, then `arcsin arccos arctan` — a family of three, its reciprocals, and its inverses — and beside
 * `sinh cosh tanh` it carried nothing at all. **The gap is visible in the drawing rather than argued
 * from a specification**, which is the only kind of argument that survives a person looking at the
 * panel.
 *
 * **They are also the only functions the engine can evaluate that no key in this project reaches.**
 * `DefaultFunctions` registers `asinh`, `acosh` and `atanh`, and they are the only registrations in the
 * whole registry that live behind a file of their own: `InverseHyperbolics.kt` exists because they are
 * the one place accuracy is knowingly reduced — the JDK has no `asinh`, so all three are written
 * through `Math.log1p` against a 28-digit reference — **so they are the engine's most deliberately
 * built functions and `:app` had no way to press any of them.**
 *
 * **The captions say `arc` and the inserts say `as`/`ac`/`at`, exactly as `arcsin`/`asin` above them
 * do**, because the registry holds one name per function and `Parser.parseCall` folds to lower case
 * before it is consulted. `:app`'s `CalculatorKey` owns the mapping and `KeypadTest` holds every key's
 * insert text distinct, so a fourth caption spelling one function cannot be added quietly.
 *
 * ## The angle key is gone from this block, and that is what made room for `10ˣ`
 *
 * **Row zero used to be `2nd` `DEG` `(` `)` and is now `2nd` `(` `)` `10ˣ`.** The angle control was
 * never drawn here: `KeyGridPopupContent` filtered it out on the way to the panel because the
 * display's action row is where §4.6 puts `DEG`/`RAD` and where the live unit can be read without
 * pressing anything. **What it was, for three tasks, is a key in a table that nothing draws** — the
 * exact shape `KeyGridPopupContent`'s own KDoc calls "a table kept alive by its own assertions is a
 * table nothing draws" — and it was standing in the one cell the panel's first row needed.
 *
 * **The panel's first row was three keys in a four-column grid, and `Task 5` had settled that by
 * padding it with an empty cell** so the three would render as wide as the twelve below them.
 * `10ˣ` fills that cell, so **every row of both layers is now four keys and there is no empty cell
 * anywhere in the panel.** See `emptyCellsIn`'s removal in `KeySpec.kt` for what that deleted.
 *
 * ## [SHIFT_KEY] is one key in both layers and not a copy in each
 *
 * **`2nd` is a single [KeySpec] written once and placed in row zero of both tables**, because
 * `KeyGridPopup` hands `KeyBlock` one `shift` key and `KeyBlock` compares every key in the drawn
 * rows against it. Two equal copies would satisfy every equality in this module and leave the
 * latch's drawn half and announced half reading two different objects — `ShiftAnnouncementTest`'s
 * identity walk is what would catch it, and it walks `===`, so the arrangement is what makes that
 * test able to fail at all. **It is row zero of both layers, which is what makes the cell it occupies
 * land on the same column above and below the toggle.**
 */
internal object ScientificKeys {

    /**
     * The shift control, written once and placed in row zero of both layers.
     *
     * **Declared before the tables because an object's properties initialise in the order they are
     * written**, and [PRIMARY_ROWS] and [SECOND_ROWS] both read this value while they are being
     * built. A table declared above it would read a null and crash on the first composition's worth
     * of tests rather than failing a comparison.
     *
     * **A [KeySpec] and never a `String`, which is §4.8's whole rule about dispatch.** The
     * calculator this project replaced dispatched on `btn.Text` and every caption a theme pass
     * rewrote broke it.
     */
    val SHIFT_KEY: KeySpec = KeySpec("2nd", "toggle second functions", KeyRole.FUNCTION)

    /**
     * The base layer: four rows of four, drawn with `2nd` off.
     *
     * **Public as a `val` and not a function so a test can read the shape without composing
     * anything** — this is the table the "four rows of four" assertion is made against, and a
     * function taking a `Boolean` would make the test assert a call rather than the data.
     *
     * **The whole block is static now, and that is worth one sentence.** There is no angle caption
     * inside it any more, so there is no flag left to thread through, and `scientificRows` is a
     * choice between two tables rather than a transform. Every other arrangement in this file's
     * history existed to make one state's substitution visible to a test; there is nothing left to
     * substitute.
     */
    val PRIMARY_ROWS: KeyRows = listOf(
        listOf(
            SHIFT_KEY,
            // A grouping bracket, and it is the one place a `(` is not a call. `√` ends in `(` because
            // `sqrt(` is a function call; a bare `(` is the user opening an argument list of their own.
            KeySpec("(", "open bracket", KeyRole.FUNCTION),
            KeySpec(")", "close bracket", KeyRole.FUNCTION),
            // **The fourth cell, and it is a key the base layer was short of rather than one chosen for
            // the grid.** See the class KDoc: this cell was the empty one, and a key in it is what
            // makes every row of both layers four wide.
            KeySpec("10ˣ", "ten to the power of the argument", KeyRole.FUNCTION),
        ),
        listOf(
            KeySpec("sin", "sine", KeyRole.FUNCTION),
            KeySpec("cos", "cosine", KeyRole.FUNCTION),
            KeySpec("tan", "tangent", KeyRole.FUNCTION),
            KeySpec("log", "logarithm", KeyRole.FUNCTION),
        ),
        listOf(
            KeySpec("ln", "natural logarithm", KeyRole.FUNCTION),
            KeySpec("√", "square root", KeyRole.FUNCTION),
            KeySpec("x²", "square", KeyRole.FUNCTION),
            KeySpec("π", "insert pi", KeyRole.FUNCTION),
        ),
        listOf(
            KeySpec("e", "insert Euler's number", KeyRole.FUNCTION),
            KeySpec("x^y", "raise to a power", KeyRole.FUNCTION),
            KeySpec("!", "factorial", KeyRole.FUNCTION),
            KeySpec("x⁻¹", "reciprocal", KeyRole.FUNCTION),
        ),
    )

    /**
     * The second layer, drawn with `2nd` latched: four rows of four, which is the base layer's shape.
     *
     * **Four rows against the base layer's four, and the equality is this task's ruling.** The second
     * layer was three rows, so pressing `2nd` took a key-row away from the panel under the finger that
     * had pressed it — a control that changed its own size when it was used. **Every cell edge lands on
     * the same four columns in both layers and both are the same number of rows tall**, so `2nd` now
     * changes what the sixteen keys say and nothing else about the block's shape.
     *
     * **The fourth row is one restoration and three choices, and they are recorded here rather than
     * left to be inferred from the order.** `log_b` had a key in this block and `KeypadTest` held its
     * insert text apart from `log`'s, and it was deleted for a reason that was arithmetic rather than
     * design — the layer had twelve cells and the user had filled every one of them. **Restoring it is
     * the ruling and not a new invention**; `ScientificKeys`' class KDoc says why the three beside it
     * are the inverse hyperbolics, and the short version is that this layer carries `sinh cosh tanh`
     * with nothing beside them while carrying `sin cos tan` with both `cot sec csc` and `arcsin arccos
     * arctan`, and that `asinh`/`acosh`/`atanh` are the only registered functions in the engine no key
     * in this project could press.
     *
     * **`coth` is still not here, and `arccot` is still the user's own twelfth cell.** The user's list
     * named `arccot` and the exclusion of `coth` is on the record as that list's rather than this
     * file's preference; **the three new cells fill the gap beside the hyperbolics and not the one
     * beside `arccot`**, so a decision somebody else made is not revisited here.
     *
     * **`log_b` is captioned with an underscore rather than set with a subscript**, and that is the
     * spec's own spelling: `10ˣ` next to it sets a real superscript, but there is no subscript `b` in
     * this project's vocabulary and inventing one would be a glyph the font has not been asked about.
     * `KeypadTest`'s "no two keys insert the same text" is what holds `log_b` apart from `log`, and it
     * is why the two need no other difference.
     *
     * **The four inverse keys in each family insert the engine's short spellings, not their own
     * captions.** A key captioned `arcsin` inserting `arcsin(` would need an engine alias named
     * `arcsin`, and the registry has one function per name; `:app`'s `CalculatorKey` holds the mapping
     * and `KeypadTest` asserts every key's insert text is distinct.
     */
    val SECOND_ROWS: KeyRows = listOf(
        listOf(
            SHIFT_KEY,
            KeySpec("cot", "cotangent", KeyRole.FUNCTION),
            KeySpec("sec", "secant", KeyRole.FUNCTION),
            KeySpec("csc", "cosecant", KeyRole.FUNCTION),
        ),
        listOf(
            KeySpec("sinh", "hyperbolic sine", KeyRole.FUNCTION),
            KeySpec("cosh", "hyperbolic cosine", KeyRole.FUNCTION),
            KeySpec("tanh", "hyperbolic tangent", KeyRole.FUNCTION),
            KeySpec("arcsin", "inverse sine", KeyRole.FUNCTION),
        ),
        listOf(
            KeySpec("arccos", "inverse cosine", KeyRole.FUNCTION),
            KeySpec("arctan", "inverse tangent", KeyRole.FUNCTION),
            KeySpec("arccot", "inverse cotangent", KeyRole.FUNCTION),
            KeySpec("|x|", "absolute value", KeyRole.FUNCTION),
        ),
        listOf(
            // **The restoration, and the first cell of the row that makes both layers four tall.**
            KeySpec("log_b", "logarithm to a chosen base", KeyRole.FUNCTION),
            // **The three the class KDoc argues for, captioned `arc` over an `as`/`ac`/`at` insert for
            // the same reason the row above is.** `asinh` is `InverseHyperbolics.asinh`, which is not
            // `java.lang.Math`'s — the JDK has never had it — and that is why the engine put these three
            // in a file of their own.
            KeySpec("arcsinh", "inverse hyperbolic sine", KeyRole.FUNCTION),
            KeySpec("arccosh", "inverse hyperbolic cosine", KeyRole.FUNCTION),
            KeySpec("arctanh", "inverse hyperbolic tangent", KeyRole.FUNCTION),
        ),
    )
}

/**
 * The block's rows in the state [secondActive] names.
 *
 * **A choice between two tables and no longer a transform, and it is one line because there is
 * nothing left to do.** `2nd` used to replace one row of four, which is why this was a `mapIndexed`
 * with an `ANGLE_KEY_ROW_INDEX` and a `withAngle` beside it: two edits inside one table, each with
 * an index that a later row could move under. **Both are gone** — the second layer is a whole table
 * of its own and the angle key left the block — so the function is a `?:`, and the two states have
 * no common failure mode left to guard against beyond the one every table pair in this project has.
 *
 * **It is a function and not a `val` of both states, because `2nd` *replaces* the block rather than
 * adding a row to it.** Two tables with a flag over them would draw the base layer's four rows under
 * a latched `2nd` and be wrong in a way no test in the module could describe, because there would be
 * no expected shape to be wrong against.
 *
 * **The two states share exactly one key and it is [ScientificKeys.SHIFT_KEY]**, so the invariant a
 * caller can rely on is that row zero column zero is the same object in both — which is what keeps
 * `KeyBlock`'s latch and `KeyGridPopup`'s press handler reading one key rather than two. **They are
 * also the same number of rows**, so the second invariant a caller can rely on is that the block's
 * height does not depend on the latch: a caller sizing a container around it does not have to ask which
 * state it is in, and pressing `2nd` cannot change the answer.
 */
internal fun scientificRows(secondActive: Boolean): KeyRows =
    if (secondActive) ScientificKeys.SECOND_ROWS else ScientificKeys.PRIMARY_ROWS
