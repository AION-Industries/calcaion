package com.aion.calculator.navigation

/**
 * The five tabs of the floating tab bar, and **the switcher that replaced the drawer.**
 *
 * ## Why five values and not eight
 *
 * **A tab bar is a place, not an inventory.** [Tool] names every tool the roadmap knows about —
 * including the three Phase 4 tools, reached from the hub rather than a tab — while this enum names
 * only the places a person can stand: Calculator, Convert, Matrix and Geometry are tools with a tab
 * each, and [MORE] is the hub Settings lives under, whose rows open History, Variables and those
 * three tools. **Settings is a live tool with no tab of its
 * own**, which is the one fact [visibleTools] and [currentToolFor] cannot express between them:
 * `visibleTools()` yields Settings as a fifth live tool (so a bar drawn from it would need a sixth
 * tab), and `currentToolFor()` yields `null` for History (so a bar highlighted from it would light
 * nothing, or worse, whatever it last held). **[tabForTool] and [tabForRoute] are the one place the
 * two are reconciled** — a builder-check finding from the redesign spec, settled here rather than
 * left for a reader of the bar to rediscover.
 *
 * **Pure functions of values, and no Compose in this file**, for the reason `ToolDestination.kt`
 * gives for its own existence: `:app` has no Compose UI testing, so *which tab lights* has to be an
 * answer a JVM suite can read rather than a rendering it cannot. What the bar draws is
 * `TabBar.kt`'s weaker, KDoc-guarded half; what it lights is this file's checked half.
 *
 * ## The hub tools claim no tab
 *
 * **[tabForTool] is exhaustive over [Tool] with no `else`**, so a tool cannot arrive without
 * somebody deciding which tab it claims — the same discipline [phaseOf] enforces. The Phase 4 tools
 * map to [MORE]: they are reached from hub rows rather than the bar (D-P4-1), so the only honest
 * answer is "none of the four tool tabs", and More is the one tab that is not a tool. **Phase 5's
 * Solver, Calculus, Financial and Graphing map the same way** (D-P5-5) — hub rows, no new tab —
 * **Phase 6's Statistics and Probability do too** (D-P6-1), **and Phase 7's Discrete Mathematics
 * does** (D-P7-1).
 * **A reserved route highlighting More rather than Calculator is the same honesty [currentToolFor]'s
 * `null` for History was protecting** — the bar never claims the user is somewhere they are not.
 */
internal enum class AppTab {

    /** The calculator, and the graph's start destination — the tab back returns to. */
    CALCULATOR,

    /** Unit conversion. */
    CONVERT,

    /** The standalone matrix workbench; live since the tab bar replaced the drawer. */
    MATRIX,

    /** The formula reference. */
    GEOMETRY,

    /** The hub: Settings lives here, and its rows open History, Variables and the Phase 4 tools. */
    MORE,
}

/**
 * The tab a tool belongs to, and **the mapping [AppTab]'s KDoc argues for.**
 *
 * **Exhaustive, with Settings under [AppTab.MORE] and the ten hub tools (Phase 4's three, Phase 5's four, Phase 6's Statistics and Probability and Phase 7's Discrete Mathematics) under it as well.** A tool
 * added to [Tool] fails to compile here until somebody has decided what it is called, which phase
 * ships it ([phaseOf]) and which tab it claims — three questions, three exhaustive `when`s, and no
 * fourth place for a tool to hide.
 */
internal fun tabForTool(tool: Tool): AppTab = when (tool) {
    Tool.CALCULATOR -> AppTab.CALCULATOR
    Tool.CONVERT -> AppTab.CONVERT
    Tool.MATRIX -> AppTab.MATRIX
    Tool.GEOMETRY -> AppTab.GEOMETRY
    Tool.SETTINGS -> AppTab.MORE
    Tool.PROGRAMMING, Tool.NUMBER_THEORY, Tool.DATE_TIME, Tool.SOLVER, Tool.CALCULUS, Tool.FINANCIAL, Tool.GRAPHING, Tool.STATISTICS, Tool.PROBABILITY, Tool.DISCRETE_MATHEMATICS -> AppTab.MORE
}

/**
 * The tab a route highlights, or `null` when the route names no place in the bar.
 *
 * **A pure function of a route string**, handed one by `MainActivity` out of
 * `currentBackStackEntryAsState()` — the same arrangement [currentToolFor] uses, and for the same
 * reason: read off the controller directly it would be a stale highlight that never moves when the
 * back stack does.
 *
 * **`null` for a `null` route, an empty one and an unknown one**, because a bar asked to highlight a
 * place it does not have must light nothing rather than guess. **The Settings route lights
 * [AppTab.MORE]**, because Settings lives under the hub — and Variables lights it too, because
 * that page is pushed above the hub by its hub row (Phase 4). History lights Calculator, by
 * being pushed above the calculator instead.
 */
internal fun tabForRoute(route: String?): AppTab? = when (route) {
    Route.MORE -> AppTab.MORE
    Route.HISTORY -> AppTab.CALCULATOR
    Route.VARIABLES -> AppTab.MORE
    else -> currentToolFor(route)?.let { tabForTool(it) }
}
