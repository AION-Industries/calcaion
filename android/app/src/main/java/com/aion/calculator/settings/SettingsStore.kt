package com.aion.calculator.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.aion.calculator.core.engine.AngleMode
import com.aion.calculator.core.engine.NumberFormatter
import com.aion.calculator.designsystem.theme.AccentDuo
import com.aion.calculator.designsystem.theme.ThemeMode
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * The restart tier: §3.7's five settings in a DataStore Preferences file.
 *
 * ## Why this file is thin, and where the logic went
 *
 * **Every decision this store makes is [settingsFrom] or [MutablePreferences.writeFrom], and both are
 * pure functions over a `Preferences`.** What is left in this file is a `DataStore` handle, a `map` and
 * an `edit` — **there is no branch here that a test could have been written about, which is the point.**
 * The arrangement is `SavedStateHandleStubTest`'s argument applied to a new library: `app`'s
 * `unitTests.isReturnDefaultValues` makes every android.jar method a bare `return default`, so a test
 * that reached for a platform object in here would pass vacuously. `Preferences` is not such an object
 * — it is a plain class in a pure-JVM artifact — so the projection is testable for real, and
 * `SettingsStoreTest` states which half is and which half is not.
 *
 * ## The other tier
 *
 * **`SavedStateHandle` is the rotation tier and this is the restart tier, and they are not
 * interchangeable.** The handle restores when the activity is recreated and dies with the process; this
 * outlives the process. **`angleMode` is the one value both hold, and the restart tier wins** — a
 * rotation is not a request to change a preference. `AppSettings`'s class KDoc carries that ruling and
 * `CalculatorViewModel`'s says the same from the other side; **two files both stating it is deliberate,
 * because one of them being wrong later is what makes the agreement worth having.**
 *
 * ## What is deliberately not here
 *
 * **No screen, and no `Context` in the constructor.** `AionApplication` owns one of these for the
 * process's lifetime, because DataStore's own KDoc forbids two instances acting on one file — so the
 * ownership has to live somewhere that is genuinely once-per-process. **`AppContainer` was the obvious
 * home and cannot be it**: it is constructed with no platform argument in three places in
 * `CalculatorViewModelTest`, and giving it a `Context` would mean either a fake platform class or a
 * rewrite of that suite. **The asymmetry is the reason and it is a real one — the calculator is
 * constructible without a platform object, and a settings file is not.**
 */
internal class SettingsStore(private val data: DataStore<Preferences>) {

    /**
     * The five settings, re-read on every change, and the first thing to emit on a first launch.
     *
     * **[catch] is load-bearing rather than defensive here, and that is because of ruling 3.** The gate
     * in `MainActivity` waits for this flow: **an exception reaching the collector is a screen that waits
     * forever**, with no calculator and no explanation, which is the worst state this app can be in.
     * DataStore's own failure type for a read that cannot be satisfied is `IOException`, so exactly that
     * is caught and it becomes [emptyPreferences] — **the defaults, which is the same answer a corrupt
     * file gets.**
     *
     * **A `CancellationException` is rethrown rather than swallowed, which is why this is a `when` and
     * not a blanket `catch { emit(emptyPreferences()) }`.** A blanket catch on the flow ruling 3 makes
     * the app's critical path would turn a cancelled scope into "the settings are the defaults" — **a
     * silent wrong unit, produced by the failure mode that exists to stop one.**
     */
    val settings: Flow<AppSettings> = data.data
        .catch { cause -> if (cause is IOException) emit(emptyPreferences()) else throw cause }
        .map { settingsFrom(it) }

    /**
     * The one writer: read the current settings, transform them, write all five back.
     *
     * **A transform rather than five setters, and the reason is atomicity.** `edit` is a
     * read-modify-write transaction, so two screens changing two settings cannot interleave and lose
     * one. **Five setters would be five transactions and a window between them.**
     *
     * **[writeFrom] writes all five rather than only what the transform changed, and that is
     * `MutablePreferences`' doing what a merge does rather than a choice with an argument**: `edit`
     * replaces the file's contents, so a write of one key would drop the other four. **The cost is four
     * writes of unchanged values per change; the benefit is one function whose output is a complete
     * file.**
     */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        data.edit { preferences ->
            transform(settingsFrom(preferences)).let { preferences.writeFrom(it) }
        }
    }

    companion object {
        /**
         * **One store per process, and this is where the process's is built.**
         *
         * **`preferencesDataStoreFile` rather than a hand-written path**, because DataStore requires the
         * file to carry the `preferences_pb` extension and that function is what puts it there; a path
         * spelled out here would be a second thing to keep in step with the library's own requirement.
         *
         * **The corruption handler is the other half of [settings]' `catch`, and its cost is stated
         * rather than hidden: a settings file that cannot be read is silently reset to the defaults.**
         * That is the right trade for this file — a calculator that cannot open its settings is a
         * calculator that cannot open — but it means a user whose file is corrupt loses their unit
         * without being told, and a reader deciding to change that should know it is what they are
         * changing.
         *
         * **DataStore's own default scope is used deliberately.** Its factory gives one per store, it is
         * scoped to the store's lifetime, and this store's lifetime *is* the process's. Handing it a
         * scope would be one more decision to keep in step with the library's.
         */
        fun create(context: Context): SettingsStore = SettingsStore(
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                produceFile = { context.applicationContext.preferencesDataStoreFile(FILE_NAME) },
            ),
        )

        /** One file, one store. See [create]. */
        private const val FILE_NAME = "aion_settings"
    }
}

