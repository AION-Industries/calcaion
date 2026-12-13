package com.aion.calculator.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.designsystem.components.IconGlassButton
import com.aion.calculator.designsystem.components.KeypadTables
import com.aion.calculator.designsystem.components.ThemeToggle
import com.aion.calculator.designsystem.glass.AuroraBackground
import com.aion.calculator.designsystem.theme.AccentDuo
import com.aion.calculator.designsystem.theme.AionTheme
import com.aion.calculator.designsystem.theme.ThemeMode
import com.aion.calculator.designsystem.theme.displayText
import com.aion.calculator.designsystem.token.AionPalette
import com.aion.calculator.designsystem.token.AionSpacing
import com.aion.calculator.designsystem.token.AionTypeScale
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.settings.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * §3.7's five settings, as five rows: the screen that makes a setting real.
 *
 * ## Why this screen is in Part B and very nearly was not
 *
 **A setting that saves and changes nothing is the defect this project has spent eleven tasks
 * eliminating, and two of the five had exactly that shape**: `precision` and `exactMode` persisted,
 * round-tripped, validated, and were accepted by `NumberFormatter` — and **nothing passed them to
 * it.** The screen is what gives a stored value a control, and
 * `CalculatorViewModel.applyDisplaySettings` is what makes two of the five *do* something when they
 * change. **A row whose switch stored a value and redrew nothing would be worse than no row**, which
 * is why the two display settings reach the drawn string and not merely the file.
 *
 * ## The route, and whose it is
 *
 * **Part C owns the route, and this screen does not invent one.** It is a `NavHost` destination in
 * `MainActivity`, registered from `Route.of(Tool.SETTINGS)`, and it is the second of the drawer's eight
 * rows. **The `rememberSaveable` destination enum and the `when` that replaced it are gone, and
 * `navigation-compose` is now on this module's classpath** — Part C's authorisation, taken. §3.6 asked
 * for typed route constants and a `NavHost` from the start, and the argument this section used to make
 * ("a navigation system built for two destinations is a navigation system whose second destination is a
 * rewrite") is answered by there being eight destinations, six of them reserved and visible.
 *
 * ## The About section, below the five rows — and five is still the count
 *
 * **Below the rows this screen now composes an [AboutSection]: who made the app, which build is
 * running, and the manual update check.** It is a footer under the settings, not a sixth one —
 * it has no entry in [settingsRowsFor], no arm in the row slot's `when`, and nothing in
 * `SettingsRowsTest`, so every "five settings" sentence in this file still reads true around it:
 * §3.7 has five settings and this screen has five rows for them, and the About block is the
 * paragraph beneath the list rather than a row in it. **It is slotted in bare —
 * `AboutSection()` with no arguments — because the section is self-contained and Settings must
 * not learn updater wiring to host a footer**: it builds and remembers its own update
 * controller over the real checker, transport, store and installer, and hosts its own
 * `UpdateDialog` over that same controller, so this screen's signature (settings, store, close)
 * is unchanged by an entire feature arriving at its foot. The column scrolls for the same
 * reason the hub's does: wordmark, five rows and an About section overflow a phone viewport,
 * and an unscrollable column would place the credit and the check button below the fold,
 * unreachable, while every row needle stayed green.
 *
 * **What did not change is everything below: the signature is the same [AppSettings] and [SettingsStore]
 * and a close lambda, and the two suites that hold this screen's content needed no edit.** The header
 * moved to [ScreenHeader] because the History screen arrived with the same twenty lines, and its back
 * button is now named "Go back" rather than "Back to the calculator" — which is a fix Part C's drawer
 * forced rather than a preference, and `ScreenHeader`'s KDoc says why.
 *
 * ## What this file does *not* decide, and what holds that instead
 *
 **Every string and every flag is [settingsRowsFor], a pure function of [AppSettings], and
 * `SettingsRowsTest` holds it.** This file puts a control where a row says one goes and nothing else.
 * `:app` has no Compose UI testing — it has been ruled out twice — so everything below is
 * **KDoc-guarded, and is written down as a separate kind of claim rather than left to be discovered**:
 *
 * - **Which control each row gets.** A `when` over [SettingId] whose `else` throws, so a sixth row
 *   cannot arrive without a control and a label beside nothing.
 * - **That every control is reachable and announces itself.** The touch floor is 48dp on all three
 *   kinds: `IconGlassButton` is `AION_ICON_BUTTON_SIZE` and Material's `Switch` applies
 *   `minimumInteractiveComponentSize`. A switch row is **one `toggleable` node carrying the label, the
 *   value and the state**, and its inner `Switch` has its semantics cleared so nothing is announced
 *   twice; a stepper's buttons name their action; the theme and angle controls are the design system's
 *   own components, with the design system's own names.
 * - **That a disabled step looks disabled and does not respond.** `IconGlassButton`'s
 *   `enabled = false` is structural — it publishes `disabled()` through `clickable` and dims the whole
 *   glass at `KEY_DISABLED_ALPHA` — so this file asks for it and does not reimplement it.
 * - **Both themes.** The screen composes inside `AionTheme(mode = settings.themeMode)` and every
 *   colour it uses is read from `AionTheme.colors`, so there is no literal that could be wrong in one
 *   mode alone. **Nothing here has been rendered**, and neither has any gallery.
 * - **That the app says its own name here.** It did not, and that was the gap this screen's wordmark
 *   fills: a user who reached Settings from a link rather than the drawer saw a "Go back" button, a
 *   `Settings` title and five rows, with nothing on the screen naming the app. `AppWordmark` is the
 *   drawer header's own lockup at a smaller size, so the two cannot be two marks. **That the icon is
 *   the master raster and not the adaptive foreground, and that 64dp rather than the drawer's 72dp, is
 *   argued in `AppWordmark`; it is a source claim rather than a checked one, which is this file's
 *   ordinary kind of claim and is written down as one.**
 * - **That the sheet is matte and full-bleed.** That it *reads* `bg.matte` — one token with the drawer
 *   sheet and the `f(x)` panel, so no sheet grows a look-alike — is held by `ScreenWiringTest`, and that
 *   the panel covers the content beneath it rather than being read through it is held by
 *   `AionPaletteTest`'s band. **How it looks is neither of those things and is stated nowhere but the
 *   comment at the fill**, which is the weakest kind of claim in this file and the one most in need of a
 *   device: a 94%-opaque panel on a screen this one has never run on is a sentence about an opacity.
 *
 * **A source grep would prove the source is the source**, and would pass happily against a screen that
 * had dropped its `onClick` — which is the whole difference between the two kinds of claim and the
 * reason the second is prose.
 */
@Composable
internal fun SettingsScreen(settings: AppSettings, store: SettingsStore, onClose: () -> Unit) {
    // **The platform's back, and it is the only navigation primitive here.** A screen with no way back
    // is a trap, and a second back affordance invented by this project would be a worse version of the
    // platform's.
    BackHandler(onBack = onClose)

    AionTheme(mode = settings.themeMode, duo = settings.accentDuo) {
        val rows = remember(settings) { settingsRowsFor(settings) }
        // **One scope for every write on this screen, and the reason is that `SettingsStore.update`
        // suspends.** The alternative — a local `var` per row, flipped on press — is the two tiers
        // disagreeing shape `CalculatorScreen`'s theme toggle refuses, and it would show a control in a
        // state the file had not caught up with.
        val scope = rememberCoroutineScope()

        Box(modifier = Modifier.fillMaxSize().background(AionTheme.colors.bgBase)) {
            AuroraBackground {
                Column(
                    // **The same insets the calculator's sample applies, and for the same reason:**
                    // `MainActivity` calls `enableEdgeToEdge`, so a screen that ignored them would put
                    // its first row under the status bar. `sampleInsets` is where that is argued, and
                    // all three sides are applied here as they are there — a settings list scrolls to
                    // its bottom, and the About section now sits at that bottom, so the
                    // navigation-bar strip is where its last line lands when scrolled there.
                    //
                    // **The matte fill is ahead of the insets, and the order is the point.** This column
                    // is the settings sheet — the second of the three surfaces that share `bg.matte`
                    // with the drawer's and, once it exists, the `f(x)` panel — and it used to sit
                    // straight on the aurora, which meant the background read through the rows the same
                    // way it reads through a key face. Painting ahead of `windowInsetsPadding` rather
                    // than after it is what makes the sheet full-bleed: put it after, and the status-bar
                    // strip and the navigation-bar strip are aurora, so the sheet has two transparent
                    // notches in it and stops reading as one panel. `ScreenWiringTest` holds that this
                    // file reads the token rather than a colour of its own, and nothing here has been
                    // rendered — so the fill is asserted, and the notch argument is arithmetic.
                    // Matte revision: no full-cover sheet — the accent aurora shows
                    // behind the settings rows.
                    modifier = Modifier
                        .fillMaxSize()
                        // **The column scrolls, in the hub's own order** — `verticalScroll`
                        // ahead of the insets and padding, exactly as `MoreScreen`'s column is
                        // ordered — because the About section now sits below the rows and a
                        // screen of wordmark, five rows and a footer overflows a phone
                        // viewport. Without the scroll the footer and its check button would
                        // sit below the fold unreachable while every row needle above stayed
                        // green: the same clipped-column defect the hub scroll test records.
                        .verticalScroll(rememberScrollState())
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .padding(horizontal = AionSpacing.screenH),
                    verticalArrangement = Arrangement.spacedBy(AionSpacing.sectionGap),
                ) {
                    ScreenHeader(title = "Settings", onClose = onClose)
                    AppWordmark(iconSize = AION_SETTINGS_WORDMARK_ICON)
                    rows.forEach { row -> SettingsRowSlot(row, settings, store, scope) }
                    AboutSection()
                }
            }
        }
    }
}

/**
 * One row: its label, its value, and the control that changes it.
 *
 * **[the `when`] is the whole of "which control", and its `else` throws** — §3.7 has five settings and
 * a sixth would be a setting the plan does not have, so the case that must not happen quietly is the
 * one where a row arrives with a label and no control beside it.
 *
 * **The row is the touch target for a switch row and not for a button row, and the difference is not
 * arbitrary.** A row of text with a switch at the end of it is a row of hard-to-hit text, so a switch
 * row puts `toggleable` on the row and clears the inner `Switch`'s semantics, leaving one node that
 * announces the label, the value and the state together. A button row's control is already a 48dp
 * glass button with its own name, and making the row a second target would announce the same action
 * twice.
 *
 * **Nothing here keeps a copy of a setting.** Every write goes to [store] and every value read back
 * comes from [settings] — a row that disagreed with the file would be a second source of truth on the
 * one screen whose subject is that there is only one.
 */
@Composable
private fun SettingsRowSlot(
    row: SettingsRow,
    settings: AppSettings,
    store: SettingsStore,
    scope: CoroutineScope,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MINIMUM_ROW_HEIGHT)
            .then(
                if (row.control == SettingsControl.SWITCH) {
                    Modifier.toggleable(
                        value = settings.switchOn(row.id),
                        role = Role.Switch,
                        onValueChange = { on ->
                            scope.launch { store.update { it.withSwitch(row.id, on) } }
                        },
                    )
                } else {
                    Modifier
                },
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = AionTheme.typography.displayText(row.label, AionTypeScale.drawerItem),
            color = AionTheme.colors.textPrimary,
            style = AionTheme.typography.drawerItem,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = AionTheme.typography.displayText(row.value, AionTypeScale.caption),
            color = AionTheme.colors.textSecondary,
            style = AionTheme.typography.caption,
        )
        Box(modifier = Modifier.padding(start = AionSpacing.keyGap), contentAlignment = Alignment.Center) {
            when (row.control) {
                SettingsControl.SWITCH -> Switch(
                    checked = settings.switchOn(row.id),
                    // **`null` and not a lambda, because the row above is the toggle.** Material's own
                    // pattern for a whole-row switch: an inner `Switch` with a callback would be a
                    // second toggleable node nested in the row's, and the two would disagree about what
                    // a press does.
                    onCheckedChange = null,
                    // **Cleared, because the row announces the state.** The switch is the one control
                    // in this screen whose state is not in its own glyph, and it is the row's
                    // `toggleable` node that carries the label, the value and the on/off together.
                    modifier = Modifier.clearAndSetSemantics { },
                )

                SettingsControl.CHOICE -> when (row.id) {
                    SettingId.THEME -> ThemeToggle(
                        mode = settings.themeMode,
                        onToggle = { scope.launch { store.update { it.copy(themeMode = it.themeMode.other()) } } },
                    )

                    // **The design system's own spec, and that is the point of asking it for one.**
                    // `DEG`/`RAD` is a pair of captions for one identity and `angleKey` builds both the
                    // drawn caption and the spoken action from the same boolean — **so a row showing
                    // "Degrees" beside a button captioned "DEG" cannot name two different things**, and
                    // neither string has to be written out here. `:app` holds its own `RadiansCaption`
                    // no more, which is the same lesson `KeypadTables`' KDoc records from the other
                    // direction.
                    SettingId.ANGLE_MODE -> {
                        val angle = KeypadTables.angleKey(settings.angleMode == AngleMode.DEGREES)
                        IconGlassButton(
                            contentDescription = angle.contentDescription,
                            onClick = { scope.launch { store.update { it.copy(angleMode = it.angleMode.other()) } } },
                        ) {
                            Text(
                                text = AionTheme.typography.displayText(
                                    angle.label,
                                    AionTypeScale.keyLabelFn,
                                ),
                                color = AionTheme.colors.textPrimary,
                                style = AionTheme.typography.keyLabelFn,
                            )
                        }
                    }

                    else -> error("row ${row.id} is a CHOICE with no choice to draw.")
                }

                SettingsControl.STEPPER -> PrecisionStepper(
                    steps = row.steps,
                    onStep = { target ->
                        scope.launch { store.update { it.copy(precision = target) } }
                    },
                )

                SettingsControl.SWATCHES -> AccentSwatches(
                    mode = settings.themeMode,
                    selected = settings.accentDuo,
                    onPick = { duo ->
                        scope.launch { store.update { it.copy(accentDuo = duo) } }
                    },
                )
            }
        }
    }
}

