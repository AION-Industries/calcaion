# AION Calculator — Roadmap, Phases 2 to 7

What we intend to build, precisely, and what each phase must **not** contain.

**Status:** Phases 2–7 shipped. Phase 5 shipped 2026-12-11 (widget removed by the owner,
2026-12-11; 1007 tests green). Phase 6 (§6b: statistics and probability) shipped 2026-12-11
(1115 tests green: engine 318, designsystem 216, app 581); the owner narrowed the registered
Phase 6 on 2026-12-11 — statistics and probability ship as Phase 6, and the discrete-mathematics
tools move to Phase 7 (§6c). Phase 7 (§6c: discrete mathematics) shipped 2026-12-11
(1218 tests green: engine 318, designsystem 216, app 684). This file
states intent so a future session knows what "done" means without re-deriving it.

**Companion documents**
- Project status and how work is done: `README.md`
- Release process: `docs/RELEASING.md`

---

## 1. Why this document exists

Phase 1 was built to a design spec, so its decisions are traceable. Phases 2–5 were decided in
conversation and recorded in a one-line roadmap table. That is not enough to build against: it does
not say what is in scope, what is deliberately out, what contract each phase must honour, or which
defects from the old WinForms app must not be reintroduced.

This document closes that gap. **It is a scope contract, not a plan.** A plan is written per phase,
immediately before that phase's first task, once the toolchain and the code are fresh.

---

## 2. What is already built, and what every later phase inherits

Phase 1 is complete: **519 unit tests, zero failures**, across three modules.

| Module | Role |
|---|---|
| `:core:engine` | expression engine — pure Kotlin/JVM, no Android dependency |
| `:core:designsystem` | tokens, glass surfaces, key components, galleries |
| `:app` | the calculator screen, history, settings, navigation |

The contracts below are load-bearing. A phase that breaks one is a phase that rewrote the engine
instead of extending it.

### 2.1 The engine's public surface — closed, and it stays closed

```kotlin
Engine                        // evaluate(source): Result<Value>
fun Engine.bind(name, value)
Value                         // sealed — Scalar today, Matrix/Complex in Phase 3
ExpressionError               // six cases, each with English user-facing copy
Result<T>.errorOrNull()
NumberFormatter               // the ONLY number → display-string path
ENGINE_CONTEXT                // the ONLY MathContext; 15 significant digits
EvalContext, AngleMode
EngineInfo, engineName(), engineVersion()
```

Everything else is `internal` and stays that way: `Token`, `Expr`, `Tokenizer`, `Parser`,
`Ops`, `Functions`, `FunctionRegistry`, `CONSTANTS`, `DecimalMath`, `Double.toDecimal`,
`EngineException`.

The seal was proven by adding a `Parser` reference to `:app`, watching the build fail with
visibility errors, and removing it. **Note for the record:** `javap` cannot verify `internal` —
Kotlin emits `public` bytecode and enforces visibility through compiler metadata. Only a `:app`
compile proves it.

### 2.2 Contracts every later phase must honour

| # | Contract | Why it exists |
|---|---|---|
| C1 | `Engine.evaluate` never throws; failures are `ExpressionError` in a failed `Result` | the UI renders errors, it does not catch |
| C2 | `BigDecimal` is the canonical numeric type | `0.1 + 0.2` must not be `0.30000000000000004` |
| C3 | `ENGINE_CONTEXT` is the module's only `MathContext`, 15 significant digits | one rounding policy, so one answer per question |
| C4 | The tokenizer is the only text→number path and accepts only `.` as a decimal separator | the WinForms app parsed `"1.5"` as `15` under `de-DE` |
| C5 | `NumberFormatter` is the only number→string path | anything else bypasses grouping, precision and the scientific threshold |
| C6 | Postfix `%` is divide-by-100, so `200 + 10%` is `200.1` | every phone calculator does the other thing; documented so nobody "fixes" it |
| C7 | `2e3` is `2000`; the `e` constant needs `e` alone or `2*e*3` | resolved in the spec, tested in the golden table |
| C8 | Non-finite is an error state, never a displayed `∞` | `BigDecimal` cannot hold one |
| C9 | `:core:engine` and `:core:app` core stay free of Android and coroutines | enforced by `CorePurityTest`, which byte-scans compiled classes *and* verifies its own scanner finds a real reference |
| C10 | Dependencies point inward: `:app` → `:core:designsystem` → `:core:engine` | the engine must stay testable on the JVM in milliseconds |

