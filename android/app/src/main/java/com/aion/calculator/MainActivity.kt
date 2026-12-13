package com.aion.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.theme.motionEnabled
import com.aion.calculator.designsystem.token.AionMotion
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.di.LocalAppContainer
import com.aion.calculator.history.HistoryStore
import com.aion.calculator.navigation.AppTab
import com.aion.calculator.navigation.Route
import com.aion.calculator.navigation.Tool
import com.aion.calculator.navigation.ToolDestination
import com.aion.calculator.navigation.labelOf
import com.aion.calculator.navigation.phaseOf
import com.aion.calculator.navigation.tabForRoute
import com.aion.calculator.navigation.toolDestinations
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.settings.ScreenFrame
import com.aion.calculator.settings.SettingsStore
import com.aion.calculator.settings.frameFor
import com.aion.calculator.ui.AppTabBar
import com.aion.calculator.ui.CalculatorScreen
import com.aion.calculator.ui.ConvertScreen
import com.aion.calculator.ui.GeometryScreen
import com.aion.calculator.ui.HistoryScreen
import com.aion.calculator.ui.MatrixScreen
import com.aion.calculator.ui.MoreScreen
import com.aion.calculator.ui.DateTimeScreen
import com.aion.calculator.ui.NumberTheoryScreen
import com.aion.calculator.ui.ProgrammerScreen
import com.aion.calculator.ui.CalculusScreen
import com.aion.calculator.ui.FinancialScreen
import com.aion.calculator.ui.GraphingScreen
import com.aion.calculator.ui.SolverScreen
import com.aion.calculator.ui.DiscreteScreen
import com.aion.calculator.ui.ProbabilityScreen
import com.aion.calculator.ui.StatisticsScreen
import com.aion.calculator.ui.ScreenHeader
import com.aion.calculator.ui.SettingsScreen
import com.aion.calculator.ui.UpdateDialog
import com.aion.calculator.ui.VariablesScreen
import com.aion.calculator.ui.WordmarkCaption
import com.aion.calculator.update.GithubReleaseTransport
import com.aion.calculator.update.SharedPreferencesUpdateStateStore
import com.aion.calculator.update.SystemApkInstaller
import com.aion.calculator.update.UpdateChecker
import com.aion.calculator.update.UpdateController
import com.aion.calculator.update.installedVersionName
import java.io.File

