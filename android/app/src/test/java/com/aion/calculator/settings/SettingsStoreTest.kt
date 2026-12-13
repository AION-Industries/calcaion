package com.aion.calculator.settings

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.designsystem.theme.AccentDuo
import com.aion.calculator.designsystem.theme.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The decision logic of the settings store, which is the map-to-value projection and nothing else.
 *
 * ## What this file can reach, and what it deliberately cannot
 *
 * **[settingsFrom] and [writeFrom] are pure functions over a
 * `androidx.datastore.preferences.core.Preferences`, and they are the whole of the store's logic.**
 * `SettingsStore` around them is a `DataStore` handle, a `map`, and an `edit` — there is no branch in
 * it that a test could have been written about.
 *
 * **The reason the logic lives out here rather than inside the store is the same reason
 * `SavedStateHandleStubTest` exists.** `app/build.gradle.kts` sets `unitTests.isReturnDefaultValues`,
 * **which makes every android.jar method a bare `return default`, so a JVM test that reached for a real
 * platform object would pass vacuously.** `Preferences` is not one of those objects: it is a plain
 * `abstract class` in a pure-JVM artifact with no `android.*` in its signature, and
 * `datastore-preferences-core` is what carries it. **So the values below are real values, built by
 * DataStore's own `preferencesOf`, and nothing here is a stub standing in for something else** — which
 * is the property that makes this file worth more than the `SavedStateHandleStubTest` shape it is
 * guarding against.
 *
 * **What is I/O-only, and stated rather than implied:**
 *
 * - **That a real `DataStore` writes a file and reads it back.** A `preferences_pb` file needs a
 *   directory, and a JVM unit test has neither. **The round trip below is the projection round trip** —
 *   settings to preferences to settings, through the same two functions the store calls — and it is
 *   labelled that way rather than being called a file round trip.
 * - **That a corrupt file is replaced rather than thrown.** `SettingsStore` installs a
 *   `ReplaceFileCorruptionHandler` whose body is `emptyPreferences()`. **It is tested as its output,
 *   not as a mechanism**: "a file that cannot be read arrives as the defaults" is
 *   `settingsFrom(emptyPreferences())`, which is the first test in this file.
 * - **That `updateData` is atomic and that `data` re-emits after an edit.** Both are DataStore's
 *   published guarantees, and a test of either would be a characterisation test of the library.
 */
class SettingsStoreTest {

    /**
     * First launch: DataStore has nothing at all, and the calculator must be the one it already was.
     *
     * **This is not a "defaults are nice" test — it is the case the whole feature exists for backwards.**
     * Every value a user has never chosen has to come back as the value the app used before settings
     * existed, and **three of the five are not what a blank object's defaults would be**: haptics on
     * (the current behaviour fires a tick on every key, and a user who never opened Settings must not
     * lose one), precision at the engine's own fifteen digits rather than `0`, and the theme dark,
     * which design spec §1 calls the designed primary.
     *
     * **Precision's default is read back from [NumberFormatter.MAX_DISPLAY_DIGITS] rather than written
     * as `15`,** so the assertion is that the app's default and the engine's ceiling are one number
     * rather than two to be kept in step. The number itself is asserted as a literal in
     * `NumberFormatterSettingsTest`, which is where a hardcoded `15` would be caught.
     */
    @Test
    fun `a first launch, where DataStore has nothing, is the defaults a user already had`() {
        val settings = settingsFrom(emptyPreferences())

        assertEquals(AppSettings(), settings)
        assertEquals("the designed primary is dark", ThemeMode.DARK, settings.themeMode)
        assertEquals("and a calculator starts in degrees", AngleMode.DEGREES, settings.angleMode)
        assertEquals(
            "and its default precision is the engine's own digit count, not a number invented here",
            NumberFormatter.MAX_DISPLAY_DIGITS,
            settings.precision,
        )
        assertTrue("haptics were on before settings existed and must stay on", settings.hapticsEnabled)
        assertEquals("and exact mode is off, because trimming is the published policy", false, settings.exactMode)
        assertEquals(
            "and the accent duo is Volt, the duo the published palettes are spelled in",
            AccentDuo.VOLT,
            settings.accentDuo,
        )
    }

