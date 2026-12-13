package com.aion.calculator.di

import androidx.compose.runtime.staticCompositionLocalOf
import com.aion.calculator.core.CalculatorCore
import com.aion.calculator.core.ConvertCore
import com.aion.calculator.core.engine.EvalContext

/**
 * The object graph, which is one object.
 *
 * **It exists so that "the app's lifetime" has a name and a place.** There is nothing to configure and
 * nothing to inject at runtime, so a framework would be all cost and no benefit; what Part A needed was a
 * single decision — *one [CalculatorCore] for as long as the process lives* — written down where the
 * next reader will find it. Room and DataStore arrive in Parts B and C and are the first things that
 * would make this more than one field.
 *
 * ## Two cores since Phase 2, and the reason is a second-writer argument rather than a second tool
 *
 **[convertCore] was added with the converter and it is the second field in this class.** The temptation was
 * to give the converter the calculator's context, **because conversion does not use one** — and that is
 * exactly the "a seam that looks wired and carries nothing" shape `CalculatorCore`'s own KDoc refuses. **A
 * shared [EvalContext] has one writer today (`CalculatorCore.evaluate`) and the promise that keeps it honest
 * is that nothing else can reach it; a converter sharing it would be a second writer nobody could see.**
 *
 * **Built on first use rather than in a constructor chain**, so nothing here can be half-built: a
 * container either exists completely or does not exist at all.
 *
 * **[com.aion.calculator.MainActivity] provides it, and the eager access in
 * [AionApplication.onCreate] is what it reads.** `MainActivity` casts `application` to
 * `AionApplication` and hands the container to [LocalAppContainer] inside its `setContent`, which is
 * the only wiring there is — a framework builds the `Application` before any Kotlin here runs — and
 * `CalculatorScreen` reads the local rather than being handed the object. **So the lifetime decision
 * this class exists to record is now being paid for:** the graph is built once per process, at the
 * point the process's lifetime is decided, and the screen does not get to outlive it.
 */
internal class AppContainer {

    /**
     * **One core for the whole app, and the sharing is the point rather than an accident.**
     *
     * `CalculatorCore` holds the one [com.aion.calculator.core.engine.Engine] whose `parseSafely` resets
     * its own token cursor *because* the live preview reuses one instance across keystrokes, so building
     * a core per screen would throw that guarantee away for no gain — and the engine is the expensive part.
     *
     * **The cost of one core for the app is a second source of truth for the angle unit, and the rule
     * that keeps it honest lives in `CalculatorCore.evaluate`.** `EvalContext.angleMode` is a mutable
     * field and this core owns it for the process, while [com.aion.calculator.core.CalculatorUiState]
     * carries its own `angleMode` — two holders of one value. `evaluate` writes the context from the
     * state immediately before every call, so a restored state saying `RADIANS` is re-asserted on a core
     * whose context still says `DEGREES`, and the first preview after a restore is in the right unit.
     *
     * **So never read the angle mode from the context; read it from the state.** The context is right
     * there and it is the more convenient thing to reach for, which is why this is written where the
     * context is handed out rather than only where the state is defined.
     *
     * **And that is why this class deliberately does not hold on to the context it built.** A
     * `val context: EvalContext` here, exported for convenience, would be a *second* holder of a value the
     * state also carries — and then the rule above would be documentation rather than structure, because
     * a context nobody can reach is a context nobody can read the unit off. **The guarantee that the
     * state's `angleMode` and the engine's context cannot disagree is structural today only because
     * `CalculatorCore.engine` is private and this class drops the context on the floor** — every writer is
     * `CalculatorCore.evaluate` and every reader is inside the `engine.evaluate` that it has just been
     * called for. Add a getter for convenience and both halves become documentation.
     *
     * **A fresh container starts in degrees, deliberately.** The unit is restored from saved state
     * rather than remembered here, so a new process begins with the engine's own default and is put
     * right by the first evaluation — there is nothing to synchronise and nothing that can be stale.
     */
    val core: CalculatorCore = CalculatorCore(EvalContext())

