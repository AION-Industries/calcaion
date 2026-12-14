package com.aion.calculator.core.engine

import java.math.BigDecimal

/**
 * The default function table.
 *
 * Every entry is registered here rather than in a `when` chain, so adding a function is one
 * registration and no other file changes. That is the whole point of the registry: the previous
 * approach grew an `if (op == …)` chain per feature, and every added name was another branch to
 * keep in step.
 */
internal object FunctionRegistry {

    fun install(into: MutableMap<String, FunctionEntry>, context: EvalContext) {
        // **The Phase 3 seam (spec D9).** A registration still *writes* its body as scalar
        // arithmetic — `(List<BigDecimal>) -> BigDecimal`, exactly as in Phase 1 — and the one line
        // below is the whole of the widening: [scalarBody] wraps it so the entry the table stores
        // takes [Value]s and answers a [Value], refusing a non-scalar argument with a `Domain`
        // that carries this registration's own name. Forty-plus registrations were adapted by this
        // one edit and none of their bodies changed.
        fun register(
            name: String,
            minArgs: Int,
            maxArgs: Int,
            doc: String,
            body: (List<BigDecimal>) -> BigDecimal,
        ) {
            into[name] = FunctionEntry(minArgs, maxArgs, doc, scalarBody(name, body))
        }

        // The value-aware counterpart, for the functions whose domain genuinely spans siblings —
        // `abs` today, the matrix family in batch 3. A value-aware body receives the operands as
        // [Value]s and decides per arm; it is registered directly, with no adapter, because
        // requiring scalars is precisely what it exists not to do.
        fun registerValue(
            name: String,
            minArgs: Int,
            maxArgs: Int,
            doc: String,
            body: (List<Value>) -> Value,
        ) {
            into[name] = FunctionEntry(minArgs, maxArgs, doc, body)
        }

        fun oneValue(name: String, doc: String, body: (Value) -> Value) =
            registerValue(name, 1, 1, doc) { args -> body(args[0]) }

        fun one(name: String, doc: String, body: (BigDecimal) -> BigDecimal) =
            register(name, 1, 1, doc) { args -> body(args[0]) }

        fun two(name: String, doc: String, body: (BigDecimal, BigDecimal) -> BigDecimal) =
            register(name, 2, 2, doc) { args -> body(args[0], args[1]) }

        // Unbounded above, but at least one argument: the minimum of nothing is undefined, and
        // `reduce` on an empty list throws a raw `UnsupportedOperationException` that would escape
        // the table. An arity error is the failure that belongs here.
        fun any(name: String, doc: String, body: (List<BigDecimal>) -> BigDecimal) =
            register(name, 1, -1, doc, body)

        // ---- trigonometry ------------------------------------------------
        // The angle unit lives on the context, not in the call, so `sin(30)` and `sin(0.52)` mean
        // what the current mode says they mean and the keypad has no per-call suffix to type.
        // `tan`, `cot`, `sec` and `csc` go through [atPoles] instead of [forward]: a pole is an
        // argument where they have no value, and `java.lang.Math` cannot tell us where one is — it
        // answers `6.12E-17` for the cosine of ninety degrees and lets a rounded-up 16-digit integer
        // stand in for an infinity. `sin` and `cos` are the two that have no pole at all.

        fun forward(name: String, doc: String, f: (Double) -> Double) = one(name, doc) {
            f(toAngle(it, context)).toDecimal()
        }

        /**
         * [bounds] is a [BigDecimal] rather than a `Double` so the domain check is exact: `asin`
         * of `1.0000000000000000001` must be a domain error, and that argument widens to exactly
         * `1.0`, so a `Double` comparison would let it through and answer 90°. The message is
         * derived from [bounds] rather than written out, so it cannot drift from the limit.
         */
        fun inverse(
            name: String,
            doc: String,
            f: (Double) -> Double,
            bounds: BigDecimal? = null,
            body: (BigDecimal) -> kotlin.Unit = {},
        ) =
            one(name, "$doc, in the current angle mode") { argument ->
                body(argument)
                val limit = bounds
                if (limit != null && (argument < -limit || argument > limit)) {
                    domain(name, "an argument outside [-$limit, $limit]")
                }
                fromAngle(f(argument.toDouble()), context).toDecimal()
            }

        forward("sin", "sine of the argument", Math::sin)
        forward("cos", "cosine of the argument", Math::cos)
        one("tan", "tangent of the argument", atPoles("tan", Poles.QUARTER_PAST_A_TURN, context, Math::tan))
        one("cot", "cotangent of the argument", atPoles("cot", Poles.EACH_TURN, context) {
            1.0 / Math.tan(it)
        })
        one("sec", "secant of the argument", atPoles("sec", Poles.QUARTER_PAST_A_TURN, context) {
            1.0 / Math.cos(it)
        })
        one("csc", "cosecant of the argument", atPoles("csc", Poles.EACH_TURN, context) {
            1.0 / Math.sin(it)
        })

        inverse("asin", "arcsine", Math::asin, bounds = BigDecimal.ONE)
        inverse("acos", "arccosine", Math::acos, bounds = BigDecimal.ONE)
        inverse("atan", "arctangent", Math::atan)
        inverse("acot", "arccotangent", ::acot)

        // ---- hyperbolic --------------------------------------------------
        // A hyperbolic argument is a number, not an angle: `sinh(1)` is the same whether the mode
        // is degrees or radians, so these neither convert the argument nor the result. Routing them
        // through [forward] and [inverse] would make `sinh(1)` mean `sinh(0.01745)`.

        fun plain(name: String, doc: String, f: (Double) -> Double) = one(name, doc) {
            f(it.toDouble()).toDecimal()
        }

        fun inversePlain(
            name: String,
            doc: String,
            f: (Double) -> Double,
            body: (BigDecimal) -> kotlin.Unit = {},
        ) = one(name, doc) {
            body(it)
            f(it.toDouble()).toDecimal()
        }

        plain("sinh", "hyperbolic sine", Math::sinh)
        plain("cosh", "hyperbolic cosine", Math::cosh)
        plain("tanh", "hyperbolic tangent", Math::tanh)
        plain("coth", "hyperbolic cotangent") { 1.0 / Math.tanh(it) }
        plain("sech", "hyperbolic secant") { 1.0 / Math.cosh(it) }
        plain("csch", "hyperbolic cosecant") { 1.0 / Math.sinh(it) }

        // The domain bounds below are compared as `BigDecimal`, not as the widened `Double`:
        // `1.0000000000000000001` becomes exactly `1.0` in a `Double`, so a `Double` check would
        // let it through, and `atanh` would then divide by zero and report NotFinite where a
        // domain error is the truth.
        inversePlain("asinh", "inverse hyperbolic sine", InverseHyperbolics::asinh)
        inversePlain("acosh", "inverse hyperbolic cosine", InverseHyperbolics::acosh) { argument ->
            if (argument < BigDecimal.ONE) domain("acosh", "an argument below 1")
        }
        inversePlain("atanh", "inverse hyperbolic tangent", InverseHyperbolics::atanh) { argument ->
            if (argument <= -BigDecimal.ONE || argument >= BigDecimal.ONE) {
                domain("atanh", "an argument outside (-1, 1)")
            }
        }

        // ---- logarithms and exponentials ----------------------------------
        // The five registrations live in [Logarithms] rather than here; that file records why, and
        // [LogBaseTest] is where their contracts are pinned.

        Logarithms.install(
            oneValue = { name, doc, body -> oneValue(name, doc, body) },
            twoValue = { name, doc, body -> registerValue(name, 2, 2, doc) { args -> body(args[0], args[1]) } },
            domain = { function, reason -> domain(function, reason) },
            context = context,
        )

        // ---- matrices -----------------------------------------------------
        // The ten-name reduction family (spec §7.1) lives in [MatrixFunctions] rather than here;
        // that file records why, and [MatrixFunctionsTest] is where its contracts are pinned.

        MatrixFunctions.install(
            oneValue = { name, doc, body -> oneValue(name, doc, body) },
            twoValue = { name, doc, body -> registerValue(name, 2, 2, doc) { args -> body(args[0], args[1]) } },
        )

        // ---- powers and roots ---------------------------------------------

        one("sqrt", "square root") {
            if (it.signum() < 0) domain("sqrt", "a negative argument")
            Math.sqrt(it.toDouble()).toDecimal()
        }
        one("cbrt", "cube root") { Math.cbrt(it.toDouble()).toDecimal() }
        // The last two bodies that do not route through [ENGINE_CONTEXT], and the bound on them is
        // deliberately *not* applied yet. `it.multiply(it)` is exact, so the only cost is digits: the
        // precision of a nested `square(square(square(…)))` grows x2 per level, and reaching a width
        // worth refusing takes about fifteen nested calls. The four paths that are bounded — the width
        // bound on `gcd`/`lcm`/`floor`/`ceil`/`round`, `factorial`'s cap, `nPr`'s inherited one, and
        // the exact-exponent cap — were each measured against a typed input first. If this pair ever
        // needs a bound, it is the same [DecimalMath.requireNarrow] and it belongs here in the body,
        // where the un-rounded multiply is.
        one("square", "the argument squared") { it.multiply(it) }
        one("cube", "the argument cubed") { it.multiply(it).multiply(it) }
        two("pow", "the first argument raised to the second", DecimalMath::pow)
        two("hypot", "the hypotenuse of the two arguments") { a, b ->
            Math.hypot(a.toDouble(), b.toDouble()).toDecimal()
        }

        // ---- rounding and sign --------------------------------------------
        // `setScale(0, …)` is not the free operation it looks like: dividing by a scale of a hundred
        // million means *building* a hundred-million-digit divisor first, and then hanging or running
        // the heap out. `round(1e-100000000)` is nineteen typed characters and measured **about 80
        // seconds** on this JDK before [DecimalMath.requireNarrow] was called from here — 78.9 s, 80.7 s
        // and 81.1 s in three runs at three different heap sizes, so the figure belongs to the scale
        // and not to the machine's memory. The bound is the same one `gcd` and
        // `lcm` already share — the defect was identical and one layer up, and it survived only because
        // the bound lived inside `DecimalMath` while these three are registered outside it. The reason
        // is not [DecimalMath.TOO_WIDE_TO_REDUCE] because a value here is not being divided down; it is
        // being rounded to a whole number.
        fun whole(name: String, doc: String, f: (BigDecimal) -> BigDecimal) = one(name, doc) { argument ->
            DecimalMath.requireNarrow(name, argument, "an argument too wide to round to a whole number")
            f(argument)
        }

        // ---- complex ------------------------------------------------------
        // The four functions that answer *about* a complex value (spec §7.2), plus `abs`, which
        // gains the complex modulus as its second meaning (D14) — the name the user already knows
        // is the point of a typed hierarchy, so `abs(3+4*i)` is the 5 every textbook says it is.
        //
        // **All four promote a scalar rather than refusing it (spec §7.3), and that is a
        // mathematical claim, not a convenience:** a real number *is* the complex number `s+0i`, so
        // `re(5)` is 5, `im(5)` is 0, `conj(5)` is 5, and `arg(-5)` is 180° — refusing `im(5)`
        // while answering `re(3+4*i)` would be two policies for one hierarchy. `re`, `im`, `abs`
        // and `arg` return `Scalar` by definition; `conj` is the one that returns the sibling.

        oneValue("abs", "absolute value, or the modulus of a complex value") { argument ->
            when (argument) {
                is Value.Scalar -> Value.Scalar(argument.value.abs())
                is Value.Complex -> Value.Scalar(ComplexMath.absOf(argument))
                // D14: `det(A)` is the name for the thing a matrix has; abs is the modulus of a
                // complex value and the magnitude of a scalar, and not a third thing here.
                is Value.Matrix -> throw EngineException(ExpressionError.Domain("abs", "a matrix value"))
            }
        }
        oneValue("re", "the real part") { argument ->
            Value.Scalar(argument.toComplexOrKeep("re").re)
        }
        oneValue("im", "the imaginary part") { argument ->
            Value.Scalar(argument.toComplexOrKeep("im").im)
        }
        oneValue("conj", "the complex conjugate") { argument ->
            when (argument) {
                is Value.Scalar -> argument
                is Value.Complex -> Value.Complex(argument.re, argument.im.negate())
                is Value.Matrix -> throw EngineException(ExpressionError.Domain("conj", "a matrix value"))
            }
        }
        oneValue("arg", "the argument (angle) of a complex value, in the current angle mode") { argument ->
            Value.Scalar(ComplexMath.argOf(argument.toComplexOrKeep("arg"), context))
        }
        one("sign", "1 for a positive value, -1 for a negative one, 0 for zero") {
            BigDecimal.valueOf(it.signum().toLong())
        }
        whole("floor", "the greatest integer not above the argument") { it.setScale0Floor() }
        whole("ceil", "the least integer not below the argument") { it.setScale0Ceil() }
        whole("round", "the nearest integer, halves away from zero") {
            it.setScale(0, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
        }

        // ---- reduction ------------------------------------------------------

        any("min", "the smallest of its arguments") { args ->
            args.reduce { a, b -> if (a <= b) a else b }
        }
        any("max", "the largest of its arguments") { args ->
            args.reduce { a, b -> if (a >= b) a else b }
        }
        // The remainder of the first argument divided by the second.
        //
        // `a.remainder(b, ENGINE_CONTEXT)` is `a - b × (a/b)` computed at the *preferred scale* of
        // `min(a.scale(), 15)`, so a quotient with more integral digits than that scale has is not
        // representable and the call throws. `mod(1e15, 3)` is exactly `1` and works; `mod(1e16, 3)` is
        // also exactly `1` and throws `Division impossible`, because `3333333333333333` is sixteen
        // digits and the context holds fifteen.
        //
        // Left alone, that `ArithmeticException` reaches the evaluator's boundary and is reported as
        // [ExpressionError.NotFinite] — a lie, on exactly the ground the `gcd` ruling settled: the
        // remainder is finite and representable, it is the *quotient* that does not fit. So it is
        // caught here and reported as [ExpressionError.Domain], with the same sentence the width bound
        // reports, because refusing to reduce is what this is.
        //
        // Note that this bound is on the width of the **quotient**, not of the argument, so the same
        // input can be reduced by one function and refused by another: `gcd(1e500, 3)` is `1` and
        // `mod(1e500, 3)` is refused, because the Euclidean algorithm never forms the quotient. Both
        // are deliberate, and the alternative — computing the exact remainder — needs a
        // hundred-million digit `BigInteger` on the same inputs that defeat the context, which is the
        // materialisation this module refuses elsewhere. The exact remainder is cheap below that width
        // (0.02 ms at `1e16`), so this is a scope decision rather than a capability one.
        two("mod", "the remainder of the first argument divided by the second") { a, b ->
            if (b.signum() == 0) throw EngineException(ExpressionError.DivisionByZero)
            try {
                a.remainder(b, ENGINE_CONTEXT)
            } catch (_: ArithmeticException) {
                domain("mod", DecimalMath.TOO_WIDE_TO_REDUCE)
            }
        }

        // ---- number theory ---------------------------------------------------

        one("factorial", "the product of the integers up to the argument") {
            DecimalMath.factorial(toWhole("factorial", it))
        }
        two("gcd", "the greatest common divisor, always non negative", DecimalMath::gcd)
        two("lcm", "the least common multiple", DecimalMath::lcm)
        // Lower case, like every other key here and like the name the parser folds a call to before
        // this table is consulted. A key with capitals matches no spelling at all, because the fold
        // has already happened by the time `applyCall` looks it up — so `nCr` and `nPr` were dead
        // functions that every registry-level test still passed. The `toWhole` labels below carry the
        // same name for the same reason: one name down the whole path, not two that have to agree.
        two("ncr", "how many ways to choose the second from the first") { n, r ->
            DecimalMath.nCr(toWhole("ncr", n), toWhole("ncr", r))
        }
        two("npr", "how many ways to arrange the second of the first") { n, r ->
            DecimalMath.nPr(toWhole("npr", n), toWhole("npr", r))
        }

        // ---- the monitor's own spellings -----------------------------------
        // **The keypad writes the caption it is drawn with, and the engine answers to that
        // spelling as well as to its own.** `arcsin(` is what the `arcsin` key puts on the line
        // and `asin(` is this table's name for the same function; `log_b(` carries the underscore
        // of its caption where `logb(` has none. An alias is the *same entry* under a second
        // name — one body, one arity, one domain rule — copied after every registration above,
        // so the two spellings cannot drift into two functions that happen to agree today.
        // `SymbolFunctionAliasTest` holds each pair to the same answer.
        for ((alias, name) in listOf(
            "arcsin" to "asin",
            "arccos" to "acos",
            "arctan" to "atan",
            "arccot" to "acot",
            "arcsinh" to "asinh",
            "arccosh" to "acosh",
            "arctanh" to "atanh",
            "log_b" to "logb",
        )) {
            into[alias] = into.getValue(name)
        }
    }

    /**
     * The whole number an argument stands for, for the functions that take an `Int`.
     *
     * [DecimalMath.factorial], [DecimalMath.nCr] and [DecimalMath.nPr] count, so the table has to
     * narrow before it calls them. [BigDecimal.toIntExact] narrows the same way but throws a raw
     * [java.lang.ArithmeticException] on a fractional or oversized value, and `BigDecimal.toInt`
     * truncates silently — either would let a bad argument out of the table as a crash, or as a
     * plausible-looking wrong answer. A fractional argument is a domain failure like any other, so
     * it is reported as one.
     *
     * Exactness is decided on the scale, not on a round trip through `Double`. A test such as
     * `value.toDouble() != Math.rint(value.toDouble())` accepts anything whose excess sits below
     * double resolution, so `factorial(5.0000000000000000000001)` would widen to `5.0`, pass, and
     * answer 120. `stripTrailingZeros().scale() <= 0` is true only for an exact integer.
     *
     * **This is the module's only whole-number narrowing, and the evaluator's postfix `!` calls it
     * too.** `5!` and `factorial(5.5)` are the same argument reached by two different syntaxes, and
     * the UI has to show one message for both — so there is one reason string here, not a copy in
     * each caller that happens to match. `internal` rather than `private` is what lets the evaluator
     * share it; a second private copy would leave that invariant resting on two matching literals.
     */
    internal fun toWhole(function: String, value: BigDecimal): Int {
        val fractional = value.stripTrailingZeros().scale() > 0
        val outOfRange = value.compareTo(INT_MIN) < 0 || value.compareTo(INT_MAX) > 0
        if (fractional || outOfRange) domain(function, "an argument that is not a whole number")
        return value.toInt()
    }

    private fun domain(function: String, reason: String): Nothing =
        throw EngineException(ExpressionError.Domain(function, reason))

    private val INT_MIN = BigDecimal(Int.MIN_VALUE)
    private val INT_MAX = BigDecimal(Int.MAX_VALUE)

    private fun BigDecimal.setScale0Floor(): BigDecimal = setScale(0, java.math.RoundingMode.FLOOR)

    private fun BigDecimal.setScale0Ceil(): BigDecimal = setScale(0, java.math.RoundingMode.CEILING)
}
