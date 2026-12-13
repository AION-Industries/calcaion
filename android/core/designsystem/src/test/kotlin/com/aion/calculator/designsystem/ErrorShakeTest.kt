package com.aion.calculator.designsystem

import androidx.compose.animation.core.FastOutSlowInEasing
import com.aion.calculator.designsystem.components.errorShakeOffsetPx
import com.aion.calculator.designsystem.components.errorShakeSpec
import com.aion.calculator.designsystem.token.AionMotion
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The four contracts of the shake's arithmetic, and the one about the spec it animates with.
 *
 * They are here rather than on the composable because this module has `junit` and nothing else:
 * there is no `ui-test` on the classpath, so a `@Composable` is a function no JVM test can call.
 * The offset is therefore a plain function the composable calls, which is the shape Task 6's
 * `insertKeyFor` uses — a pure decision plus a thin caller — and it is why the cycle count is
 * something a test can **count** rather than something a comment asserts.
 *
 * The amplitude in every test below is 24px, which is `ERROR_SHAKE_AMPLITUDE`'s 8dp on a 3x screen.
 * It is a literal and not a constant read, so that every expected number is derived by hand: 8dp × 3
 * is 24, and at an extreme phase the sine is exactly ±1, so 1 × 24 is 24.
 */
class ErrorShakeTest {

    /**
     * **Contract 1: the phase is at the centre at both ends of the sweep.**
     *
     * The production change it catches is a phase shift, and the quarter-period offset is the
     * specific one — it is the standard patch for a shake driven by a linear phase, which begins at
     * full speed. Give this function an offset, or drop the `coerceIn` at its low end, and `phase =
     * 0` stops being the centre: the shake would start displaced rather than leaving from where the
     * element already is, and `phase = 1` would arrive somewhere other than where it left, which
     * reads as a cut rather than a settle.
     *
     * This survives the cycle count being dropped from the formula, because both ends are the centre
     * at any whole number of cycles. What holds the settles is the *ends*, not the frequency.
     */
    @Test
    fun `the phase is at the centre at both ends of the sweep`() {
        assertEquals(0, errorShakeOffsetPx(0f, AMPLITUDE_PX))
        assertEquals(0, errorShakeOffsetPx(1f, AMPLITUDE_PX))
    }

    /**
     * **Contract 2: the extremes are at a half cycle in, at the full amplitude and alternating.**
     *
     * A wave of [AionMotion.ERROR_SHAKE_CYCLES] cycles in one sweep reaches its extremes at
     * `(2k + 1) / (4 × cycles)` — the eighths 0.125, 0.375, 0.625 and 0.875 for two cycles — where
     * the offset is the amplitude itself, 24, and consecutive ones are exact negatives. That is the
     * trace a shake is made of: centre → right → centre → left → centre, twice over. At the quarters,
     * where one cycle per sweep puts them, a two-cycle wave is *at the centre* instead, so a test
     * pinning the quarters pins the opposite of an extreme.
     *
     * The phases are **derived from the cycle count rather than written out**, and that is the whole
     * point of the contract being separate from contract 3. `AionMotionTest` is what pins the count
     * to the ruling; here the positions the wave must reach are what is held, so a ruling that moved
     * the count would move this test's probes with it and leave contract 3 to fail alone. The
     * assertions are on the magnitude and on consecutive extremes being exact negatives, never on
     * which of them is positive, because a refactor may legitimately flip the sense of the wave — a
     * shake to the left first is still a shake, and pinning the sign would fail it.
     *
     * The production change it catches: anything that moves the extremes off a half cycle or off the
     * amplitude — a rectified wave (`abs`), an amplitude that is not the amplitude, or a frequency
     * that is not the count. A quarter-cycle offset reds here as it does on contract 1, where
     * `phase = 0` stops being the centre. A **half**-cycle offset is deliberately not one of them:
     * `sin(θ + π)` is the same wave negated, so it is the same shake mirrored — left first instead of
     * right first — and every contract here is green for it. That is the whole reason the assertions
     * are on magnitude and alternation and never on which extreme is positive.
     */
    @Test
    fun `the extremes are a half cycle in, at full amplitude and alternating`() {
        val extremes = extremePhases().map { errorShakeOffsetPx(it, AMPLITUDE_PX) }
        for (offset in extremes) {
            assertEquals("an extreme is the amplitude, not $offset", 24, abs(offset))
        }
        for (i in 1 until extremes.size) {
            assertEquals("extremes ${i - 1} and $i alternate", -extremes[i - 1], extremes[i])
        }
    }