### 2.3 Defects from the old WinForms app that must not come back

The WinForms `Calcaion` app in `F:\C# Project\.NET FORM Project\Calcaion\Calcaion` was read for
its feature list only. These are its defects, recorded here because the same mistake is easy to make
again when the new feature looks like the old one.

| Defect | Rule it becomes |
|---|---|
| Six unit converters were **85% duplicated** line-for-line | one data-driven unit table, zero per-category screens |
| `double.Parse` on sentential strings — **crashed the app** on `1/0` then `+` | `C1` |
| `double.TryParse("1.5", de-DE)` returned **15** | `C4` |
| Time converter jumped Seconds → Weeks, **no Days** | every category ships a complete unit set |
| Area had **no acres** | as above |
| Volume had 4 units, Weight 4 units | as above |
| Weight rounded to 4 dp, so **1 mg displayed as `0`** | precision is per-unit-range, not per-screen |
| Gallon factor truncated to `3.78541`, unlabelled US vs Imperial | full precision constants, and the label says which |
| Year defined as **365.25 days**, unlabelled | ambiguous units name their convention |
| Backspace always edited the source box, not the focused one | one focus model, everywhere |
| No swap button — reversing a conversion **destroyed the source value** | swap is a first-class key |
| Three parallel theme systems, two of them dead | one token layer |
| Theme dispatched on `btn.Text`, so restyling **changed behaviour** | dispatch on semantic role, never on a caption |

---

## 3. Phase 2 — Unit conversion

**Goal:** every everyday measurement, data-driven, with no duplicated code and no lost precision.

### In scope

- A `UnitCategory` and `Unit` model: symbol, display name, factor to a category base unit, and an
  additive offset for affine scales (temperature). **Data, not code.** Adding a unit is one table row.
- **20+ categories**, each complete:

  | Category | Units |
  |---|---|
  | Length | nm, µm, mm, cm, m, km, in, ft, yd, mi, nmi, mil, fathom, furlong, AU, light-year, parsec |
  | Mass | mg, g, kg, t, oz, lb, st, ton (US short), ton (long), gr, carat, stone |
  | Temperature | °C, °F, K, °R — affine, so offset handling is mandatory not optional |
  | Area | mm², cm², m², km², in², ft², yd², acre, mi², hectare, are, barn |
  | Volume | mL, L, m³, cm³, in³, ft³, yd³, tsp, tbsp, floz, cup, pint, quart, **US gallon**, **Imperial gallon**, fluid ounce |
  | Time | ns, µs, ms, s, min, **hour, day, week, fortnight, month (30 d), year (365.25 d), decade, century, millennium** — the Julian year is labelled as such |
  | Angle | degree, radian, gradian, turn, arcminute, arcsecond |
  | Speed | m/s, km/h, mph, ft/s, knot, mach, c |
  | Acceleration | m/s², ft/s², g, gal |
  | Pressure | Pa, kPa, bar, atm, psi, mmHg, torr, inHg |
  | Energy | J, kJ, cal, kcal, Wh, kWh, BTU, eV, erg |
  | Power | W, kW, hp (mech), hp (metric), BTU/h |
  | Force | N, kN, dyn, lbf, kgf, poundal |
  | Frequency | Hz, kHz, MHz, GHz, rpm |
  | Data | bit, byte, KB, MB, GB, TB, PB, KiB, MiB, GiB, TiB |
  | Fuel economy | L/100km, km/L, mpg (US), mpg (UK) |
  | Frequency/radio | Hz, and radio-frequency notation |
  | Typography | point, pica, didot, cicero, mm |
  | Cooking | tsp, tbsp, floz, cup, pint, quart — metric and US |
  | Digital storage bits vs bytes | as Data, with the 1000/1024 distinction named |
  | Cooking volume, plus any category the table grows into | — |

  **The "20+" is a floor, not a target.** The point is that adding the twenty-first costs one row.