    /**
     * A file with some of the five in it, which is what a half-configured app looks like.
     *
     * **Every assertion is that a missing key took its own default and not a neighbour's value.** The
     * break this names is a projection that reads keys positionally or returns a partly-populated
     * object, and both show up here as a setting carrying a *neighbour's* value — which is why each
     * assertion is a whole-field equality rather than a "not null".
     *
     * **One key, on purpose.** A file with one of five set is what a first settings change leaves
     * behind, and it is the state that catches an off-by-one between a key and the field it feeds.
     * [SettingsStoreKeys.ANGLE] is the one chosen because the angle is the field both tiers hold, so
     * `SettingsPrecedenceTest` builds on this fixture rather than inventing a second one.
     */
    @Test
    fun `a file with one of the five keys in it takes that value and the default for the rest`() {
        val settings = settingsFrom(preferencesOf(SettingsStoreKeys.ANGLE to "RADIANS"))

        assertEquals("the key that was there", AngleMode.RADIANS, settings.angleMode)
        assertEquals("and the four that were not are each their own default", ThemeMode.DARK, settings.themeMode)
        assertEquals(NumberFormatter.MAX_DISPLAY_DIGITS, settings.precision)
        assertTrue(settings.hapticsEnabled)
        assertEquals(false, settings.exactMode)
        assertEquals("and the accent duo, absent, is Volt", AccentDuo.VOLT, settings.accentDuo)
    }

    /**
     * All five, over a spread of values, in both directions: settings to preferences to settings.
     *
     * **This is the projection round trip, and it is the strongest thing this suite can say about the
     * store.** A write and a read that disagree in either direction produce two settings that look
     * identical and a user who flips a switch and finds it off again on next launch. **The spread
     * matters more than the count**: it is built from the corners of each field rather than from one
     * representative value, so a projection that hardcoded a default would be caught here and so would
     * one that dropped a field.
     *
     * **Both ends of the engine's digit range are in it, because a range check that only ever sees the
     * middle passes.** `1` is legal and prints `3` for `pi`; the ceiling is legal and prints the
     * published fifteen digits. **Exact mode is exercised both off and on**, because the formatter
     * documents the two as exclusive rather than composed and a projection that passed them the other
     * way round would still round-trip.
     */
    @Test
    fun `all five settings survive a write and a read, at the ends of every range`() {
        val cases = listOf(
            "the defaults" to AppSettings(),
            "everything moved, exact mode off" to AppSettings(
                themeMode = ThemeMode.LIGHT,
                accentDuo = AccentDuo.EMERALD,
                angleMode = AngleMode.RADIANS,
                precision = 4,
                hapticsEnabled = false,
                exactMode = false,
            ),
            "everything moved, exact mode on" to AppSettings(
                themeMode = ThemeMode.LIGHT,
                accentDuo = AccentDuo.BURGUNDY,
                angleMode = AngleMode.RADIANS,
                precision = 1,
                hapticsEnabled = false,
                exactMode = true,
            ),
            "only the accent duo moved, to Flare" to AppSettings(accentDuo = AccentDuo.FLARE),
            "only the precision at the floor" to AppSettings(precision = 1),
            "only the precision at the ceiling" to AppSettings(
                precision = NumberFormatter.MAX_DISPLAY_DIGITS,
            ),
        )

        for ((what, settings) in cases) {
            val written = emptyPreferences().toMutablePreferences().apply { writeFrom(settings) }
            assertEquals("the write and the read are one answer, for $what", settings, settingsFrom(written))
        }
    }

    /**
     * One setting changed and the other four at their defaults, which is the case a crossed key cannot
     * survive.
     *
     * **The round trip above cannot see a crossed key on its own**, because every case in it moves all
     * five fields together — a projection feeding the haptics key to the theme's accessor round-trips
     * perfectly in that situation. **This is the case that does not move them together**, so a crossed
     * key shows up as a field that changed when it should not have.
     *
     * **`precision` is not asserted here and that is stated rather than tidied away**: its default is
     * derived from the engine, so comparing it against itself is the tautology
     * `NumberFormatterSettingsTest` is written against. Its own field is pinned by the two precision
     * cases in the round trip above.
     */
    @Test
    fun `a single changed setting cannot be read back as a neighbour's field`() {
        val written = emptyPreferences().toMutablePreferences()
            .apply { writeFrom(AppSettings(hapticsEnabled = false)) }
        val read = settingsFrom(written)

        assertEquals(false, read.hapticsEnabled)
        assertEquals("the theme key is not the haptics key", ThemeMode.DARK, read.themeMode)
        assertEquals("the angle key is not the haptics key", AngleMode.DEGREES, read.angleMode)
        assertEquals("and the exact-mode key is not either", false, read.exactMode)
        assertEquals("and the accent-duo key is not the haptics key either", AccentDuo.VOLT, read.accentDuo)
    }

