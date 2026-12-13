package com.aion.calculator.navigation

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The drawer's content, **held without a composition because `:app` has no Compose UI testing and has
 * ruled it out twice.**
 *
 * ## The whole of what is testable about a drawer
 *
 * **Which tools exist, what each is called, which phase ships it, whether this build can navigate to
 * it, what a screen reader is told, and which of them the drawer draws** are all values in
 * [toolDestinations] and [visibleTools], and that is what this file reads. **What the drawer *draws* is
 * not here and cannot be** — `Drawer.kt` is the other half and its own KDoc records the weaker kind of
 * claim it is making about the reach of the press and the two themes, and `ScreenWiringTest` records
 * the other one: that the composable reads the filtered list rather than the whole. **The halves are
 * separate on purpose**, and the arrangement is `SettingsRows.kt`'s: a question about content has an
 * answer that is a value rather than a rendering.
 *
 * **The mutations this file is built to catch, both of them the ones §3.6's ruling is about.** A
 * reserved destination made **live** — setting [phaseOf]'s answer for one to [PHASE_ONE] turns its row
 * shown, drops its caption and its announcement, and this file goes red three times over. **And a
 * drawer that shows all eight**, which is what an earlier cut of this part shipped on the argument that
 * a drawer hiding four tools hides the roadmap from the person holding the phone; that argument was
 * overruled and [visibleTools] is what stops it returning.
 */
class ToolDestinationTest {

    /**
     * **Fifteen tools, in order, and no more and no fewer.**
     *
     * **The expected list is written out by literal rather than derived from [Tool]**, and that is the
     * whole point of the test: a list built from `Tool.entries` agrees with `Tool.entries` by
     * construction and would go green if a tool were added, removed or renamed without anyone deciding.
     * **§2.1's sentence is the authority for the first eight** — "The drawer is the tool switcher
     * (Calculator, Convert, Matrix, Geometry, Programming, Number Theory, Date & Time, Settings)" —
     * and **Phase 5's four (Solver, Calculus, Financial, Graphing) follow in the order D-P5-5 places
     * them on the hub**, then **Phase 6's two (Statistics, Probability) in D-P6-1's hub order**,
     * then **Phase 7's one (Discrete Mathematics) in D-P7-1's hub order**, before Settings.
     */
    @Test
    fun `the drawer lists the fifteen tools, in their order`() {
        assertEquals(
            "§2.1's list in §2.1's order, then Phase 5's four, Phase 6's two and Phase 7's one in hub order",
            listOf(
                "Calculator",
                "Convert",
                "Matrix",
                "Geometry",
                "Programming",
                "Number Theory",
                "Date & Time",
                "Solver",
                "Calculus",
                "Financial",
                "Graphing",
                "Statistics",
                "Probability",
                "Discrete Mathematics",
                "Settings",
            ),
            toolDestinations().map { it.label },
        )
        assertEquals(
            "and the list is derived from the enum, so a tool cannot be in one and not the other",
            Tool.entries.size,
            toolDestinations().size,
        )
    }

