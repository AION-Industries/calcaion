package com.aion.calculator.designsystem.glass

import android.os.Build

/**
 * The one place that answers "can this device blur a backdrop?".
 *
 * `RenderEffect` is API 31+. `minSdk` is 26, so a large share of devices take the fallback and it
 * is a first-class path, not an edge case. Below 31 the aurora layer is not created at all: nothing
 * is recorded into it and nothing draws it, rather than a layer being built for an effect the
 * platform silently ignores.
 */
val canBlurBackdrop: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
