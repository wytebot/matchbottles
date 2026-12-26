package com.matchbottles.game

import androidx.compose.runtime.compositionLocalOf

/** True when endless animations (water, bubbles, pulses, confetti) should be cut back for smoother play. */
val LocalReduceMotion = compositionLocalOf { false }
