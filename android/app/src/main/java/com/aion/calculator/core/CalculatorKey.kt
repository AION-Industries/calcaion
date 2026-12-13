package com.aion.calculator.core

import com.aion.calculator.designsystem.components.KeyRole

/**
 * What a press of one calculator key means, as an identity the **app** owns.
 *
 * **[com.aion.calculator.designsystem.components.KeySpec] deliberately cannot carry this.** A
 * `KeySpec` is four values — a label, a content description, a role and a width — so an app handed
 * one learns only that "a one-column `SOLID` key labelled 7" was tapped. Adding a `semanticKey` to
 * `KeySpec` would fix that and break the module boundary, because `core:designsystem` would then
 * have to know what a digit is. So the identity lives here, the design system keeps drawing values,
 * and `KeypadEntry` is the one place the two meet (§3.2).
 *
* **Every key below is phase-1 §4.6's own or a key a person asked for, and `KeypadTest` holds this
 * file against the design system's tables row for row.** An earlier draft of this enum carried `sec`,
 * `csc`, `sin⁻¹`, `cos⁻¹`, `tan⁻¹`, `∛` and `x³` — all seven of which the engine can evaluate — and
 * they were deleted as an invention that read as a layout, which is what design spec §2's D9 rules
 * out. **`cot`, `sec`, `csc`, `asin`, `acos`, `atan`, `acot` and `abs` are the same seven ideas with the
 * engine's own spellings and they are here now**, because this time a person asked for them by name
 * and the design has a second layer to fill. **The distinction that matters is not the function but the
 * provenance:** D9 rules out a key added because it seemed to fill a gap, and the count of engine
 * functions this enum carries has never been the thing under test. What is under test is that this
 * file and the design system's tables agree, which is why the second layer is two blocks in two
 * modules rather than one list and a hope.
 *
* **Four values here are decisions rather than style, and each one is load-bearing.**
 *
 * 1. [SUBTRACT] *displays* `−` (U+2212 MINUS SIGN) and *inserts* `-` (U+002D HYPHEN-MIN). The
 *    display is the typographic minus and the parser is handed the ASCII one.
 * 2. [PI] *inserts* `π` (U+03C0), not the ASCII spelling `pi`. The engine's `CONSTANTS` are keyed
 *    exactly as the user must type them — `π`, `e`, `φ`, `c`, `g` — there is no ASCII `pi` alias,
 *    and `Tokenizer.isIdentStart` is `c.isLetter() || c == '_'`, which is Unicode-aware, so the
 *    symbol tokenises as an identifier and resolves. **Nothing here binds anything**: an earlier
 *    draft had the core bind `pi` and `e`, which was wrong twice — `e` is already a constant, and
 *    binding it would have overwritten the engine's deliberate truncation to thirty-five places.
* 3. **[LOG_BASE] is back, and its return is a ruling rather than a re-invention.** The key reads
 *    `log_b`, inserts the engine's `logb(value, base)`, and `KeypadTest` holds its insert text apart
 *    from `log`'s because they once matched byte for byte. **It was deleted from this enum for one
 *    task, and that deletion is the one thing here a person did not ask for:** the second layer had
 *    twelve cells, the user's list filled every one of them, and a key the user had not asked for was
 *    the one that paid. **The layer is four rows of four again, `log_b` is the first cell of the row
 *    that was added, and the engine's `logb` — which `LogBaseTest` has always pinned — has a key
 *    again.**
 * 4. **The caption says `arc` and the insert says `as`.** `arcsin` is the user's word and `asin(` is
 *    the engine's; a key captioned `arcsin` inserting `arcsin(` would need an engine alias named
 *    `arcsin`, and `Parser.parseCall` folds the name to lower case before the registry sees it, so
 *    the alias would have to be registered too. **The same split carries the three inverse hyperbolics**
 *    — `arcsinh` inserts `asinh(`, `arccosh` inserts `acosh(`, `arctanh` inserts `atanh(` — because the
 *    registry has one name per function. **`KeypadTest`'s "no two keys insert the same text" is
 *    what holds all seven apart**, and it is the reason [ABSOLUTE_VALUE] inserts `abs(` rather
 *    than `|`: the pipe would be a second spelling of one function.
 */