- **Swap key** (`⇄`) on every converter. First-class, not a side effect of focusing the other field.
- **Batch conversion** — paste or type a list, get a column back.
- **Precision policy per unit range** — so 1 mg is never `0`.
- A converter that is a **view over the engine**, not a parallel calculation path: converting is
  `evaluate("value * factor")` where the factor is formatted with the engine's own number rules, so
  `C2` and `C5` hold for converters too.

### Out of scope, deliberately

- **Currency.** It needs network, caching, a rate source and an offline story. It is the single
  feature most likely to make the app feel unreliable. **Deferred to Phase 5** — see the Phase 2
  design spec, decision D1, which resolved the contradiction between this paragraph and O1 below.
- Custom user-defined units. The table is code, and a user-editable one needs a format spec.
- Natural-language parsing ("five kilos in pounds").

### Risks

| Risk | Note |
|---|---|
| Affine categories are easy to get wrong | Celsius→Fahrenheit is not `× 9/5`; the offset must be applied after the scale, and the reverse before it. This is the single most likely source of a wrong-answer bug in Phase 2. |
| Round-trip drift | Every category must have a property test: `toBase(toUnit(x)) == x` for representative values, including both signs. |
| Unit aliasing | `m` is metre and also minute and also mile in some locales. The table needs an explicit disambiguation, not a guess. |

---

## 4. Phase 3 — Matrix, vector, complex, geometry

**Goal:** the linear-algebra calculator, plus the geometry calculator the old app had.

This is the **heaviest phase in the roadmap.** It is also the one Phase 1 was architected for.

### In scope — engine

- `Value.Matrix` and `Value.Complex` as **siblings of `Scalar`** in the same sealed interface. This
  is why `[[1,2],[3,4]] * [[5,6],[7,8]]` can evaluate through the existing expression tree with no
  signature change. The KDoc in `Value.kt` already says so; this phase is that promise kept.
- Matrix literal syntax in the tokenizer, and the arithmetic rules: `+`, `-`, scalar `×`, matrix
  `×` with dimension checking, `^` for integer powers, transpose, determinant, inverse, rank,
  trace, identity, zeros.
- Reduction: row-echelon and reduced row-echelon, with the pivot choice documented (first
  non-zero, or partial pivoting) so results are reproducible.
- Decomposition: LU, and eigenvalues for small matrices.
- Solving linear systems via the same reduction path, not a separate solver.
- `Value.Complex` arithmetic, and `re`/`im`/`conj`/`abs`/`arg`, and the complex exponential and
  logarithm that Phase 5's solver needs.
- **Dimension mismatch is a domain error, never a silently broadcast result.**

### In scope — UI

- A **matrix editor**: a grid the user types into, with the expression bar and the result line
  showing the live value. Not a separate calculator — the same one, because the engine accepts a
  matrix as a value.
- A **vector** view as a 1×n or n×1 matrix, not a separate type.
- **Geometry**, carried over from the old app but rebuilt: 14 shapes with area and perimeter
  (or volume and total surface area for the 3-D ones). Every formula must be asserted against a
  known value.

### Out of scope

- Tensors, symbolic eigenvectors, matrix calculus.
- 3-D coordinate geometry beyond the closed-form shape formulas.

### Risks — read this before planning

| Risk | Why it matters |
|---|---|
| **Reduced row-echelon is a pivot-choice contract.** | Choosing "first non-zero" versus "largest magnitude" gives different answers on the same input. It must be decided and pinned in a test, or the feature will be unexplainable when a user disagrees. |
| Division by a singular matrix | must be a `DivisionByZero`, never `Infinity` leaking out of a `BigDecimal` divide |
| Big-number growth | `det` of a 12×12 is a 144-digit number; the display policy must switch to scientific earlier for matrices |
| **The geometry formulas in the old app were partly wrong.** | its triangle area was `base × height / 2` for three side lengths, which is wrong for a general triangle. Every formula is re-derived from the mathematical definition here and asserted, not ported. |

---

## 5. Phase 4 — Programmer, number theory, base, date

**Goal:** the tool belt a calculator earns a place for.

**Status: complete.** All four tools and the variables panel shipped in Phase 4 — Programmer,
Number Theory and Date & Time from the More hub (D-P4-1, no new tab), Variables as its own page —
emptying the reserved set. The scope text below is history and is not rewritten to match.

