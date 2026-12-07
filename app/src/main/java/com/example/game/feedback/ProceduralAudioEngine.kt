package com.example.game.feedback

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.game.model.SoundCue
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Synthesizes magical sound effects purely in Kotlin as 16-bit mono PCM waveforms
 * so the app delivers tactile, zero-asset pastoral & arcane audio without external files.
 */
class ProceduralAudioEngine {
    @Volatile
    var enabled: Boolean = true

    private val sampleRate = 22050
    private val executor = Executors.newFixedThreadPool(3)
    private val bank: Map<SoundCue, ShortArray> = buildSoundBank()
    private var lastPlayedTime = HashMap<SoundCue, Long>()

    fun play(cue: SoundCue) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        val prev = lastPlayedTime[cue] ?: 0L
        if (now - prev < 55L) return
        lastPlayedTime[cue] = now

        val pcm = bank[cue] ?: return
        executor.execute {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (pcm.size * 1000L) / sampleRate + 35L
                Thread.sleep(durationMs)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Gracefully ignore audio focus or teardown race
            }
        }
    }

    fun release() {
        executor.shutdownNow()
    }

    private fun buildSoundBank(): Map<SoundCue, ShortArray> = mapOf(
        SoundCue.FIRE_CHARGE_RELEASE to synthSweepNoise(0.28f, 440f, 150f, noiseMix = 0.55f, amp = 0.55f),
        SoundCue.EXPLOSION to synthExplosion(0.52f),
        SoundCue.EXPLOSION_BEAM to synthExplosion(0.88f, lowPitch = 64f, amp = 0.85f),
        SoundCue.RUNE_RING_LOCK to synthArpeggio(floatArrayOf(587.33f, 880f, 1174.66f), 0.24f, amp = 0.44f),
        SoundCue.LIGHTNING to synthLightning(0.19f),
        SoundCue.FROST_PULSE to synthChimeNoise(0.16f, 1520f, 2240f, noiseMix = 0.45f, amp = 0.32f),
        SoundCue.WIND_WHOOSH to synthSweepNoise(0.22f, 320f, 680f, noiseMix = 0.78f, amp = 0.34f),
        SoundCue.GROWTH_CHIME to synthArpeggio(floatArrayOf(523.25f, 659.25f, 783.99f, 1046.5f), 0.36f, amp = 0.40f),
        SoundCue.SINGULARITY_OPEN to synthSweepNoise(0.55f, 190f, 52f, noiseMix = 0.35f, amp = 0.62f),
        SoundCue.SINGULARITY_BURST to synthExplosion(0.75f, lowPitch = 58f, amp = 0.80f),
        SoundCue.TORNADO_HOWL to synthSweepNoise(0.45f, 260f, 490f, noiseMix = 0.72f, amp = 0.42f),
        SoundCue.TIME_REWIND to synthArpeggio(floatArrayOf(880f, 783.99f, 659.25f, 987.77f), 0.30f, amp = 0.36f),
        SoundCue.CLEAVE_FREEZE to synthChimeNoise(0.32f, 1760f, 2637f, noiseMix = 0.14f, amp = 0.46f),
        SoundCue.CLEAVE_SLASH to synthSweepNoise(0.24f, 1480f, 260f, noiseMix = 0.42f, amp = 0.58f),
        SoundCue.CLEAVE_SNAP to synthSweepNoise(0.42f, 2100f, 95f, noiseMix = 0.55f, amp = 0.72f),
        SoundCue.WARD_RAISE to synthChimeNoise(0.26f, 660f, 990f, noiseMix = 0.10f, amp = 0.42f),
        SoundCue.WARD_PARRY to synthArpeggio(floatArrayOf(880f, 1318.5f, 1760f), 0.34f, amp = 0.55f),
        SoundCue.WALL_RISE to synthExplosion(0.32f, lowPitch = 78f, amp = 0.55f),
        SoundCue.DASH to synthSweepNoise(0.17f, 620f, 240f, noiseMix = 0.65f, amp = 0.36f),
        SoundCue.JUMP to synthSweepNoise(0.13f, 240f, 460f, noiseMix = 0.15f, amp = 0.28f),
        SoundCue.HIT_CONFIRM to synthChimeNoise(0.11f, 920f, 1280f, noiseMix = 0.08f, amp = 0.42f),
        SoundCue.PLAYER_DAMAGED to synthSweepNoise(0.24f, 190f, 75f, noiseMix = 0.48f, amp = 0.58f),
        SoundCue.WORLD_RESET to synthArpeggio(floatArrayOf(440f, 554.37f, 659.25f, 880f), 0.45f, amp = 0.45f),
        SoundCue.ROUND_GONG to synthGong(0.68f)
    )

    private fun synthSweepNoise(
        durationSec: Float,
        fStart: Float,
        fEnd: Float,
        noiseMix: Float,
        amp: Float
    ): ShortArray {
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = sin(minOf(1f, t * 8f) * PI * 0.5).toFloat() * exp(-t * 3.8f)
            val freq = fStart + (fEnd - fStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val tone = sin(phase).toFloat()
            val white = Random.nextFloat() * 2f - 1f
            lp = lp * 0.72f + white * 0.28f
            val sample = (tone * (1f - noiseMix) + lp * noiseMix) * env * amp
            out[i] = (sample.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthExplosion(durationSec: Float, lowPitch: Float = 96f, amp: Float = 0.72f): ShortArray {
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = exp(-t * 4.5f)
            val freq = lowPitch * (1f - t * 0.65f)
            phase += 2.0 * PI * freq / sampleRate
            val sub = sin(phase).toFloat()
            val white = Random.nextFloat() * 2f - 1f
            lp = lp * 0.82f + white * 0.18f
            val sample = (sub * 0.55f + lp * 0.75f) * env * amp
            out[i] = (sample.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthLightning(durationSec: Float): ShortArray {
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val env = exp(-t * 6.2f)
            val freq = 1900f - t * 1400f
            phase += 2.0 * PI * freq / sampleRate
            val crack = (Random.nextFloat() * 2f - 1f) * 0.7f
            val zap = if (sin(phase) >= 0.0) 0.45f else -0.45f
            val sample = (crack + zap) * env * 0.62f
            out[i] = (sample.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthChimeNoise(
        durationSec: Float,
        f1: Float,
        f2: Float,
        noiseMix: Float,
        amp: Float
    ): ShortArray {
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val sec = i.toFloat() / sampleRate
            val env = exp(-t * 4.2f)
            val tone = (sin(2.0 * PI * f1 * sec) + 0.5 * sin(2.0 * PI * f2 * sec)).toFloat() * 0.65f
            val shimmer = (Random.nextFloat() * 2f - 1f)
            val sample = (tone * (1f - noiseMix) + shimmer * noiseMix) * env * amp
            out[i] = (sample.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthArpeggio(notes: FloatArray, durationSec: Float, amp: Float): ShortArray {
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        val noteLen = n / notes.size
        for (i in 0 until n) {
            val idx = (i / noteLen).coerceAtMost(notes.lastIndex)
            val localT = (i % noteLen).toFloat() / noteLen
            val sec = i.toFloat() / sampleRate
            val env = exp(-localT * 3.0f) * (1f - (i.toFloat() / n) * 0.35f)
            val f = notes[idx]
            val s = (sin(2.0 * PI * f * sec) + 0.35 * sin(4.0 * PI * f * sec)).toFloat() * env * amp
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }

    private fun synthGong(durationSec: Float): ShortArray {
        val n = (sampleRate * durationSec).toInt()
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / n
            val sec = i.toFloat() / sampleRate
            val env = exp(-t * 3.1f)
            val s = (
                sin(2.0 * PI * 220.0 * sec) * 0.55 +
                sin(2.0 * PI * 330.0 * sec) * 0.30 +
                sin(2.0 * PI * 528.0 * sec) * 0.22
            ).toFloat() * env * 0.52f
            out[i] = (s.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        return out
    }
}