    /**
     * **Contract 3: one sweep of the phase crosses the centre three times.**
     *
     * This is the contract that pins the cycle count, and it pins it by **counting**. A wave of N
     * cycles in one sweep crosses the centre at every half cycle, and the two ends of the sweep are
     * themselves crossings, so there are `2N − 1` *interior* ones: three for two cycles, and it
     * discriminates — one cycle gives 1, two gives 3, three gives 5. Both ends are the centre at
     * rest, which is ruling 1's point about the easing, so they are where the wave *is* rather than
     * where it goes through, and the count is over the samples strictly between them.
     *
     * The expected count is a literal and not `2 × ERROR_SHAKE_CYCLES − 1`, which is deliberate:
     * derived, it would be the same statement as `AionMotionTest`'s assertion that the count is two
     * and would agree with any wave, including a wrong one. Counting sign changes over the *joined*
     * sweeps of a `repeatable` is wrong in the other direction, and was measured before this form
     * replaced it: the phase restarts at 0 at each join, so the wave arrives at the centre from one
     * side and leaves it on the same, and the sign flip across the join was counted as a crossing
     * that never happened — 3 where 2 were expected, which is what sent the frequency into the
     * formula rather than the repetition.
     *
     * A zero crossing is counted as a sign change between two consecutive samples, and only between
     * two samples that are both off the centre: an exact zero is a phase the wave passed through, not
     * a sign, so it carries the sign on either side instead. 4,000 steps over two cycles leaves 1,000
     * samples per half cycle, which is why a crossing cannot fall between two samples of one sign.
     *
     * The production change it catches is the cycle-count factor in the phase formula. Dropping it
     * takes the sweep to one cycle and the count to 1; raising the count to three takes it to 5 and
     * leaves contract 2 green, because that test's probes move with the count.
     */
    @Test
    fun `one sweep of the phase crosses the centre three times, which is what two cycles leave`() {
        val steps = 4_000
        var crossings = 0
        var previous = 0
        for (step in 0..steps) {
            val sign = signOf(errorShakeOffsetPx(step / steps.toFloat(), AMPLITUDE_PX))
            if (sign != 0 && previous != 0 && sign != previous) crossings++
            if (sign != 0) previous = sign
        }
        assertEquals("two cycles inside one sweep leave three interior crossings", 3, crossings)
    }

    /**
     * **Contract 4: a phase outside the sweep is clamped, not extrapolated.**
     *
     * The composable can hand this function a value a hair outside the range mid-frame, and `sin`
     * extrapolates rather than saturating — a phase of 1.2 would put the element out at nearly the
     * full amplitude again, on the far side, after the shake had already finished. So the phase is
     * clamped, and this test says which of the two it is: clamped, to the nearest end, and both
     * ends are the centre, so an out-of-range phase reads as no offset at all.
     */
    @Test
    fun `a phase outside the unit range is clamped to the nearest end`() {
        assertEquals(0, errorShakeOffsetPx(-0.2f, AMPLITUDE_PX))
        assertEquals(0, errorShakeOffsetPx(1.2f, AMPLITUDE_PX))
    }

    /**
     * The composable animates the token itself, easing and all, **once for the whole shake**.
     *
     * **This is the assertion ruling 1 exists for.** `AionMotion.errorShake` already carried
     * `FastOutSlowInEasing` before this task, and the plan's version of this shake read the token's
     * `durationMillis` and built `tween(duration, easing = LinearEasing)` in its place — the same
     * failure one level deeper, since a component that reads a token's number and discards the rest
     * of it has not consumed the token at all. Nothing in a JVM test can see a composable compose,
     * so the spec the composable uses is a function and this is where it is pinned: on the duration,
     * on the easing, and on identity with the token itself.
     *
     * The break it catches is exactly that substitution, and it was measured rather than argued: a
     * rebuild of the spec leaves the duration assertion green — it read the token's own number —
     * and fails the easing and the identity.
     *
     * **The duration assertion is also what keeps the shake bounded.** A spec that loops carries no
     * duration to read at all: `infiniteRepeatable` returns an `InfiniteRepeatableSpec`, which has
     * no `durationMillis`, so the plan's endless shake cannot report a time and would fail here even
     * though it names the right token. What closes the door in the source is the return type —
     * `TweenSpec<Float>`, which neither `repeatable` nor `infiniteRepeatable` produces — so a loop
     * at that boundary does not compile.
     */
    @Test
    fun `the shake is driven by the token itself, easing included, once for the whole shake`() {
        val spec = errorShakeSpec()
        assertEquals("the token's own duration", 300, spec.durationMillis)
        assertSame("the token's own easing", FastOutSlowInEasing, spec.easing)
        assertSame("the token itself, not a spec rebuilt from it", AionMotion.errorShake, spec)
    }

    /** The phases a wave of [AionMotion.ERROR_SHAKE_CYCLES] cycles in one sweep peaks at. */
    private fun extremePhases(): List<Float> = (0 until AionMotion.ERROR_SHAKE_CYCLES * 2).map {
        (2 * it + 1) / (4f * AionMotion.ERROR_SHAKE_CYCLES)
    }

    private fun signOf(offsetPx: Int): Int = when {
        offsetPx > 0 -> 1
        offsetPx < 0 -> -1
        else -> 0
    }

    private companion object {
        /** 8dp at 3x, hand-derived from `ERROR_SHAKE_AMPLITUDE`. */
        const val AMPLITUDE_PX = 24f
    }
}