### In scope

- **Programmer mode**: bitwise `AND OR XOR NOT`, shifts, masks, two's complement, sign/unsigned
  views, and a base grid that shows the same value in binary, octal, decimal and hex
  simultaneously. Bit width is explicit (8/16/32/64) and stated in the UI, because "which width" is
  the usual source of disagreement.
- **Number theory**: primes (next/previous, primality, nth prime), factorisation, `gcd`/`lcm`
  (already in the engine — this is the UI), divisors, totient, perfect numbers.
- **Base converter**, generalised from the programmer grid so it is one implementation used twice.
- **Date and time**: age, date difference, add and subtract working days, week-of-year, day count
  between dates. **Offline only** — no network, no timezone database. Timezone arithmetic is a
  different product and is out of scope.
- A **variables panel**, exposing the bindings `EvalContext` already holds. Phase 1 gave the engine
  the state; nothing has surfaced it yet.

### Out of scope

- Timezones and DST. Needs a database and gets wrong in ways that are hard to explain.
- Scientific notation display modes beyond what `NumberFormatter` already does.

### Risks

| Risk | Note |
|---|---|
| Bit width ambiguity | an 8-bit and a 64-bit XOR give different answers; the width must be part of the displayed state, not a hidden setting |
| Negative numbers in unsigned bases | two's complement rendering must be stated on screen, or `0xFF` is meaningless |
| Prime enumeration performance | a naive sieve is fine to ~10⁸; beyond that it needs a segmented sieve and a progress affordance |

---

## 6. Phase 5 — Solver, calculus, financial, graphing

**Status: shipped 2026-12-11** — solver with visible iteration steps, calculus stating its
method and parameters, financial tools in exact cents under stated bank-loan conventions, a
custom Compose graphing library that breaks series at poles, and offline currency conversion
with its as-of date on screen. 1007 tests green; device pass on the Galaxy A55 is the owner's.

**Goal:** the capabilities that make it a calculator for work rather than for arithmetic.

### In scope

- **Equation solver**: one equation, one unknown, solved numerically (bisection, Newton, Brent).
  **Numeric, not symbolic.** A symbolic solver is a research project and this is a phone app.
- **Calculus**: derivative and definite integral numerically, numerical differentiation error
  stated honestly rather than implied, and Taylor series expansion. Symbolic differentiation is out
  of scope for the same reason.
- **Financial**: loan and amortisation schedules, compound and simple interest, ROI, break-even.
  Decimal-exact by construction — money is `BigDecimal` with a scale of 2, and rounding is
  half-up at the cent, stated in the UI.
- **Graphing**: a function plot over a domain, with the same expression grammar as the calculator so
  there is one parser, not two. Touch to evaluate, pinch to zoom.
- **Currency conversion**: the deferred Phase 2 item (O1, answered: in Phase 5), over a rates table
  the app carries offline with its date stated on screen.
- ~~**Home-screen widget**~~ — **removed from this phase by the owner, 2026-12-11**: not needed for
  now. It is not deferred to a later phase here; if it ever returns it is specified fresh.

### Out of scope

- Symbolic algebra, CAS, simplification.
- 3-D plotting.
- Cloud sync, accounts, telemetry, ads.

### Risks — the largest in the roadmap

| Risk | Note |
|---|---|
| **Graphing needs a rendering stack** | this is a new dependency and a new subsystem, not a screen. Budget it as its own plan and decide the library before writing a line. |
| Solver convergence is silent | a solver that does not converge must say so, with the bracket it tried, rather than returning the last iterate. |
| Floating error in money | a loan schedule computed in `Double` is wrong in the cents by month 300. `BigDecimal`, scale 2, and a rounding rule the user can see. |
| One parser, two consumers | graphing must reuse the tokenizer and parser. A second expression grammar is how the app ends up evaluating `sin(x)` differently in the plot than in the calculator. |

---

## 6b. Phase 6 — Statistics and probability

