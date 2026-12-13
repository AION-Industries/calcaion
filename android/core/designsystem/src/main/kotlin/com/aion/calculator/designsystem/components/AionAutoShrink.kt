package com.aion.calculator.designsystem.components

import androidx.compose.ui.text.TextStyle

/**
 * Which step of the result ladder a string needs.
 *
 * Discrete steps, never continuous scaling: text that is continuously resizing reads as broken, and
 * a result the user cannot read while it animates is a result they mistype.
 *
 * The measurement is a parameter rather than something this file reaches for, because a test must
 * be able to drive the walk without a font rasteriser. Production passes `TextMeasurer.measure`;
 * the test passes a length-proportional stand-in. **The walk is the logic; the measurement is not,
 * and nothing here should ever grow a default measurement.**
 *
 * **The walk returns the first step that fits, so [steps] is a precondition to be ordered largest
 * first, and nothing here can check it.** Reversed order is not the same list with the entries
 * shuffled: the walk returns the *first* entry that fits, so a list ordered smallest-first returns
 * the smallest step that fits, and a display fed one would never leave 28sp however wide it got. The
 * function is total — it answers for any list, empty included — but the answer is only "the largest
 * step that fits" when the list descends. `AionTypeScale.resultSteps` is the list in question and
 * `AionTypeScaleTest` pins its order; that pin is load-bearing rather than decorative, and it is the
 * only thing standing between this function and a caller that reorders the ladder.
 *
 * **The text is an [androidx.compose.ui.text.AnnotatedString] and not a `String`, and that is the
 * display face arriving.** Every `Text` in this project is drawn from `displayText(...)`, whose runs
 * carry their own `fontFamily`, so a result carrying one character Space-Gome cannot draw is two
 * `TextStyle`s wide rather than one — **and measuring the plain `String` would fit a width the device
 * never draws.** The walk is unchanged; only the thing it is handed is.
 *
 * **The three early returns are the whole of the degenerate space, and the first two are a trade
 * while the third is only a guard.** An empty string has nothing to shrink, and a non-positive width
 * has no room to shrink it into — which is what a `0f` is on a `CalculatorDisplay`'s first
 * composition, before `onSizeChanged` has ever run. Both answer `0`, the largest step, because a
 * result shown too large is a row of `…` and one shown too small is a figure nobody asked for. **An
 * empty [steps] is different: there is no largest step, `0` is an index into nothing, and the caller
 * would throw on it.** The return is kept because leaving the loop unguarded would throw on
 * `steps.lastIndex` instead, and because `AionTypeScale.resultSteps` is a five-element literal no
 * caller can empty. It is a guard on a list that cannot be empty, not a fourth answer.
 *
 * Pure, and deliberately so: this is the whole of the shrink logic, and it is the part a test can
 * reach. The wiring that supplies a real width lives in `CalculatorDisplay` and is not reachable
 * from a JVM test, which is a fact about this module's tooling and not a claim that it is covered.
 */
fun resultStepIndex(
    text: CharSequence,
    availableWidthPx: Float,
    measure: (CharSequence, TextStyle) -> Float,
    steps: List<TextStyle>,
): Int {
    if (text.isEmpty() || availableWidthPx <= 0f || steps.isEmpty()) return 0
    for (i in steps.indices) {
        if (measure(text, steps[i]) <= availableWidthPx) return i
    }
    return steps.lastIndex
}
