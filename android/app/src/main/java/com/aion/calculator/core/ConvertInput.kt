package com.aion.calculator.core

import java.math.BigDecimal

/**
 * The converter's input grammar, **and the whole of it is ASCII.**
 *
 * ## Why this file exists at all, when the engine already has a tokenizer
 *
 * **Because C4 makes the tokenizer the wrong tool for this.** C4: "the tokenizer is the only text→number
 * path and accepts only `.` as a decimal separator" — and the WinForms defect it exists to prevent is
 * `double.TryParse("1.5", de-DE)` returning `15`. **`parseConvertInput` reads the characters the app's own
 * keypad produced, and the keypad is a painted surface with no OS keyboard anywhere near it**, so there is
 * no locale in the picture to be wrong about. The tokenizer is the right tool for the calculator's
 * *expression*, which is a grammar of operators and brackets; a converter's source is a **number field**,
 * and giving it the expression grammar would mean accepting `sin` where only digits belong.
 *
 * **So the grammar is four characters wide and it is written out here rather than delegated:** an optional
 * leading `-`, the digits, and at most one `.`. **There is no grouping separator, no exponent and no
 * `e`,** and that is not a simplification — a painted surface produces exactly the characters its keys
 * produce, so there is nothing to reformat and nothing to reject.
 *
 * ## The input is stored **as typed** and is never reformatted
 *
 * **A displayed figure and an editable field are different things, and `EditableNumber.kt` is the file that
 * argues the difference at length.** It applies to the converter more sharply than to the calculator: a
 * painted field cannot re-group as it is typed, so `1000` is stored as four characters and rendered by the
 * hero through [displayString] — **and if the field itself were reformatted the caret's column and the
 * digits under it would disagree**, which is the mis-drawn caret `ExpressionCaret.kt` exists to prevent.
 */

/** The decimal point, and it is a full stop because [CONVERT_DECIMAL] is C4's own character. */
internal const val CONVERT_DECIMAL: Char = '.'

/** The sign character, **and it is ASCII `-` rather than the typographic `−` the keypad draws.** */
internal const val CONVERT_SIGN: Char = '-'

/**
 * A digit appended to [input], **and every way this can refuse.**
 *
 * **A non-digit is refused rather than ignored, and the difference is visible.** An ignored key is a key
 * that looks broken; a refused one is a key whose dispatch found no action for it, which
 * `ConverterScreenTest`'s map over the table cannot produce and a future editor would find by reading this
 * line. **`require` rather than a silent no-op is `KeySpec`'s rule restated: the failure belongs on the
 * line that made it.**
 *
 * **Nothing else is refused**, and that is worth saying because a converter's field is the one place a
 * leading-zero rule would be tempting: **it is not applied.** `007` is a number, the keypad produced it, and
 * discarding a leading zero would make the painted figure disagree with what the user can see in it.
 *
 * ## The sign is already in the right place, so appending needs no special case
 *
 * **The field is append-only and has no caret** — a number field is not an expression, and the calculator's
 * `ExpressionCaret` earns its place on a grammar of operators and brackets that this field does not have. So
 * a digit always goes on the end, and a leading `-` is already at index 0 where it belongs.
 *
 * **An earlier version branched on `isSigned` and dropped the first character before appending, which turned
 * `-5` plus a digit into `55` — the sign eaten and a negative number silently becoming a positive one.** That
 * is the worst class of bug this project has: it produces a plausible number rather than an error. The branch
 * bought nothing, because appending to `"-5"` already yields `"-55"`, which is the answer.
 */
internal fun insertConvertDigit(input: String, digit: Char): String {
    require(digit in '0'..'9') { "'$digit' is not a digit, and the converter's keypad has no other key " +
        "that inserts one" }
    return input + digit
}

/**
 * A decimal point appended to [input], **refused when there is already one or the field has no digit.**
 *
 * **Both refusals are arithmetic rather than taste.** A second `.` would make `1.2.3` unparseable, and a
 * point with nothing in front of it would make `.` the whole input — **so both would turn a key press into a
 * state the parser has to special-case**, which is exactly the "a second answer to one question" shape this
 * codebase removes. **A leading `.` is not refused at the parse**, because `.5` is a number and a phone
 * dialler accepts it; it is refused *here*, at the key, because this field is append-only and a `.` typed
 * into an empty field would land at index 0 with nothing before it to attach to.
 */
internal fun insertConvertDecimal(input: String): String {
    require(CONVERT_DECIMAL !in input) { "the converter's field takes one decimal point and '$input' has " +
        "one already" }
    require(input.isNotEmpty() && !isSigned(input)) { "a decimal point needs a digit in front of it, and " +
        "'$input' has none" }
    return input + CONVERT_DECIMAL
}

