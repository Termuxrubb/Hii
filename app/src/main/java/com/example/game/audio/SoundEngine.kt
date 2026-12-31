package com.example.game.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin real-time procedural audio synthesizer (zero external MP3 assets required):
 * - Engine RPM hum & gear shift tone modulation
 * - Multi-tone realistic Car Horn, deep Heavy SUV Dual-Horn, crisp Bike Beep
 * - Turbo Nitro Booster spool & afterburner jet whoosh
 * - Drift tire screech
 * - Impact thud / glass crunch burst
 * - Rain ambient noise bed
 */
class SoundEngine {
    private val sampleRate = 22050
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null
    private var track: AudioTrack? = null

    @Volatile var isMuted: Boolean = false
    @Volatile var inVehicle: Boolean = false
    @Volatile var isBike: Boolean = false
    @Volatile var rpmRatio: Float = 0.1f
    @Volatile var isHonking: Boolean = false
    @Volatile var hornFreqA: Float = 420f
    @Volatile var hornFreqB: Float = 525f
    @Volatile var isBoosting: Boolean = false
    @Volatile var isDrifting: Boolean = false
    @Volatile var rainIntensity: Float = 0f
    @Volatile var masterVolume: Float = 0.90f
    @Volatile var engineVolume: Float = 0.85f
    @Volatile var hornSirenVolume: Float = 0.90f
    @Volatile var ambientRadioVolume: Float = 0.65f
    @Volatile private var crashImpulse: Float = 0f
    @Volatile private var punchImpulse: Float = 0f
    @Volatile private var shiftPopImpulse: Float = 0f

    fun triggerCrash(strength: Float) {
        crashImpulse = (crashImpulse + strength).coerceIn(0f, 1f)
    }

    fun triggerPunch() {
        punchImpulse = 0.85f
    }

    fun triggerGearShiftPop() {
        shiftPopImpulse = 0.65f
    }

    fun start() {
        if (running.getAndSet(true)) return
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(1024)

        val audioTrack = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Throwable) {
            running.set(false)
            return
        }
        track = audioTrack
        try {
            audioTrack.play()
        } catch (_: Throwable) {
            running.set(false)
            return
        }

        thread = Thread({
            val chunk = ShortArray(512)
            var engPhase = 0.0
            var hornPhaseA = 0.0
            var hornPhaseB = 0.0
            var turboPhase = 0.0
            var screechPhase = 0.0
            var lpNoise = 0f
            val twoPi = 2.0 * PI

            while (running.get()) {
                val muted = isMuted
                val veh = inVehicle
                val bike = isBike
                val rpm = rpmRatio.coerceIn(0f, 1.2f)
                val honk = isHonking
                val hA = hornFreqA.toDouble()
                val hB = hornFreqB.toDouble()
                val boost = isBoosting
                val drift = isDrifting
                val rain = rainIntensity

                for (i in chunk.indices) {
                    if (muted) {
                        chunk[i] = 0
                        continue
                    }
                    var out = 0f
                    val white = Random.nextFloat() * 2f - 1f
                    lpNoise = lpNoise * 0.88f + white * 0.12f

                    val mVol = masterVolume.coerceIn(0f, 1f)
                    val eVol = engineVolume.coerceIn(0f, 1f)
                    val hVol = hornSirenVolume.coerceIn(0f, 1f)
                    val aVol = ambientRadioVolume.coerceIn(0f, 1f)

                    // Engine hum
                    if (veh) {
                        val baseHz = if (bike) 95.0 + rpm * 240.0 else 56.0 + rpm * 155.0
                        engPhase += twoPi * baseHz / sampleRate
                        if (engPhase > twoPi) engPhase -= twoPi
                        val engWave = (sin(engPhase) * 0.55 + sin(engPhase * 2.0) * 0.30 + sin(engPhase * 3.0) * 0.15).toFloat()
                        out += engWave * (0.12f + rpm * 0.14f) * eVol
                    }

                    // Multi-tone Horn
                    if (honk) {
                        hornPhaseA += twoPi * hA / sampleRate
                        hornPhaseB += twoPi * hB / sampleRate
                        if (hornPhaseA > twoPi) hornPhaseA -= twoPi
                        if (hornPhaseB > twoPi) hornPhaseB -= twoPi
                        val tone = (sin(hornPhaseA) + sin(hornPhaseB)) * 0.32 +
                            (sin(hornPhaseA * 2.0) + sin(hornPhaseB * 2.0)) * 0.10
                        out += tone.toFloat() * 0.38f * hVol
                    }

                    // Nitro turbo spool & jet roar
                    if (boost) {
                        turboPhase += twoPi * (420.0 + rpm * 980.0) / sampleRate
                        if (turboPhase > twoPi) turboPhase -= twoPi
                        out += (sin(turboPhase).toFloat() * 0.11f + lpNoise * 0.32f) * eVol
                    }

                    // Drift tire screech
                    if (drift) {
                        screechPhase += twoPi * (1480.0 + sin(engPhase) * 110.0) / sampleRate
                        if (screechPhase > twoPi) screechPhase -= twoPi
                        out += (sin(screechPhase).toFloat() * 0.08f + white * 0.06f) * eVol
                    }

                    // Gear shift exhaust pop
                    if (shiftPopImpulse > 0.01f) {
                        out += (white * 0.35f + lpNoise * 0.45f) * shiftPopImpulse * 0.35f * eVol
                        shiftPopImpulse *= 0.996f
                    }

                    // Crash impact crunch
                    if (crashImpulse > 0.01f) {
                        out += (lpNoise * 0.7f + white * 0.35f) * crashImpulse * 0.65f
                        crashImpulse *= 0.9985f
                    }

                    // Melee punch thump
                    if (punchImpulse > 0.01f) {
                        out += lpNoise * punchImpulse * 0.45f
                        punchImpulse *= 0.994f
                    }

                    // Rain ambient layer
                    if (rain > 0.02f) {
                        out += white * 0.042f * rain * aVol
                    }

                    val clamped = (out * mVol).coerceIn(-0.92f, 0.92f)
                    chunk[i] = (clamped * 32767f).toInt().toShort()
                }

                try {
                    audioTrack.write(chunk, 0, chunk.size)
                } catch (_: Throwable) {
                    break
                }
            }
        }, "MetroDriveAudio").apply {
            priority = Thread.MIN_PRIORITY + 2
            start()
        }
    }

    fun stop() {
        if (!running.getAndSet(false)) return
        try {
            thread?.join(250)
        } catch (_: InterruptedException) {
            // ignore
        }
        thread = null
        try {
            track?.pause()
            track?.flush()
            track?.release()
        } catch (_: Throwable) {
            // ignore
        }
        track = null
    }
}