/**
 * The window: the container and the settings, and **the frame that is drawn before the settings have
 * been read.**
 *
 * ## The gate, and what is drawn in its place
 *
 * **Settings load asynchronously and the calculator needs them on frame one.** The angle lives in a
 * shared mutable `EvalContext` whose only writer is `CalculatorCore.evaluate`, which re-asserts the
 * state's unit on *every* recomputation — **so a settings value arriving after the calculator is on
 * screen does not merely paint a label, it changes the value the next preview computes.** A calculator
 * that draws `DEG` and then flips to `RAD` is the user reading the wrong unit, twice, and the second
 * one is a number. `frameFor` is the decision; the `when` below is the obeying of it.
 *
 * **What is drawn during the wait: the app's own backdrop and its own caption. No keypad.**
 *
 * - **Not nothing, because the read is a file read and a parse — a few milliseconds — and a window
 *   painted by nothing is a colour flash.** The frame below is painted in the calculator's *own*
 *   surface and aurora, so what the user sees first is what the screen looks like.
 * - **Not a spinner, and that is the load-bearing exclusion.** An indeterminate spinner says "a length of
 *   work is unknown", and on a screen whose job is to be **instantly tappable** a moving element is a
 *   promise about a wait the user did not ask for; it also replaces a surface the user has seen every
 *   other time they opened the app with a shape that means nothing here.
 * - **Not the calculator with its keys drawn and disabled**, which is the shape this screen's own KDoc
 *   calls "reads as broken": a row of keys that look tappable and do nothing. **Not the calculator with
 *   its keys drawn and live either**, which is the wrong-unit defect the gate exists to prevent.
 *
 * **The colour settles at most once, and it is not the same kind of defect as the unit.** The theme is
 * one of the five values being waited for, so **this frame cannot know it** — it uses
 * `isSystemInDarkTheme()`, which is available synchronously. A user whose stored theme differs from
 * their system configuration therefore sees the surface settle once. **That asymmetry is the argument
 * for the gate rather than against it**: the theme is a colour and the worst case is one repaint of a
 * background, while the unit is a number the user's next keystroke is interpreted by, and the worst case
 * is an answer to a question they did not ask.
 *
 * ## What this file does not decide
 *
 * **The precedence between this store and the `SavedStateHandle` is not here.** It is
 * `com.aion.calculator.settings.initialState`, one pure function, and `SettingsPrecedenceTest` pins it.
 * **Whether the screen *obeys* the gate is not provable from a JVM suite** — that needs Compose UI
 * testing, which this project has ruled out twice — so what is pinned here is the decision and what is
 * argued here is the wiring, and the two are recorded as different kinds of claim.
 *
 * ## Navigation, and what it cost to arrive
 *
 * **The gate is outside the drawer and outside the graph on purpose.** `frameFor` decides once, above
 * both, so there is no frame in which the calculator is composed in a unit the user has already changed
 * and no frame in which a route is reachable before the settings behind it have been read.
 *
 * **The graph is a list and the reserved routes are real.** `composable` is called once per
 * `toolDestinations()` entry and once for the history route, so §3.6's "every other tool route declared
 * but not yet implemented" is true of the graph and not only of a comment. **The six that are not built
 * land on a screen that says which phase they are for** rather than on a `NavHost` that throws
 * "destination not found", because a declared route that crashed would not be a reserved graph shape.
 *
 * **What this cost, honestly: one dependency, one dependency's transitive set, and a file that no longer
 * has one `when`.** `navigation-compose` 2.8.0 was already pinned in the version catalogue before this
 * part and is now on `:app`'s classpath; **nothing this project already pinned moved version, measured
 * by diffing the resolved graph** (see `app/build.gradle.kts`). What it bought is what it was always
 * for: a rename of a route is a compile error, the back stack is the platform's rather than a
 * `rememberSaveable` enum, and the six reserved tools have somewhere to arrive.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // **Edge-to-edge, and the screen compensates for it — all three sides, including the bottom.**
        // Nothing below this line reads an inset, and the layout sample is the only thing on screen
        // that could: it pads its column by `WindowInsets.systemBars` unioned with `displayCutout`,
        // limited to `Top + Horizontal + Bottom`. **An earlier version of this comment said the bottom
        // was deliberately excluded and named design spec §2's D10 as the reason, and both halves were
        // wrong** — the sample applies it, and D10 is the ruling a device render overruled: the bottom
        // three keys sat under the navigation bar and could not be tapped. See `sampleInsets`' own
        // KDoc for the whole of that, which is where the cost and the lesson are recorded. Deleting this
        // call would not be a visual change — the content would simply stop being compensated, which is
        // the one thing ruling 5 exists to prevent.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // **The container is read from the application and published here, and this line is what made
        // `AppContainer` reachable at all.** `LocalAppContainer` had been declared with a default that
        // throws, and the screen that reads it had nothing to read: the graph was built by
        // `AionApplication`'s eager `container` access and then unreachable, so the lifetime decision
        // the container's own KDoc exists to record was being paid for on every launch and used for
        // nothing. **The cast is to `AionApplication` and not to a container field**, because
        // `android:name=".AionApplication"` in the manifest is the only wiring there is — a framework
        // builds the Application before any Kotlin here runs — and a wrong `application` would be a
        // manifest change this file cannot see. It throws rather than falling back, which is the same
        // choice `LocalAppContainer`'s default makes for the same reason: a missing container would
        // otherwise be a fresh calculator and a lost session.
        val application = application as AionApplication
        val container = application.container
        val store = application.settingsStore
        val history = application.historyStore
        setContent {
            // **`initial = null` is the gate, and it is a value rather than a flag.** There is no
            // "have the settings arrived" boolean anywhere in this file — the flow's own emission is the
            // answer, so a reader cannot find a flag that a late arrival fails to set. `null` means "not
            // read yet", which is also what a store that has nothing says on its first emission, and the
            // two are the same case.
            //
            // **`collectAsStateWithLifecycle` rather than `collectAsState`,** so collection stops when the
            // activity stops and the frame it is driving is never drawn behind a background app.
            val settings by store.settings.collectAsStateWithLifecycle(initialValue = null)
            // **The navigation graph and the floating tab bar, and neither keeps a second copy of
            // "where the user is".** The graph is built from `toolDestinations()`; the bar's lit tab
            // is `tabForRoute` read off `currentBackStackEntryAsState()` below. The drawer this file
            // used to wrap around the graph is gone — the redesign replaced it with the five-tab bar
            // — so there is no drawer state, no open/close coroutine, and no `onOpenDrawer` asking a
            // screen to open a switcher that no longer exists.
            val navController = rememberNavController()
            CompositionLocalProvider(LocalAppContainer provides container) {
                // **The switch, and it is exhaustive over [ScreenFrame] so a third case cannot be added
                // without a decision.** `CalculatorScreen` and `SettingsScreen` are not composed at all
                // while the answer is [ScreenFrame.Waiting], so there is no frame in which either is in a
                // unit the user has already changed — not a dimmed one, not an invisible one, not one
                // composited and then covered. **The gate therefore covers the History screen too, which
                // is the reason it is outside the `when` below rather than inside it**: a history list
                // drawn in the wrong theme, showing a time formatted for the wrong zone, is the same
                // defect as a calculator in the wrong unit.
                // **The back stack as a `State`, and this is a fix rather than a convenience.**
                // `navController.currentBackStackEntry` is not observable: reading it in a composition
                // gives whatever the controller held *at that composition*, with nothing to invalidate
                // it, so a highlight read from it would stay on whichever tab was current when the bar
                // was first composed. `currentBackStackEntryAsState` is a `State<NavBackStackEntry?>`
                // and a `popBackStack` moves it, which is the whole of "the lit tab follows the screen".
                val backStackEntry by navController.currentBackStackEntryAsState()
                when (val frame = frameFor(settings)) {
                    is ScreenFrame.Waiting -> SettingsWaitFrame()
                    is ScreenFrame.Ready -> AionTheme(
                        mode = frame.settings.themeMode,
                        duo = frame.settings.accentDuo,
                    ) {
                        // **The pending expression, held here because neither screen can hold it.**
                        // Matrix sets it and asks for the Calculator tab; the calculator is the
                        // graph's start destination, so its ViewModel is retained and no factory
                        // ever re-runs to receive a constructor argument. It lives one level above
                        // the graph, is applied exactly once by `CalculatorScreen`, and is cleared
                        // there — a value held by either screen would outlive the navigation that
                        // produced it or die with the composition that needed it.
                        var pendingCalculatorExpression by remember { mutableStateOf<String?>(null) }
                        // **Whether a numeric sheet is up, held here because the bar is here.**
                        // Convert and Geometry report their keypad sheets into this one boolean,
                        // each from the very fact that already drives its sheet's `visible`
                        // argument — Convert's `keypadOpen`, Geometry's focused input — so the
                        // bar cannot disagree with the sheet it hides beside. Task 5 of the
                        // redesign consumes Task 2's `visible` seam this way: while a modal
                        // keypad is up, the capsule leaves rather than standing as a second
                        // answer to "what can I press right now". The picker sheets are lists,
                        // not keyboards, and do not report here.
                        var numericSheetOpen by remember { mutableStateOf(false) }
                        // **The launch-time update check, held here because the root is the only
                        // place that outlives every screen.** One store and one transport instance
                        // are shared by the checker and the controller built over them, so the
                        // throttle and snooze state the checker reads and the state the controller
                        // writes are one persisted answer rather than two. Both are built over
                        // `applicationContext`, because a controller remembered here for the
                        // process's life must not hold this activity hostage past its own — the
                        // same ruling Task 5's About section makes for its own controller.
                        //
                        // **Once per process, by the effect's key.** `LaunchedEffect` keyed on the
                        // remembered controller runs when that instance first composes and not on
                        // recompositions or tab switches over it, so launch asks the question once;
                        // where a restart or recreation does re-run the effect, the checker's own 24-hour
                        // throttle and the user's snooze — decided inside the checker, never
                        // re-decided here — are the backstop that keeps that re-ask silent.
                        //
                        // **Silent unless `Available`, and behind the settings gate.** The
                        // controller maps every other outcome of the automatic check back to
                        // `Idle` with nothing shown and nothing recorded, so nobody is interrupted
                        // by a question they did not pose; and this wiring sits inside
                        // `ScreenFrame.Ready`'s `AionTheme` block, beside the graph, so the dialog
                        // that hosts an available release draws in the user's stored theme over
                        // whichever screen is up — rather than in the system theme the pre-gate
                        // frame is confined to, because the stored one has been read by now.
                        // Settings' About keeps its own controller (Task 5); the two share only
                        // the persisted prefs, which is the point — merging them would thread
                        // updater wiring through Settings to solve a sharing the store already
                        // provides.
                        val updateStore = remember { SharedPreferencesUpdateStateStore(applicationContext) }
                        val updateTransport = remember { GithubReleaseTransport() }
                        val updateController = remember {
                            UpdateController(
                                checker = UpdateChecker(updateTransport, updateStore),
                                store = updateStore,
                                transport = updateTransport,
                                installer = SystemApkInstaller,
                                updatesDir = File(applicationContext.cacheDir, "updates"),
                                currentVersion = installedVersionName(applicationContext),
                            )
                        }
                        LaunchedEffect(updateController) { updateController.autoCheck(System.currentTimeMillis()) }
                        UpdateDialog(updateController)
                        // **The bar is in the layout, below the graph, rather than floating over it.**
                        // A bar laid over content would cover the calculator's bottom key row — the one
                        // place in this app where "covered" means "untappable", and the defect the
                        // keypad's height budget exists to prevent. In the layout it still reads as a
                        // floating capsule (its own margins and radius on the theme base) and covers
                        // nothing: every screen simply becomes shorter by the bar's height.
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AionTheme.colors.bgBase),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                        // **The graph's transitions, and the swap's own tokens.** Switching tools
                        // is a change of place, not a change of level, so the travel is horizontal
                        // — the incoming screen arrives from the side the drawer stands on offset
                        // by an eighth of the width, never the third of the screen the motion
                        // rules put a ceiling on — and the `swapEnter`/`swapExit` pair is the
                        // horizontal pair the design system already publishes for exactly that
                        // reading. The fade rides its own tokens ([AionMotion.panelFade] in,
                        // [AionMotion.panelExit] out) so entrance and exit keep the asymmetry
                        // every other pair in the table holds. Pop reverses the direction: back
                        // returns the screen the way it came. Under reduced motion all four are
                        // `None` and the tool simply swaps, which is the `None` spelling this
                        // API takes.
                        val motion = motionEnabled
                        NavHost(
                            navController = navController,
                            startDestination = Route.of(Tool.CALCULATOR),
                            enterTransition = {
                                if (motion) {
                                    fadeIn(AionMotion.panelFade) +
                                        slideInHorizontally(AionMotion.swapEnter) { it / 8 }
                                } else {
                                    EnterTransition.None
                                }
                            },
                            exitTransition = {
                                if (motion) {
                                    fadeOut(AionMotion.panelExit) +
                                        slideOutHorizontally(AionMotion.swapExit) { -it / 8 }
                                } else {
                                    ExitTransition.None
                                }
                            },
                            popEnterTransition = {
                                if (motion) {
                                    fadeIn(AionMotion.panelFade) +
                                        slideInHorizontally(AionMotion.swapEnter) { -it / 8 }
                                } else {
                                    EnterTransition.None
                                }
                            },
                            popExitTransition = {
                                if (motion) {
                                    fadeOut(AionMotion.panelExit) +
                                        slideOutHorizontally(AionMotion.swapExit) { it / 8 }
                                } else {
                                    ExitTransition.None
                                }
                            },
                        ) {
                            // **One registration per tool, from the same list [Tool.entries] derives.**
                            // §3.6 asked for every tool route declared but not yet implemented, and this
                            // is how "declared" is true rather than aspirational: the reserved routes
                            // exist in the graph and land on a screen that says so. **A tool that arrives
                            // is a new `when` arm in [ToolScreen] and nothing else** — its route and its
                            // graph entry are derived from [Tool], and its tab from `tabForTool`.
                            toolDestinations().forEach { destination ->
                                composable(Route.of(destination.tool)) {
                                    ToolScreen(
                                        tool = destination.tool,
                                        settings = frame.settings,
                                        store = store,
                                        history = history,
                                        navController = navController,
                                        pendingCalculatorExpression = pendingCalculatorExpression,
                                        onPendingCalculatorExpressionConsumed = {
                                            pendingCalculatorExpression = null
                                        },
                                        onOpenInCalculator = { expression ->
                                            pendingCalculatorExpression = expression
                                            openTab(navController, AppTab.CALCULATOR)
                                        },
                                        onNumericSheetVisibilityChanged = { numericSheetOpen = it },
                                    )
                                }
                            }
                            // **More is a hub and is not a tool**, so it is registered beside the
                            // eight rather than inside the loop: the tab bar's fifth place is where
                            // Settings lives, not a ninth entry in [Tool] inventing a roadmap tool
                            // for it. History and Variables are pages of their own beside it
                            // (below), pushed above whichever screen asked for them.
                            composable(Route.MORE) {
                                MoreScreen(
                                    settings = frame.settings,
                                    onOpenSettings = {
                                        navController.navigate(Route.of(Tool.SETTINGS)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenHistory = {
                                        navController.navigate(Route.HISTORY) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenProgramming = {
                                        navController.navigate(Route.of(Tool.PROGRAMMING)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenNumberTheory = {
                                        navController.navigate(Route.of(Tool.NUMBER_THEORY)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenDateTime = {
                                        navController.navigate(Route.of(Tool.DATE_TIME)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenSolver = {
                                        navController.navigate(Route.of(Tool.SOLVER)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenCalculus = {
                                        navController.navigate(Route.of(Tool.CALCULUS)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenFinancial = {
                                        navController.navigate(Route.of(Tool.FINANCIAL)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenGraphing = {
                                        navController.navigate(Route.of(Tool.GRAPHING)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenStatistics = {
                                        navController.navigate(Route.of(Tool.STATISTICS)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenProbability = {
                                        navController.navigate(Route.of(Tool.PROBABILITY)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenDiscreteMathematics = {
                                        navController.navigate(Route.of(Tool.DISCRETE_MATHEMATICS)) {
                                            launchSingleTop = true
                                        }
                                    },
                                    onOpenVariables = {
                                        navController.navigate(Route.VARIABLES) {
                                            launchSingleTop = true
                                        }
                                    },
                                )
                            }
                            // **History is its own page, not a tool** — beside the hub rather
                            // than inside the tool loop, pushed above the calculator by its
                            // HISTORY button and above the hub by its History row.
                            composable(Route.HISTORY) {
                                HistoryScreen(
                                    settings = frame.settings,
                                    history = history,
                                    clearScope = lifecycleScope,
                                    onClose = { navController.popBackStack() },
                                )
                            }
                            // **Variables is its own page, not a tool** — beside History's page
                            // rather than inside the tool loop, pushed above the hub by its hub
                            // row. Using a variable hands its name to the calculator as the
                            // pending expression and switches to the Calculator tab, the Matrix
                            // arm's handoff restated over the name the panel bound.
                            composable(Route.VARIABLES) {
                                VariablesScreen(
                                    settings = frame.settings,
                                    onClose = { navController.popBackStack() },
                                    onUseVariable = { name ->
                                        pendingCalculatorExpression = name
                                        openTab(navController, AppTab.CALCULATOR)
                                    },
                                    onNumericSheetVisibilityChanged = { numericSheetOpen = it },
                                )
                            }
                            }
                            }
                            AppTabBar(
                                selected = tabForRoute(backStackEntry?.destination?.route),
                                onSelect = { tab -> openTab(navController, tab) },
                                visible = !numericSheetOpen,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The screen a tool's route lands on, and **the one place the two live tools are told apart.**
 *
 * **The `else` is a reserved tool and not a mistake, and it is the arm that makes the six reserved
 * routes safe to declare.** §3.6's reason for declaring them is to reserve the graph shape now rather
 * than restructure it in phase 2, and a declared route that crashed would defeat it — so a reserved
 * destination lands on a screen that says which phase it is for rather than on a `NavHost` that throws
 * "destination not found". **The drawer does not offer it at all** (`visibleTools` is what the drawer
 * reads, so a reserved destination has no row), so this arm is unreachable from the UI in phase 1 and
 * is here for the back stack, a deep link and the next part.
 *
 * **The back stack is popped rather than navigated**, so a reserved destination's own back affordance
 * goes where the user came from, and the history screen's `popBackStack` in the graph above is the same
 * call for the same reason.
 */
