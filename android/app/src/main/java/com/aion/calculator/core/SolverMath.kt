package com.aion.calculator.core

import com.aion.calculator.core.engine.ENGINE_CONTEXT
import java.math.BigDecimal

/**
 * One point of an equation, asked of the expression. `null` means the expression refused there
 * (a pole, a domain error) — never zero, because a silent zero is a fake root.
 */
internal fun interface ScalarProbe {
    fun at(x: BigDecimal): BigDecimal?
}

/** One recorded iteration: the candidate [x] and the expression's value [fx] there. */
internal data class SolverStep(val index: Int, val x: BigDecimal, val fx: BigDecimal)

/** Which method produced an outcome. */
internal enum class SolverMethod { BISECTION, NEWTON, BRENT }

/** Why a run stopped without a root. */
internal enum class SolverRefusal { NO_SIGN_CHANGE, ZERO_DERIVATIVE, MAX_ITERATIONS, DOMAIN_ERROR }

/**
 * The result of one run. A [Converged] carries every candidate step taken; a [Refused] carries
 * the steps taken before the refusal, so the screen can show exactly how far it got. Endpoint
 * evaluations of the bracket guard are not steps — a step is a candidate the method chose.
 * [Refused.detail] for [SolverRefusal.NO_SIGN_CHANGE] is `"f(a)=…, f(b)=…"` in plain decimals.
 */
internal sealed interface SolverOutcome {
    data class Converged(
        val root: BigDecimal,
        val steps: List<SolverStep>,
        val method: SolverMethod,
    ) : SolverOutcome

    data class Refused(
        val kind: SolverRefusal,
        val steps: List<SolverStep>,
        val atX: BigDecimal?,
        val detail: String?,
    ) : SolverOutcome
}

/**
 * One-unknown root finding over a [ScalarProbe] (Phase 5, spec §4): bisection, Newton and Brent,
 * each recording its iterations. The steps are the product — a run that does not converge lists
 * what it tried and refuses, rather than returning a plausible number (Roadmap §6).
 *
 * Convergence is `|f(x)| ≤ tolerance` or a bracket width of at most `tolerance`. Every run is
 * capped at [MAX_ITERATIONS] candidate steps; past it the outcome is a refusal, never a hang.
 * All divisions go through [ENGINE_CONTEXT], the engine's one rounding policy.
 */
internal object SolverMath {

    const val MAX_ITERATIONS = 200

    val DEFAULT_TOLERANCE: BigDecimal = BigDecimal("1e-12")

    fun bisect(
        f: ScalarProbe,
        a: BigDecimal,
        b: BigDecimal,
        tolerance: BigDecimal = DEFAULT_TOLERANCE,
    ): SolverOutcome {
        val guard = bracketGuard(f, a, b)
        if (guard is GuardOutcome) return guard.outcome
        if (guard is EndpointRoot) {
            val root = if (guard.atA) a else b
            return SolverOutcome.Converged(
                root,
                listOf(SolverStep(0, root, BigDecimal.ZERO)),
                SolverMethod.BISECTION,
            )
        }
        val (fa0, _) = guard as BracketValues

        val steps = mutableListOf<SolverStep>()
        var lo = a
        var hi = b
        var flo = fa0
        while (steps.size < MAX_ITERATIONS) {
            val mid = lo.add(hi).divide(BigDecimal(2), ENGINE_CONTEXT)
            val fmid = f.at(mid)
                ?: return SolverOutcome.Refused(SolverRefusal.DOMAIN_ERROR, steps.toList(), mid, null)
            steps += SolverStep(steps.size, mid, fmid)
            if (fmid.abs().compareTo(tolerance) <= 0) {
                return SolverOutcome.Converged(mid, steps.toList(), SolverMethod.BISECTION)
            }
            if (flo.signum() == fmid.signum()) {
                lo = mid
                flo = fmid
            } else {
                hi = mid
            }
            if (hi.subtract(lo).abs().compareTo(tolerance) <= 0) {
                return SolverOutcome.Converged(mid, steps.toList(), SolverMethod.BISECTION)
            }
        }
        return SolverOutcome.Refused(
            SolverRefusal.MAX_ITERATIONS, steps.toList(), steps.lastOrNull()?.x, null,
        )
    }

