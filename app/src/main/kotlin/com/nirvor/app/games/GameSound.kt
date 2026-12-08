package com.nirvor.app.games

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.nirvor.app.R
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Short sounds, made by the app itself (no audio files). Call [release] when the screen closes. */
class GameSound(context: Context, private val player: PlayerProfile) {
    enum class S { Hit, Wall, Pocket, Slide, Tap, Win, Lose }

    private val pool = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
    ).build()

    private val ids: Map<S, Int> = try {
        val dir = File(context.cacheDir, "gamesound").apply { mkdirs() }
        val rawIds = mapOf(
            S.Hit to R.raw.carrom_hit,
            S.Wall to R.raw.carrom_wall,
            S.Pocket to R.raw.carrom_pocket,
            S.Slide to R.raw.carrom_slide,
        )
        S.entries.associateWith { s ->
            val raw = rawIds[s]
            if (raw != null) {
                pool.load(context, raw, 1)
            } else {
                val f = File(dir, "${s.name}2.wav")
                if (!f.exists()) f.writeBytes(wav(make(s)))
                pool.load(f.absolutePath, 1)
            }
        }
    } catch (e: Exception) {
        emptyMap() // no space: play silently
    }

    fun play(s: S, volume: Float = 1f) {
        if (player.sound) ids[s]?.let { pool.play(it, volume, volume, 1, 0, 1f) }
    }

    fun release() = pool.release()

    private fun make(s: S): FloatArray = when (s) {
        // Crisp wooden/acrylic carrom coin clack
        S.Hit -> tone(0.055, 85.0) { t, n ->
            0.55 * sin(2 * PI * 620 * t) + 0.30 * sin(2 * PI * 1240 * t) + 0.15 * sin(2 * PI * 1950 * t) + 0.45 * n * exp(-140 * t)
        }
        // Wooden board frame knock
        S.Wall -> tone(0.085, 55.0) { t, n ->
            0.65 * sin(2 * PI * 270 * t) + 0.25 * sin(2 * PI * 540 * t) + 0.35 * n * exp(-90 * t)
        }
        // Soft net pocket drop
        S.Pocket -> tone(0.24, 18.0) { t, n ->
            0.65 * sin(2 * PI * (155 - 140 * t) * t) + 0.25 * n * exp(-25 * t)
        }
        // Powdered wood rubbing/sliding friction ("কাঠে ঘষা খাওয়ার সাউন্ড")
        S.Slide -> slideSound(0.24)
        S.Tap -> tone(0.06, 80.0) { t, n -> 0.7 * sin(2 * PI * 900 * t) + 0.1 * n }
        S.Win -> melody(523.0, 659.0, 784.0, 1047.0)
        S.Lose -> melody(392.0, 330.0, 262.0)
    }

    private fun slideSound(sec: Double): FloatArray {
        val r = Random(19)
        val count = (sec * RATE).toInt()
        var lp = 0.0
        var prev = 0.0
        return FloatArray(count) { i ->
            val t = i.toDouble() / RATE
            val env = sin(PI * (t / sec)).coerceIn(0.0, 1.0) * exp(-4.5 * t)
            val white = r.nextDouble() * 2 - 1
            // Band-pass style wood friction: smooth out harsh highs, keep woody mid texture
            lp = lp * 0.78 + white * 0.22
            val band = lp - prev * 0.55
            prev = lp
            val grain = 0.12 * sin(2 * PI * 340 * t) + 0.08 * sin(2 * PI * 520 * t)
            ((band * 1.45 + grain * 0.25) * env).toFloat()
        }
    }

    private fun tone(sec: Double, fade: Double, f: (Double, Double) -> Double): FloatArray {
        val r = Random(7)
        return FloatArray((sec * RATE).toInt()) { i ->
            val t = i.toDouble() / RATE
            (f(t, r.nextDouble() * 2 - 1) * exp(-fade * t)).toFloat()
        }
    }

    private fun melody(vararg notes: Double): FloatArray =
        notes.map { n -> tone(0.16, 9.0) { t, _ -> 0.5 * sin(2 * PI * n * t) } }.reduce { a, b -> a + b }

    private fun wav(x: FloatArray): ByteArray {
        val b = ByteBuffer.allocate(44 + x.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + x.size * 2).put("WAVEfmt ".toByteArray()).putInt(16)
        b.putShort(1).putShort(1).putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(x.size * 2)
        x.forEach { b.putShort((it.coerceIn(-1f, 1f) * 32000).toInt().toShort()) }
        return b.array()
    }

    private companion object {
        const val RATE = 22050
    }
}
