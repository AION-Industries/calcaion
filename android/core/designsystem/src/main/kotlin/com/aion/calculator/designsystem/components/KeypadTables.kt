package com.aion.calculator.designsystem.components

/**
 * The two keypads as the tables this module actually draws, published so `:app` can hold its own
 * against them without reflection.
 *
 * ## Why this file exists
 *
 * **`:app` read these tables off the compiled module, and that was a stopgap.** It was at least a loud
 * one: a rename makes `Class.forName` throw rather than letting the comparison pass vacuously. But two
 * modules in one project verifying each other with `getMethod("getROWS")` is not a contract, and the
 * thing most likely to drift is the app's key inventory, because that is the copy nobody renders.
 *
 * ## An accessor and not a second set of tables
 *
 * **Every member hands back the *same object* the matching `internal` declaration holds**, so this
 * file contains no key, no caption and no description of its own. `KeypadTables.basic` *is*
 * `KeypadKeys.ROWS`. Had the rows been written out here instead, the two copies would agree until one
 * was edited, which is the drift every "the block is ..." comment in this module exists to prevent.
 *
 * ## The shape, and what was rejected
 *
 * **It returns [KeySpec] and [KeyRows], both of which are already public.** `CalculatorLayoutSample`'s
 * `onKey` is a `(KeySpec) -> Unit`, so the type already sits in a public signature and `:app` already
 * imports it: publishing it costs no new vocabulary at all. **The rejected alternative is a narrower
 * public pair** — a `PublishedKey(label, contentDescription)` and a table of those. It would add two
 * names to carry four values, and it is precisely the second, partial copy of a key that [KeySpec]
 * exists to be a single copy of. It would also be narrower than the consumer needs: `role` and
 * `columns` are what §4.8's doubled `0` is made of, and a surface that cannot report a row's column
 * sum cannot be checked against the one decision in this module most likely to be undone.
 *
 * **Label *and* contentDescription, and that is not a detail.** A labels-only comparison is how `PI`'s
 * description diverged silently once already: the app said `pi`, this module said `insert pi`, and
 * every label agreed. Returning the whole key is what makes the next such divergence visible, and it
 * is why nothing here is projected down to a caption.
 *
 * ## Read-only, at every level
 *
 * **[`List`] and not `MutableList`, and the tables behind it are already `listOf`.** So the members
 * return those very lists rather than copies of them, and a caller who casts its way to `MutableList`
 * gets an `UnsupportedOperationException` rather than a keypad edited behind the sample's back.
 * [KeySpec] is a `data class` of `val`s, so there is no third level to defend either.
 *
 * ## Every state a key can be drawn in, and why that is the test of the surface
 *
* **The block has two states and this object publishes both, in both orders of naming.** `2nd` shifts a
     * row; the angle state replaces one key inside another row. A surface that published only the
     * unshifted, degrees block would be a surface that answers one question of the two a caller can ask —
     * which is the state of this file until `angleKey` and the second parameter of `scientific` were added,
     * and the reason `:app` held a hand-written `RAD` and a hand-written "switch to degrees" that no test
     * in either module could check against anything. **A published table is only a contract if it covers
     * the states a screen can be in**, and a screen that cannot be in the state the module can describe is
     * a state no test in the module has ever drawn.
     *
     * **Both states are four rows, and that is now part of what this surface promises.** It used to
     * publish three rows for the shifted block, so a caller that drew either state got a panel of a
     * different height and had to know which state it had asked for before it could size anything. **A
     * caller asking this surface for a block to put in a fixed frame gets the same frame either way**,
     * and `KeyGridPopupContentTest` holds that as a count rather than leaving it to be re-derived.
     */
object KeypadTables {

    /**
     * The keypad proper: the five rows `CalculatorLayoutSample` draws last.
     *
     * **A `get()` and not a copied `val`,** so this stays the module's own list even if
     * [KeypadKeys.ROWS] ever becomes a function. The read-only promise is easier to keep on a
     * reference than on a copy, and a copy is a second thing that can fall behind.
     */
    val basic: KeyRows get() = KeypadKeys.ROWS

    /**
     * The scientific block as drawn, in whichever of its **two** layers [secondActive] names.
     *
     * **The drawn rows and not [ScientificKeys.PRIMARY_ROWS], because the second layer is a different
     * table rather than an edit of the first.** `2nd` *replaces* the whole block — four rows of sixteen
     * keys with four rows of sixteen — so a caller comparing the block against its own has to compare
     * what the panel shows, and what the panel shows in the second state is not the base table. **Both
     * states are four rows**, which is worth knowing here as well: a caller that sizes a container
     * around this block gets the same figure either way, so the parameter cannot change its height.
     *
     * **The `inDegrees` parameter this used to take is gone, and its absence is the shape of the change
     * rather than a simplification.** The angle key lived in the block's first row and was the only key
     * in either block whose drawn values moved with the unit; the display's action row is where
     * §4.6 puts `DEG`/`RAD` and where the live unit can be read without a press, so the block's copy was
     * filtered away on the way to the panel and drawn by nothing. **With it gone there is no key left
     * for the flag to reach**, and a parameter that cannot change the answer is the dead-parameter shape
     * `LayoutRuleTest` holds shut elsewhere in this module. **`:app` still gets both units** — through
     * [angleKey], which is the one reader the angle state has left.
     *
     * **The screen stopped drawing this block in one-keypad Task 3** — there is one keypad now and the
     * rows belong to the panel Task 5 draws over it — **so `:app`'s `spec → key` lookup is the reader this
     * surface now serves.**
     */
    fun scientific(secondActive: Boolean): KeyRows = scientificRows(secondActive)

    /**
     * The angle control alone, as a [KeySpec], in whichever of its two states [inDegrees] names.
     *
     * **This is now the only member of this surface that depends on the angle unit, and that is what
     * its survival says.** The block carried a second copy of this key for three tasks — filtered out
     * of the panel on the way to the screen, drawn by nothing — and every cell of both layers has
     * since been filled by a key the panel actually draws. The display's action row is the one place
     * §4.6 puts it, so this accessor is the one reader the angle state has left, and `:app` builds the
     * action row's entry from it.
     *
     * **It is [AngleMode.specFor] and not a copy of what that returns**, for the reason every other
     * member of this object exists: this file holds no key, no caption and no description of its own.
     * `:app` had a `RadiansCaption` object holding the two strings this key draws in radians, written
     * down because the module published no way to ask; the answer is a function of a flag, not a
     * second copy of the flag's output. **A `KeySpec` is built per call, so a caller compares this by
     * value and never by identity** — the distinction `AngleStateTest` writes out.
     */
    fun angleKey(inDegrees: Boolean): KeySpec = AngleMode.specFor(inDegrees)

    /**
     * The rows the second layer draws, on its own.
     *
     * **A separate member and not merely a second position of [scientific].** Comparing the two layers
     * beside each other is what catches a `2nd` wired to the wrong block: the state comparison above
     * could pass with `2nd` swapping some other table entirely, and a caller that wanted "what does
     * `2nd` show" has no other way to ask.
     */
    val shiftRows: KeyRows get() = ScientificKeys.SECOND_ROWS
}