    fun newton(
        f: ScalarProbe,
        x0: BigDecimal,
        tolerance: BigDecimal = DEFAULT_TOLERANCE,
    ): SolverOutcome {
        val steps = mutableListOf<SolverStep>()
        var x = x0
        var fx = f.at(x)
            ?: return SolverOutcome.Refused(SolverRefusal.DOMAIN_ERROR, steps.toList(), x, null)
        steps += SolverStep(0, x, fx)
        if (fx.abs().compareTo(tolerance) <= 0) {
            return SolverOutcome.Converged(x, steps.toList(), SolverMethod.NEWTON)
        }
        while (steps.size < MAX_ITERATIONS) {
            val h = derivativeStep(x)
            val fp = f.at(x.add(h))
                ?: return SolverOutcome.Refused(SolverRefusal.DOMAIN_ERROR, steps.toList(), x, null)
            val fm = f.at(x.subtract(h))
                ?: return SolverOutcome.Refused(SolverRefusal.DOMAIN_ERROR, steps.toList(), x, null)
            val derivative = fp.subtract(fm).divide(h.multiply(BigDecimal(2)), ENGINE_CONTEXT)
            if (derivative.compareTo(BigDecimal.ZERO) == 0) {
                return SolverOutcome.Refused(
                    SolverRefusal.ZERO_DERIVATIVE, steps.toList(), x, null,
                )
            }
            val next = x.subtract(fx.divide(derivative, ENGINE_CONTEXT))
            val fnext = f.at(next)
                ?: return SolverOutcome.Refused(SolverRefusal.DOMAIN_ERROR, steps.toList(), next, null)
            steps += SolverStep(steps.size, next, fnext)
            if (fnext.abs().compareTo(tolerance) <= 0) {
                return SolverOutcome.Converged(next, steps.toList(), SolverMethod.NEWTON)
            }
            x = next
            fx = fnext
        }
        return SolverOutcome.Refused(
            SolverRefusal.MAX_ITERATIONS, steps.toList(), steps.lastOrNull()?.x, null,
        )
    }