@Composable
private fun ToolScreen(
    tool: Tool,
    settings: AppSettings,
    store: SettingsStore,
    history: HistoryStore,
    navController: NavHostController,
    pendingCalculatorExpression: String?,
    onPendingCalculatorExpressionConsumed: () -> Unit,
    onOpenInCalculator: (String) -> Unit,
    onNumericSheetVisibilityChanged: (Boolean) -> Unit,
) = when (tool) {
    Tool.CALCULATOR -> CalculatorScreen(
        settings = settings,
        store = store,
        history = history,
        onOpenHistory = { navController.navigate(Route.HISTORY) },
        pendingExpression = pendingCalculatorExpression,
        onPendingExpressionConsumed = onPendingCalculatorExpressionConsumed,
    )

    Tool.SETTINGS -> SettingsScreen(settings = settings, store = store) {
        navController.popBackStack()
    }

    /**
     * The converter, **and the arm Phase 2 added.**
     *
     * **It is handed [HistoryStore] and not a [com.aion.calculator.history.ConversionStore] of its own,
     * because the two live in one database and Room's own rule forbids two `RoomDatabase` instances opening
     * one file.** So the converter reaches its store through `history.conversions()`, which builds it lazily
     * over the database the calculator already opened — **and that is why this arm has one new argument
     * rather than two new ones.** A separate `ConversionStore` parameter would have been a second handle on
     * the same file, which is the two-tiers-disagreeing shape `AppContainer`'s KDoc exists to prevent.
     *
     * **Two destinations and no special-casing**, for `ToolScreen`'s own stated reason: the converter's
     * header closes back to the drawer and its own drawer button asks for the drawer, **which is exactly what
     * `CalculatorScreen` does** — so the two screens differ in what they draw and not in how they are reached.
     */
    Tool.CONVERT -> ConvertScreen(
        settings = settings,
        conversions = history.conversions(),
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The geometry screen, **and the arm Phase 3 added** — the same shape as the converter's:
     * settings for the theme, no store, `onClose` back to the drawer. **No history store, because
     * geometry writes none** — the live figures are read, not recorded — and that absence is the
     * spec's own (§10.2: this phase changes no storage policy).
     */
    Tool.GEOMETRY -> GeometryScreen(
        settings = settings,
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The Matrix workbench, **and the arm the redesign added** — the converter's shape again:
     * settings for the theme, the history store because a settled operation records there, and
     * [onOpenInCalculator] because its result opens as the calculator's current line. **No
     * calculator core**: the workbench evaluates through the engine directly, so there is no
     * ViewModel to hand it and no second expression path to keep in step.
     */
    Tool.MATRIX -> MatrixScreen(
        settings = settings,
        history = history,
        onOpenInCalculator = onOpenInCalculator,
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The programmer, **and the first arm reached from the hub rather than a tab** (Phase 4,
     * D-P4-1) — the converter's shape again: settings for the theme, no store, because the
     * programmer writes no history rows, and [onOpenInCalculator] because its signed decimal
     * opens as the calculator's current line, the Matrix arm's handoff restated.
     */
    Tool.PROGRAMMING -> ProgrammerScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
        onOpenInCalculator = onOpenInCalculator,
    )

    /**
     * The number-theory screen, **and the second arm reached from the hub** (Phase 4, D-P4-1) —
     * the converter's shape: settings for the theme and no store, because number theory writes
     * no history rows. Its core comes from the container, whose fourth context is the tool's own.
     */
    Tool.NUMBER_THEORY -> NumberTheoryScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The date-and-time screen, **and the last arm reached from the hub** (Phase 4, D-P4-1) —
     * the converter's shape: settings for the theme and no store, because dates write no
     * history rows. Its core is a stateless object, so there is no container field to hand it.
     */
    Tool.DATE_TIME -> DateTimeScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The solver, **and the first arm of Phase 5 reached from the hub** (D-P5-5) — the
     * programmer's shape: settings for the theme, no store, because the solver writes no
     * history rows, and [onOpenInCalculator] because its root opens as the calculator's
     * current line. Its core comes from the container, whose fifth context is the tool's own.
     */
    Tool.SOLVER -> SolverScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
        onOpenInCalculator = onOpenInCalculator,
    )

    /**
     * The calculus screen, **the second arm of Phase 5 reached from the hub** (D-P5-5) — the
     * solver's shape without the handoff: settings for the theme, no store, because calculus
     * writes no history rows. Its core comes from the container, whose sixth context is the
     * tool's own.
     */
    Tool.CALCULUS -> CalculusScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The financial screen, **the third arm of Phase 5 reached from the hub** (D-P5-5) — the
     * date-and-time shape: settings for the theme and no store, because money answers write
     * no history rows. Its core is a stateless object, so there is no container field to
     * hand it.
     */
    Tool.FINANCIAL -> FinancialScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The graphing screen, **the fourth arm of Phase 5 reached from the hub** (D-P5-5) — the
     * calculus shape: settings for the theme, no store, because a sampled series writes no
     * history rows. Its core comes from the container, whose seventh context is the tool's own.
     */
    Tool.GRAPHING -> GraphingScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The statistics screen, **the first arm of Phase 6 reached from the hub** (D-P6-1) — the
     * financial shape: settings for the theme and no store, because statistics answers write
     * no history rows. Its core is a stateless object, so there is no container field to
     * hand it.
     */
    Tool.STATISTICS -> StatisticsScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The probability screen, **the second arm of Phase 6 reached from the hub** (D-P6-1) —
     * the statistics shape: settings for the theme and no store, because probability answers
     * write no history rows. Its core is a stateless object, so there is no container field
     * to hand it.
     */
    Tool.PROBABILITY -> ProbabilityScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    /**
     * The discrete mathematics screen, **the arm of Phase 7 reached from the hub** (D-P7-1) —
     * the probability shape: settings for the theme and no store, because discrete answers
     * write no history rows. Its core is a stateless object, so there is no container field
     * to hand it.
     */
    Tool.DISCRETE_MATHEMATICS -> DiscreteScreen(
        settings = settings,
        onClose = { navController.popBackStack() },
        onNumericSheetVisibilityChanged = onNumericSheetVisibilityChanged,
    )

    else -> ReservedToolScreen(tool = tool, settings = settings, onClose = { navController.popBackStack() })
}

/**
 * Navigate to a tab, **the standard bottom-bar shape: pop to the graph start, save and restore state.**
 *
 * **`popUpTo` the start destination with `saveState`, then `restoreState` on the way in** — the
 * arrangement every bottom bar in the platform guidance uses, and the one that makes switching tabs a
 * change of place rather than a growing stack: Calculator → Convert → Geometry leaves Calculator at
 * the root with the other two saved, so system back from any tab returns to Calculator instead of
 * walking backwards through every tab the user tapped. **`launchSingleTop` stays**, because tapping
 * the tab already on top must not push a second copy of it either.
 *
 * **The route is derived from the tab in one `when` here and nowhere else**, mirroring [tabForTool]:
 * More is a hub with a route of its own, and the four tool tabs are their tools' routes. A tab added
 * to [AppTab] without a route here fails to compile, which is the same exhaustive discipline the
 * navigation model uses everywhere else.
 */
private fun openTab(navController: NavHostController, tab: AppTab) {
    val route = when (tab) {
        AppTab.CALCULATOR -> Route.of(Tool.CALCULATOR)
        AppTab.CONVERT -> Route.of(Tool.CONVERT)
        AppTab.MATRIX -> Route.of(Tool.MATRIX)
        AppTab.GEOMETRY -> Route.of(Tool.GEOMETRY)
        AppTab.MORE -> Route.MORE
    }
    navController.navigate(route) {
        popUpTo(navController.graph.startDestinationId) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * A tool this build has not shipped, drawn as such.
 *
 * **It exists so the six reserved routes are destinations rather than traps**, and it says the one thing
 * that is certainly true: the phase it is for. **The drawer does not list a reserved tool** — there is
 * no row for it to press, rather than a row that is dimmed and refuses — and it is not an error state,
 * so nothing here is the coral treatment. **A person who reaches it has found a gap in the drawer, not
 * a bug in the app**, which is the outcome the screen is designed for.
 *
 * **[settings.themeMode] and not `ThemeMode.DARK`, and the gate is what makes that available.** This
 * screen is inside the `ScreenFrame.Ready` branch, so the stored theme has been read by the time it
 * composes — **a hard-coded dark theme here would be the "drawn in the wrong theme" defect the gate
 * exists to prevent, reintroduced on the one screen that is composed after the gate.** It is drawn in
 * `frameFor`'s terms, not `isSystemInDarkTheme`'s: the user chose this theme, and a screen they reach by
 * accident should not be the one place the choice is ignored.
 *
 * **The phase is drawn from [phaseOf] and not written here**, for the reason every other row of the
 * drawer's content is: the number lives in one place and the phase table is §2's, not this file's.
 */
@Composable
private fun ReservedToolScreen(tool: Tool, settings: AppSettings, onClose: () -> Unit) {
    // **The destination is built from the two pure functions rather than looked up in the drawer list**,
    // so the sentence this screen draws is the *same string* the drawer's row announces — one source,
    // two readers. `toolDestinations()` would have worked too and would have made a reader wonder what
    // happens if the tool is absent from it, which cannot happen and is not worth a `!!`.
    val destination = ToolDestination(tool = tool, label = labelOf(tool), phase = phaseOf(tool))
    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        Box(modifier = Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    ScreenHeader(title = destination.label, onClose = onClose)
                    Text(
                        // **The same sentence a screen reader would have heard on the drawer's row, had the drawer
                        // drawn one** — which is why it is `availability` and not a caption written here:
                        // a person who reached this screen by a route the drawer does not offer must be
                        // told the same thing the drawer would have told them.
                        // **And it goes through the fallback like every other `Text`, which is how this
                        // site was found**: it is a string this module composes at runtime out of a tool's
                        // name and a phase number, so nothing in the design system can enumerate it — and
                        // `TextFaceWiringTest` is what holds it to the same rule as the rest. `Text` is
                        // imported here only by this file's two sites, which is what made them easy to
                        // leave behind.
                        text = AionTheme.typography.displayText(
                            destination.availability.orEmpty(),
                            AionTypeScale.drawerItem,
                        ),
                        color = AionTheme.colors.textSecondary,
                        style = AionTheme.typography.drawerItem,
                    )
                }
            }
        }
    }
}

