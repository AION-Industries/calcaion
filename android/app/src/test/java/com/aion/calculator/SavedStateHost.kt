package com.aion.calculator

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.enableSavedStateHandles
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import com.aion.calculator.di.AppContainer
import com.aion.calculator.settings.AppSettings
import com.aion.calculator.settings.SettingsWriter
import com.aion.calculator.ui.CalculatorViewModel

/**
 * The fixture a saved-state test needs, in one place, because it is not one thing.
 *
 * **Why this is its own file rather than the tail of `CalculatorViewModelTest`.** That suite is about
 * what the ViewModel does to a state; this is about how a state is reached at all, and the two grew
 * apart when the settings tier arrived — a third constructor argument on the ViewModel is two more
 * fixture lines, which pushed a file that was already at 496 over the 500 cap. **The split is by
 * responsibility, which is the reason the cap moved from 300 to 500 in the first place**, and it also
 * means a suite about the *other* tier can reach the same host rather than growing a second copy of it.
 *
 * ## Why the fixture is this shape at all
 *
 * **The obvious test — `CalculatorViewModel(SavedStateHandle(), core)` — compiles, passes, and proves
 * nothing:** it hands the ViewModel a brand-new empty handle, so it can only ever show that an empty map
 * restores to an empty state. **The first cut of Part A's plan did exactly that in *production*,** which
 * is why the whole restore path was dead code wearing a feature. So every test reaches the ViewModel the
 * way Compose does:
 *
 * 1. a [SavedStateRegistryOwner] that is also a [ViewModelStoreOwner] and a [LifecycleOwner], with a
 *    real [SavedStateRegistry] behind it — the three things `ComponentActivity` is;
 * 2. [enableSavedStateHandles], which is the enablement that installs the provider;
 * 3. [MutableCreationExtras] carrying `SAVED_STATE_REGISTRY_OWNER_KEY` and `VIEW_MODEL_STORE_OWNER_KEY` —
 *    the keys `defaultViewModelCreationExtras` carries;
 * 4. a real [ViewModelProvider], which is what supplies the third key `createSavedStateHandle` demands,
 *    `VIEW_MODEL_KEY`.
 *
 * **Step 4 is not optional and that is measured, not asserted.** Hand-building the extras and calling
 * `createSavedStateHandle()` on them fails with `CreationExtras must have a value by 'VIEW_MODEL_KEY'` —
 * the handle can only be reached through a provider that has decided *which* ViewModel it is for. **A
 * test that reaches the handle any other way is not reaching it the way the app will.**
 *
 * ## What this fixture cannot reach, and it is worth being exact about
 *
 * **A *process death* re-creates the handle from the saved `android.os.Bundle`, and that hop is not
 * testable here.** `Bundle` is `final` at `compileSdk 34` so it cannot be subclassed, and with the
 * default mockable android.jar its methods throw `not mocked` — measured, and `createSavedStateHandle`
 * cannot be reached at all without `unitTests.isReturnDefaultValues`, which `app/build.gradle.kts` sets
 * and explains. **That setting does not hide anything in the flow these tests use**: the one `Bundle`
 * call in it is `getBundle`, and `null` is the correct answer for a registry that has just restored with
 * nothing saved. **A fake `android.os.Bundle` in this source set was considered and rejected** — it
 * would have to implement every method androidx calls on it, and a platform class maintained by hand in
 * a test directory is the kind of fake this project does not keep. So the save-then-rebuild hop belongs
 * to the androidTest row that spec §8.1 already leaves open. Everything between the handle and the
 * ViewModel — that it is the registry's, that what is written to it is read back by the next
 * generation, and that it can be saved at all — is covered.
 *
 * **The settings default rather than being required, and the reason is which suite this serves.** These
 * are the *rotation* tier's tests: `SettingsPrecedenceTest` is where the two tiers disagree, and it
 * exercises `initialState` directly rather than through a container. **Defaulting here means the
 * rotation tests keep saying what they said before the second tier existed**, rather than each of them
 * growing a line about a value none of them varies — and a test that *does* care passes one explicitly,
 * which is a difference a reader can see.
 */
internal class SavedStateHost : SavedStateRegistryOwner, ViewModelStoreOwner {

    /**
     * **Declared before [registry] on purpose.**
     *
     * `SavedStateRegistryController.create(owner)` reads `owner.lifecycle` in its constructor, so a
     * `lifecycle` that is not yet assigned hands it null and the failure appears a long way from its
     * cause.
     */
    private val lifecycleRegistry = LifecycleRegistry.createUnsafe(this)
    private val registry = SavedStateRegistryController.create(this)

    /** Kept across generations on purpose: see [rotate] for what a rotation models. */
    private val store = ViewModelStore()

    init {
        // **What `ComponentActivity.onCreate` does, and the call is required rather than tidy.**
        // `performRestore(null)` is `onCreate`'s restore with no bundle, which is exactly what a first
        // creation passes; without it `consumeRestoredStateForKey` refuses with "You can
        // consumeRestoredStateForKey only after super.onCreate of corresponding component" and the handle
        // cannot be reached at all. **Its own source says it performs the attachment too** — it calls
        // `performAttach()` when the controller has not attached, "to support backward compatibility with
        // libraries that do not explicitly call performAttach()" — so the second call is not made here
        // and adding one throws `SavedStateRegistry was already attached`.
        //
        // **`null` is not a shortcut around the missing `Bundle`; it is what a fresh process actually
        // passes.** The argument a *recreated* process passes is the one this suite cannot build, for the
        // reason in the file KDoc.
        registry.performRestore(null)
    }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = registry.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store
}

