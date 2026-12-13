package com.aion.calculator

import android.os.Bundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * What `android.os.Bundle` is in this module's unit tests, which is **not** a Bundle.
 *
 * **`app/build.gradle.kts` sets `unitTests.isReturnDefaultValues = true`** because
 * `SavedStateHandleSupport.createSavedStateHandle` reaches the handle through `Bundle.getBundle` and the
 * default mockable android.jar throws `Method getBundle in android.os.Bundle not mocked` there. Measured:
 * with the flag off, ten of `CalculatorViewModelTest`'s tests fail that way and the other 114 tests in
 * this module are unaffected — so the flag is load-bearing for the file that models a rotation, and
 * harmless to the rest.
 *
 * **The price of that flag is this file's reason to exist.** With it on, every method body in the
 * mockable android.jar is a bare `return default`, so `android.os.Bundle` here is a hollow stub: `putString`
 * returns `void` and stores nothing, `size()` is `0`, and `getBundle` is `null`. **The writes are
 * discarded, not merely unread.** That is the hazard, and it is scheduled rather than hypothetical —
 * `CalculatorViewModelTest` deliberately cannot test the save → `Bundle` → restore hop of a process death,
 * spec §8.1 leaves it to an androidTest row that is still open, and the day that hop is pulled down into
 * `:app` this flag will make a completely broken round trip pass, because "nothing came back" is exactly
 * what a stub that can never carry anything returns.
 *
 * **So this is stated as an assertion rather than left to a comment.** Every other android.jar assumption
 * in this module is inherited silently; this one is the only one that can make a test *pass* wrongly, and
 * a test that says so is worth more than a paragraph describing it. **If this test ever goes red, the
 * module's `isReturnDefaultValues` assumption has changed** — most plausibly because a real Bundle arrived
 * (Robolectric, or an androidTest dependency), and the fix is to re-read every test that touches a
 * `SavedStateHandle`, not to update this number.
 */
class SavedStateHandleStubTest {

    @Test
    fun `a Bundle in this module discards what is written to it, and returns null for what is read`() {
        // **The whole hazard, in one method.** A `putString` that returns `void` and leaves `size()` at `0`
        // is not a Bundle that a restore could read from; it is a no-op with a Bundle's type. Asserting
        // this is what stops a future JVM test from claiming to have covered a hop that this module's
        // android.jar cannot perform.
        val bundle = Bundle()
        bundle.putString("com.aion.calculator.expression", "2+3*4")
        assertEquals("a write to the stub is discarded, so it can never carry anything", 0, bundle.size())
        assertNull("and a read of a sub-bundle is null whatever was put in one", bundle.getBundle("anything"))
    }
}