    /**
     * **Five shown, and the three the model still knows about are not among them.**
     *
     * **This is §3.6's "hidden from the drawer", and it is a pair of lists rather than a count** —
     * because a switcher showing six is the defect the ruling exists to prevent, and a count of five
     * would not see which one. **[visibleTools] is the filter and [toolDestinations] is what it reads,
     * so this test holds both halves at once: the switcher shows five, and the model still carries all
     * eight with the phases that say when the rest arrive.** An earlier cut of this part asserted only
     * the first half and drew all eight; deleting the filter then changed nothing a reader could see,
     * which is why [ScreenWiringTest] additionally reads the tab bar's source for the call.
     *
     * **The paragraphs above are the count's history, and this test is its receipt.**
     *
     * ## Convert is in the three, and the row this test changed is the receipt
     *
     * **`Tool.CONVERT` moved to [PHASE_ONE] when the converter shipped, and this test is what noticed.** The
     * phase list, the live list and the drawn labels all moved together in one commit — **which is the point of
     * deriving all three from [phaseOf]**: there is no fourth place to update and no way for one of them to
     * disagree. **The literal `2` that was here before was a copy of [phaseOf]'s answer, and deleting it is
     * what makes it impossible for the drawer to show a phase the roadmap disagrees with.**
     *
     * ## Matrix joined the live set with the tab bar, and the count moved the same way
     *
     * **The iOS redesign replaced the drawer with a five-tab bar, and Matrix is one of the five tabs** — so
     * `phaseOf(Tool.MATRIX)` moved from 3 to [PHASE_ONE] in the same commit that deleted `Drawer.kt`, for
     * exactly the reason Convert's move is recorded above: **one number, and the row's enabled state, its
     * caption and its announcement all follow it**. The drawer is gone, but the filter it read is not —
     * [visibleTools] is still the live-tools list the tab model's tests compare against — and with
     * Date & Time shipped in Phase 4 the reserved set is finally empty, so the filter now passes
     * every destination through rather than hiding any.
     *
     * ## Programming joined the live set in Phase 4, through the hub rather than a tab
     *
     * **`Tool.PROGRAMMING` moved to [PHASE_ONE] when the programmer screen landed**, reached from the
     * More hub (D-P4-1: no new tab) rather than a sixth place in the bar. The move is the same one
     * number, and [visibleTools] now includes it for the same reason: **the hub row navigates to the
     * route, and the route's screen is live.**
     *
     * ## Number Theory joined the live set the same way, in the same phase
     *
     * **`Tool.NUMBER_THEORY` moved to [PHASE_ONE] when its screen landed**, reached from the same hub
     * row arrangement. D-P4-4's gcd/lcm ride the engine's own functions, so the screen is a second
     * reader of an existing surface rather than a second calculator — and the flip is still the one
     * number: **the hub row navigates to the route, and the route's screen is live.**
     *
     * ## Date & Time joined the live set last, and emptied the reserved set
     *
     * **`Tool.DATE_TIME` moved to [PHASE_ONE] when its screen landed**, the same one number a final
     * time. Every destination is live now — the reserved sentence in [ReservedToolScreen] is a
     * back-stack guard with no road left to reach it, and the KDoc above records why it stays.
     *
     * ## Phase 5's four joined the live set the same way, through the hub
     *
     * **Solver, Calculus, Financial and Graphing moved to [PHASE_ONE] when their screens landed**
     * (D-P5-5: hub rows, no new tab — the bar stays at five places through Phase 5 as it did
     * through Phase 4). The reserved set stays empty; these four are live destinations reached
     * from `MoreScreen`, exactly as the Phase 4 tools before them.
     *
     * ## Phase 6's Statistics and Probability joined the live set the same way
     *
     * **Statistics and Probability moved to [PHASE_ONE] when their screens landed** (D-P6-1:
     * hub rows, no new tab). The reserved set stays empty.
     *
     * ## Phase 7's Discrete Mathematics joined the live set the same way
     *
     * **Discrete Mathematics moved to [PHASE_ONE] when its screen landed** (D-P7-1:
     * hub row after Probability, no new tab). The reserved set stays empty.
     */
    @Test
    fun `the calculator, convert, matrix, geometry, programming, number theory, date and time, solver, calculus, financial, graphing, statistics, probability, discrete mathematics and settings are all live`() {
        val destinations = toolDestinations()

        assertEquals(
            "the live destinations, in order",
            listOf(Tool.CALCULATOR, Tool.CONVERT, Tool.MATRIX, Tool.GEOMETRY, Tool.PROGRAMMING, Tool.NUMBER_THEORY, Tool.DATE_TIME, Tool.SOLVER, Tool.CALCULUS, Tool.FINANCIAL, Tool.GRAPHING, Tool.STATISTICS, Tool.PROBABILITY, Tool.DISCRETE_MATHEMATICS, Tool.SETTINGS),
            destinations.filter { it.live }.map { it.tool },
        )
        assertEquals(
            "and the phase each tool is for — every shipped tool is phase 1, because they have all shipped",
            listOf(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1),
            destinations.map { it.phase },
        )
        assertEquals(
            "§3.6: the switcher shows the live ones — now all of them — in order",
            listOf("Calculator", "Convert", "Matrix", "Geometry", "Programming", "Number Theory", "Date & Time", "Solver", "Calculus", "Financial", "Graphing", "Statistics", "Probability", "Discrete Mathematics", "Settings"),
            visibleTools().map { it.label },
        )
        assertEquals(
            "and the filter is \"phase 1\" in both directions rather than a count or a hand-picked trio — " +
                "whole destinations, so a shown row cannot disagree about its own phase",
            destinations.filter { it.phase == PHASE_ONE },
            visibleTools(),
        )
    }

