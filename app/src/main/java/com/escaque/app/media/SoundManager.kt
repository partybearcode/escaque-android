package com.escaque.app.media

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.escaque.app.R
import com.escaque.app.data.Settings

class SoundManager(context: Context, private val settings: Settings) {

    enum class Effect { MOVE, CAPTURE, CHECK, SUCCESS, ERROR, GAME_END }

    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .build()

    private val ids: Map<Effect, Int> = mapOf(
        Effect.MOVE to pool.load(context, R.raw.sfx_move, 1),
        Effect.CAPTURE to pool.load(context, R.raw.sfx_capture, 1),
        Effect.CHECK to pool.load(context, R.raw.sfx_check, 1),
        Effect.SUCCESS to pool.load(context, R.raw.sfx_success, 1),
        Effect.ERROR to pool.load(context, R.raw.sfx_error, 1),
        Effect.GAME_END to pool.load(context, R.raw.sfx_game_end, 1),
    )

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    /** Reproduce un efecto si el sonido está activado. */
    fun play(effect: Effect) {
        if (!settings.soundEnabled) return
        ids[effect]?.let { pool.play(it, 1f, 1f, 1, 0, 1f) }
    }

    /** Sonido adecuado para una jugada según sea captura, jaque o normal. */
    fun playMove(capture: Boolean, check: Boolean) = play(
        when {
            check -> Effect.CHECK
            capture -> Effect.CAPTURE
            else -> Effect.MOVE
        },
    )

    /** Vibra brevemente si la vibración está activada. */
    fun vibrateError() {
        if (!settings.vibrationEnabled) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 40, 60, 40), -1))
        } else {
            @Suppress("DEPRECATION")
            v.vibrate(longArrayOf(0, 40, 60, 40), -1)
        }
    }
}
