package com.aion.calculator.navigation


/**
 * The fifteen tools the hub and tab bar reach, as a **plain list of values with no Compose in it.**
 *
 * ## Why a list and not a composable, which is the whole of this file's existence
 *
 * **`:app` has no Compose UI testing — it has been ruled out twice — so nothing in this project can
 * ask "what does the drawer draw".** What it *can* do is refuse to put the answer in a composable:
 * [toolDestinations] is a pure function of nothing at all, it holds every tool's name, its phase and
 * the sentence assistive tech is given, and `Drawer.kt` does nothing but put a row where an entry says
 * one goes. **`ToolDestinationTest` therefore holds the drawer's content without a composition, and
 * what it cannot hold — what a row looks like, and that `Drawer.kt` reads the list rather than another
 * one — is split into a weaker claim written down in `Drawer.kt` and a checked one in
 * `ScreenWiringTest`.** This is the arrangement `SettingsRows.kt` already uses, and for the same reason.
 *
 * **Two lists, and the difference between them is §3.6.** [toolDestinations] is the eight tools §2.1
 * names and is what the navigation graph is built from; [visibleTools] is what the drawer draws, which
 * is the two of them phase 1 ships. **A tool this build cannot open is not in the drawer at all**, so
 * the phase numbers, the announcements and the captions below are published for all eight and read by
 * six readers nobody ships.
 *
 * ## `Tool` is the inventory and everything else is derived from it
 *
 * **The enum, not the list, is the one place a tool is named.** [toolDestinations] maps
 * [Tool.entries], so a ninth tool cannot be added to the drawer without also being added here — and
 * adding it makes both `when`s below fail to compile, because neither takes an `else`. **That is the
 * point of the shape: a tool that arrives in phase 2 cannot arrive in the drawer without somebody
 * deciding what it is called and in which phase, and the compiler asks.**
 *
 * **The two `when`s are separate on purpose.** One answers "what is it called" and one answers "which
 * phase ships it", and they are separate facts that can each be got wrong on their own — a tool named
 * for phase 3 that ships in phase 2, or a phase recorded for a name that was later reworded. A single
 * `when` returning a pair would be one answer to two questions in one place, and the second question
 * would have nowhere else to live.
 */
internal enum class Tool {
    /** The one this part is about, and the screen the app opens on. */
    CALCULATOR,

    /** Phase 2: unit conversion, ~20 categories. §2's own phase table. **Shipped — see [phaseOf].** */
    CONVERT,

    /** Phase 3: matrices, vectors, complex numbers. **Shipped as a tab — see [phaseOf].** */
    MATRIX,

    /** Phase 3: geometry. **Shipped — see [phaseOf]**; the fourteen-row table is [Tool]'s live row. */
    GEOMETRY,

    /** Phase 4: programmer mode, the base converter. */
    PROGRAMMING,

    /** Phase 4: primes, factors, `gcd`. */
    NUMBER_THEORY,

    /** Phase 4: date and time arithmetic. */
    DATE_TIME,

    /** Phase 5: solve f(x) = 0 with its steps shown. **Shipped — see [phaseOf].** */
    SOLVER,

    /** Phase 5: numerical derivative, integral and Taylor coefficients. **Shipped — see [phaseOf].** */
    CALCULUS,

    /** Phase 5: loans, growth, ROI and break-even in exact cents. **Shipped — see [phaseOf].** */
    FINANCIAL,

    /** Phase 5: plot an expression with breaks at its poles. **Shipped — see [phaseOf].** */
    GRAPHING,

    /** Phase 6: descriptive statistics and linear regression over typed data. **Shipped — see [phaseOf].** */
    STATISTICS,

    /** Phase 6: discrete distributions and probability tools. **Shipped — see [phaseOf].** */
    PROBABILITY,

    /** Phase 7: logic, sets, graphs, modular arithmetic, recurrences. **Shipped — see [phaseOf].** */
    DISCRETE_MATHEMATICS,

