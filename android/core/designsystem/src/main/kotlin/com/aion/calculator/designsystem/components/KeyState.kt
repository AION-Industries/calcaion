package com.aion.calculator.designsystem.components

/**
 * The three *resting* states a key can be in. Spec §4.9.
 *
 * **A press is not one of them, and that is a decision rather than an omission.** `PRESSED` was the
 * fourth value until this round, and listing it beside the resting states is a category error: it
 * reads as "these are peers, pick one", which is exactly what the first implementation did, with
 * `effective = if (pressed) PRESSED else state`. A held selected operator therefore lost its accent
 * tier, its 2dp border, its glow and its full-white highlight in one frame, and got all four back on
 * release. **The bug was not a missing `&&`; it was that the type invited choosing instead of
 * composing.** A press is a transient derived from the interaction source, and a state model that
 * erases a co-occurring signal is worse than one that lacks the signal — so a caller saying `SELECTED`
 * and a finger saying "down" are two facts, and neither is allowed to overwrite the other.
 *
 * The price is that a press can no longer be *asserted* through `state` — there is no value to pass
 * that would buy a press visual with no finger on the key. For a calculator's touch targets that price
 * is nothing, and if a caller ever needs it — a `=` pulse shown as a still, say — it arrives as a
 * parameter *beside* [CalculatorKey]'s `state`, never as a fourth resting value.
 *
 * **Not four, either.** The spec's fifth, `Error`, described a coral tint and a shake on the
 * *result*, and a key cannot fail — so it was a state no key could reach, which is the same defect as
 * a missing one, pointing the other way. The error treatment belongs to the result component, and
 * §4.9 now says so where it used to imply otherwise.
 *
 * Colour is never the only signal: `SELECTED` also changes the border's weight and the highlight's
 * brightness, because a calculator that signals a held operator only by tint is unusable for a
 * colour-blind user.
 */
enum class KeyState { IDLE, SELECTED, DISABLED }
