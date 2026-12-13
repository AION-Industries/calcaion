package com.aion.calculator.settings

/**
 * The restart tier's write, in the shape the one writer can call.
 *
 * ## Why this is an interface at all, and why its one method is not `suspend`
 *
 **[CalculatorViewModel.onAction] is a UI callback and cannot suspend**, and
 * [SettingsStore.update] does suspend — `DataStore.edit` is a read-modify-write transaction that
 * completes when the value is durably on disk. **So the ViewModel asks for a change and the thing on
 * the other side of this interface runs the transaction.** In the app that other side is a
 * `rememberCoroutineScope`'s `launch`; in `SettingsWriteThroughTest` it is a recorder. **Neither is
 * the writer in the sense that matters: the ViewModel is, because it is the only thing that decides
 * *what* changes.**
 *
 * **This is the difference from the `LaunchedEffect` that was refused for the DEG/RAD key, and it is
 * worth stating precisely because both arrangements touch the store.** A mirror would have had the
 * *composable* deciding a field's value on every recomposition, from a state the ViewModel owns —
 * two writers for one value. This has the ViewModel decide once, inside `onAction`, at the moment the
 * action that caused it arrives, and the composition carries the request rather than making it.
 *
 * ## Why the parameter is a transform and not a value
 *
 **Because a value would silently undo whatever the Settings screen changed in the meantime.**
 `SettingsStore.update`'s own KDoc is the argument: `edit` reads, applies and writes back inside one
 transaction, so the only safe payload is a *change* to apply to what is there. **A whole
 * [AppSettings] would carry four stale fields — a theme, a precision, haptics and exact mode — and the
 * unit, the one thing meant to be written, would be the only survivor.** `SettingsWriteThroughTest`
 * pins exactly this, and it is the test that reds if the parameter is ever "helpfully" narrowed.
 *
 * **A `fun interface` rather than a typealias for a function type**, so that a test's recorder and the
 * screen's `launch` are named things and a reader can tell from the signature which side is which.
 */
internal fun interface SettingsWriter {

    /**
     * Ask for [change] to be applied to the stored settings.
     *
     * **The return is nothing and the outcome is not reported, which is deliberate.** The caller is
     * `onAction`, a UI callback that cannot suspend and has nowhere to show a failure; a `Result` here
     * would be a value every call site discards, which is a worse claim than none. **What happens if
     * the write fails is that the unit does not survive the process** — a single missed preference,
     * the same consequence as the store's own `catch`, and recorded in `SettingsStore`'s KDoc.
     */
    fun write(change: (AppSettings) -> AppSettings)
}