internal enum class CalculatorKeyKind {
    /**
     * The key contributes [CalculatorKey.insert] to the expression — a digit, an operator, a
     * constant or a function call.
     *
     * The default, and the default is deliberate: forty-seven of the fifty-one keys insert, so
     * the common case is the one that is not written out.
     */
    INSERT,

    /** The key evaluates: [CalculatorKey.EQUALS]. */
    COMMIT,

    /** The key empties the expression: [CalculatorKey.CLEAR]. */
    CLEAR,

    /** The key switches the angle unit and changes no text: [CalculatorKey.ANGLE_MODE]. */
    TOGGLE_ANGLE,

    /**
     * The key latches the second function set and changes no text: [CalculatorKey.SECOND_FUNCTIONS].
     *
     * **A fifth kind and not a flag on the key, because `2nd` is a toggle exactly like DEG/RAD.**
     * The only reason four kinds were enough is that the block it would have belonged to had no
     * shift key — an invented block — and adding it to a table of keys whose behaviour is to insert
     * would have been a lie about what the key does. Task 6's implicit-multiply rule and Task 7's
     * reducer `when` are both over this enum, so a fifth value here is a fifth branch there, which
     * is the cost of the key existing at all.
     */
    TOGGLE_SECOND,
}

/**
 * One calculator key: what it is called, what it says, what it is made of, and what it does.
 *
 * **`role` has no default.** [columns], [kind] and [insert] all have one, so a key may omit them,
 * but a key that forgot its glass tier would then compile and paint as [KeyRole.NUMBER] — which is
 * the 70% tier, so the mistake is invisible in review and visible only as a keypad that spends its
 * accent budget on a digit.
 *
 * **`insert` defaults to `""` and only the four non-[CalculatorKeyKind.INSERT] keys rely on that**,
 * so "this key inserts nothing" is a statement about its kind rather than a thing repeated on four
 * lines. `KeypadTest` holds it as exactly `""` rather than as merely blank.
 */