**Goal:** the second tool belt — data and chance. Registered by the owner on
2026-12-11, after Phase 4 shipped; recorded here so Phase 5 is not planned as if it were the end of
the roadmap. Specified in scope only — no spec or plan yet, and it starts after Phase 5. **The owner
narrowed it on 2026-12-11: statistics and probability ship first, as Phase 6; the discrete-
mathematics tools are Phase 7 (§6c), unchanged in scope.**

### In scope

- **Descriptive statistics** over an entered data list: mean, median, mode(s), range, quartiles and
  IQR, percentiles, variance and standard deviation (population and sample, both stated), sum, count.
- **Probability distributions**: binomial, Poisson, normal (with z-score in both directions),
  exponential, geometric, hypergeometric — PMF and CDF where they exist. The engine already carries
  factorials and `nCr`; the normal distribution needs a numerical erf the JDK does not provide.
- **Probability tools**: conditional probability, Bayes' theorem, and the expected value and variance
  of a discrete distribution entered as a value/probability table.
- **Linear regression**: slope, intercept, Pearson's r, r² and prediction from entered (x, y) points.

### Out of scope, for now

- Symbolic statistics or a CAS; hypothesis-test suites beyond a plain z-interval; simulation beyond
  trivial dice/coin experiments (revisit only if asked); infinite structures of any kind.
- Any new tab: like the Phase 4 tools, these are reached from the More hub (D-P4-1 holds).

### Risks

| Risk | Note |
|---|---|
| Distribution CDFs are numerical | accuracy against the engine's `BigDecimal` exactness must be stated on screen, not implied — the same honesty Phase 5's calculus owes |
| Exponential growth | CDF sums over huge `n` explode; caps are refusals, the Phase 4 pattern, never hangs |
| Two new editors | lists and point pairs each want an entry surface; reuse the variables/keypad editor patterns rather than inventing two |

---

## 6c. Phase 7 — Discrete mathematics

**Status: shipped 2026-12-11** — one Discrete Mathematics tool from the More hub (logic truth
tables with stated verdicts, set algebra, graphs over the entered graph drawn by a deterministic
spring layout, the modular toolkit, and recurrences & notation). 1218 tests green: engine 318,
designsystem 216, app 684.

**Goal:** finite structures — logic, sets, graphs and modular arithmetic. Split out of the original
Phase 6 by the owner on 2026-12-11 so statistics and probability ship first; the scope below is the
registered Phase 6 discrete scope, moved unchanged. The scope text below is history and is not
rewritten to match.

### In scope

- **Logic**: a truth-table generator over entered propositions, with tautology / contradiction /
  equivalence verdicts stated, not implied.
- **Sets**: union, intersection, difference, symmetric difference, complement against a stated
  universal set, Cartesian product, and the power set — size-capped, refused past the cap.
- **Graph theory** over an entered adjacency list or matrix: degree sequence, connected components,
  bipartiteness, Dijkstra shortest path, minimum spanning tree.
- **Modular toolkit**, extending Phase 4's number theory: modular inverse, the Chinese Remainder
  Theorem, extended-gcd / Bézout coefficients, discrete logarithms.
- **Recurrences and notation**: numeric evaluation of a linear recurrence at term n from entered
  seeds and coefficients, and infix → postfix/prefix display over the parse tree the engine already
  builds.

### Out of scope, for now

- Infinite structures of any kind; any new tab (the More hub, D-P4-1, holds).

### Risks

| Risk | Note |
|---|---|
| Exponential growth | power sets, graph walks and truth tables explode; caps are refusals, the Phase 4 pattern, never hangs |
| A relations editor | sets and graphs each want an entry surface; reuse the variables/keypad editor patterns rather than inventing another |

---

## 7. Cross-phase rules

These apply to Phases 2 through 7 without exception.

1. **Data over code for anything enumerable.** Units, categories, shapes, bit widths, financial
   formulas. A list that becomes an `if` chain is a list that will grow a branch nobody remembers
   to update. This is the exact failure of the WinForms app and it is the project's first law.
2. **One parser, one formatter, one engine.** Every feature routes through `Engine.evaluate` and
   renders through `NumberFormatter`. A second calculation path is a second set of bugs.
3. **No new public surface without a named caller.** The engine's surface is closed for a reason.
4. **Round-trip and property tests, not just example tests.** Convert, then convert back. Invert,
   then multiply. Solve, then substitute. One example proves a case; a property proves a rule.
