package com.aion.calculator

import com.aion.calculator.core.CalculatorAction
import com.aion.calculator.core.CalculatorCore
import com.aion.calculator.core.CalculatorUiState
import com.aion.calculator.core.DisplayPolicy
import com.aion.calculator.core.Reduction

/**
 * The core as the reducer suites reach it: one that has been told which display policy it is drawing
 * at.
 *
 * **This exists because [CalculatorCore.reduce] takes a third argument and the alternative was worse
 * than a file.** `DisplayPolicy`'s KDoc states the rule — no default argument, so that a caller who
 * forgets the policy cannot silently get the published one — and the receipt for that decision is that
 * every call site names a policy. **Forty-odd of those call sites are in suites about the
 * *arithmetic*, which have no opinion about how a number is drawn, and making each of them pass
 * `DisplayPolicy.PUBLISHED` would be forty-odd lines of a fact none of them is asserting.**
 *
 * **So the fact is written down once, here, where it can be read.** A test that *does* care about the
 * display passes its own policy — `SettingsDisplayTest` never touches this class, and reaches
 * [CalculatorCore] through a ViewModel instead, which is the whole point of that suite.
 *
 * **A delegating wrapper rather than a defaulted parameter on [CalculatorCore.reduce], and the reason
 * is the same one that rejected the default in production.** A `format(value)` that quietly meant
 * `format(value, MAX_DISPLAY_DIGITS, exact = false)` would make a test of the formatter assert that a
 * function equals itself — `SavedStateHandleStubTest`'s shape, which this project names as the
 * canonical vacuous test. **Here the wrapper is in the test source set, which is not published, and
 * the production signature stays the honest three-argument one.**
 */
internal class CoreUnderTest(
    private val core: CalculatorCore,
    /** The policy these suites draw at. See the file KDoc. */
    val display: DisplayPolicy = DisplayPolicy.PUBLISHED,
) {
    /**
     * Two arguments, because that is what the arithmetic suites say. See the file KDoc for why the
     * policy is not a default on the production signature.
     */
    fun reduce(state: CalculatorUiState, action: CalculatorAction): Reduction =
        core.reduce(state, action, display)

    /**
     * The core itself, for the tests that construct their own `EvalContext`.
     *
     * **A getter rather than a second constructor parameter**, because a suite that builds its own
     * context is testing that a *fresh* context is put right by the first evaluation, and it needs the
     * real object for that — there is no wrapper whose wrapping would be the point.
     */
    val unwrapped: CalculatorCore get() = core
}
