package com.aion.calculator.core

/**
 * A string and where the caret sits in it, returned together.
 *
 * Every edit produces both halves, so a caller can never apply half of an edit. That is the reason
 * this is a type rather than a `Pair`: a `Pair` can only be taken apart positionally, and
 * destructuring it is *not* the discriminator it looks like — `data class` generates `component1`
 * and `component2`, so `val (text, _) = …` compiles on `Edit` exactly as it does on a `Pair`. The
 * real and non-negotiable gain is the **named** accessors: the cursor is read as `.cursor`, never
 * as `.second` or the unnamed `_`.
 *
 * Invariant: `0 <= cursor <= text.length`. Nothing here enforces it — `Edit("2+3", 99)` and
 * `edit.copy(cursor = 99)` both compile, and the rule deliberately lives in [clampCursor] rather
 * than in the type. Every producer in this file goes through [clampCursor]; that convention is
 * exercised by one test, the clamp test, whose assertions cover both producers.
 */
internal data class Edit(val text: String, val cursor: Int)

/**
 * The cursor, inside the string.
 *
 * A caret can arrive out of range from two places: a `TextField`'s `TextRange` after the text was
 * replaced underneath it, and arithmetic that removed a character the cursor was pointing after.
 * `String.substring` **throws** on an out-of-range bound, so an un-clamped cursor is a crash in a
 * function called on every keystroke — which is the worst possible place to discover it.
 *
 * This is the one definition of that rule, and it is the only place the expression
 * `cursor.coerceIn(0, text.length)` appears. `ParenBalance.kt` inlines the identical expression and
 * deliberately keeps it: that file is complete, reviewed and has its own passing clamp tests, so
 * reaching back into it from a later task would invert the plan's order and reopen a closed task
 * for no behaviour gain. There are therefore two clamp sites **on purpose**, not two by accident.
 *
 * **The forward rule: later callers call this function and do not re-inline `coerceIn`.** This is
 * what makes the second site the last one. `internal` is module-wide, so `com.aion.calculator.ui`
 * can call it too — visibility was never the reason for the duplicate.
 */
internal fun clampCursor(text: String, cursor: Int): Int = cursor.coerceIn(0, text.length)

/** [text] with [insert] spliced in at [cursor], and the caret immediately after it. */
internal fun insertAt(text: String, cursor: Int, insert: String): Edit {
    val at = clampCursor(text, cursor)
    return Edit(text.substring(0, at) + insert + text.substring(at), at + insert.length)
}

/** [text] with the character before [cursor] removed. A no-op at cursor 0. */
internal fun backspaceAt(text: String, cursor: Int): Edit {
    val at = clampCursor(text, cursor)
    if (at == 0) return Edit(text, 0)
    return Edit(text.substring(0, at - 1) + text.substring(at), at - 1)
}
