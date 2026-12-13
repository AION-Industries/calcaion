package com.aion.calculator

import android.app.Application
import com.aion.calculator.di.AppContainer
import com.aion.calculator.history.HistoryStore
import com.aion.calculator.settings.SettingsStore

/**
 * The application, which owns the [AppContainer] and the [SettingsStore] for the process's lifetime.
 *
 * **Named in `AndroidManifest.xml` rather than reached for, because a framework instantiates this class
 * before any Kotlin code runs.** There is no constructor call to add it to and no place to register it,
 * so `android:name=".AionApplication"` is the whole wiring and a screen reads the container through
 * [com.aion.calculator.di.LocalAppContainer] rather than casting this.
 *
 * **The container is built by `lazy` here rather than by a field, so the graph is created on first use
 * and exactly once.** A process that never shows the calculator — a content provider warming the app,
 * a background broadcast — pays for nothing, and there is no path on which a half-built container is
 * reachable.
 *
 * ## Two process-lifetime objects, owned by different things, and why
 *
 * **[container] is the object graph and the other two are files, and they cannot all live in
 * `AppContainer`.** DataStore's own KDoc forbids two instances acting on one file, and Room's forbids
 * two `RoomDatabase` instances opening one, so both stores have to be created exactly once per
 * process — and **the only object here with a `Context` is the `Application`.** `AppContainer` is
 * constructed with no platform argument in three places in `CalculatorViewModelTest`, and giving it a
 * `Context` would mean either a fake platform class or a rewrite of that suite. **So the asymmetry is
 * the reason: the calculator is constructible without a platform object, and a settings file and a
 * database are not**, and the graph stays that way so that the whole calculator remains drivable in a
 * JVM suite with no fake and no emulator.
 */
class AionApplication : Application() {

    internal val container: AppContainer by lazy { AppContainer() }

    /**
     * **The restart tier, and it is `applicationContext` rather than the application.**
     *
     * `SettingsStore.create` uses the context it is given for the file's directory, and holding the
     * `Application` in a store that outlives nothing in particular would keep the whole application
     * reachable for no gain. **The application context is the one a `Context`-typed holder should ever
     * keep**, and passing it here means the cast inside `create` is the only place that has to be right.
     *
     * **`lazy` rather than a field, for the same reason the container's is**: nothing here is built
     * until a screen asks for it, and the settings file's first read is that ask.
     */
    internal val settingsStore: SettingsStore by lazy { SettingsStore.create(applicationContext) }

    /**
     * **The history, and the second platform object on this class, for the reason [settingsStore] is
     * one.**
     *
     * A Room database needs a `Context` for its file's directory, and `AppContainer` is constructed
     * with no platform argument in three places in `CalculatorViewModelTest` — **so the asymmetry that
     * recorded itself for DataStore is the one that holds here too: the calculator is constructible
     * without a platform object, and a database is not.** The store itself is one per process for the
     * same reason the settings file is: Room's own KDoc forbids two `RoomDatabase` instances opening
     * one file.
     *
     * **`lazy` rather than a field, and for the same reason as the two above**: nothing here is built
     * until a screen asks for it. **Unlike them it is not forced in [onCreate]** — a Room database
     * opens a SQLite file, and a process that is only warming the app should not pay for one. **The
     * calculator is what asks for it**, by composing the history screen or by pressing `=`.
     */
    internal val historyStore: HistoryStore by lazy { HistoryStore.create(applicationContext) }

    override fun onCreate() {
        super.onCreate()
        // **Forced here on purpose, and this is the one statement in the class.** It reads like a no-op
        // and is not: a bare property access is what triggers the `lazy`. **The gain is that the
        // container's lifetime is decided at the point where the process's lifetime is decided** rather
        // than by whichever screen happens to ask first, and the cost is one object with one engine in
        // it — `Engine` construction builds a function table, which is real work, so doing it here keeps
        // it off the first frame of the first screen instead of putting it there. Deleting the line is
        // also correct behaviour and would only move that cost to the first frame, which is why the
        // comment exists: the next reader should know the line is load-bearing rather than delete it as
        // dead code.
        container
    }
}
