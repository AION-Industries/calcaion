package com.aion.calculator.designsystem.token

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset

/**
 * Every animation the design system uses, as a token.
 *
 * Nothing in a component may name a duration or a spring literal. That rule is what makes the
 * 450ms ceiling checkable at all: with literals scattered through the components it is not a
 * property anyone can see, and `AionMotionTest` reads it straight off this table.
 *
 * It is *not* what makes reduced motion checkable. Per §6.3 that is decided by not animating, from
 * the flag `ThemeMode.kt` carries — not by picking a different token here — so nothing in this file
 * covers it and nothing here should pretend to.
 */
object AionMotion {

    /**
     * Going *down* on a press: 170ms, decelerating.
     *
     * §4.9 previously specified `spring(dampingRatio = 0f, stiffness = 1400f)` for this, and a fully
     * undamped spring overshoots by more than the 10–15% a light-weight control is allowed to; it was
     * also paired with a separate `tween(90)` for the brightness, so the scale and the colour were
     * running on two different curves and arrived at two different times. **One press, one curve, one
     * duration** fixes both, and the value is a decelerating 170ms because a press is an entrance
     * into the pressed state and an entrance should settle rather than arrive. 140ms was the first
     * value and the user asked for a longer one on sight; 170ms is still inside the 120–180ms band a
     * light-weight control is given, so the request was satisfiable without leaving it.
     */
    val pressTighten = tween<Float>(170, easing = FastOutSlowInEasing)

    /**
     * Letting *go*: 260ms, the same easing, and deliberately the slower of the pair.
     *
     * A release is a departure, but this is the one departure in the system that should not be
     * hurried: press feedback that snaps back faster than it went down reads as a rebound, while a
     * slower release reads as the surface settling. 260ms against 170ms is the whole asymmetry, and
     * it is why a press cannot be expressed as a single `animationSpec` — `animateFloatAsState` takes
     * one spec for both directions, so the two values have to be separate tokens to exist at all.
     */
    val pressRelease = tween<Float>(260, easing = FastOutSlowInEasing)

    /**
     * **Kept with no reader, and that is a decision this file records rather than one a reader should
     * have to infer.**
     *
     * This spring was the mode selector's sliding thumb and it is the only `spring<Float>` in the table
     * that no component animates: one-keypad Task 3 deleted `ModeSelector.kt`, and with it the only
     * call site. `TokenGallery` still prints it, so the table and `AionMotionTest`'s 450ms ceiling both
     * still read it, and **deleting it would change two test counts to remove one unused constant.**
     *
     * **The alternative was not obviously better.** Task 5's panel moves a `Dp` offset rather than a
     * `Float` fraction, so it wants a `tween<Offset>` or a `spring<Offset>` rather than this — **a
     * token that exists for a control that has not been designed yet is a guess about what the control
     * will want.** It stays because deleting a published token in the same commit that removes its only
     * reader makes the diff harder to read for no gain, and because `AionMotion` is the one place in the
     * module where an unused value is visible rather than buried: the token table prints it and the
     * ceiling test counts it.
     */
    val modeThumb = spring<Float>(dampingRatio = 0.8f, stiffness = 380f)
    val panelExpand = spring<Float>(dampingRatio = 0.85f, stiffness = 320f)
    val panelFade = tween<Float>(180, easing = FastOutSlowInEasing)

    /**
     * The `f(x)` panel arriving: **200ms, decelerating.** Design spec Ruling 4's own figure, and the
     * easing is [FastOutSlowInEasing] because Compose's own KDoc for it is "they speed up quickly and
     * slow down gradually, in order to emphasize the end of the transition" — which is what arriving
     * has to read as. A panel that crept in at a constant rate would arrive rather than appear, and the
     * difference between those two words is the whole of why an entrance is decelerated.
     *
     * **200 and 140 are a decision and not a pair of round numbers, and the asymmetry is the reason.**
     * An entrance runs about 40% longer than its exit because a user is looking at what appeared and
     * has no idea yet whether it is what they asked for; a departure is committed the moment it starts,
     * and holding it past that is holding a user on a screen they have left.
     *
     * **[panelExit] exists as a second token rather than as one spec read twice because an
     * `animateFloatAsState` takes a single `animationSpec` for both directions.** That is the same
     * constraint `pressTighten` and `pressRelease` exist under, and the panel is the third consumer of
     * it: `KeyGridPopup` drives an `Animatable` and hands `animateTo` a spec per direction, which is
     * what makes a decelerating entrance and an accelerating exit the same code path.
     */
    val panelEnter = tween<Float>(200, easing = FastOutSlowInEasing)