    /** Phase 1, and the second of the two live destinations. */
    SETTINGS,
}

/**
 * The phase that ships this part, and the number a reserved destination is announced with.
 *
 * **A named constant rather than `1` written at eight call sites**, for the reason
 * `HistoryRow.LIMIT` gives: a phase is a fact about the roadmap and the drawer reads it. **The
 * phases are §2's own table and are not this file's invention** — Convert in 2, Matrix and Geometry in
 * 3, the last three in 4 — so a reader who wants to check them checks the spec and not this file.
 */
internal const val PHASE_ONE = 1

/**
 * Which phase ships [tool], and **a `when` with no `else` so a tool added to [Tool] cannot arrive
 * without a decision about this.**
 *
 * **An exhaustive `when` is used rather than a map because the compiler is the argument.** A
 * `mapOf(Tool.CALCULATOR to 1, …)` compiles with one tool missing and returns `null` for it, and a
 * `null` phase in a drawer row is a row that says "arrives in phase null" to a screen reader.
 *
 * ## Convert is phase **one**, and that is this round's only change to the table
 *
 **`Tool.CONVERT` moved from `2` to [PHASE_ONE] when the converter landed**, and **one number is the whole
 of the change**: the row's enabled state, its caption and its announcement are all derived from [phase], and
 * `MainActivity`'s `ToolScreen` gained a `Tool.CONVERT` arm. **The tool's own KDoc still says "Phase 2:
 * unit conversion, ~20 categories"** — which is the phase of the *roadmap*, and the phase a tool is *for*,
 * not the phase it shipped in. **The two are different questions and the enum comment answers the first.**
 *
 * **[PHASE_ONE] means `live`, and `live` means the drawer offers a row that navigates.** So the change is
 * not cosmetic: it turns a reserved route into a drawer row, which is §3.6's filter doing its job in the
 * direction the filter exists for.
 *
 * ## Matrix is phase **one** too, and for the same reason in the other direction
 *
 * **`Tool.MATRIX` moved from `3` to [PHASE_ONE] when the floating tab bar replaced the drawer**, and
 * the move is the same one-line change Convert's was: one number, and the destination is live, its tab
 * is drawn (`AppTab.MATRIX` in `AppTab.kt`) and its caption and announcement follow. **The enum
 * comment still says "Phase 3: matrices…"** — the roadmap's phase, not the shipping one, exactly as
 * Convert's comment still says Phase 2.
 *
 * ## Programming is phase **one** as well, and reached from the hub rather than a tab
 *
 * **`Tool.PROGRAMMING` moved from `4` to [PHASE_ONE] in Phase 4 when its screen landed**, and the move
 * is the same one number again — with one difference the earlier moves did not need: **it has no tab.**
 * D-P4-1 keeps the five-tab bar as it is, so the programmer is reached from a `MoreScreen` hub row
 * over the route this function already derived, and `tabForRoute` maps that route to the Settings tab
 * as every reserved route before it did. **The enum comment still says "Phase 4: programmer mode"** —
 * the roadmap's phase, not the shipping one.
 *
 * ## Number Theory is phase **one** as well, reached the same way
 *
 * **`Tool.NUMBER_THEORY` moved from `4` to [PHASE_ONE] in Phase 4 when its screen landed**, the same
 * one number and the same hub row — no tab, because D-P4-1 holds the bar at five places for the
 * whole phase. Its gcd/lcm ride the engine's own functions on a context of the tool's own, so the
 * flip changes who can reach the screen and nothing about what it computes.
 *
 * ## Date & Time is phase **one** too, and the reserved set is empty
 *
 * **`Tool.DATE_TIME` moved from `4` to [PHASE_ONE] in Phase 4 when its screen landed** — the last
 * of the eight, by the same one number. With it, [phaseOf] has no reserved arm left to keep: the
 * `else` in `MainActivity`'s `ToolScreen` still guards the back stack and a deep link, but no
 * destination any longer lands there by design.
 *
 * ## Phase 5's four are phase **one** as well, reached from the hub
 *
 * **Solver, Calculus, Financial and Graphing moved from `5` to [PHASE_ONE] in Phase 5 when their
 * screens landed** — D-P5-5 keeps them off the tab bar, reached from `MoreScreen` hub rows over
 * the routes this function already derived, exactly as the Phase 4 tools were. **The enum comments
 * still say "Phase 5: …"** — the roadmap's phase, not the shipping one.
 *
 * ## Statistics and Probability are phase **one** as well, reached from the hub
 *
 * **Statistics and Probability moved to [PHASE_ONE] in Phase 6 when their screens landed** —
 * D-P6-1 keeps them off the tab bar, reached from `MoreScreen` hub rows over the routes this
 * function already derived, exactly as the Phase 5 tools were. **The enum comments still
 * say "Phase 6: …"** — the roadmap's phase, not the shipping one.
 *
 * ## Discrete Mathematics is phase **one** as well, reached from the hub
 *
 * **Discrete Mathematics moved to [PHASE_ONE] in Phase 7 when its screen landed** —
 * D-P7-1 keeps it off the tab bar, reached from a `MoreScreen` hub row after Probability
 * over the route this function already derived, exactly as the Phase 6 tools were. **The
 * enum comment still says "Phase 7: …"** — the roadmap's phase, not the shipping one. Its
 * core is a stateless object, so the flip changes who can reach the screen and nothing
 * about what it computes.
 */