/** The extras `defaultViewModelCreationExtras` carries, and no others that matter here. */
internal fun SavedStateHost.extras() = MutableCreationExtras().apply {
    set(SAVED_STATE_REGISTRY_OWNER_KEY, this@extras)
    set(VIEW_MODEL_STORE_OWNER_KEY, this@extras)
}

/**
 * One screen's ViewModel: a real provider, a real core from a real container, the real handle.
 *
 * **[writer] defaults to a writer that discards rather than one that stores, because a silent discard
 * is the single thing this fixture could hide — [DISCARDING_WRITER] argues that and
 * `SettingsWriteThroughTest` is the suite that watches a write instead of dropping it.**
 */
internal fun viewModel(
    host: SavedStateHost = SavedStateHost(),
    container: AppContainer = AppContainer(),
    settings: AppSettings = AppSettings(),
    writer: SettingsWriter = DISCARDING_WRITER,
): CalculatorViewModel {
    host.enableSavedStateHandles()
    val provider = ViewModelProvider(
        ViewModelStore(),
        CalculatorViewModel.factory(container.core, settings, writer),
        host.extras(),
    )
    return provider[CalculatorViewModel::class.java]
}

/**
 * The restart tier's writer for a suite that is not about the restart tier.
 *
 * **It discards, and that is stated rather than made to look like a store.** The tests that *are*
 * about the write through — whether an action produces one, what it carries, and whether a settings
 * value beats the handle — are `SettingsWriteThroughTest`, and they pass a recorder of their own.
 * **This default exists so that the rotation tier's fourteen tests keep saying what they said before
 * the write-through existed**, rather than each growing a line about a writer none of them reads.
 *
 * **A silent discard is the one thing that would be dangerous if it hid a write**, and it cannot: the
 * ViewModel writes nothing at construction, so a suite here that dispatched an angle action would be
 * discarding a write that no assertion in this module is watching — which is precisely why the suite
 * that *does* watch one exists and why this one carries this comment.
 */
private val DISCARDING_WRITER = SettingsWriter { }

/**
 * The rotation: the same registry and the same handle, a fresh core, and a ViewModel built again.
 *
 * **The fresh [AppContainer] is the point, not a detail** — it is a new
 * [com.aion.calculator.core.CalculatorCore] over a new [com.aion.calculator.core.engine.EvalContext],
 * which starts in degrees, so anything restored has to re-assert itself to be right.
 *
 * **The fresh [ViewModelStore] is faithful rather than convenient.** A configuration change keeps the
 * store, keeps the `SavedStateHandlesVM` inside it, and so keeps the `SavedStateHandle` instances keyed
 * to it: **the handle a ViewModel is given is a property of the *owner*, not of the ViewModel**, which is
 * why a re-created ViewModel gets the handle the previous one wrote to.
 *
 * **[settings] is a parameter because the settings tier does not rotate.** A rotation returns the same
 * file, so the second generation reads the same values; passing them again rather than letting
 * `AppSettings()` stand would only hide that if a caller passed something different on one side.
 */
internal fun rotate(
    host: SavedStateHost,
    settings: AppSettings = AppSettings(),
    writer: SettingsWriter = DISCARDING_WRITER,
): CalculatorViewModel = viewModel(host, AppContainer(), settings, writer)

/**
 * The ViewModel's two private saved-state keys, written out as literals.
 *
 * **This file asserts on key *names* for exactly one reason, and it is a decision rather than an
 * oversight: a corrupt name can only be supplied under the real key, because the name is the value being
 * corrupted.** Everywhere else the keys are never named — no test here asserts that a rotation restored
 * a field *by name*, only that the field came back — and the characterisation test that does need a key
 * deliberately uses [A_KEY_THAT_IS_NOT_OURS] instead, because there the name is not what is under test.
 *
 * **A rename of either key is expected to turn the corrupt-enum test red, and that is the intended
 * outcome rather than a false alarm**: a saved name that no longer restores is a user losing their line,
 * so the suite refusing to let the two copies drift is the correct answer. Nothing production-facing
 * reads these.
 */
internal const val ANGLE_KEY = "com.aion.calculator.angleMode"
internal const val MODE_KEY = "com.aion.calculator.mode"

/**
 * The key the `2nd` latch was saved under by the Task 5 build, named here and nowhere else.
 *
 * **A literal for a key this module no longer writes, and that is the whole reason it lives in this file.**
 * `CalculatorViewModel`'s `SECOND` constant was deleted in one-keypad Task 6 with the field it wrote, and
 * **a deleted constant cannot be named by a test that needs to prove the key is ignored.** The
 * characterisation this supports is "a bundle from the build before the latch left restores to the
 * ordinary default state", and the only way to supply one is to write the old key — which is exactly what
 * `CalculatorViewModelTest`'s stale-bundle test does.
 *
 * **It is here rather than in that test because this file already holds the keys a test has to name, and
 * the argument at the top of this one — *asserting on a key's name is for exactly one reason, and the
 * reason is that the name is the value being corrupted or ignored* — applies to a third key for the same
 * reason. `SavedStateHandle`'s `Map` constructor validates nothing, which is what makes supplying an
 * arbitrary key possible at all.
 */
internal const val THE_SHIFT_KEY_TASK_5_WROTE = "com.aion.calculator.secondActive"

/**
 * A key that is deliberately none of ours, so the characterisation test cannot be read as pinning one:
 * the assertion there is about the *type* check, and `SavedStateHandle` validates a name no more than a
 * value.
 */
internal const val A_KEY_THAT_IS_NOT_OURS = "a.key.that.is.not.ours"