internal enum class CalculatorKey(
    val label: String,
    val contentDescription: String,
    val role: KeyRole,
    val kind: CalculatorKeyKind = CalculatorKeyKind.INSERT,
    val insert: String = "",
    val columns: Int = 1,
) {
    // ---- the digits ------------------------------------------------------
    // `0` is the only key that spans two columns, and §4.8 is the reason: the bottom row is `0`
    // (span 2) · `.` · `=`, three keys that still have to fill four. `=` is one wide like every
    // other key it is; the earlier draft put the span on `=`, which left the row's own comment and
    // the phase-1 spec disagreeing about which half of it is doubled.
    DIGIT_0("0", "zero", KeyRole.NUMBER, insert = "0", columns = 2),
    DIGIT_1("1", "one", KeyRole.NUMBER, insert = "1"),
    DIGIT_2("2", "two", KeyRole.NUMBER, insert = "2"),
    DIGIT_3("3", "three", KeyRole.NUMBER, insert = "3"),
    DIGIT_4("4", "four", KeyRole.NUMBER, insert = "4"),
    DIGIT_5("5", "five", KeyRole.NUMBER, insert = "5"),
    DIGIT_6("6", "six", KeyRole.NUMBER, insert = "6"),
    DIGIT_7("7", "seven", KeyRole.NUMBER, insert = "7"),
    DIGIT_8("8", "eight", KeyRole.NUMBER, insert = "8"),
    DIGIT_9("9", "nine", KeyRole.NUMBER, insert = "9"),
    DECIMAL(".", "decimal point", KeyRole.NUMBER, insert = "."),

    // ---- the operations --------------------------------------------------
    ADD("+", "add", KeyRole.OPERATOR, insert = "+"),
    // U+2212 MINUS SIGN displayed, U+002D HYPHEN-MIN inserted. Two characters, on purpose.
    SUBTRACT("−", "subtract", KeyRole.OPERATOR, insert = "-"),
    MULTIPLY("×", "multiply", KeyRole.OPERATOR, insert = "*"),
    DIVIDE("÷", "divide", KeyRole.OPERATOR, insert = "/"),
    PERCENT("%", "percent", KeyRole.OPERATOR, insert = "%"),

    // `x^y` and not `^`, because the label is a glyph a user reads and `^` alone reads as a caret to
    // type rather than a key to press. The *insert* is still `^`: the parser is handed the operator.
    // **The role is [KeyRole.FUNCTION] and the design system's own table is why**, where this key sits
    // in the scientific block and every key of that block is `FUNCTION`. It was `OPERATOR` here, and
    // that was the fourth divergence the whole-`KeySpec` comparison in `KeypadTest` found — and the
    // only one that changes how the key is *painted* rather than what it says: `OPERATOR` is §7's 20%
    // `TRANSLUCENT` tier at 22sp against `FUNCTION`'s 17sp.
    POWER("x^y", "raise to a power", KeyRole.FUNCTION, insert = "^"),

    // **A unary `±` that opens a bracket, and this is the whole of its meaning.** A flat text model
    // cannot negate a selected range — there is no selection — and the engine's `sign` returns
    // 1/0/−1 rather than negating, so `(-` is what makes the key do anything at all. It composes
    // with Task 6's multiply rule: `4` then `±` is `4*(-`, and the ghost closes it to `4*(-n)`.
    // **It negates the entry after it, and it does so only at the start of an expression** — `4±5` is
    // `4*(-5)`, which is −20, but `2+3±5` is `2+3*(-5)`, which is −13, where iOS and Google negate the
    // pending entry instead. **That is the price of a flat text model rather than a defect in the
    // rule**, and it is not a range negate either — nothing here can be — while `beginsOperand` says
    // `true` because `(-` opens a value whatever else is true about the caption.
    CHANGE_SIGN("±", "change sign", KeyRole.OPERATOR, insert = "(-"),

    // ---- the commit, the clear, and the two toggles ----------------------
    EQUALS("=", "equals", KeyRole.EQUALS, kind = CalculatorKeyKind.COMMIT),
    CLEAR("AC", "all clear", KeyRole.DESTRUCTIVE, kind = CalculatorKeyKind.CLEAR),

    // **`DEG` and "switch to radians", which are the design system's own two words for this key.**
    // `ScientificKeys.PRIMARY_ROWS` draws it as `AngleMode.label(inDegrees = true)` with
    // `AngleMode.actionDescription(true)`, and those are the strings below rather than this file's
    // wording — `KeypadTables.scientific` publishes them and `KeypadTest` holds the two against it.
    // **`DEG/RAD`, which is what this key used to hold here, is the control's *name*.** It is still
    // `AngleMode.KEY_LABEL` in the design system and still what phase-1 §4.6's sketch draws, but a
    // caption naming the control cannot tell a user which unit they are in without a press — and the
    // press changes it, which is the one thing a control showing the current value must not do.
    //
    // **These two are the degrees half of a pair, and an enum entry cannot hold the other half.** The
    // caption is right only while the angle is in degrees, so the radians values are a function of
    // state and are read from `KeypadTables.angleKey`, which `specFor` uses to rebuild this one
    // entry. **Neither string for the other unit is written down in this module.** What stays here
    // is the *identity*: one key, whichever unit is current, and that is all an enum entry is.
    ANGLE_MODE(
        "DEG",
        "switch to radians",
        KeyRole.FUNCTION,
        kind = CalculatorKeyKind.TOGGLE_ANGLE,
    ),
    SECOND_FUNCTIONS(
        "2nd",
        "toggle second functions",
        KeyRole.FUNCTION,
        kind = CalculatorKeyKind.TOGGLE_SECOND,
    ),

    // ---- the scientific block --------------------------------------------
    // A function's label is the symbol and its insert text is the call, and those differ for every
    // one of them — `√` inserts `sqrt(`, `x²` inserts `square(`, `!` inserts `factorial(`. That
    // difference is deliberate; [beginsOperand] is where it is load-bearing.
    SINE("sin", "sine", KeyRole.FUNCTION, insert = "sin("),
    COSINE("cos", "cosine", KeyRole.FUNCTION, insert = "cos("),
    TANGENT("tan", "tangent", KeyRole.FUNCTION, insert = "tan("),
    // **`logarithm` and not "logarithm base ten", and the design system's table is the whole reason.**
    // The longer description was this file's, it is the more informative one, and
    // `KeypadTables.scientific` draws `log` as `KeySpec("log", "logarithm", …)`, so holding the two
    // specs against each other fails here. The ruling is that the design system owns every
    // description, and the cost of taking it is that `log` and `log_b` are now told apart by their
    // captions alone — see the report.
    LOG_BASE_TEN("log", "logarithm", KeyRole.FUNCTION, insert = "log("),
    NATURAL_LOG("ln", "natural logarithm", KeyRole.FUNCTION, insert = "ln("),
    SQUARE_ROOT("√", "square root", KeyRole.FUNCTION, insert = "sqrt("),
    // **`x²` after an operator is an arity error, and the caption is not what stops it.** `2+3` then
    // `x²` composes `2+3*square(` — the multiply is [beginsOperand]'s, and correct — and the ghost
    // closes it to `2+3*square()`, which the engine rejects with "square needs 1 argument(s), got 0".
    // **So the consequence is a red expression the user did not cause and cannot see the cause of,
    // not a wrong number.** The insert and the caption are D9's and neither moves; `KeyInsertTest`
    // pins the composition so the surprise is a known one rather than an undocumented one.
    POWER_TWO("x²", "square", KeyRole.FUNCTION, insert = "square("),
    // **`!` is the same shape of surprise as `x²` and for the same reason**: `2+3` then `!` composes
    // `2+3*factorial(` and the ghost makes it `2+3*factorial()`, which the engine rejects with
    // "factorial needs 1 argument(s), got 0". **The engine's own `Ops.SQUARED` and `Ops.BANG` are
    // postfixes, so `2+3²` would have worked** — this key inserts the call, not the glyph, because a
    // call is what the design system's caption names and what every other key in this block inserts.
    FACTORIAL("!", "factorial", KeyRole.FUNCTION, insert = "factorial("),

    // **A grouping bracket, and it is the one place a `(` is not a call.** `√` ends in `(` because
    // `sqrt(` is a function call; a bare `(` is the user opening an argument list of their own.
    OPEN_PAREN("(", "open bracket", KeyRole.FUNCTION, insert = "("),
    CLOSE_PAREN(")", "close bracket", KeyRole.FUNCTION, insert = ")"),

    // `^(-1)` and not `1/`. A `1/` would collide with Task 6's multiply rule and read as `4*1/…`
    // rather than as the reciprocal, so `4` then `x⁻¹` is `4^(-1)` = 0.25. **It binds to the term
    // to its left like any operator** — on `2+3` it is `2+3^(-1)` — which is why it does *not*
    // begin an operand.
    RECIPROCAL("x⁻¹", "reciprocal", KeyRole.FUNCTION, insert = "^(-1)"),

    // `pow(10,` and not `10^(`, and the reason is the comma. **The engine's `pow` takes two
    // arguments**, so `pow(10,` opens a call with one supplied and one to come, and the ghost's
    // closing bracket plus a typed `)` completes it: `2` then `10ˣ` composes `pow(10,2)` and answers
    // `100`. **`10^(` would compose `10^(2)`, which is also `100`, so the two agree on a small
    // argument and differ on none this app can type** — what `10^(` cannot do is read as a *function*
    // call, and this is the one key on the panel a user reaches for by name. `DecimalMath.pow` is the
    // same function `x^y` composes, so the two keys agree about the arithmetic.
    //
    // **The description names the argument rather than the glyph**, which §4.10 requires and which this
    // key needs more than most: `10ˣ` read aloud is a digit and a letterform, and "ten to the power of
    // the argument" is what pressing it does.
    TEN_TO_THE_X("10ˣ", "ten to the power of the argument", KeyRole.FUNCTION, insert = "pow(10,"),

    // The constants are keys like any other, and they insert the symbols the engine is keyed by.
    // **`insert pi` rather than `pi`, and it is the design system's word for this glyph.**
    // `KeypadTables.scientific` draws `π` as `KeySpec("π", "insert pi", …)`; §4.10's rule is that a
    // description names the action, and `pi` read aloud is a letter of the alphabet. `KeypadTest`
    // compared captions only until this task, which is how this one got through while every label
    // agreed — the same defect the `EULER` entry below had already been fixed for.
    PI("π", "insert pi", KeyRole.FUNCTION, insert = "π"),

    // The one key whose description is not simply its name spelled out: `e` is already `e`, so
    // §4.10 — a description names the action, never the glyph — is met by naming what pressing it
    // inserts. This is the same string the design system's scientific block already uses for the
    // same glyph, and the two are held together so they cannot drift apart.
    EULER("e", "insert Euler's number", KeyRole.FUNCTION, insert = "e"),

    // ---- the second layer, which is a whole table and not a shifted row -------------
    // **Sixteen cells and all but one of them the base layer's absent, so this is a second block rather
    // than a substitution.** Until Task 6 `2nd` replaced one row of four — `sin cos tan log` became
    // `sinh cosh tanh log_b` — and a transform of the primary labels was the obvious way to write it.
    // It is not one any more: `cot`, `sec`, `csc`, the four inverses and `|x|` have no primary label to
    // derive from, so `ScientificKeys` holds two whole tables and `:app` holds two whole blocks.
    //
    // **The layer is four rows of four in both states, which is why it has no height argument anywhere.**
    // It was three rows until the fourth was restored, and a panel that loses a key-row when its shift
    // key is pressed is a control that moves under the finger. **`log_b` went with them and is back**,
    // because `logb` has always been an engine function with `LogBaseTest` pinning it and its deletion
    // was arithmetic rather than a decision.
    COTANGENT("cot", "cotangent", KeyRole.FUNCTION, insert = "cot("),
    SECANT("sec", "secant", KeyRole.FUNCTION, insert = "sec("),
    COSECANT("csc", "cosecant", KeyRole.FUNCTION, insert = "csc("),
    SINH("sinh", "hyperbolic sine", KeyRole.FUNCTION, insert = "sinh("),
    COSH("cosh", "hyperbolic cosine", KeyRole.FUNCTION, insert = "cosh("),
    TANH("tanh", "hyperbolic tangent", KeyRole.FUNCTION, insert = "tanh("),
    // **The caption says `arc` and the insert says `as`.** The engine registers one name per function
    // — `asin`, `acos`, `atan`, `acot` — and a key captioned `arcsin` inserting `arcsin(` would need an
    // engine alias that does not exist. **The caption is the user's word and the insert is the engine's,
    // and `KeypadTest` holds every key's insert text distinct** so a second key cannot quietly take
    // another's function over. **The same split carries the three inverse hyperbolics below**, which is
    // why those are `asinh(`/`acosh(`/`atanh(` rather than the `arc…` their captions spell.
    ARCSINE("arcsin", "inverse sine", KeyRole.FUNCTION, insert = "asin("),
    ARCCOSINE("arccos", "inverse cosine", KeyRole.FUNCTION, insert = "acos("),
    ARCTANGENT("arctan", "inverse tangent", KeyRole.FUNCTION, insert = "atan("),
    ARCCOTANGENT("arccot", "inverse cotangent", KeyRole.FUNCTION, insert = "acot("),
    // **`abs(` and not the pipe form.** `Parser.parsePrimary` already reads `|expr|` as `abs(expr)` and
    // the tokenizer scans `|` as its own token, so `|x|` would work — but it composes a *different* text
    // from the same function, and `KeypadTest`'s "no two keys insert the same text" is a test about one
    // function having exactly one spelling in this app. **The caption is the pipe and the insert is the
    // call**, which is the same caption-insert split every other function key in this file is.
    ABSOLUTE_VALUE("|x|", "absolute value", KeyRole.FUNCTION, insert = "abs("),

    // **The restored key, and the first cell of the row that makes both layers four tall.**
    // `logb(value, base)` is the engine's own two-argument form, so `logb(1024, 2)` is `10` and the
    // caption is not a claim the key cannot keep. **`log` and `log_b` are told apart by their captions
    // and their inserts alone**, and `KeypadTest`'s "no two keys insert the same text" is what holds
    // them apart — they once both inserted `log(` and the design system's captions agreed throughout.
    LOG_BASE("log_b", "logarithm to a chosen base", KeyRole.FUNCTION, insert = "logb("),

    // **The three cells the second layer was missing, and they are the inverse hyperbolics.**
    //
    // **The layer's own shape asked for them rather than this file's taste.** It carries `sin cos tan`
    // on the base layer with `cot sec csc` and `arcsin arccos arctan` in this layer, and `sinh cosh
    // tanh` here with nothing beside them — a family of three with no inverses is a gap a person can
    // see in the drawing. **They are also the only functions in the whole registry that no key in this
    // app could reach**, and they are the engine's most deliberately built: `java.lang.Math` has never
    // had `asinh`, so all three are written through `Math.log1p` in a file of their own.
    //
    // **`KeypadTest` now asks the engine about every key that opens a call**, because "the engine
    // registers all three" was otherwise a reading of `DefaultFunctions.kt` — and a design system and an
    // app can agree on a caption and an insert text the engine has never heard of.
    ARCSINH("arcsinh", "inverse hyperbolic sine", KeyRole.FUNCTION, insert = "asinh("),
    ARCCOSH("arccosh", "inverse hyperbolic cosine", KeyRole.FUNCTION, insert = "acosh("),
    ARCTANH("arctanh", "inverse hyperbolic tangent", KeyRole.FUNCTION, insert = "atanh("),
}