/**
 * The five keys, and nothing else.
 *
 * **Prefixed, because a DataStore Preferences file is a shared namespace within an app and a bare
 * `themeMode` is a name another module could also be using** — the same reason
 * `CalculatorViewModel`'s saved-state keys are prefixed, and the same reason the prefix is written once
 * here rather than at each use.
 *
 * **They live outside the class so the store has no key literals of its own**, which is what lets
 * [settingsFrom] and [MutablePreferences.writeFrom] be tested without a store: the tests read the same
 * five names the production code does.
 */
internal object SettingsStoreKeys {
    val THEME = stringPreferencesKey("com.aion.calculator.settings.themeMode")
    val ACCENT_DUO = stringPreferencesKey("com.aion.calculator.settings.accentDuo")
    val ANGLE = stringPreferencesKey("com.aion.calculator.settings.angleMode")
    val PRECISION = intPreferencesKey("com.aion.calculator.settings.precision")
    val HAPTICS = booleanPreferencesKey("com.aion.calculator.settings.hapticsEnabled")
    val EXACT = booleanPreferencesKey("com.aion.calculator.settings.exactMode")
}

/**
 * The read half: a file to five values, and the whole of the store's decision logic.
 *
 * **Every absent key falls back to its default, and that is the first-launch case rather than a
 * convenience.** A DataStore a user has never written to is empty, so a projection that demanded all
 * five keys would refuse to open the calculator on a fresh install. `SettingsStoreTest`'s first test is
 * this function with the empty file, and its second is this function with one key.
 *
 * **`valueOf` with no fallback for the two enums, and the reason here is not the same as the saved
 * state's.** `CalculatorViewModel` refuses a corrupt enum name because a saved `Bundle` is written by
 * the app that reads it. **A settings file outlives the version that wrote it**, so this is the place
 * where a rename could become a silent wrong unit: a default would make `angleMode` become `DEGREES`,
 * the user's own expression would be evaluated in the wrong unit, and nothing on screen would say so.
 *
 * **The other two defaults are stated rather than defaulted.** Haptics is `true` because the behaviour
 * before settings existed was a tick on every key press; exact mode is `false` because trimming to
 * fifteen digits is the published policy and exact mode is the departure from it. **Both would be
 * defensible the other way round, which is why each has an argument here and a test in
 * `SettingsStoreTest` rather than being left to a reader of `AppSettings` to guess.**
 *
 * **There is no range check on [SettingsStoreKeys.PRECISION] and [AppSettings]'s own `init` is the
 * check** — one place to refuse a value the engine would also refuse, rather than two that could
 * disagree about the bounds.
 *
 * **Measured rather than assumed**: wrapping both enums in `runCatching { }.getOrDefault(AppSettings())`
 * turns `a stored enum name that neither enum has is refused` red and leaves the rest of the suite green.
 */
internal fun settingsFrom(preferences: Preferences): AppSettings = AppSettings(
    themeMode = preferences[SettingsStoreKeys.THEME]?.let { ThemeMode.valueOf(it) } ?: ThemeMode.DARK,
    // **The same `valueOf` with no fallback as the two enums above, and for the same reason**: a
    // renamed duo defaulting silently to Volt would rebrand the app under a user who chose Emerald,
    // with nothing on screen saying why its colours changed.
    accentDuo = preferences[SettingsStoreKeys.ACCENT_DUO]?.let { AccentDuo.valueOf(it) } ?: AccentDuo.VOLT,
    angleMode = preferences[SettingsStoreKeys.ANGLE]?.let { AngleMode.valueOf(it) } ?: AngleMode.DEGREES,
    precision = preferences[SettingsStoreKeys.PRECISION] ?: NumberFormatter.MAX_DISPLAY_DIGITS,
    hapticsEnabled = preferences[SettingsStoreKeys.HAPTICS] ?: true,
    exactMode = preferences[SettingsStoreKeys.EXACT] ?: false,
)

/**
 * The write half: five values into a file, and the inverse of [settingsFrom].
 *
 * **Enums by `name`, for the same reason the saved state stores them by `name`**: a `Bundle` and a
 * `preferences_pb` are both name-keyed, and a name survives a reordering of the enum's constants where
 * an ordinal would not.
 *
 * **`SettingsStoreTest`'s round trip is what holds this and [settingsFrom] to each other.** Two
 * projections that disagree produce two settings that look identical and a user who flips a switch and
 * finds it off again on next launch — **and it is invisible in review, because each half reads
 * correctly on its own.**
 */
internal fun MutablePreferences.writeFrom(settings: AppSettings) {
    set(SettingsStoreKeys.THEME, settings.themeMode.name)
    set(SettingsStoreKeys.ACCENT_DUO, settings.accentDuo.name)
    set(SettingsStoreKeys.ANGLE, settings.angleMode.name)
    set(SettingsStoreKeys.PRECISION, settings.precision)
    set(SettingsStoreKeys.HAPTICS, settings.hapticsEnabled)
    set(SettingsStoreKeys.EXACT, settings.exactMode)
}
