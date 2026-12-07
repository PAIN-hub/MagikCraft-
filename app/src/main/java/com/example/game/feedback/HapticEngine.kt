package com.example.game.feedback

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.game.model.HapticCue

/**
 * Tactile spell-impact vibration controller compatible from Android API 24 to 36.
 */
class HapticEngine(context: Context) {
    @Volatile
    var enabled: Boolean = true

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    fun trigger(cue: HapticCue) {
        if (!enabled) return
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = when (cue) {
                    HapticCue.LIGHT_TICK -> VibrationEffect.createOneShot(18L, 95)
                    HapticCue.SPELL_SELECT -> VibrationEffect.createOneShot(14L, 75)
                    HapticCue.CHARGE_PULSE -> VibrationEffect.createOneShot(24L, 110)
                    HapticCue.LIGHTNING_SNAP -> VibrationEffect.createWaveform(longArrayOf(0, 22, 18, 28), intArrayOf(0, 210, 0, 160), -1)
                    HapticCue.HEAVY_BLAST -> VibrationEffect.createOneShot(78L, 240)
                    HapticCue.CLEAVE_SLICE -> VibrationEffect.createWaveform(longArrayOf(0, 35, 16, 22), intArrayOf(0, 220, 0, 140), -1)
                    HapticCue.WARD_PARRY -> VibrationEffect.createWaveform(longArrayOf(0, 28, 22, 42), intArrayOf(0, 190, 0, 255), -1)
                    HapticCue.DAMAGE_THUD -> VibrationEffect.createOneShot(90L, 255)
                    HapticCue.DASH_BURST -> VibrationEffect.createOneShot(26L, 130)
                }
                vib.vibrate(effect)
            } else {
                val ms = when (cue) {
                    HapticCue.HEAVY_BLAST, HapticCue.DAMAGE_THUD -> 75L
                    HapticCue.CLEAVE_SLICE, HapticCue.WARD_PARRY -> 45L
                    else -> 20L
                }
                @Suppress("DEPRECATION")
                vib.vibrate(ms)
            }
        } catch (_: SecurityException) {
            // Safely ignore if vibrator permission is unavailable
        }
    }
}
