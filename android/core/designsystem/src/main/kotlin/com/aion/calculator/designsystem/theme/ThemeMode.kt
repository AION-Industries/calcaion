package com.aion.calculator.designsystem.theme

import android.animation.ValueAnimator

/** Dark is the designed primary; light is a first-class peer, not an afterthought. */
enum class ThemeMode { DARK, LIGHT }

/**
 * Whether animation is permitted at all.
 *
 * Read from [ValueAnimator.areAnimatorsEnabled], which is API 26+ and therefore exactly `minSdk`,
 * and which reflects the system setting rather than a guess at it. This is the single source for
 * that decision — a component that polls for itself is how a reduced-motion user ends up with one
 * animation that never stops.
 */
val motionEnabled: Boolean
    get() = ValueAnimator.areAnimatorsEnabled()