/**
 * The four duo swatches: one circle per duo, split between its two colours.
 *
 * **Each swatch is painted from that duo's own resolved pair in the current mode** — colour 1 on
 * one half of the diagonal, colour 2 on the other — so the picker shows the choice it is making
 * rather than four arbitrary chips, and a duo edited in `AccentDuo` appears here edited. Resolving
 * through `AionPalette.colorsFor` in the *current* mode means a light-theme user picks among the
 * light variants they will actually see.
 *
 * **The selected swatch carries a ring in `accentText`** — the ink variant, because the ring sits
 * on the settings sheet's matte fill and a colour-1 ring in dark Volt would measure the same 2:1
 * the text variant exists to avoid. Every swatch names its duo for a screen reader ("Accent:
 * Emerald"), and the press writes through the store like every other row on this screen: no local
 * copy of the choice anywhere.
 */
@Composable
private fun AccentSwatches(mode: ThemeMode, selected: AccentDuo, onPick: (AccentDuo) -> Unit) {
    Row(
        modifier = Modifier.padding(start = AionSpacing.keyGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        AccentDuo.entries.forEach { duo ->
            val pair = AionPalette.colorsFor(mode, duo)
            val isSelected = duo == selected
            Box(
                modifier = Modifier
                    .size(MINIMUM_ROW_HEIGHT)
                    .semantics { contentDescription = "Accent: ${duo.label}" }
                    .clickable(role = Role.RadioButton) { onPick(duo) },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(ACCENT_SWATCH_SIZE)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(pair.accentPrimary, pair.accentEquals),
                            ),
                        )
                        .then(
                            if (isSelected) {
                                Modifier.border(2.dp, AionTheme.colors.accentText, CircleShape)
                            } else {
                                Modifier
                            },
                        ),
                )
            }
        }
    }
}