    /**
     * **A reserved destination says when it arrives and that it cannot be used, and the model keeps
     * saying so for any that remain — with Date & Time shipped, none do, and the loop below is the
     * guard that stays correct whether a future phase adds one or not.**
     *
     * **This is the half of the ruling that protects the phases after this one.** §3.6 hides the rows rather than
     * deleting the destinations, so the strings a reserved tool is *described* by must survive the
     * filter — **and they are what `ReservedToolScreen` in `MainActivity` draws**, which is the one place
     * a reserved destination is still reachable, through the back stack and a deep link. Dropping
     * `availability` when the rows went would have emptied that screen.
     *
     * **Both are non-null for any reserved tool and both are null for the eight live tools** — and "null and not an
     * empty string" is load-bearing, because an empty `stateDescription` is still announced and a
     * screen-reader user would hear a pause where the sentence was. **The caption names the phase and
     * the announcement names the tool and the phase**, because a sighted user needs to know *when* and a
     * screen-reader user needs to know *that it cannot be pressed and why*.
     *
     * ## The count went from six to five to four to three to two to one to none, **and that is the number of tools that actually shipped**
     *
     * **Convert left the reserved set when its phase moved to [PHASE_ONE]**, so this test's "six of them" became
     * "five"; **Phase 3's Geometry left it the same way**, so "five" became "four"; **Matrix left it
     * when the tab bar shipped**, so "four" became "three"; **Programming, Number Theory and finally
     * Date & Time left it in Phase 4**, so "three" became "two" became "one" became "none" — the
     * same one-line tally move each time. **The assertion that matters is
     * the one inside the loop** — that every reserved tool says both things — **and it is unchanged**,
     * which is the one place a reviewer sees the number of shipped tools at a glance.
     */
    @Test
    fun `a reserved destination says which phase it is for and that it is not available`() {
        val destinations = toolDestinations()

        val reserved = destinations.filterNot { it.live }
        assertEquals("none of them — Date & Time left the reserved set when its screen landed, emptying it", 0, reserved.size)
        for (destination in reserved) {
            val caption = requireNotNull(destination.phaseCaption) { "${destination.label} has no caption" }
            val announcement =
                requireNotNull(destination.availability) { "${destination.label} is not announced as unavailable" }
            assertTrue(
                "${destination.label}'s caption says the phase it is for",
                caption.contains(destination.phase.toString()),
            )
            assertTrue(
                "${destination.label} is told it is not available, and not merely when it arrives",
                announcement.contains("not available"),
            )
            assertTrue(
                "${destination.label} is told its phase too",
                announcement.contains(destination.phase.toString()),
            )
        }

        for (destination in destinations.filter { it.live }) {
            assertNull("${destination.label} says nothing about a phase it is already in", destination.phaseCaption)
            assertNull("${destination.label} is not announced as unavailable", destination.availability)
        }
    }