/**
 * The frame drawn while the settings are being read: the app's own surface, its own aurora, and the one
 * caption that is already on this screen when the calculator arrives.
 *
 * **The caption is the wordmark — the same `calcaion` [com.aion.calculator.ui.CalculatorScreen]
 * draws in its `note` slot, through the same composable** — and reusing it here is why this frame
 * looks like the top of the screen rather than like a splash. **It is text and nothing else**: no
 * key, no button, no indicator, and no control that a finger can find and press. **Nothing follows
 * the name**: the engine build this frame used to spell out after it belongs in the audit trail,
 * not on a screen whose only job is to not flash.
 *
 * **The insets are applied for the same reason the sample applies them** — `enableEdgeToEdge` is still
 * in force above, so the caption would otherwise sit under the status bar. **The top only**, because
 * there is nothing at the bottom of this frame to be covered and a bottom padding would be an arbitrary
 * number rather than a device property.
 *
 * **The theme is the system's and not the stored one, and the class KDoc says why it cannot be the
 * stored one**: it is one of the values being waited for.
 */
@Composable
private fun SettingsWaitFrame() {
    AionTheme(mode = if (isSystemInDarkTheme()) ThemeMode.DARK else ThemeMode.LIGHT) {
        Box(modifier = Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = AionSpacing.screenH),
                ) {
                    // **The same caption the calculator draws, composed rather than respelled** —
                    // `WordmarkCaption` goes through `displayText` at `keyLabel` itself, so this
                    // frame inherits the fallback and the size instead of restating them, and the
                    // two screens cannot drift apart on the app's own name.
                    WordmarkCaption()
                }
            }
        }
    }
}