internal fun phaseOf(tool: Tool): Int = when (tool) {
    Tool.CALCULATOR, Tool.SETTINGS, Tool.CONVERT, Tool.MATRIX, Tool.GEOMETRY, Tool.PROGRAMMING, Tool.NUMBER_THEORY, Tool.DATE_TIME, Tool.SOLVER, Tool.CALCULUS, Tool.FINANCIAL, Tool.GRAPHING, Tool.STATISTICS, Tool.PROBABILITY, Tool.DISCRETE_MATHEMATICS -> PHASE_ONE
}

/**
 * The name a user reads, and §2.1's own words in the order §2.1 gives them.
 *
 * **"Programming" and not "Programmer".** The spec's drawer line reads "Programming", and the
 * *screen* that tool will draw may well be called "Programmer" — but a drawer that renames a tool the
 * roadmap calls something else is a second vocabulary, and this is the one place that decides which
 * name the app uses for a thing that does not exist yet.
 */
internal fun labelOf(tool: Tool): String = when (tool) {
    Tool.CALCULATOR -> "Calculator"
    Tool.CONVERT -> "Convert"
    Tool.MATRIX -> "Matrix"
    Tool.GEOMETRY -> "Geometry"
    Tool.PROGRAMMING -> "Programming"
    Tool.NUMBER_THEORY -> "Number Theory"
    Tool.DATE_TIME -> "Date & Time"
    Tool.SOLVER -> "Solver"
    Tool.CALCULUS -> "Calculus"
    Tool.FINANCIAL -> "Financial"
    Tool.GRAPHING -> "Graphing"
    Tool.STATISTICS -> "Statistics"
    Tool.PROBABILITY -> "Probability"
    Tool.DISCRETE_MATHEMATICS -> "Discrete Mathematics"
    Tool.SETTINGS -> "Settings"
}

/**
 * One row of the drawer, as a value.
 *
 * **[live] is derived from [phase] and is not a field**, and the reason is that two fields holding the
 * same fact is the defect the ledger has a row for. A `ToolDestination(tool, label, phase, live)`
 * would compile with `phase = 4, live = true` and produce a row that navigates to a tool phase 4 has
 * not built; **[live] as a property cannot be constructed inconsistent.**
 *
 * **[availability] is what a screen reader is told, and it is a field of the model rather than a string
 * the composable builds**, for the same reason [SettingsRow.value] is: the announcement is a fact
 * about the tool, and composing it at the display edge would make it a second place to get right. **It
 * is `null` for the two live tools and not an empty string**, because an empty string would still be
 * read — a TalkBack user would hear "Convert" and then a pause where a sentence used to be.
 */