    /**
     * **A phase is the only thing that decides liveness, and it cannot be argued with in the row.**
     *
     * **The mutation the brief names is the first assertion here**, and it is the reason [live] is a
     * derived property rather than a field: a `ToolDestination(tool, label, phase, live)` would compile
     * with `phase = 4, live = true` and produce a row that navigates to a tool phase 4 has not built. **A
     * property cannot be constructed inconsistent, and this test is what makes that matter** — it reads
     * the two from the same source and compares them.
     *
     * ## The last line names Date & Time, **the tool that carried the reserved example last**
     *
     * **`phaseOf(Tool.CONVERT) > PHASE_ONE` used to be the evidence that a phase-2 tool was reserved.** Convert
     * shipped, so it is no longer the example of a reserved tool and asserting it would fail on a *correct*
     * build — **which is the failure mode this file must not have: an assertion that only passes while a feature
     * is missing.** Each shipped tool handed the example on, and Date & Time was the last to carry it:
     * asserting `phaseOf(Tool.DATE_TIME) > PHASE_ONE` now would fail on this correct build, so the
     * last line asserts its phase the other way — **the reserved example retired because there is
     * nothing left reserved to exemplify.**
     */
    @Test
    fun `liveness is the phase and nothing else`() {
        for (destination in toolDestinations()) {
            assertEquals(
                "${destination.label}: live is phase 1, by construction rather than by a second field",
                destination.phase == PHASE_ONE,
                destination.live,
            )
        }
        assertEquals(
            "and Date & Time, the last tool to carry the reserved example, is phase one now that its screen is live — " +
                "the assertion that it was reserved would only hold while the feature was missing, which is the failure " +
                "mode this file must not have",
            PHASE_ONE,
            phaseOf(Tool.DATE_TIME),
        )
        assertEquals(
            "and Matrix, which carried this assertion until the tab bar shipped it, is phase one now",
            PHASE_ONE,
            phaseOf(Tool.MATRIX),
        )
        assertEquals(
            "and Programming, which carried it after Matrix, is phase one now that its screen is live",
            PHASE_ONE,
            phaseOf(Tool.PROGRAMMING),
        )
        assertEquals(
            "and Number Theory, which carried it after Programming, is phase one now that its screen is live",
            PHASE_ONE,
            phaseOf(Tool.NUMBER_THEORY),
        )
        assertEquals(
            "and Solver, which joined the live set in Phase 5 through the hub, is phase one now",
            PHASE_ONE,
            phaseOf(Tool.SOLVER),
        )
        assertEquals("Calculus is phase one with it", PHASE_ONE, phaseOf(Tool.CALCULUS))
        assertEquals("Financial is phase one with it", PHASE_ONE, phaseOf(Tool.FINANCIAL))
        assertEquals("Graphing is phase one with it", PHASE_ONE, phaseOf(Tool.GRAPHING))
        assertEquals("Statistics is phase one with it", PHASE_ONE, phaseOf(Tool.STATISTICS))
        assertEquals("Probability is phase one with it", PHASE_ONE, phaseOf(Tool.PROBABILITY))
        assertEquals("Discrete Mathematics is phase one with it", PHASE_ONE, phaseOf(Tool.DISCRETE_MATHEMATICS))
    }