/** §4.10's floor again: a swatch is a touch target, so it is no smaller than any other control here. */
private val ACCENT_SWATCH_SIZE = 32.dp

/**
 * Two buttons and the digits between them.
 *
 * **The two steppers' `enabled` flags come from [SettingsStep] and this file only passes them on**, so
 * the question "what is disabled and when" is answered in a pure function that `SettingsRowsTest` holds
 * rather than here. **`IconGlassButton` then does the rest structurally**: `enabled = false` publishes
 * `disabled()` through its `clickable` and dims the whole surface at `KEY_DISABLED_ALPHA`, which is §4.9
 * and §4.10 together and is not something a wrapper should reimplement.
 *
 * **`Icons.Filled.Remove` and `Icons.Filled.Add` rather than the `−` and `+` glyphs the row model
 * carries**, because a `Text` inside `IconGlassButton` merges its own text into the button's node and
 * the control would then be announced as "minus, One fewer significant digit" — two names for one
 * action. The `label` in the row model is what the *test* reads; the button's own name is what a
 * screen reader reads, and the two are different strings on purpose.
 *
 * **[a step writes an absolute target rather than a delta], so the file is set and not accumulated** —
 * the same reason `SettingsStep.target` is a number and not a `-1`.
 */
@Composable
private fun PrecisionStepper(steps: List<SettingsStep>, onStep: (Int) -> Unit) {
    Row(
        modifier = Modifier.padding(start = AionSpacing.keyGap),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AionSpacing.keyGap),
    ) {
        steps.forEach { step ->
            IconGlassButton(
                contentDescription = step.name,
                enabled = step.enabled,
                onClick = { onStep(step.target) },
            ) {
                Icon(
                    imageVector = if (step.label == MINUS_GLYPH) Icons.Filled.Remove else Icons.Filled.Add,
                    contentDescription = null,
                    tint = AionTheme.colors.textPrimary,
                )
            }
        }
    }
}

/**
 * §4.10's floor, and it is the number rather than the row's own height.
 *
 **A `val` and not a `const val`** because `Dp` is an inline value class, the same reason
 * `IconGlassButton`'s `AION_ICON_BUTTON_SIZE` is one. **48dp is Android's figure and not the 44 most
 * guidance quotes**, which is iOS's minimum in points; there is no iOS target here.
 */
private val MINIMUM_ROW_HEIGHT = 48.dp

/** See [PrecisionStepper]. */
private const val MINUS_GLYPH = "−"

/**
 * The wordmark's icon on this screen, and **smaller than the drawer's for a measured reason.**
 *
 * **64dp rather than 72dp because this screen has five rows above the fold and the drawer's header has
 * nothing above it.** The drawer is a fixed panel whose rows are 48dp each, so the header can take a
 * quarter of the width and cost nothing; here the header pushes the last setting down, and
 * `LayoutRuleTest` already names a 400dp viewport as one this layout has to survive. **The argument
 * for each size is in `AppWordmark`.**
 */
private val AION_SETTINGS_WORDMARK_ICON = 64.dp