    /**
     * A stored enum name that neither enum has, which is what a downgraded or hand-edited file holds.
     *
     * **`valueOf` with no fallback, for the same reason `CalculatorViewModel.restored` uses it — and
     * this is the one respect in which the two tiers differ.** **A settings file *does* outlive the
     * version that wrote it; a saved `Bundle` does not.** So a rename is a real possibility here rather
     * than a theoretical one, and a default would make `angleMode` become `DEGREES`, the user's own
     * expression be evaluated in the wrong unit, and nothing on screen say so: `sin(30)` previewing
     * `0.5` where they left `-0.988031624092862`. **A loud refusal is the only answer that is not a
     * confidently wrong calculator.**
     *
     * **The theme is asserted as well, and it is the one nobody would think of** — the same `valueOf`
     * in the same projection, one line above, so a fix that caught one and not the other is a fix that
     * half happened.
     *
     * **Measured rather than assumed**: replacing both with
     * `runCatching { }.getOrDefault(AppSettings())` turns this test red and leaves the rest of the
     * suite green.
     */
    @Test
    fun `a stored enum name that neither enum has is refused rather than defaulted`() {
        val angleFailure = assertThrows(IllegalArgumentException::class.java) {
            settingsFrom(preferencesOf(SettingsStoreKeys.ANGLE to "GRADIANS"))
        }
        assertTrue(
            "the refusal is valueOf's, and it names the enum that had no such constant",
            angleFailure.message.orEmpty().contains("AngleMode"),
        )

        assertThrows(IllegalArgumentException::class.java) {
            settingsFrom(preferencesOf(SettingsStoreKeys.THEME to "SEPIA"))
        }

        // **The accent duo is the third enum in the same projection, and it takes the same refusal.**
        // A duo renamed between versions would otherwise become Volt silently — the user's chosen
        // colours gone, with nothing on screen saying why — which is the same confidently-wrong
        // answer the angle case above refuses, one setting over.
        val duoFailure = assertThrows(IllegalArgumentException::class.java) {
            settingsFrom(preferencesOf(SettingsStoreKeys.ACCENT_DUO to "NEON"))
        }
        assertTrue(
            "and the refusal names the enum that had no such constant",
            duoFailure.message.orEmpty().contains("AccentDuo"),
        )
    }

    /**
     * A stored digit count the engine will refuse, and the refusal arrives where the bad value is.
     *
     * **The break is a clamp, and a clamp here is the worse of the two answers.** Clamping `0` up to
     * `1` or `99` down to 15 hands back a display for a setting nobody chose, silently, while the
     * control the user set still reads `0` or `99` — **a screen disagreeing with a control it is
     * showing.**
     *
     * **The range is the engine's, not the app's.** A digit count above
     * [NumberFormatter.MAX_DISPLAY_DIGITS] asks the display for digits the arithmetic never computed:
     * the engine's transcendentals are computed in `Double` and widened, so the sixteenth digit of
     * `sin(1)` is noise. **That ceiling is a claim about `:core:engine`, which is why the assertion
     * compares against the engine's own constant rather than a literal here.**
     */
    @Test
    fun `a stored digit count outside the engine's range is refused rather than clamped`() {
        assertThrows(IllegalArgumentException::class.java) {
            settingsFrom(preferencesOf(SettingsStoreKeys.PRECISION to 0))
        }
        assertThrows(IllegalArgumentException::class.java) {
            settingsFrom(preferencesOf(SettingsStoreKeys.PRECISION to NumberFormatter.MAX_DISPLAY_DIGITS + 1))
        }

        // **Both ends are legal**, so the two refusals above are a range rather than a "nothing is
        // accepted" accident that would also satisfy every other test in this file.
        assertEquals(1, settingsFrom(preferencesOf(SettingsStoreKeys.PRECISION to 1)).precision)
        assertEquals(
            NumberFormatter.MAX_DISPLAY_DIGITS,
            settingsFrom(preferencesOf(SettingsStoreKeys.PRECISION to NumberFormatter.MAX_DISPLAY_DIGITS)).precision,
        )
    }

    /**
     * A key that was never written reads as null rather than as a zero, which is what makes the
     * first-launch case reachable at all.
     *
     * **This is the one assertion in this file that is about DataStore rather than about this app, and
     * it is here because the alternative was a projection whose first-launch behaviour rested on an
     * unstated fact about someone else's library.** `Int` is the one stored type with a meaningful
     * zero, so a projection written `prefs[PRECISION] ?: 0` and one written
     * `prefs[PRECISION] ?: default` are different functions that look identical until the engine's
     * `require` rejects the zero. **Both key types named are the two where "absent" is easy to confuse
     * with "set":** an unset `Int` and an unset `String`.
     */
    @Test
    fun `an unwritten key reads as null, and that is what makes first launch the defaults`() {
        val absent = emptyPreferences()

        assertNull("an absent Int is null and not zero", absent[SettingsStoreKeys.PRECISION])
        assertNull("and an absent String is null and not the empty string", absent[SettingsStoreKeys.ANGLE])
        assertEquals(
            "so the projection's fallback is what a first launch gets, not a zero",
            NumberFormatter.MAX_DISPLAY_DIGITS,
            settingsFrom(absent).precision,
        )
    }
}
