package com.matchbottles.game

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool

enum class Sfx(val file: Int) { PICKUP(R.raw.sfx_pickup), PLACE(R.raw.sfx_place), MATCH(R.raw.sfx_match), ICE(R.raw.sfx_ice), WIN(R.raw.sfx_win) }

class SoundManager(context: Context) {
    private val pool = SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        .build()
    private val ids = Sfx.values().associateWith { pool.load(context, it.file, 1) }

    fun play(sfx: Sfx, rate: Float = 1f) { pool.play(ids.getValue(sfx), 0.8f, 0.8f, 1, 0, rate) }
    fun release() = pool.release()
}
