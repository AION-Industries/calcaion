package com.aion.calculator.designsystem.components

/**
 * The `f(x)` panel's contents as data, and the pure answer to which of them is the shift control.
 *
 * ## A model and not a component, and the reason is testability rather than taste
 *
 * **Nothing in this file draws anything, and Task 5's `KeyGridPopup` is the file that will.** A
 * panel's rows are a question a plain JUnit test can ask; a panel that composed its own rows would
 * need `ui-test`, which this module may not add and which this plan rules out in as many words.
 * [KeySpec] is four values rather than a composable for the same reason one level down, so **every
 * fact about which keys the panel carries is a value a JVM test can read** — and Task 5 is left with
 * placement and paint, which is all that should be left.
 *
 * ## The reader this gives back
 *
 * **One-keypad Task 3 deleted the segmented control and with it the last production caller of the
 * scientific block.** `KeypadTables.scientific`, `ScientificKeys.PRIMARY_ROWS` and `scientificRows`
 * were left read by their own tests and by nothing else, which is the shape this project has removed
 * four times — `ModeSelector` went from the same plan for exactly it, and Task 2 removed a published
 * height maximum nobody read. **A table kept alive by its own assertions is a table nothing draws.**
 *
 * **This file is that reader, and it is written as a derivation rather than as a fourth table** so
 * that the two cannot drift apart. That is not a style preference: see the next section, where the
 * drift it would cause has happened in this project already, twice.
 *
 * ## The shape, and that not one of its keys is written down here
 *
 * **The approved panel is the base layer — `2nd` `(` `)` `10ˣ` · `sin cos tan log` · `ln √ x² π` ·
 * `e x^y ! x⁻¹` — with `2nd` substituting `2nd cot sec csc` · `sinh cosh tanh arcsin` ·
 * `arccos arctan arccot |x|` · `log_b arcsinh arccosh arctanh` for all four of its rows.** That is two
 * whole layers rather than one table with a shifted row, and it is [ScientificKeys]' own pair of
 * tables. **Not one of those keys, captions or descriptions is written into this file as data**: the
 * panel is [KeypadTables.scientific]'s block in the layer [secondActive] names, whole.
 *
 * **A restated table is the trap the ledger names twice.** Phase 1's cross-module comparison in `:app`
 * existed *because* a copied table there let an invention through unnoticed — both sides agreed, since
 * both sides were the same typo. **A derivation has no second copy to disagree with**, so a key added
 * to `ScientificKeys` reaches the panel on its own, and a key the panel was supposed to carry cannot
 * be invented here without appearing in a test that walks the panel against a written-out inventory.
 *
 * ## What is deliberately absent, and one thing that is not
 *
 * - **No composable, no `@Composable`, and no Compose import.** Task 4 is a model, and keeping it free
 *   of Compose is what makes it testable at all — the module has `junit` and no `ui-test`.
 * - **No `inDegrees` parameter, and its absence used to be a filter.** This file once removed the angle
 *   key from the block's first row so the panel could not carry a second control for a value the
 *   display's action row already shows; **the key has left the block itself, so there is nothing left
 *   to filter** and the panel is the block. See [rows].
 * - **No second state.** The panel holds `2nd`, and `2nd` is the panel's own transient latch; where
 *   that latch lives is Task 6's business, and this model takes it as a flag and holds nothing.
 * - **No positions, sizes, colours or durations.** The panel's matte fill, its 200ms/140ms motion and
 *   its bottom-inset compensation are Task 5's, and none of them is observable from here: there is no
 *   `ui-test` in this module, so nothing in this repository can confirm that a panel renders at all.
 *   That half is held by KDoc and by the user's device, and this file does not pretend otherwise.
 */
object KeyGridPopupContent {