/**
 * The last character removed, **and an empty field stays empty.**
 *
 * **Backspace on `-5` leaves `-`, not `5`, and the bare sign is a real intermediate state rather than a
 * leftover.** The field is append-only, so `-` is simply "a sign with no digits yet" — `parseConvertInput`
 * reads it as no number and the hero draws `0`, and the next digit appends to give `-5` again. **That is the
 * behaviour every phone calculator has**, and it means the sign survives a digit being corrected, which
 * stripping it would not: a user who mistypes the first digit of a negative number would otherwise have to
 * re-toggle the sign as well.
 *
 * *(An earlier version of this KDoc claimed backspace "removes the sign, leaving `5`", and a test pinned
 * that. Both were wrong for an append-only field and were changed together — see the record in
 * `ConvertCoreTest`.)*
 *
 * **A field that refused to fall below empty would make backspace do nothing at the left edge**, and a key
 * that does nothing reads as broken.
 */
internal fun backspaceConvertInput(input: String): String = input.dropLast(1)

/**
 * The sign toggled, **and `0` is not a special case because a converter has no sign to give it.**
 *
 * `-0` is a legal [java.math.BigDecimal] and formats as `0`, so no branch is needed here and none is
 * offered: **the field's whole sign vocabulary is one leading character, and a rule about which values may
 * carry it would be a second answer to a question nothing asks.**
 */
internal fun toggleConvertSign(input: String): String =
    if (isSigned(input)) input.drop(1) else CONVERT_SIGN + input

/**
 * The number [input] holds, **or `null` when it holds nothing yet.**
 *
 * **`null` rather than zero**, and the distinction is the whole reason this function returns a nullable:
 * an empty field is not a conversion of zero, it is **no conversion yet** — and the two differ in three
 * places downstream. **[ConvertCore] falls back to [BigDecimal.ZERO] for the figures it draws** (a converter
 * opening on `0 km` and seventeen `0`s is a readable screen, and §9.1 settles a row only once the user has
 * typed something), **and it declines to settle a row while this returns `null`.**
 *
* ## `BigDecimal(String)` and not `BigDecimal.valueOf(Double)`, and C2 is the reason
 *
 * **The string is exact and the double is not.** `1000.1` through a binary64 double is
 * `1000.1000000000000227373675443232059478759765625`, **which is the WinForms defect's other half** — the app
 * promises decimal-exactness and would deliver a double's noise. **`BigDecimal`'s own string constructor is
 * also locale-independent by construction**, so C4 holds here for a second reason: there is no `Locale`
 * involved anywhere on this path.
 *
 * *(This paragraph said `1000.5`, on the belief that any figure with a decimal place is inexact in binary. It
 * is not: `1000.5 = 2001 × 2⁻¹` is dyadic and therefore exact, so `BigDecimal(1000.5)` **is** `1000.5` — and
 * the figure it quoted, `1000.49999999999995452526…`, is not the expansion of any double at all. The claim was
 * directionally right and its example was wrong, and the criterion the example has to satisfy is whether the
 * fraction is dyadic: `0.5 = 2⁻¹` is, `0.1 = 1/10` is not. `ConvertCoreTest` pins both halves.)*
 *
 * **Every rejected shape is checked before the constructor rather than by catching its exception**, because
 * `NumberFormatException` from a library is a *wrong input* signal and C1 says failures are values in this
 * project, not throwables. **The four shapes are: empty, a bare `-`, a bare `.`, and anything with a
 * second `.` or a non-digit** — and `insertConvertDecimal` and `insertConvertDigit` make the last two
 * unreachable, so this function is a **check rather than a parser**: it can only say no to the three shapes
 * the keypad can produce while the field is empty.
 */
internal fun parseConvertInput(input: String): BigDecimal? {
    val digits = if (isSigned(input)) input.drop(1) else input
    if (digits.isEmpty()) return null
    if (digits.count { it == CONVERT_DECIMAL } > 1) return null
    if (digits.any { it != CONVERT_DECIMAL && it !in '0'..'9' }) return null
    // **The only shape left that parses to nothing is `.` and `-.`,** and `BigDecimal` refuses both — so
    // they are caught by hand rather than by letting the constructor throw. **This is the one place the
    // check is not redundant**, and the comment says so rather than leaving a reader to re-derive it.
    if (digits.all { it == CONVERT_DECIMAL }) return null
    return BigDecimal(input)
}

/** Whether [input] already carries its sign, which is a question about its first character only. */
private fun isSigned(input: String): Boolean = input.startsWith(CONVERT_SIGN)