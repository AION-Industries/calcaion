package com.aion.calculator.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import com.aion.calculator.designsystem.token.AionColors
import com.aion.calculator.designsystem.token.AionPalette
import com.aion.calculator.designsystem.token.AionTypeScale

/**
 * Everything the theme publishes, in one immutable value.
 *
 * A data class rather than three separate `CompositionLocal`s because the three always change
 * together: a screen reads colours, typography and mode as one fact about itself, never two.
 */
@Immutable
data class AionThemeState(
    val colors: AionColors,
    val mode: ThemeMode,
    val typography: AionTypography,
    /**
     * The duo the colours were resolved under. Carried beside [colors] because the colours alone
     * cannot say which duo produced them — two duos share no value, but nothing in a single
     * `AionColors` names the pair as a pair, and the Settings accent picker and the gallery both
     * need the identity rather than a guess from one channel.
     */
    val duo: AccentDuo = AccentDuo.VOLT,
)

/**
 * Dark, which is the designed primary, and the state a screen falls back to if it reads the theme
 * outside an `AionTheme`. [AionTheme] supplies a real state for every other case.
 */
private val LocalState = staticCompositionLocalOf {
    AionThemeState(AionPalette.dark, ThemeMode.DARK, AionTypography.of())
}

/**
 * The theme. Its public surface is the module's API, so it is deliberately small: colours,
 * typography, mode, and the state object that holds all three.
 *
 * `staticCompositionLocalOf` rather than `compositionLocalOf` because a mode change invalidates every
 * reader at once — colours, typography and mode all change together, so the dynamic variant has no
 * per-reader state to track that would let a reader survive a flip — and the static variant reads
 * cheaper for the same result. The reduced-motion flag is deliberately not here: it is not a property
 * of a theme but of the system, and it lives on `motionEnabled` so a component cannot read it as if
 * a mode had chosen it.
 */
object AionTheme {

    val colors: AionColors
        @Composable @ReadOnlyComposable get() = LocalState.current.colors

    val mode: ThemeMode
        @Composable @ReadOnlyComposable get() = LocalState.current.mode

    val typography: AionTypography
        @Composable @ReadOnlyComposable get() = LocalState.current.typography

    /** The duo the colours were resolved under. See [AionThemeState.duo]. */
    val duo: AccentDuo
        @Composable @ReadOnlyComposable get() = LocalState.current.duo

    val state: AionThemeState
        @Composable @ReadOnlyComposable get() = LocalState.current
}

/**
 * The [TextStyle] for a type-scale entry, resolved in the theme layer.
 *
 * `KeyRole` carries an `AionTypeScale.Style` rather than a `TextStyle` so the role can be unit
 * tested with no composition on the path, and this is where that becomes typography. It cannot live
 * in `AionTypeScale.kt`, because a token type must not depend on the theme.
 *
 * **The `else` is a throw and not a fallback, and that is the whole design of this function.**
 * `AionTypeScale.Style` is a data class rather than an enum — `AionTypography` builds the shrink
 * ladder with `copy` — so Kotlin cannot tell at compile time that a `when` over it is exhaustive and
 * demands an `else` regardless. A `when` that fell back to `keyLabel` would then do exactly what the
 * rule it is here to enforce forbids: a new key style would quietly render at the wrong size. So the
 * uncovered case throws, naming the fix, and the only way a third key style reaches a screen is
 * after someone has decided what it looks like.
 */
val AionTypeScale.Style.text: TextStyle
    @Composable @ReadOnlyComposable get() = when (this) {
        AionTypeScale.keyLabel -> AionTheme.typography.keyLabel
        AionTypeScale.keyLabelFn -> AionTheme.typography.keyLabelFn
        else -> error("no TextStyle for $this; add a branch to AionTypeScale.Style.text")
    }

/**
 * Publishes the theme to everything below it. Defaults to [ThemeMode.DARK] because dark is the
 * designed primary; passing [ThemeMode.LIGHT] is a first-class choice, not a fallback.
 *
 * **[duo] defaults to [AccentDuo.VOLT], which is the resolution the base palettes spell out** — so
 * a screen that passes only a mode keeps compiling and keeps its colours, and a screen given the
 * persisted setting passes it through. The colours are resolved by `AionPalette.colorsFor`, which
 * is the identity for Volt: the default is not a different palette wearing Volt's name.
 */
@Composable
fun AionTheme(
    mode: ThemeMode = ThemeMode.DARK,
    duo: AccentDuo = AccentDuo.VOLT,
    content: @Composable () -> Unit,
) {
    val state = AionThemeState(
        colors = AionPalette.colorsFor(mode, duo),
        mode = mode,
        typography = AionTypography.of(),
        duo = duo,
    )
    CompositionLocalProvider(LocalState provides state, content = content)
}
