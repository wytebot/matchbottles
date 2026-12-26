package com.matchbottles.game

import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.activity.ComponentActivity
import androidx.compose.runtime.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** Reliable looping music: starts immediately when enabled while the Activity is resumed. */
@Composable
fun BackgroundMusic(activity: ComponentActivity, enabled: Boolean) {
    val player = remember(activity) {
        MediaPlayer.create(
            activity.applicationContext,
            R.raw.music_loop,
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
            0
        )?.apply {
            isLooping = true
            setVolume(0.85f, 0.85f)
            setOnErrorListener { mp, _, _ ->
                runCatching { mp.reset() }
                true
            }
        }
    }
    var resumed by remember(activity) {
        mutableStateOf(activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(activity, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> resumed = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> resumed = false
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        // addObserver does not replay ON_RESUME; sample the current state explicitly.
        resumed = activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        onDispose {
            activity.lifecycle.removeObserver(observer)
            runCatching { player?.stop() }
            player?.release()
        }
    }

    LaunchedEffect(player, enabled, resumed) {
        if (player == null) return@LaunchedEffect
        if (enabled && resumed) {
            runCatching {
                if (!player.isPlaying) player.start()
                player.setVolume(0.85f, 0.85f)
            }
        } else {
            runCatching { if (player.isPlaying) player.pause() }
        }
    }
}
