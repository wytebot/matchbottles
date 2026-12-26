package com.matchbottles.game

import androidx.activity.ComponentActivity
import android.media.MediaPlayer
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** Looping background tune. It plays only while [enabled] is true and the app is in front. */
@Composable
fun BackgroundMusic(activity: ComponentActivity, enabled: Boolean) {
    val player = remember(activity) {
        MediaPlayer.create(activity, R.raw.music_loop)?.apply { isLooping = true; setVolume(0.6f, 0.6f) }
    }
    var resumed by remember { mutableStateOf(false) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumed = true
            if (event == Lifecycle.Event.ON_PAUSE) resumed = false
        }
        // A newly added observer is caught up to the current state, so this also picks up a resumed activity.
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer); player?.release() }
    }
    DisposableEffect(player, enabled && resumed) {
        if (enabled && resumed) player?.start() else player?.pause()
        onDispose { }
    }
}