    fun brent(
        f: ScalarProbe,
        a0: BigDecimal,
        b0: BigDecimal,
        tolerance: BigDecimal = DEFAULT_TOLERANCE,
    ): SolverOutcome {
        val guard = bracketGuard(f, a0, b0)
        if (guard is GuardOutcome) return guard.outcome
        if (guard is EndpointRoot) {
            val root = if (guard.atA) a0 else b0
            return SolverOutcome.Converged(
                root,
                listOf(SolverStep(0, root, BigDecimal.ZERO)),
                SolverMethod.BRENT,
            )
        }
        val (fa0, fb0) = guard as BracketValues

        var a = a0
        var b = b0
        var fa = fa0
        var fb = fb0
        if (fa.abs().compareTo(fb.abs()) < 0) {
            val tx = a; a = b; b = tx
            val tf = fa; fa = fb; fb = tf
        }
        var c = a
        var fc = fa
        var d = BigDecimal.ZERO
        var mflag = true
        val steps = mutableListOf<SolverStep>()

        while (steps.size < MAX_ITERATIONS) {
            if (b.subtract(a).abs().compareTo(tolerance) <= 0) {
                return SolverOutcome.Converged(b, steps.toList(), SolverMethod.BRENT)
            }
            var s: BigDecimal
            if (fa.compareTo(fc) != 0 && fb.compareTo(fc) != 0) {
                // Inverse quadratic interpolation through (a,fa), (b,fb), (c,fc).
                s = a.multiply(fb).multiply(fc)
                    .divide(fa.subtract(fb).multiply(fa.subtract(fc)), ENGINE_CONTEXT)
                    .add(
                        b.multiply(fa).multiply(fc).divide(
                            fb.subtract(fa).multiply(fb.subtract(fc)), ENGINE_CONTEXT,
                        ),
                    )
                    .add(
                        c.multiply(fa).multiply(fb).divide(
                            fc.subtract(fa).multiply(fc.subtract(fb)), ENGINE_CONTEXT,
                        ),
                    )
            } else {
                s = b.subtract(
                    fb.multiply(b.subtract(a)).divide(fb.subtract(fa), ENGINE_CONTEXT),
                )
            }
            val quarter = a.multiply(BigDecimal(3)).add(b).divide(BigDecimal(4), ENGINE_CONTEXT)
            val loBound = minOf(quarter, b)
            val hiBound = maxOf(quarter, b)
            val useBisect = s.compareTo(loBound) < 0 || s.compareTo(hiBound) > 0 ||
                (mflag && s.subtract(b).abs().compareTo(b.subtract(c).abs().divide(BigDecimal(2), ENGINE_CONTEXT)) >= 0) ||
                (!mflag && s.subtract(b).abs().compareTo(c.subtract(d).abs().divide(BigDecimal(2), ENGINE_CONTEXT)) >= 0) ||
                (mflag && b.subtract(c).abs().compareTo(tolerance) <= 0) ||
                (!mflag && c.subtract(d).abs().compareTo(tolerance) <= 0)
            if (useBisect) {
                s = a.add(b).divide(BigDecimal(2), ENGINE_CONTEXT)
                mflag = true
            } else {
                mflag = false
            }
            val fs = f.at(s)
                ?: return SolverOutcome.Refused(SolverRefusal.DOMAIN_ERROR, steps.toList(), s, null)
            steps += SolverStep(steps.size, s, fs)
            if (fs.abs().compareTo(tolerance) <= 0) {
                return SolverOutcome.Converged(s, steps.toList(), SolverMethod.BRENT)
            }
            d = c
            c = b
            fc = fb
            if (fa.multiply(fs).signum() < 0) {
                b = s
                fb = fs
            } else {
                a = s
                fa = fs
            }
            if (fa.abs().compareTo(fb.abs()) < 0) {
                val tx = a; a = b; b = tx
                val tf = fa; fa = fb; fb = tf
            }
        }
        return SolverOutcome.Refused(
            SolverRefusal.MAX_ITERATIONS, steps.toList(), steps.lastOrNull()?.x, null,
        )
    }

    /**
     * The central-difference step `1e-6 · max(1, |x|)`. CalculusMath exposes the same rule
     * (Task 3 of the Phase 5 plan); the two copies must not drift apart.
     */
    internal fun derivativeStep(x: BigDecimal): BigDecimal =
        BigDecimal("0.000001").multiply(maxOf(BigDecimal.ONE, x.abs()))

    // -- Bracket guard -------------------------------------------------------

    private sealed interface GuardResult
    private data class BracketValues(val fa: BigDecimal, val fb: BigDecimal) : GuardResult
    private data class GuardOutcome(val outcome: SolverOutcome) : GuardResult
    private data class EndpointRoot(val atA: Boolean) : GuardResult

    /**
     * Evaluates both ends. Returns the values, an early [SolverOutcome.Refused] (domain error or
     * no sign change), or [EndpointRoot] when an endpoint is already an exact root — the caller
     * then converges there in one step, under its own method name.
     */
    private fun bracketGuard(f: ScalarProbe, a: BigDecimal, b: BigDecimal): GuardResult {
        val fa = f.at(a)
            ?: return GuardOutcome(
                SolverOutcome.Refused(SolverRefusal.DOMAIN_ERROR, emptyList(), a, null),
            )
        val fb = f.at(b)
            ?: return GuardOutcome(
                SolverOutcome.Refused(SolverRefusal.DOMAIN_ERROR, emptyList(), b, null),
            )
        if (fa.compareTo(BigDecimal.ZERO) == 0) return EndpointRoot(atA = true)
        if (fb.compareTo(BigDecimal.ZERO) == 0) return EndpointRoot(atA = false)
        if (fa.signum() == fb.signum()) {
            return GuardOutcome(
                SolverOutcome.Refused(
                    SolverRefusal.NO_SIGN_CHANGE,
                    emptyList(),
                    null,
                    "f(${plain(a)})=${plain(fa)}, f(${plain(b)})=${plain(fb)}",
                ),
            )
        }
        return BracketValues(fa, fb)
    }

    private fun plain(v: BigDecimal): String = v.stripTrailingZeros().toPlainString()
}
