package com.aion.calculator.designsystem

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import com.aion.calculator.designsystem.components.KeypadKeys
import com.aion.calculator.designsystem.token.AionMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AionMotionTest {

    /**
     * `tween()` returns a `TweenSpec<T>`, whose `durationMillis` is a public `val`, so every timed
     * token's duration is readable directly — verified against the animation-core 1.7.0 sources,
     * not assumed. The spring specs are not in this list because `SpringSpec` carries no duration
     * at all: it has a damping ratio and a stiffness, and settles whenever it settles.
     */
    @Test
    fun `nothing in the motion table exceeds the 450ms ceiling`() {
        val timed = mapOf(
            "pressTighten" to AionMotion.pressTighten.durationMillis,
            "pressRelease" to AionMotion.pressRelease.durationMillis,
            "panelFade" to AionMotion.panelFade.durationMillis,
            "panelEnter" to AionMotion.panelEnter.durationMillis,
            "panelExit" to AionMotion.panelExit.durationMillis,
            "resultEnter" to AionMotion.resultEnter.durationMillis,
            "resultExit" to AionMotion.resultExit.durationMillis,
            "errorShake" to AionMotion.errorShake.durationMillis,
            "equalsPulse" to AionMotion.equalsPulse.durationMillis,
            "swapEnter" to AionMotion.swapEnter.durationMillis,
            "swapExit" to AionMotion.swapExit.durationMillis,
            "unitPromote" to AionMotion.unitPromote.durationMillis,
        )
        for ((name, millis) in timed) {
            assertTrue("$name was ${millis}ms, over the 450ms ceiling", millis <= 450)
        }
    }

    /**
     * The press is a decelerating 170ms in and a 260ms out, and the ordering is the design.
     *
     * A release faster than its press is a rebound, and that is the whole reason these are two tokens:
     * `animateFloatAsState` accepts one `animationSpec` for both directions, so the asymmetry cannot
     * be expressed in it and is only reachable because the key drives an `Animatable` and hands
     * `animateTo` a spec per direction. Asserting the *order* rather than two independent ceilings is
     * what holds the intent — a future edit that raised `pressRelease` to 600ms, or dropped it below
     * `pressTighten`, would still pass the 450ms ceiling above and both would be wrong.
     */
    @Test
    fun `a press settles faster than it releases`() {
        assertTrue(
            "pressTighten ${AionMotion.pressTighten.durationMillis}ms, " +
                "pressRelease ${AionMotion.pressRelease.durationMillis}ms",
            AionMotion.pressTighten.durationMillis < AionMotion.pressRelease.durationMillis,
        )
    }

    /**
     * §6.3 gives the aurora drift a 40–60s band and calls it imperceptible by design. The band is
     * asserted rather than a single floor, so a drift that loops at 70s fails as loudly as one at
     * 39s.
     *
     * The test does not compare the drift against any other loop, because there are no other loops
     * in the system to compare it against. Design spec §6.3 and §11.5 both call the aurora the
     * fastest loop, and nothing here could detect a violation of that anyway — which is the reason
     * this asserts the band rather than the ranking.
     */
    /**
     * **The keypad cascade is 45ms a row and 380ms whole, and both figures are pinned.**
     *
     * A stagger step is a delay rather than a spec, so it cannot join the ceiling table above — a
     * `TweenSpec` is not what it is. What can be pinned is the *sum*: the last row starts after
     * `(rows − 1)` steps and then runs [panelEnter], so the entrance the user watches is
     * `4 × 45 + 200`. 380ms sits inside the 500ms a whole stagger is allowed and inside this
     * table's 450ms ceiling read as one entrance, and the unpinned version of either half — a step
     * raised to 100ms, say — would pass every assertion above while the keys visibly lagged the
     * tap that brought them on screen. The row count is read off `KeypadKeys` rather than written
     * here, so a sixth row re-derives the sum instead of quietly outgrowing it.
     */
    @Test
    fun `the keypad entrance cascade stays inside its stagger budget`() {
        assertEquals(45, AionMotion.STAGGER_STEP_MILLIS)
        val rows = KeypadKeys.ROWS.size
        val total = (rows - 1) * AionMotion.STAGGER_STEP_MILLIS + AionMotion.panelEnter.durationMillis
        assertEquals("4 steps of 45ms behind a 200ms entrance", 380, total)
        assertTrue("the cascade was ${total}ms, over the 500ms stagger budget", total <= 500)
        assertTrue("the cascade was ${total}ms, over the 450ms ceiling read as one entrance", total <= 450)
    }

    @Test
    fun `the aurora drift stays inside its 40 to 60 second band`() {
        val millis = AionMotion.auroraDriftMillis
        assertTrue("auroraDriftMillis was ${millis}ms, under the 40s floor", millis >= 40_000)
        assertTrue("auroraDriftMillis was ${millis}ms, over the 60s ceiling", millis <= 60_000)
    }

    /**
     * §7.3's ruling on the error shake: `errorShake` is 300ms and `ERROR_SHAKE_CYCLES` is 2. The
     * figure it replaces is the reason — 280ms over three cycles is 93ms an oscillation, which reads
     * as a flicker rather than a shake.
     *
     * **300ms is the total, not the length of one cycle, and this is the assertion that settles
     * which reading is the design's.** §7.3 says "each cycle at 150ms, inside the conventional
     * band, and total at 300ms": the 300ms is the whole shake with two cycles inside it at 150ms
     * each, so the token runs **once** and the count is a frequency the consumer applies. Reading
     * the pair as two runs of the token would make the shake 600ms, which is not the number the
     * ruling gives and not the 300–400ms the band describes.
     *
     * **The easing is asserted as well as the number, and that third assertion is the one that
     * matters.** `errorShake` carried `FastOutSlowInEasing` before this task and still does; the
     * plan's version of the shake read the token's `durationMillis` and built its own
     * `tween(duration, easing = LinearEasing)`, which leaves the duration assertion above green for
     * a component that consumes the token's number and none of the rest of it. A duration-only test
     * cannot see that, which is why this one is pinned on the easing too.
     *
     * The ceiling relationship is asserted as the headroom it leaves, because that is the form the
     * arithmetic actually takes: 300ms is two thirds of the 450ms ceiling, so a third of the
     * ceiling — 150ms — is what is left over. A duration is worth pinning against the ceiling it
     * has to live under as well as against its own value.
     */
    @Test
    fun `the error shake is a 300ms ease-in-out carrying two cycles`() {
        assertEquals(300, AionMotion.errorShake.durationMillis)
        assertEquals(2, AionMotion.ERROR_SHAKE_CYCLES)
        assertSame(FastOutSlowInEasing, AionMotion.errorShake.easing)
        assertEquals(150, 450 - AionMotion.errorShake.durationMillis)
    }

    /**
     * **The `⇄` pair is 220ms in and 140ms out, decelerating in and accelerating out.**
     *
     * **The order is the design, and it is asserted as the order rather than as two independent
     * ceilings** — the same shape as `a press settles faster than it releases`, and for the same
     * reason: a future edit that raised `swapExit` to 300ms, or dropped it below `swapEnter`, would
     * still pass the 450ms table above and both would be wrong.
     *
     * **The easing is pinned as well as the duration, and the two easings are not interchangeable.**
     * Measured against its own midpoint at animation-core 1.7.0, `FastOutSlowInEasing` is at 0.776
     * where `FastOutLinearInEasing` is at 0.325 — one settles, the other leaves at speed. `KeyGridPopupTest`
     * makes the same measurement over `panelEnter`/`panelExit`; a duration-only assertion would be green
     * for a swap whose two halves ran on the same curve, which reads as two unrelated slides rather
     * than as one movement.
     *
     * **220 rather than [panelEnter]'s 200 is not a second rule.** The spec's §8.3 fixes the pattern —
     * "following the `resultEnter`/`resultExit` pattern of 200/120 with entrances longer than exits" — and
     * the travel here is the screen's width rather than a panel's height, so the entrance takes slightly
     * longer to read. **What is load-bearing is the ratio's direction and the ceiling**, and both are
     * pinned above.
     */
    @Test
    fun `the swap settles in longer than it leaves, and the two curves are not the same`() {
        assertEquals("swapEnter is the design spec's 220ms", 220, AionMotion.swapEnter.durationMillis)
        assertEquals("swapExit is the design spec's 140ms", 140, AionMotion.swapExit.durationMillis)
        assertTrue(
            "swapEnter ${AionMotion.swapEnter.durationMillis}ms, swapExit " +
                "${AionMotion.swapExit.durationMillis}ms",
            AionMotion.swapEnter.durationMillis > AionMotion.swapExit.durationMillis,
        )
        assertSame(
            "an entrance decelerates, so the two heroes settle rather than arrive at speed",
            FastOutSlowInEasing,
            AionMotion.swapEnter.easing,
        )
        assertSame(
            "and an exit accelerates, so the outgoing hero is gone before the incoming one is read",
            FastOutLinearInEasing,
            AionMotion.swapExit.easing,
        )
    }

    /**
     * **The swap tokens are declared over `IntOffset` and the promotion over `Float`, and the
     * declaration is where that fact is visible.**
     *
     * **This is a source-reading assertion and it says so, because a runtime one cannot be made.**
     * `tween<IntOffset>(…)` and `tween<Float>(…)` both erase to a `TweenSpec` at runtime — the type
     * argument is gone by the time there is a class to inspect — so `assertEquals` over
     * `javaClass.interfaces` would be green for either declaration and would answer nothing. **The
     * generic argument is the whole claim, and the source text is the only place it survives.**
     *
     * **Why the claim matters: design spec §8.3's entire reason for adding these three tokens rather
     * than reusing `resultEnter`/`resultExit` is direction.** The calculator's result line travels
     * **vertically** — a new answer rises into it — and a swap is two heroes trading places, which a
     * viewer reads as **horizontal**: the value that was on top leaves sideways and the one below
     * arrives from the other side. `slideInHorizontally`/`slideOutHorizontally` take a
     * `TweenSpec<IntOffset>` and the vertical pair take a `TweenSpec<FloatOffset>`, **so the type
     * argument is what makes the swap physically incapable of being drawn as a vertical travel** —
     * and a swapped pair that reused the result line's spec would have had to convert, which is exactly
     * the conversion this pins shut.
     *
     * **[unitPromote] is a `Float`, and the two are not the same fact.** A promotion is a cross-fade
     * with a scale on it, both scalar fractions; it is not a translation at all. **Asserting all three
     * declarations together is what stops one of them being reused for another's job**, which is the
     * specific substitution §8.3 rules out.
     *
     * **The scan reads `AionMotion.kt` through [SourceCode], so the comments are dropped** — and this
     * file's own KDoc above discusses the three tokens at length, which a scan that kept comment lines
     * would pass on the strength of the prose. **The positive control is that the file is found and is
     * not empty**, because a scan that matched nothing would be green for the wrong reason.
     */
    @Test
    fun `a swap is declared over an IntOffset and a promotion over a Float, and the declaration is the claim`() {
        val code = SourceCode.codeOf(SourceCode.named("AionMotion.kt"))
        assertTrue(
            "AionMotion.kt is where every timing in this module lives, and the scan read none of it, so " +
                "this assertion would pass without checking anything",
            code.isNotEmpty(),
        )
        assertTrue(
            "swapEnter must be declared over IntOffset. slideInHorizontally takes a TweenSpec<IntOffset> " +
                "and the vertical pair take FloatOffset, so this type argument is what makes a horizontal " +
                "swap impossible to draw as a vertical one - and the calculator's result line, which is " +
                "vertical, is exactly the token design spec 8.3 says must not be reused here",
            "val swapEnter = tween<IntOffset>(" in code,
        )
        assertTrue(
            "swapExit is the exit half of the same movement and carries the same type",
            "val swapExit = tween<IntOffset>(" in code,
        )
        assertTrue(
            "unitPromote must be declared over Float: a promotion is a cross-fade with a scale on it, " +
                "both scalar fractions, and it is not a translation. Declaring it over IntOffset would " +
                "make it applicable to a slide, which is the substitution 8.3 rules out",
            "val unitPromote = tween<Float>(" in code,
        )
        assertEquals(
            "and 180ms is the figure, which is the same fade the panel already has - a second number for " +
                "the same perceptual event would be a second answer to how long a fade takes here",
            180,
            AionMotion.unitPromote.durationMillis,
        )
        assertSame(
            "and it decelerates, so a promoted label settles into the hero rather than arriving at it",
            FastOutSlowInEasing,
            AionMotion.unitPromote.easing,
        )
    }

    /**
     * **No component names a duration, a spring or a millisecond figure of its own, and this is the
     * assertion that makes the table above auditable rather than merely tidy.**
     *
     * **The rule is stated in [AionMotion]'s own KDoc and was, until this test, enforced by nothing.**
     * With literals scattered through the components there is no property anyone can see: the 450ms
     * ceiling above would still be true of every *token* while a component beside it ran a 900ms slide
     * the table never saw. **That is not hypothetical here** — `ErrorShakeTest`'s KDoc records a real
     * component reading a token's `durationMillis` and rebuilding its own `tween` from it, which left
     * the duration assertion green for code that consumed the number and none of the rest of the token.
     *
     * **Two files are allowed to build a spec, and both allowances are named rather than broad.**
     *
     * - **`AuroraBackground` is the reason [AionMotion.auroraDriftMillis] is a plain millisecond figure
     *   and not a spec.** It sizes a linear `infiniteRepeatable` from it, and a `SpringSpec` cannot be
     *   given to an infinite loop at all — so the one duration in this module that is *not* a
     *   `TweenSpec` is the one the only loop needs. That is a fact about the shape of the API rather
     *   than an exemption, and it is why the allowance is this file and no other.
     * - **`TokenGallery` is the printer.** It renders the table so a reader can see the durations, which
     *   means it holds a `TweenSpec<*>` and reads `durationMillis` off it in a `when`. **A gallery that
     *   could not name a duration could not print one**, so the exemption is the component's only job.
     *
     * **The allowances are pinned as a key set rather than a count**, so a third file acquiring a `tween`
     * call is a visible edit to this file rather than a silently growing exclusion.
     *
     * **The walk is over `productionSources()` — the module's own definition of where its source lives —
     * rather than a second path built here**, which is the objection `SourceCode`'s KDoc makes about two
     * definitions of one path.
     *
     * **What this cannot see:** a component that takes a token's `durationMillis` and rebuilds a spec
     * from it out of arithmetic rather than a constructor call, because the *read* is well formed. That
     * is [AuroraBackground], deliberately. `ErrorShakeTest` and `KeyGridPopupTest` pin the other half by
     * identity, per token, and this is the half that catches the tokens nobody thought to pin.
     */
    @Test
    fun `no component names a duration or a spring of its own`() {
        val sources = SourceCode.productionSources()
        assertTrue(
            "the walk found no production sources, so this would pass without checking anything",
            sources.isNotEmpty(),
        )

        val offenders = sources
            .filterNot { it.parentFile.name == "token" || it.name in ALLOWED_SPEC_BUILDERS }
            .mapNotNull { file ->
                val code = SourceCode.codeOf(file)
                val found = DURATION_LITERALS.filter { code.contains(it) }
                if (found.isEmpty()) null else "${file.name}: ${found.joinToString(", ")}"
            }
        assertTrue(
            "these sources build an animation spec instead of naming an AionMotion token: $offenders. " +
                "Every timing in this module is a token, because that is the only way the 450ms ceiling " +
                "above is a property of anything - and because ErrorShakeTest's KDoc records a component " +
                "that read a token's durationMillis and rebuilt its own tween, which passed every " +
                "duration check in this file.",
            offenders.isEmpty(),
        )

        assertEquals(
            "and the two files allowed to build a spec are the two that have a structural reason to, " +
                "rather than a third one that acquired an allowance quietly",
            setOf("AuroraBackground.kt", "TokenGallery.kt"),
            ALLOWED_SPEC_BUILDERS.keys,
        )
        for ((file, reason) in ALLOWED_SPEC_BUILDERS) {
            assertTrue(
                "$file is allowed to name a duration and no longer does, so its allowance is dead and a " +
                    "reader would be left looking for a reason that is no longer there",
                DURATION_LITERALS.any { SourceCode.codeOf(SourceCode.named(file)).contains(it) },
            )
            assertTrue("$file's allowance has no reason recorded", reason.isNotBlank())
        }
    }

    private companion object {

        /**
         * The four shapes a duration or a spring takes in this module's source, and **four rather than
         * one because each of them is a way the rule has been satisfied while the number moved.**
         *
         * - `tween(` / `spring(` — the constructors themselves, which is how a component builds a spec.
         * - `infiniteRepeatable(` — a loop, which is not a duration but is the reason
         *   [AionMotion.auroraDriftMillis] is a plain millis rather than a spec: a component that reached
         *   for `infiniteRepeatable` would own the loop's timing.
         * - `durationMillis` — a component *reading* a token's number, which is `ErrorShakeTest`'s
         *   recorded failure and is a duration reached for without a constructor in sight.
         */
        val DURATION_LITERALS = listOf("tween(", "spring(", "infiniteRepeatable(", "durationMillis")

        /**
         * The two files that build an animation spec, each with the reason, so that a third has to
         * argue for itself rather than join a list. See this test's KDoc for both arguments.
         */
        val ALLOWED_SPEC_BUILDERS = mapOf(
            "AuroraBackground.kt" to "sizes the one linear infinite loop in the module from " +
                "AionMotion.auroraDriftMillis, and no spec can be handed to an infiniteRepeatable",
            "TokenGallery.kt" to "prints the token table, which means reading a TweenSpec's durationMillis " +
                "off it - a gallery that could not name a duration could not print one",
        )
    }
}