5. **Every formula is asserted against a known value**, and the assertion's derivation is written
   down next to it. The `acosh` episode in Phase 1 — a formula that was 50× wrong and still looked
   right — is the reason.
6. **The 70/20/10 surface budget holds.** 70% soft/solid surfaces, 20% translucent, 10% strong
   glass/accent. Exceeding it is the primary way this design fails, and code review enforces it.
7. **No magic numbers, no hardcoded colours, no hardcoded dimensions.** Tokens only.
8. **State never depends on text labels.** Key dispatch is by semantic role. The WinForms app
   dispatched on `btn.Text` and a theme pass silently changed its behaviour.
9. **Nothing is a page that could be a value.** Matrix and geometry live in the same calculator as
   the scalar, because the engine returns them as values. A separate screen per data type is the
   architecture this project rejected.
10. **English only.** No RTL, no localisation. Revisiting this is a separate decision, not a
    side effect.

---

## 8. Sequencing, and why

Each phase depends on the one before it:

```
Phase 2  unit engine          needs C4, C5 from Phase 1; independent of Phase 3
   ↓
Phase 3  matrix / complex     extends Value — the payoff of Phase 1's sealed hierarchy
   ↓
Phase 4  programmer, number   uses Phase 3's complex numbers? no — independent, but small
   ↓
Phase 5  solver, graphing     needs Phase 3's Complex for the complex exponential/log
   ↓
Phase 6  statistics, probability shipped 2026-12-11 (1115 tests green); independent modules
   ↓
Phase 7  discrete mathematics shipped 2026-12-11 (1218 tests green); split out of Phase 6
```

**Phase 2 first** because it is the largest everyday win and it stresses `C4` and `C5` — if the
engine's number handling is wrong, a converter will expose it immediately and cheaply.

**Phase 3 second** because it is the heaviest and the most likely to reveal that the engine needs
reshaping. Better to learn that with a converter already shipped than at the end.

**Phase 5 last of the original roadmap, and graphing last within it**, because graphing introduces
a rendering dependency. It is additive to a solid app; it is not load-bearing for one. (The widget
that stood beside it in this paragraph was removed from Phase 5 by the owner on 2026-12-11.) Phase 6
follows Phase 5 because its distribution CDFs reuse Phase 5's numerical calculus rather than growing
a second one. Phase 7 (discrete mathematics) follows Phase 6, split out by the owner on 2026-12-11
so the statistics and probability belt ships first.

---

## 9. Open decisions — these are not settled

Recorded rather than guessed. Each needs an answer before its phase is planned.

| # | Question | Blocks | Note |
|---|---|---|---|
| O1 | ~~**Currency conversion: in or out?**~~ **ANSWERED — out of Phase 2, in Phase 5** | Nothing; no longer blocks anything | Decided by the Phase 2 design spec, D1. This row said it "blocks Phase 2" while §3 said "deferred past Phase 5". Both were wrong; the contradiction is what D1 resolves. |
| O2 | ~~**Graphing library and rendering approach**~~ **ANSWERED — custom Compose Canvas library in `:core:designsystem`, axis-based and reusable** | Nothing for Phase 5 | Owner decision 2026-12-11, recorded as D-P5-2 in the Phase 5 design spec. No third-party chart dependency. |
| O3 | **Powerset: which bases and which roots, and does `^-2` mean `1/(x^2)` or `(1/x)^2`?** | Phase 3 | the old app's `%` collision showed how this goes wrong silently |
| O4 | ~~**Solver output presentation**~~ **ANSWERED — the iteration list, steps held in `:app` core** | Nothing for Phase 5 | Owner decision 2026-12-11, D-P5-3 in the Phase 5 spec: steps shown in full; the engine's public surface does not grow a step-recording type. |
| O5 | ~~**How much history?**~~ **ANSWERED for Phase 2** — 10 000 stored, 200 shown, searchable, configurable; one row per *settled* conversion, not per keypress | Nothing for Phase 2 | Phase 2 design spec §9. Still open for Phase 3, where matrix entries are larger still. |
| O6 | ~~**Widget: how much state does it share with the app?**~~ **ANSWERED — widget removed from Phase 5** | Nothing; no longer blocks anything | Owner decision 2026-12-11: not needed for now. If a widget is ever specified it is a fresh decision, not this row revived. |
| O7 | ~~**Financial: which conventions?**~~ **ANSWERED — standard bank-loan set, stated on screen** | Nothing for Phase 5 | Owner decision 2026-12-11, D-P5-4 in the Phase 5 spec: nominal annual rate compounded monthly, monthly interest rounded half-up to cents. |