internal data class ToolDestination(
    val tool: Tool,
    val label: String,
    val phase: Int,
) {
    /** Whether this build can navigate to it. See the class KDoc for why it is not a field. */
    val live: Boolean get() = phase == PHASE_ONE

    /**
     * The sentence assistive tech hears after the name, or `null` for a tool that is here.
     *
     * **It names the phase and says the tool is not available, and it says both because a screen reader
     * user has no other way to learn either.** Saying "Convert" with no state is the "reads as broken"
     * defect in its purest form: a control that announces itself as a control and does nothing.
     */
    val availability: String? get() = if (live) null else "$label is not available yet, arriving in phase $phase"

    /**
     * The visible caption, or `null` when there is nothing to say.
     *
     * **"Phase 2" and not [availability], and the two are separate because they answer different
     * questions for different readers.** A sighted user needs to know *when*; a screen-reader user needs
     * to know *that it cannot be pressed and why*. **Neither string can be trimmed into the other, so
     * one cannot be derived from the other at the display edge** — and both are derived from [phase]
     * here, which is the one fact they are about.
     */
    val phaseCaption: String? get() = if (live) null else "Phase $phase"
}

/**
 * All fifteen rows, in order — §2.1's eight first, then Phase 5's four, Phase 6's two and
 * Phase 7's one —
 * derived from [Tool.entries].
 *
 * **§2.1's order rather than [Tool]'s declaration order, and they are the same thing by
 * construction**: the enum is declared in the order the spec lists the tools, so the derived list is
 * in the spec's order without a second list to keep in step. **[Tool.entries] rather than a written-out
 * list of eight**, which is what makes the "add a tool and the `when`s break" claim in the class KDoc
 * true rather than aspirational.
 */
internal fun toolDestinations(): List<ToolDestination> = Tool.entries.map { tool ->
    ToolDestination(tool = tool, label = labelOf(tool), phase = phaseOf(tool))
}

/**
 * What the drawer draws, and **the one line a future phase changes to put a tool on screen.**
 *
 * ## The filter lives here, and it is a filter rather than a shorter list
 *
 * **§3.6 asks for it directly — "every other tool route declared but not yet implemented, **hidden
 * from the drawer**" — and this is that sentence's whole implementation.** [toolDestinations] still
 * returns all fifteen, because §3.6's *other* half is about the graph rather than the drawer and
 * `MainActivity` registers a route per entry from that same list: **a shorter list would have deleted
 * the reserved routes along with the reserved rows, which is the opposite of what was asked.**
 *
 * **The phases stay in the model on purpose.** Deleting them would make phase 2 expensive — the phase
 * table is §2's and not this file's to rederive — and a model that could not say *when* a tool is for
 * could not put a reserved route's screen back together either. **[ToolDestination.phase],
 * [ToolDestination.live], [ToolDestination.availability] and [ToolDestination.phaseCaption] are all
 * still published for the six, and `ToolDestinationTest` still reads all of them**; what changed is
 * that the drawer no longer draws them. **That is the whole difference between a filter and a shorter
 * list, and it is what makes "show me the roadmap" a one-line change rather than a reconstruction.**
 *
 * **To show a reserved tool, change [phaseOf] and nothing else.** The row's enabled state, its caption
 * and its announcement are all derived from the phase, so they follow the number. **An earlier cut of
 * this part drew all eight and overrode §3.6 to do it, on the grounds that a hidden tool hides the
 * roadmap from the person holding the phone; that reasoning was overruled, and the spec wins** — six
 * dead rows in a v1 drawer is clutter, and the roadmap belongs in the documents rather than in the app.
 * `Drawer.kt` is the only reader of this function and `ScreenWiringTest` holds that it is the reader.
 */
internal fun visibleTools(): List<ToolDestination> = toolDestinations().filter { it.live }