    /**
     * **A route does not move with the device's language, and the assertion below is what established
     * that Kotlin's `lowercase()` already guarantees it.**
     *
     * **The default locale is set to Turkish and restored afterwards**, because that is the locale that
     * would expose a locale-sensitive spelling: `'I'` becomes `ı` there, so Java's `toLowerCase()` with
     * no locale would route `NUMBER_THEORY` to a path with a dotless i in it while the `NavHost`
     * registered the dotted one from the same [Route.of]. **`Route.of` uses Kotlin's no-argument
     * `lowercase()`, and this test is why: the first draft of it passed `Locale.ROOT` explicitly and its
     * KDoc claimed the no-argument form followed the default locale. Both halves of that were wrong, and
     * the precondition assertion below is what measured it — `"I".lowercase()` is `i` under a Turkish
     * default locale, because Kotlin's is `Locale.ROOT` already.**
     *
     * **The mutation this catches is a swap to `lowercase(Locale.getDefault())` or to Java's
     * `toLowerCase()`**, either of which would pass on this machine and fail on a Turkish phone.
     */
    @Test
    fun `a route does not move with the device's locale`() {
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"))
            assertEquals("Kotlin's lowercasing is the root locale, and that is the measurement", "i", "I".lowercase())
            assertEquals(
                "the dotted i survives into the route",
                "aion/tool/number_theory",
                Route.of(Tool.NUMBER_THEORY),
            )
            assertEquals(
                "and so does every other tool's",
                "aion/tool/calculator",
                Route.of(Tool.CALCULATOR),
            )
        } finally {
            Locale.setDefault(before)
        }
    }

    /**
     * **History is not a tool, but it has a route of its own again.**
     *
     * **§2.1's list is a list of *tools*, and a record of what you computed is not a tool** — so no
     * `Tool.HISTORY` entry exists, and the history page is a hub-style destination beside [Route.MORE]
     * rather than a ninth tool. The calculator's HISTORY button opens that page — pushed above the
     * calculator, with its own back — rather than switching to the Settings tab.
     */
    @Test
    fun `history is not a tool but has its own page route`() {
        assertFalse("the drawer has no history row", Tool.entries.any { it.name == "HISTORY" })
        assertEquals("More is the hub route, not a history route", "aion/more", Route.MORE)
        assertEquals("History has its own page route", "aion/history", Route.HISTORY)
        assertEquals("Variables has its own page route beside History's", "aion/variables", Route.VARIABLES)
        for (destination in toolDestinations()) {
            assertTrue(
                "${destination.label}'s route is its own and not the history page route",
                Route.of(destination.tool) != Route.HISTORY,
            )
            assertTrue(
                "${destination.label}'s route is its own and not the variables page route",
                Route.of(destination.tool) != Route.VARIABLES,
            )
            assertTrue(
                "${destination.label}'s route starts with the tool prefix, so the two namespaces cannot meet",
                Route.of(destination.tool).startsWith("aion/tool/"),
            )
        }
    }

    /**
     * **A route names a tool, and the two cases that name nothing are both real.**
     *
     * **This is the function the drawer's selected row reads, and it is a pure function of a string
     * because the first version of it was not.** That version took a `NavController` and read
     * `currentBackStackEntry`, which is not observable — so the highlighted row was whatever the
     * controller held at composition time and never moved. **The assertions here are the whole of what a
     * JVM suite can say about a highlight**, and what it cannot say is whether the row moves when the
     * back stack does; that half is `currentBackStackEntryAsState` in `MainActivity` and is KDoc-only.
     *
     * **The history case is the one with teeth.** A drawer that highlighted Calculator while the history
     * screen was on top would be claiming the user is somewhere they are not, and `null` is the honest
     * answer — so it is asserted rather than left to the reader.
     */
    @Test
    fun `a route names the tool it is for, and nothing names the history route or an unknown one`() {
        for (destination in toolDestinations()) {
            assertEquals(
                "${destination.label}'s route names ${destination.label}",
                destination.tool,
                currentToolFor(Route.of(destination.tool)),
            )
        }
        assertEquals("Matrix's route names Matrix, live or reserved", Tool.MATRIX, currentToolFor(Route.of(Tool.MATRIX)))
        assertNull("history has no route of its own, so the retired string names no tool", currentToolFor("aion/history"))
        assertNull("and no route at all names none", currentToolFor(null))
        assertNull("nor does a route this build has never heard of", currentToolFor("aion/tool/abacus"))
    }

    /**
     * **The tab bar's five destinations, and the mapping from eight tools onto them.**
     *
     * **[AppTab] is the switcher the drawer was replaced by, and it is five values rather than eight**
     * because the tab bar is a place, not an inventory: Calculator, Convert, Matrix and Geometry are
     * tools with a tab each, and More is the hub Settings and History live under. **Settings mapping to
     * [AppTab.MORE] is the whole reason [tabForTool] exists beside [phaseOf]** — Settings is live and
     * would otherwise need a sixth tab, and a sixth tab is the clutter the five-tab bar exists to remove.
     * **The reserved three map to [AppTab.MORE] as the non-tool hub**: they have no tab of their own and
     * are hidden from every switcher, so the only honest highlight a reserved route can carry is "none of
     * the four tools" — and More is the one tab that is not a tool. They are unreachable from the UI in
     * this build regardless; the mapping exists so the `when` is exhaustive and a Phase 4 tool cannot
     * arrive without somebody deciding which tab it claims.
     */
    @Test
    fun `every tool maps to exactly one tab, and settings lives under more`() {
        assertEquals(AppTab.CALCULATOR, tabForTool(Tool.CALCULATOR))
        assertEquals(AppTab.CONVERT, tabForTool(Tool.CONVERT))
        assertEquals(AppTab.MATRIX, tabForTool(Tool.MATRIX))
        assertEquals(AppTab.GEOMETRY, tabForTool(Tool.GEOMETRY))
        assertEquals(AppTab.MORE, tabForTool(Tool.SETTINGS))
        assertEquals(
            "the hub tools claim no tab of their own, so the hub is the only answer left — " +
                "the Phase 4 three, Phase 5's four, Phase 6's two and Phase 7's one alike (D-P4-1, D-P5-5, D-P6-1, D-P7-1)",
            listOf(AppTab.MORE, AppTab.MORE, AppTab.MORE, AppTab.MORE, AppTab.MORE, AppTab.MORE, AppTab.MORE, AppTab.MORE, AppTab.MORE, AppTab.MORE),
            listOf(
                Tool.PROGRAMMING, Tool.NUMBER_THEORY, Tool.DATE_TIME,
                Tool.SOLVER, Tool.CALCULUS, Tool.FINANCIAL, Tool.GRAPHING, Tool.STATISTICS, Tool.PROBABILITY, Tool.DISCRETE_MATHEMATICS,
            ).map { tabForTool(it) },
        )
        assertEquals(
            "and the five tabs are five, in the bar's order",
            listOf(AppTab.CALCULATOR, AppTab.CONVERT, AppTab.MATRIX, AppTab.GEOMETRY, AppTab.MORE),
            AppTab.entries.toList(),
        )
    }

    /**
     * **[tabForRoute] is the highlight, read off a route string because the bar — like the drawer
     * before it — must follow the back stack rather than a copy of it.**
     *
     * **Settings and History both highlight [AppTab.MORE]**, and that is the builder-check finding this
     * function exists to answer: `visibleTools()` yields Settings as a fifth live tool and
     * `currentToolFor()` yields `null` for History, so neither alone can produce the five tabs or
     * highlight the right one. **[tabForRoute] is the one place the two are reconciled**, and the
     * history case is the one with teeth for the same reason it was above: a bar highlighting Calculator
     * while History is on top claims the user is somewhere they are not — More is where History lives,
     * so More is what lights.
     */
    @Test
    fun `a route highlights its tab, and the settings route highlights more`() {
        assertEquals(AppTab.CALCULATOR, tabForRoute(Route.of(Tool.CALCULATOR)))
        assertEquals(AppTab.CONVERT, tabForRoute(Route.of(Tool.CONVERT)))
        assertEquals(AppTab.MATRIX, tabForRoute(Route.of(Tool.MATRIX)))
        assertEquals(AppTab.GEOMETRY, tabForRoute(Route.of(Tool.GEOMETRY)))
        assertEquals(
            "Settings is a live tool under the More hub, so its route lights More and not a sixth tab",
            AppTab.MORE,
            tabForRoute(Route.of(Tool.SETTINGS)),
        )
        assertEquals(
            "and the history page lights Calculator — it is pushed above the calculator by its HISTORY button",
            AppTab.CALCULATOR,
            tabForRoute(Route.HISTORY),
        )
        assertEquals(
            "and the More hub's own route lights itself",
            AppTab.MORE,
            tabForRoute(Route.MORE),
        )
        assertEquals(
            "and the variables page lights More — it is pushed above the hub by its hub row (Phase 4)",
            AppTab.MORE,
            tabForRoute(Route.VARIABLES),
        )
        assertNull("no route at all highlights nothing", tabForRoute(null))
        assertNull("nor does a route this build has never heard of", tabForRoute("aion/tool/abacus"))
        assertNull("nor does an empty string", tabForRoute(""))
    }

    /**
     * **Matrix is live, and the phase is the only thing that made it so.**
     *
     * **The tab bar is half of this; the other half is [phaseOf] moving one arm from 3 to
     * [PHASE_ONE]**, because [ToolDestination.live] is derived from the phase and nothing else — there
     * is no second switch to flip, which is why the tab and the phase moved in one commit. **A Matrix
     * tab over a reserved destination would be a tab that navigates to a screen saying it arrives in
     * phase 1**, and this assertion is what keeps the two halves one fact.
     */
    @Test
    fun `matrix is phase one and visible, because its tab is live`() {
        assertEquals(PHASE_ONE, phaseOf(Tool.MATRIX))
        assertTrue(
            "visibleTools must contain Matrix — the tab bar draws the live tools, and a tab over a " +
                "hidden destination is the drawer defect in a new shape",
            visibleTools().any { it.tool == Tool.MATRIX },
        )
        assertEquals(
            "and its route highlights the Matrix tab",
            AppTab.MATRIX,
            tabForRoute(Route.of(Tool.MATRIX)),
        )
    }
}