---

## 10. What "done" means for a phase

A phase is finished when:

- [ ] Its units, shapes, or functions are **data**, and adding one more is a table row plus a test
- [ ] It adds **no new public engine surface** beyond what it names
- [ ] Every formula is asserted against a known value, with the derivation written beside it
- [ ] Round-trip or property tests cover the operations that have a reverse
- [ ] The full suite is green, and **no pre-existing test was edited to make it pass**
- [ ] The 70/20/10 surface budget and the token rule hold in the new UI
- [ ] It has been **looked at on a real device or emulator**, and that has not happened yet for
      Phase 1 — see `README.md`

### 10.1 Phase 2 against this list — six of seven, and the seventh is the one that matters

Phase 2 built **17 categories and 142 units in four batches**, closing every box above **except the last.**

| Box | Verdict | Evidence |
|---|---|---|
| Data | **met** | `UnitCatalog.kt` is 142 rows across 17 categories and no `if` chain. Batches 2, 3 and 4 each changed **no production code outside the table**, which is the test §13 set for itself: if a batch had needed one, the §4 model would have been wrong. |
| Public surface | **met, with a correction** | Eight names added, each with a named caller (§5.1) — **not the three an earlier draft of the spec claimed.** Naming the type `Unit` shadowed `kotlin.Unit` for its whole package, which is a cost the spec did not anticipate and now records. |
| Formulas asserted | **met** | A per-batch factor ledger with the derivation carried in the row so it prints on failure, plus 48 pinned relations across four batches. **Four defects were caught by these tests that reading the code did not catch**, including a 1000× error in the spec's own screen diagram. |
| Round-trip / property | **met** | Generic walks over `UnitCatalog.categories` now cover all 142 units, and the reciprocal-at-zero path is asserted by name. |
| Suite green | **met** | **616 tests, 0 failures**, from `--rerun-tasks`. Baseline was 535. **No pre-existing test had its meaning changed**; the tests that were generalised were renamed off the word "Batch", because the catalogue genuinely grew. |
| 70/20/10 and tokens | **met by inspection, not by render** | New UI is `GlassSurface` at the three existing `KeyRole` styles and reads `AionMotion` for every duration. **The budget is asserted by reading the code, not by looking at it** — which is the honest limit of the row above. |
| **Looked at on a device** | **NOT MET** | **No part of Phase 2, and no part of Phase 1, has been seen on a device or emulator.** 616 tests render zero pixels. |

**So the last box is the whole of what remains, and it is not a formality.** Every UI judgement in
Phase 2 — that centred heroes beat label-value-unit rows, that a half-screen keypad sheet leaves the
unit list usable where a fixed keypad leaves three of seventeen rows visible, that right-aligned figures
preserve a magnitude scan — is **an argument from geometry and established precedent.** The geometry is
checkable and was checked. The feel is not, and the converter's whole value is that it feels immediate.

---

## 11. The honest state of this plan

Phase 1 built a foundation and proved the toolchain. Phases 2–5 above are **intent, not estimate.**

What is known:

- Phases 2, 3 and 4 are ordinary engineering with named risks, all listed above.
- **Phase 5's graphing is a genuine unknown.** It introduces a rendering dependency this project has
  never used, and it is the item most likely to invalidate its own timeline.

What is not known, and should not be guessed:

- Effort. Phase 1's seven plans took a shape none of us predicted, mostly because review kept finding
  real defects. That is the desirable failure mode, and it means the plan grows.
- **No visual sign-off has happened yet.** 519 tests cover the engine, the tokens and the wiring.
  None of them render a pixel. Until the app is seen on a device, every UI judgement in this document
  — including the judgement that Phases 2–5 are worth building — is untested.

The most useful next step is not a Phase 2 plan. It is **opening the app on a device.**