package com.aion.calculator.core

import com.aion.calculator.core.engine.NumberFormatter

/**
 * The two of §3.7's five settings that decide what a number *looks* like, and nothing else.
 *
 * ## Why this is a type in `core/` and not a field of the settings
 *
 * **[CalculatorCore] formats a value and has no access to the settings tier**, so the pair has to
 * arrive from the caller, and a named pair is what makes the call site readable: `reduce(state, action,
 * display)` says what it is doing where three arguments called `precision` and `exact` would say it
 * twice and leave a reader wondering which of the core's other five arguments the numbers were.
 *
 * **The package is the point, and it is not a style choice.** `com.aion.calculator.settings` imports
 * `com.aion.calculator.core` — `AppSettings` builds a `CalculatorUiState` through `initialState` — so
 * a type in `settings` reaching into `core` would close a cycle between the two packages.
 * [com.aion.calculator.settings.AppSettings.displayPolicy] is the one-way bridge, and it is a function
 * rather than a field so that the settings tier holds no display type of its own.
 *
 * ## Why it is a parameter of `reduce` and not a field on the core
 *
 * **[CalculatorCore] is one object for the whole process** — `AppContainer`'s KDoc is explicit about
 * that, and it is the right decision for the engine inside it. **A display policy held as a `var` on
 * that object would be a second piece of mutable state on a class whose one recorded virtue is that
 * `reduce` is a pure function of what it is given**, and it would be unreadable in the one case that
 * matters: two launches in one process, or a settings value arriving while a calculation is on
 * screen. **Passing it per call makes the policy a property of the call rather than of the process,
 * and the recompile at every one of the 42 call sites is the receipt** — a default argument would have
 * left all of them silently on the published policy, which is the "a seam that looks wired and carries
 * nothing" shape this project has refused three times.
 */
internal data class DisplayPolicy(
    /** A count of significant digits, not of decimal places — `NumberFormatter`'s own distinction. */
    val significantDigits: Int,
    /** Whether to trim at all. See `NumberFormatter.format(value, significantDigits, exact)`. */
    val exact: Boolean,
) {
    init {
        require(significantDigits in 1..NumberFormatter.MAX_DISPLAY_DIGITS) {
            "significantDigits must be 1..${NumberFormatter.MAX_DISPLAY_DIGITS}, the engine's own " +
                "arithmetic precision, but was $significantDigits"
        }
    }

    companion object {
        /**
         * The policy the app has always drawn with, and the one every test of the *arithmetic* wants.
         *
         **Fifteen digits and no trimming, because that is `NumberFormatter.format(value)`'s own
         * behaviour**, which is to say `PUBLISHED` and the single-argument `format` are the same policy
         * written twice. **`exact = false` rather than `true` for the same reason**: trimming is the
         * published policy and exact mode is the departure from it, which is `AppSettings`'s argument
         * for its own default and is not restated here.
         *
         **A `val` and not a `const val`,** because [NumberFormatter.MAX_DISPLAY_DIGITS] is itself a
         * `val` — `Dp`-style reasoning is not what this is, but the rule is the same: a constant cannot
         * be initialised from another constant.
         */
        val PUBLISHED = DisplayPolicy(NumberFormatter.MAX_DISPLAY_DIGITS, exact = false)
    }
}