    /**
     * One [ConvertCore] for the whole app, **and it gets a context of its own rather than sharing the
     * calculator's.**
     *
     * **Two contexts and not one, because sharing would be the two-tiers-disagreeing shape this class's
     * KDoc exists to prevent.** `EvalContext.angleMode` is a mutable field with one writer, and
     * `CalculatorCore.evaluate` writes it from the calculator's state on every call — **so a converter that
     * shared that context would be writing a unit it has no opinion about, or being read a unit the
     * calculator set.** Conversion never reads the context at all (`ConvertCore`'s KDoc says so), **and the
     * cheapest way to make that structural rather than documentary is for the converter never to be handed
     * the same object.**
     *
     * **A second `EvalContext` costs one object with no function table** — the expensive part of `Engine` is
     * the engine, and each core builds its own — **so this is a genuinely free second context and the only
     * alternative is a shared one whose two writers could not be seen apart.**
     */
    val convertCore: ConvertCore = ConvertCore(EvalContext())

    /**
     * One [com.aion.calculator.core.GeometryCore] for the whole app, **with a context of its own for
     * the same reason the converter has one**: `bind` writes names the geometry table owns, and a
     * shared context would let a geometry shape's `a` collide with whatever a future caller binds.
     * **The cheapest way to make that structural is a third context**, which costs one object with
     * no function table — the same free second-object argument the converter's entry records.
     */
    val geometryCore: com.aion.calculator.core.GeometryCore =
        com.aion.calculator.core.GeometryCore(EvalContext())

    /**
     * One [com.aion.calculator.core.NumberTheoryCore] for the whole app, **with a context of its
     * own for the same reason the converter and geometry have theirs**: this core binds `a` and
     * `b` to evaluate gcd/lcm through the engine, and a bound `a` arriving in the calculator's
     * context would read as a variable the user defined. **The cheapest way to make that
     * structural is a fourth context**, which costs one object with no function table — the same
     * free second-object argument the converter's entry records. (Phase 4, third named core.)
     */
    val numberTheoryCore: com.aion.calculator.core.NumberTheoryCore =
        com.aion.calculator.core.NumberTheoryCore(EvalContext())

    /**
     * One [com.aion.calculator.core.SolverCore] for the whole app, **with a context of its own for
     * the same reason the converter and number theory have theirs**: this core binds `x` to
     * evaluate the typed equation, and a bound `x` arriving in the calculator's context would
     * shadow the user's own variable `x`. **The cheapest way to make that structural is a fifth
     * context**, which costs one object with no function table — the same free second-object
     * argument the converter's entry records. (Phase 5, fourth named core.)
     */
    val solverCore: com.aion.calculator.core.SolverCore =
        com.aion.calculator.core.SolverCore(EvalContext())

    /**
     * One [com.aion.calculator.core.CalculusCore] for the whole app, **with a context of its own
     * for the same reason the solver has one**: this core binds `x` at every probe point, and a
     * bound `x` arriving in the calculator's (or the solver's) context would shadow the user's
     * own variable `x`. **The cheapest way to make that structural is a sixth context**, which
     * costs one object with no function table — the same free second-object argument the
     * converter's entry records. (Phase 5, fifth named core. [com.aion.calculator.core.FinancialCore]
     * needs none: it is a stateless object over `BigDecimal` text and reaches no engine.)
     */
    val calculusCore: com.aion.calculator.core.CalculusCore =
        com.aion.calculator.core.CalculusCore(EvalContext())

    /**
     * One [com.aion.calculator.core.GraphingCore] for the whole app, **with a context of its
     * own for the same reason the calculus has one**: this core binds `x` at every sample, and
     * a bound `x` arriving in the calculator's (or the solver's) context would shadow the
     * user's own variable `x`. **The cheapest way to make that structural is a seventh
     * context**, which costs one object with no function table — the same free second-object
     * argument the converter's entry records. (Phase 5, sixth named core.)
     */
    val graphingCore: com.aion.calculator.core.GraphingCore =
        com.aion.calculator.core.GraphingCore(EvalContext())
}

/**
 * The container, for a composition that has not been handed one.
 *
 * **`staticCompositionLocalOf` rather than `compositionLocalOf`, because the value never changes.** A
 * container is built once per process, so there is nothing for a composition to be invalidated *by*,
 * and the static form does not track reads. Read by `CalculatorScreen`, from inside `MainActivity`'s
 * `CompositionLocalProvider`.
 *
 * **The default throws rather than handing out a fake.** A missing container is a wiring mistake that
 * would otherwise surface as a fresh calculator losing the user's work, and a message naming the
 * omission is worth more than an empty-looking object that behaves plausibly.
 */
internal val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("No AppContainer here: AionApplication must provide one before any screen is composed.")
}
