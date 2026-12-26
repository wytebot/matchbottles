package com.matchbottles.game

import androidx.activity.ComponentActivity
import android.media.MediaPlayer
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** Quiet looping tune that stops whenever the game leaves the screen. */
@Composable
fun BackgroundMusic(activity: ComponentActivity, enabled: Boolean) {
    DisposableEffect(activity, enabled) {
        val player = if (enabled) MediaPlayer.create(activity, R.raw.music_loop)?.apply { isLooping = true; setVolume(0.25f, 0.25f) } else null
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) player?.start()
            if (event == Lifecycle.Event.ON_PAUSE) player?.pause()
        }
        // A newly added observer is caught up to the current state, which starts the music.
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer); player?.release() }
    }
}