/**
 * The route strings, and §3.6's "typed constants rather than bare strings, so a rename is a compile
 * error".
 *
 * **Derived from [Tool] rather than written out per tool, so a route cannot exist without a tool and a
 * tool cannot exist without a route.** Eight `const val`s in an object would be eight places to forget
 * one, and the forgotten one is a destination the drawer offers and the graph cannot open.
 *
 * **No locale argument, and that is a measured decision rather than an omission.** Kotlin's
 * no-argument `lowercase()` is `Locale.ROOT`, so it cannot move with the device's language — and the
 * spelling that *would* is Java's `toLowerCase()` with no locale, where `'I'` becomes `ı` in a Turkish
 * locale and `Tool.NUMBER_THEORY` would route to a path with a dotless i in it while the `NavHost`
 * registered the dotted one from the same [Route.of]. **An earlier draft of this function passed
 * `Locale.ROOT` explicitly and its KDoc claimed the no-argument form was locale-dependent; both halves
 * were wrong**, and the test below is what found it — it asserts that `lowercase()` behaves the same
 * under a Turkish default locale and it passes, which is the measurement. **A route is a wire format
 * and must not move with the device's language**, which is the same rule `SavedStateHandle`'s prefixed
 * keys follow for the same reason.
 *
 * **`[of]` is a function and not a `const val` per tool** because `Tool.name` is not a compile-time
 * constant; [MORE] is one because it names a destination that is not a tool.
 */
internal object Route {

    /**
     * The More hub, which is **not one of the fourteen** — it is the tab Settings lives under, and a
     * hub is a place rather than a tool. A `const` because it names a destination no [Tool] entry
     * can derive. History and Variables are pages of their own beside it ([HISTORY], [VARIABLES]),
     * pushed above whichever screen asked for them.
     */
    const val MORE = "aion/more"

    /**
     * The history page, **not a tool** — a record of what you computed is not a mode of
     * calculation, so no [Tool] entry derives this route. It is a hub-style destination beside
     * [MORE]: pushed above the calculator by its HISTORY button, with its own back.
     */
    const val HISTORY = "aion/history"

    /**
     * The variables page, **not a tool** — a list of names the user bound is not a mode of
     * calculation, so no [Tool] entry derives this route. It is a hub-style destination beside
     * [HISTORY]: pushed above the hub by its hub row, with its own back (Phase 4).
     */
    const val VARIABLES = "aion/variables"

    /** [tool]'s route, and the only place a tool's route is spelled. */
    fun of(tool: Tool): String = "aion/tool/" + tool.name.lowercase()
}

/**
 * The tool a route names, or `null` when the route names none.
 *
 * **A pure function of a route string, and that is the whole reason it lives here rather than beside the
 * `NavHost`.** The first draft took a `NavController` and read `currentBackStackEntry` from it, which
 * is **not** a Compose-observable read: the drawer's selected row would have been drawn from whatever
 * the controller held at composition time and would not have moved when the back stack did — a stale
 * highlight that looks correct until the first navigation. **`MainActivity` collects
 * `currentBackStackEntryAsState()` and hands this function a `String`**, so the staleness is gone and
 * the function became testable in the same move, which is the arrangement `SettingsRows.kt` established.
 *
 * **`null` for [Route.MORE] and for a route that is not in the enum**, and the bar's answer for the
 * hub is [AppTab.MORE]'s job, not this function's — a hub is not a tool, and a mapping that claimed
 * Calculator while More was on top would be claiming the user is somewhere they are not.
 *
 * **`firstOrNull` over [Tool.entries] and not a map**, because eight entries do not need one and a map
 * would be a second list of the same eight with one more place to fall out of step. The comparison is
 * on [Route.of], so a tool whose route is derived differently would change this answer with it.
 */
internal fun currentToolFor(route: String?): Tool? =
    route?.let { wanted -> Tool.entries.firstOrNull { Route.of(it) == wanted } }