    /**
     * The `f(x)` panel leaving: **140ms, accelerating.** Compose names this one
     * [FastOutLinearInEasing], which reads like the opposite of what it is — the KDoc says "elements
     * **exiting** a screen use acceleration easing, where they **start at rest and end at peak
     * velocity**". Measured against its own midpoint it is at 0.325 where [panelEnter] is at 0.776, so
     * the pair cannot be swapped without a test noticing, and `AionMotionTest` holds both directions.
     *
     * **Acceleration and not merely "shorter", because the two do different work.** A decelerated exit
     * spends its last third creeping, so the panel is still visibly on screen when the user has already
     * started reading the keypad underneath; an accelerated one leaves at speed and is gone.
     */
    val panelExit = tween<Float>(140, easing = FastOutLinearInEasing)
    val resultEnter = tween<IntOffset>(200, easing = FastOutSlowInEasing)
    val resultExit = tween<IntOffset>(120, easing = FastOutSlowInEasing)
    val resultSize = spring<Float>(dampingRatio = 0.9f, stiffness = 250f)
    val sheet = spring<Float>(dampingRatio = 0.9f, stiffness = 300f)

    /**
     * The error shake: 300ms, decelerating then accelerating, and the **easing is load-bearing
     * rather than decorative**. The motion guidance asks for ease-in-out here for the reason it
     * gives — "ease-in-out for sharp stops, no overshoot, errors feel firm" — and the curve also
     * happens to be what makes the shake *settle*: it has a zero derivative at both ends, so a
     * shake driven by it begins from rest and returns to rest. Sampled against a linear phase the
     * same sine is at its **maximum** velocity at both ends, `sin(0) = sin(2π) = 0` while the
     * derivative is largest, so it would start at full speed and end at full speed — snapping to
     * zero while the element is still moving, which reads as a cut rather than a settle.
     *
     * 300ms rather than the 280ms this was declared with, per §7.3's ruling, which keeps the
     * duration in the token and the count in [ERROR_SHAKE_CYCLES] rather than dividing the one into
     * the other — a component that read `durationMillis / 3` would own a duration again. That 300ms is
     * the total for the shake rather than the length of one of its cycles.
     */
    val errorShake = tween<Float>(300, easing = FastOutSlowInEasing)

    /**
     * How many cycles are inside one run of [errorShake]: **two**, per §7.3's ruling.
     *
     * The token runs **once**, and its 300ms is the length of the whole shake — §7.3's own words
     * are "each cycle at 150ms, inside the conventional band, and total at 300ms" — so this is the
     * frequency the consumer applies to the phase rather than a repetition of the token. Reading it
     * the other way, two runs of the token, is 600ms for the shake the ruling puts at 300ms.
     *
     * It is a constant beside the token rather than arithmetic on the token's duration because a
     * cycle count is not a duration, and because the ruling is about the *pair*: §7.3 changed 280ms
     * over three cycles — 93ms an oscillation, which reads as a flicker — to 300ms over two. Nothing
     * derives this from [errorShake], and nothing should; a component that asked the token for its
     * duration and divided it would be reading a number it has no claim on. `ErrorShake.kt` is the
     * consumer, and it is the only one.
     */
    const val ERROR_SHAKE_CYCLES = 2

    /** The one-shot `=` pulse, at the 450ms ceiling exactly. It is the longest value the rule allows. */
    val equalsPulse = tween<Float>(450, easing = FastOutSlowInEasing)