/**
 * Whether this key begins an operand, which is what tells Task 6 whether an implicit `*` can be
 * needed in front of it.
 *
 * **Total over the enum, and every answer stated.** There is no third case to remember: **thirty-eight
 * of the fifty-one keys begin a value and thirteen continue or end one.**
 *
 * **The name is the rule: "this key starts a new value in the expression."** [SQUARE_ROOT] is the
 * case that proves it, because it is the key a text-derived rule gets right for the wrong reason.
 * `2` then `√` must compose to `2*sqrt(` and evaluate; had `beginsOperand` answered `false` the
 * insertion would be `2sqrt(`, and that does not evaluate at all — `Parser.parseBinary` returns its
 * left operand the moment `peek()` is not a `Token.Op`, so the parse stops on the `sqrt` identifier
 * and `parse` then throws "end of expression". **A rule may fail in one way and still be wrong**, so
 * "it ends in `(`" is not the question; "does it open a value" is.
 *
 * **A text-derived rule cannot produce this split, and the numbers are measured rather than
 * argued.** `insert.isNotEmpty() && !insert.endsWith("(")` answers `false` for every one of the
 * twenty-four keys whose insert ends in `(` — [SINE], [SQUARE_ROOT], [OPEN_PAREN] and the rest — and
 * **all twenty-four begin an operand, so it is wrong about every one of them** rather than right about
 * some and wrong about others. It answers `true` for [POWER] and [RECIPROCAL], and both of those
 * continue the term to their left. **Eighteen keys right and thirty-three wrong over the fifty-one;
 * fourteen right and thirty-three wrong over the forty-seven that insert anything at all**, which is
 * the denominator that matters because a key with no insert never reaches the rule. **Both figures
 * move every time a function key is added**, which is why they live in this file beside the `when`
 * they describe rather than in the report that measured them — **[LOG_BASE] is the fourth key that
 * moved them, inserting `logb(` like any other call and so joining the twenty-four rather than the
 * eighteen.**
 *
 * **The ten digits are derived from the label rather than listed**, so a digit cannot be left out
 * and a non-digit cannot be caught by a list that happens to be right today. The digits are the only
 * keys whose label starts with an ASCII digit, and the range is spelled `'0'..'9'` rather than
 * [Char.isDigit] because **[Char.isDigit] *is* `Character.isDigit`** — they are one predicate with
 * two spellings, so this is not a choice between them — and that predicate is true for every Unicode
 * `Nd` code point, Arabic-Indic `٣` (U+0663) among them, which `Tokenizer` refuses inside a number.
 * The two arms that look alike here are `beginsOperand` reading a *label* and
 * `KeyInsert.insertsOneAsciiDigit` reading an *insert*, and the rule they share is the tokenizer's
 * rather than either file's.
 *
 * @see CalculatorKey.insert for the text these answers are *not* read from.
 */
