package com.aion.calculator.designsystem

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.aion.calculator.designsystem.components.resultStepIndex
import com.aion.calculator.designsystem.token.AionTypeScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AionAutoShrinkTest {

    /**
     * A stand-in for a real measurement: width proportional to character count and font size.
     *
     * This is enough to exercise the *walk*, which is where the logic is. The production path passes
     * `TextMeasurer.measure`; the test does not need real glyph metrics to prove that a long string
     * selects a later step.
     *
     * **What none of this reaches is the wiring.** [resultStepIndex] is a pure function over a width
     * and a `measure` lambda, and that is the whole of it, so every test in this file that calls it
     * exercises the real function on real inputs. What supplies the width in production is an
     * `onSizeChanged` on the padded content area of a `Column`, and what supplies the measure is a
     * `TextMeasurer`. Both live in a `@Composable` body in `CalculatorDisplay`, and this module may
     * not add `ui-test` or Robolectric, so **nothing here says anything about them**: a passing
     * `AionAutoShrinkTest` means the walk is right given a width, not that a display on a device
     * picks the right step. The gap is a fact about this module's tooling, not a claim that the
     * wiring is covered.
     */
    private val approxWidth: (CharSequence, TextStyle) -> Float = { s, st ->
        s.length * (st.fontSize.value * 0.6f)
    }

    /**
     * The production ladder, not a copy of it. See ruling 7.
     *
     * Bare `TextStyle`s built from the token's numbers rather than `AionTypography`'s, because that
     * one carries a `FontFamily` off `R.font` and a JVM test has no resource loader for it. Only the
     * size reaches the walk, so only the size is built here.
     */
    private val steps = AionTypeScale.resultSteps.map { TextStyle(fontSize = it.sizeSp.sp) }

    /**
     * The ladder is five steps and their values are the spec's, so a change to either is a change to
     * the design rather than an implementation detail.
     *
     * **This is a second pin, not the only one.** `AionTypeScaleTest` asserts the same five values and
     * asserts that they descend, and it is the older and more natural home for both — the token is
     * what the pin is about. It is repeated here because this class's whole claim is that the walk is
     * driven by the *production* ladder rather than a copy of it, and a reader who arrives at
     * `steps` above and finds five literals typed by hand deserves to be told here, not told by a
     * failure in another file. If this is ever dropped, `AionTypeScaleTest` is what still holds.
     */
    @Test
    fun `the ladder is the five steps the spec names`() {
        assertEquals(listOf(56f, 48f, 40f, 34f, 28f), AionTypeScale.resultSteps.map { it.sizeSp })
    }

    @Test
    fun `a short result uses the largest step`() {
        assertEquals(0, resultStepIndex("42", 800f, approxWidth, steps))
    }

    /**
     * A long result steps down until one of the steps fits, and the one it picks is the *largest*
     * that does rather than merely any that does.
     *
     * The width is arithmetic rather than a guess. This stand-in charges 0.6 of the font size per
     * character, and the string is 23 characters, so the five steps measure 772.8, 662.4, 552, 469.2
     * and 386.4. A 420px panel therefore takes the 28sp step and refuses all four larger ones. A
     * `320f` here would fit *nothing*, the walk would correctly bottom out, and this test would be
     * asserting the wrong case — the one below it.
     */
    @Test
    fun `a long result steps down until it fits`() {
        val text = "123,456,789,012,345,678"
        val available = 420f
        val index = resultStepIndex(text, available, approxWidth, steps)
        assertTrue("expected a later step, got $index", index > 0)
        assertEquals("420px fits the 28sp step and nothing larger", steps.lastIndex, index)
        assertTrue(
            "the chosen step should fit: ${approxWidth(text, steps[index])} > $available",
            approxWidth(text, steps[index]) <= available,
        )
    }

    @Test
    fun `a result that cannot fit even at the smallest step stays at the smallest`() {
        assertEquals(steps.lastIndex, resultStepIndex("1".repeat(400), 40f, approxWidth, steps))
    }

    @Test
    fun `an empty result does not crash and uses the largest step`() {
        assertEquals(0, resultStepIndex("", 800f, approxWidth, steps))
    }

    @Test
    fun `a non positive width does not crash`() {
        assertEquals(0, resultStepIndex("12345", 0f, approxWidth, steps))
    }

    /**
     * The invariant that makes a resize legible: a narrower display never makes the type larger.
     * A ladder that moved backwards on a width change would be visibly wrong mid-rotation.
     */
    @Test
    fun `narrowing the width never moves the ladder backwards`() {
        var previous = 0
        for (width in listOf(900f, 700f, 500f, 320f, 200f, 120f)) {
            val index = resultStepIndex("1,234,567,890", width, approxWidth, steps)
            assertTrue(
                "width $width moved the ladder backwards from $previous to $index",
                index >= previous,
            )
            previous = index
        }
    }
}