    /**
     * The `⇄` swap **arriving**, 220ms, decelerating, and travelling **sideways**.
     *
     * ## Why a horizontal pair rather than [resultEnter] and [resultExit]
     *
     * **The two existing result tokens are `tween<IntOffset>` too, and reusing them would have made
     * "direction" mean the wrong thing.** `resultEnter`/`resultExit` belong to the calculator's result
     * line, which moves **vertically** — a new answer rises into the line from below. A swap is the
     * two heroes trading places, and the relationship it reverses is drawn **sideways**, one above the
     * other: the value that was on top travels off to the right and the one below arrives from the
     * left. **A viewer reads vertical travel as "something new arrived" and horizontal travel as
     * "these two changed places"**, which is exactly the distinction the swap needs to make and the one
     * a reused vertical token would erase.
     *
     * ## 220 and 140, and the asymmetry is the whole of it
     *
     * **The same 200/140 → 220/140 relationship [panelEnter]/[panelExit] established, and for the same
     * reason.** An entrance runs about 40% longer than its exit because the user is looking at what
     * appeared and has no idea yet whether it is what they asked for; a departure is committed the
     * moment it starts. **A swap's exit is the more committed of the two**, which is what puts the longer
     * figure on the arrival rather than the departure — the arriving hero is the one the user is
     * checking.
     *
     * **[swapEnter] is a decelerating curve and [swapExit] is an accelerating one, and a swapped pair
     * would read as two unrelated slides.** `panelExit`'s KDoc measures the pair and finds them at
     * opposite midpoints (0.776 against 0.325), so the two cannot be interchanged without a test
     * noticing; the same measurement applies here and the same test holds it.
     */
    val swapEnter = tween<IntOffset>(220, easing = FastOutSlowInEasing)

    /**
     * The `⇄` swap **leaving**, 140ms, accelerating. See [swapEnter] for why the pair is horizontal and
     * why the entrance carries the longer duration.
     *
     * **Accelerating rather than merely shorter, for [panelExit]'s reason and it is the same reason:**
     * a decelerated exit spends its last third creeping, so the outgoing hero is still crossing the
     * screen when the incoming one has begun to settle; an accelerated one leaves at speed and the
     * pair reads as one movement rather than two.
     */
    val swapExit = tween<IntOffset>(140, easing = FastOutLinearInEasing)

    /**
     * A unit **promoting** from the list to a hero, 180ms, decelerating.
     *
     * ## It animates the *label* and never the number, and that is the invariant rather than a detail
     *
     * **The converter's unit list updates on every keystroke — three to ten times a second — and
     * design spec §8.1 forbids animating any of it.** Two independent reasons, and the second is the
     * one that survives an argument: sixteen rows in motion at once is the whole screen shaking
     * (violating the one-third rule by a factor of sixteen), **and a rapid change can interrupt an
     * in-flight transition, so a value that only becomes correct when its animation ends is a value
     * that can be left wrong.**
     *
     * **This token exists for the one thing on the converter screen that is not a live value: which unit
     * a hero *names*.** Promoting `mile` to the target hero changes the identity beside the digits, not
     * the digits, so the name and symbol cross-fade and scale while the number is written straight to
     * state. **If the two were animated together the rule would be broken by a single exception, and
     * exceptions are where this kind of rule dies** — which is why the consumer is a component whose
     * animated subtree is the label and nothing else, and why `AionMotionTest` reads that source.
     *
     * **[unitPromote] is [panelFade]'s duration with a different job.** 180ms appears in this table
     * already, for the panel's fade, and reusing that figure is deliberate rather than a coincidence:
     * a cross-fade is a cross-fade, and a second number for the same perceptual event would be a second
     * answer to "how long does a fade take here". **What is new is the scale** — a fade alone does not
     * say *promoted*, and a scale alone does not say *changed*; together at one duration they say both
     * without the component owning a fourth number.
     */
    val unitPromote = tween<Float>(180, easing = FastOutSlowInEasing)

    /**
     * The delay between two neighbouring rows of the keypad's entrance cascade: **45ms**.
     *
     * Like [auroraDriftMillis] this is a plain millisecond figure rather than a spec, because what
     * a stagger step sizes is a *delay*, and no `AnimationSpec` carries one. The cascade it feeds is
     * [panelEnter] handed to each row of `KeyBlock` in turn, so the whole entrance lasts
     * `(rows − 1) × STAGGER_STEP_MILLIS + panelEnter` — 4 × 45 + 200 = **380ms** on the five-row
     * keypad, inside the 500ms budget the choreography rules give a whole stagger and far inside
     * this table's own 450ms ceiling once the step is counted as part of the entrance it delays.
     * `AionMotionTest` pins both the step and that sum, so raising either figure past the budget
     * fails rather than merely slowing the keys down.
     */
    const val STAGGER_STEP_MILLIS = 45

    /**
     * The aurora drift is a duration, not a spec, because it is used to size a linear
     * `infiniteRepeatable`, and a 40–60s cycle is imperceptible by design. Anything looping faster
     * than this is a defect, not a style.
     */
    val auroraDriftMillis = 50_000
}