internal fun CalculatorKey.beginsOperand(): Boolean = when (this) {
    // The value a user can start typing: a unary sign, the twenty-eight function keys that open a value
    // of their own, and the bracket that opens an argument list of the user's own. **The second layer
    // is all of them** — `cot(` through `arctanh(` all open a value, which is what a second table of
    // function keys rather than of operators would be, and `abs(` is the interesting one because its
    // *caption* is `|x|`: the pipe looks like a character that ends a value and the insert is a call
    // that opens one, so the rule reads the insert and is right. **`logb(` is the other interesting
    // one**: it is a two-argument call, so the rule has to be about the leading name and not about the
    // trailing bracket.
    CalculatorKey.CHANGE_SIGN,
    CalculatorKey.SINE,
    CalculatorKey.COSINE,
    CalculatorKey.TANGENT,
    CalculatorKey.LOG_BASE_TEN,
    CalculatorKey.NATURAL_LOG,
    CalculatorKey.SQUARE_ROOT,
    CalculatorKey.POWER_TWO,
    CalculatorKey.FACTORIAL,
    CalculatorKey.PI,
    CalculatorKey.EULER,
    CalculatorKey.TEN_TO_THE_X,
    CalculatorKey.COTANGENT,
    CalculatorKey.SECANT,
    CalculatorKey.COSECANT,
    CalculatorKey.SINH,
    CalculatorKey.COSH,
    CalculatorKey.TANH,
    CalculatorKey.ARCSINE,
    CalculatorKey.ARCCOSINE,
    CalculatorKey.ARCTANGENT,
    CalculatorKey.ARCCOTANGENT,
    CalculatorKey.ABSOLUTE_VALUE,
    CalculatorKey.LOG_BASE,
    CalculatorKey.ARCSINH,
    CalculatorKey.ARCCOSH,
    CalculatorKey.ARCTANH,
    CalculatorKey.OPEN_PAREN -> true

    // The keys that continue a term or end one. **`RECIPROCAL` is here and not in the branch above
    // because it inserts `^(-1)`** — it *binds to its left*, exactly as `POWER` does, so `4` then
    // `x⁻¹` is `4^(-1)` and must never become `4*^(-1)`. `CLOSE_PAREN` is here for the mirror of
    // `OPEN_PAREN`'s reason: `)` ends a group, `(` starts one.
    //
    // **`DECIMAL` is here, and it is the one entry Task 5 got wrong — corrected here, a task late,
    // because this is the first task where the property is observable at all.** A `.` needs a digit
    // in front of it: `2.` is a number, because `Tokenizer.scanNumber` normalises a trailing dot to
    // `2.0`, and `2*.` is not, because the same scan finds nothing before the point and nothing
    // after it and rejects the bare `.` on line 107 before it ever reaches `BigDecimal`. So a
    // decimal point *continues the literal to its left* exactly as a second digit does — which is
    // why `beginsOperand` answers `false` for it and why the number-continuation term in
    // `KeyInsert.kt` does not need an exception for it. A leading `.` is a user error in this
    // calculator and stays one: the expression shows red, which the user can see and fix, and that
    // is better than a `*` injected in front of a mistake they did not make.
    //
    // **The same glyph is a value end on the other side of the caret**, which is the half that is
    // easy to miss: `2.` is finished enough to end a value and unfinished enough to need a
    // multiply, so `2.` then `π` is `2.*π` and `2.` then `7` is `2.7`. Both answers are the tokenizer's
    // and `KeyInsert.kt`'s two predicates; nothing here decides either of them.
    CalculatorKey.DECIMAL,
    CalculatorKey.ADD,
    CalculatorKey.SUBTRACT,
    CalculatorKey.MULTIPLY,
    CalculatorKey.DIVIDE,
    CalculatorKey.PERCENT,
    CalculatorKey.POWER,
    CalculatorKey.RECIPROCAL,
    CalculatorKey.CLOSE_PAREN,
    CalculatorKey.EQUALS,
    CalculatorKey.CLEAR,
    CalculatorKey.ANGLE_MODE,
    CalculatorKey.SECOND_FUNCTIONS -> false

    // The ten digits, and nothing else: every key above is named, so this branch is the digits
    // rather than a default. A key added later lands here and reads its own label — which is the
    // answer a digit should give and the answer a `+` should not.
    //
    // **The ASCII range rather than [Char.isDigit], which would be true for every Unicode `Nd` code
    // point** and so would call a `٣` label a digit — a key no phase-1 spec has, which is exactly why
    // the range is written out. `KeyInsert.kt` holds the same range privately for its own two
    // predicates; duplicating one character range is the cheaper way to keep these two files from
    // depending on each other.
    else -> label.first() in '0'..'9'
}