    /**
     * The panel's rows, in one of the two layers it can be in.
     *
     * **A function and not a `val` of both layers, because `2nd` *replaces* the block rather than
     * adding a row to it.** The panel is therefore not two tables with a flag over them; it is one
     * published block per state, and [KeypadTables.scientific] performs the substitution already.
     *
     * **The very rows the design system publishes, not a rebuilt copy.** The block holds its keys in
     * `val`s and `scientificRows` answers with one of the two tables themselves, so `===` on a key is
     * a meaningful check and `KeyGridPopupContentTest`'s provenance walk is what makes it one.
     *
     * ## Why there is nothing here the caller could have got from `KeypadTables` directly
     *
     * **`rows` used to be the block with the angle key filtered out of it, which is a fact worth
     * answering in one place.** The filter and its two-spec set are gone with the key they removed, and
     * what is left is a one-line name for "the panel's contents in the layer this latch is in".
     * **It is kept for that and not for any behaviour it adds**, because `KeyGridPopup` and
     * `KeyGridPopupContentTest` both ask this question and neither should have to know that the panel
     * happens to be the whole block.
     *
     * ## Every row is four keys wide, no empty cell anywhere, and both layers are four rows tall
     *
     * **The base layer's first row was `2nd` `(` `)` beside an empty cell for three tasks**, and
     * `KeyBlock` weights a cell by `key.columns`, so those three keys each rendered a third wider
     * than every key beneath them. `Task 5` settled that by padding the short row with an empty cell;
     * **`10ˣ` fills it, so the padding pass and the parameter that drove it are both deleted** — see
     * `KeySpec.kt` for what replaced them. **The second layer used to be three rows where the base
     * layer was four**, so pressing `2nd` took a key-row out of the panel under the finger that pressed
     * it; its fourth row holds `log_b` and the three inverse hyperbolics, and **both layers are now
     * four rows of four**, so the latch cannot change the panel's height. The second test below is
     * what holds that, and it is a separate test rather than a line in the first because every caption
     * assertion here would stay green if both layers were resized together.
     */
    fun rows(secondActive: Boolean): KeyRows = KeypadTables.scientific(secondActive = secondActive)

    /**
     * The one key in [rows] that is the shift control — `2nd`.
     *
     * **A [KeySpec] and never a `String`, which is §4.8's whole rule about dispatch.** The
     * calculator this project replaced dispatched on `btn.Text` and every caption a theme pass
     * rewrote broke it; a panel that named its shift key by label would reintroduce exactly that.
     *
     * **The module's own object rather than an equal copy**, which is what makes `KeyBlock`'s
     * `shift` parameter receive the very key [rows] is holding rather than one that could be edited
     * apart from it. **It is now the very object both layers hold** — `ScientificKeys` writes `2nd`
     * once and places it in row zero of each table — so the drawn indicator and the pressed key are
     * one value in either layer and not two that happen to be equal. That is the same argument
     * `KeypadTables.basic` makes with `assertSame`.
     */
    val shiftKey: KeySpec get() = ScientificKeys.SHIFT_KEY

    /**
     * Whether [key] is the panel's shift control, for any key in [rows].
     *
     * **Defined as [shiftKey] rather than written out, so the two cannot disagree.** A caller holding a
     * *key* wants the key — Task 5 hands it to `KeyBlock` as its `shift` — while a caller walking the
     * panel's keys one at a time wants this, because that is the shape of every question about the
     * panel: which of these draws as latched, how many of these announce a toggle, is this one of
     * them. **It is a predicate over a key and not a list of one**, so "is this the shift key?" cannot
     * be answered by searching a caption.
     *
     * **Exactly one key in [rows] answers `true`, and the test asserts that as a count rather than a
     * membership.** "Mark them all" is the regression here and a membership assertion cannot see it:
     * a predicate returning `true` for every key would satisfy `any { isShift(it) }` for ever.
     * **Both layers are walked, and they share one `2nd` object** — so a predicate keyed on a row's
     * position rather than on the spec would find nothing in one layer and two in the other.
     */
    fun isShift(key: KeySpec): Boolean = key == shiftKey
}
