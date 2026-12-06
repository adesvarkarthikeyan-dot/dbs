package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.KiAttackType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class KiSoundEngine {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile
    var isEnabled: Boolean = true

    private val sampleRate = 22050

    fun playPowerUpBurst(isDivine: Boolean = false) {
        if (!isEnabled) return
        scope.launch {
            val durationSec = 0.85
            val count = (sampleRate * durationSec).toInt()
            val samples = ShortArray(count)
            var phase1 = 0.0
            var phase2 = 0.0
            val baseStart = if (isDivine) 140.0 else 95.0
            val baseEnd = if (isDivine) 560.0 else 380.0
            for (i in 0 until count) {
                val t = i.toDouble() / sampleRate
                val progress = i.toDouble() / count
                val freq = baseStart + (baseEnd - baseStart) * progress * progress
                phase1 += 2.0 * PI * freq / sampleRate
                phase2 += 2.0 * PI * (freq * 1.503) / sampleRate
                val env = sin(PI * progress).coerceAtLeast(0.0)
                val rumble = sin(phase1) * 0.45 + sin(phase1 * 2.0) * 0.25 + sin(phase2) * 0.2
                val shimmer = if (isDivine) sin(phase2 * 3.0) * 0.15 else 0.0
                val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.14 * (1.0 - progress * 0.4)
                val raw = (rumble + shimmer + noise) * env
                samples[i] = (raw.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.65).toInt().toShort()
            }
            playPcm(samples)
        }
    }

    fun playLightningCrackle() {
        if (!isEnabled) return
        scope.launch {
            val durationSec = 0.28
            val count = (sampleRate * durationSec).toInt()
            val samples = ShortArray(count)
            for (i in 0 until count) {
                val progress = i.toDouble() / count
                val spike = if (i % 190 < 40) 1.0 else 0.25
                val env = exp(-progress * 6.5) * spike
                val noise = Random.nextDouble() * 2.0 - 1.0
                val snap = sin(2.0 * PI * 1450.0 * i / sampleRate) * 0.35
                val raw = (noise * 0.7 + snap) * env
                samples[i] = (raw.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.6).toInt().toShort()
            }
            playPcm(samples)
        }
    }

    fun playTransformationFlash() {
        if (!isEnabled) return
        scope.launch {
            val durationSec = 0.55
            val count = (sampleRate * durationSec).toInt()
            val samples = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val progress = i.toDouble() / count
                val freq = 920.0 * exp(-progress * 2.4) + 75.0
                phase += 2.0 * PI * freq / sampleRate
                val env = exp(-progress * 3.8)
                val noise = (Random.nextDouble() * 2.0 - 1.0) * 0.35 * exp(-progress * 5.0)
                val raw = (sin(phase) * 0.65 + noise) * env
                samples[i] = (raw.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.72).toInt().toShort()
            }
            playPcm(samples)
        }
    }

    fun playKiAttackSound(type: KiAttackType) {
        if (!isEnabled) return
        scope.launch {
            val durationSec = 1.05
            val count = (sampleRate * durationSec).toInt()
            val samples = ShortArray(count)
            var phaseA = 0.0
            var phaseB = 0.0
            val chargePitch = when (type) {
                KiAttackType.KAMEHAMEHA -> 240.0
                KiAttackType.FINAL_FLASH -> 280.0
                KiAttackType.GALICK_GUN -> 210.0
                KiAttackType.SPECIAL_BEAM_CANNON -> 420.0
                KiAttackType.SPIRIT_BOMB -> 160.0
                KiAttackType.BIG_BANG_ATTACK -> 260.0
                KiAttackType.DESTRUCTO_DISC -> 520.0
                KiAttackType.ENERGY_BLAST -> 340.0
            }
            for (i in 0 until count) {
                val progress = i.toDouble() / count
                val isFirePhase = progress > 0.34
                val freq = if (!isFirePhase) {
                    chargePitch * (1.0 + progress * 2.1)
                } else {
                    val fireP = (progress - 0.34) / 0.66
                    if (type == KiAttackType.DESTRUCTO_DISC) {
                        chargePitch * (1.6 + 0.15 * sin(fireP * 40.0))
                    } else {
                        chargePitch * (2.0 - fireP * 1.15)
                    }
                }
                phaseA += 2.0 * PI * freq / sampleRate
                phaseB += 2.0 * PI * (freq * 0.502) / sampleRate
                val env = if (!isFirePhase) {
                    (progress / 0.34) * 0.65
                } else {
                    exp(-(progress - 0.34) * 2.4)
                }
                val roarNoise = if (isFirePhase) (Random.nextDouble() * 2.0 - 1.0) * 0.35 else 0.0
                val raw = (sin(phaseA) * 0.5 + sin(phaseB) * 0.35 + roarNoise) * env
                samples[i] = (raw.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * 0.68).toInt().toShort()
            }
            playPcm(samples)
        }
    }

    fun playTimerBeep(isFinal: Boolean) {
        if (!isEnabled) return
        scope.launch {
            val durationSec = if (isFinal) 0.24 else 0.12
            val count = (sampleRate * durationSec).toInt()
            val samples = ShortArray(count)
            val freq = if (isFinal) 1046.5 else 740.0
            for (i in 0 until count) {
                val progress = i.toDouble() / count
                val env = exp(-progress * 5.0)
                val raw = sin(2.0 * PI * freq * i / sampleRate) * env
                samples[i] = (raw * Short.MAX_VALUE * 0.45).toInt().toShort()
            }
            playPcm(samples)
        }
    }

    fun playShutterClick() {
        if (!isEnabled) return
        scope.launch {
            val count = (sampleRate * 0.09).toInt()
            val samples = ShortArray(count)
            for (i in 0 until count) {
                val progress = i.toDouble() / count
                val env = exp(-progress * 18.0)
                val raw = (Random.nextDouble() * 2.0 - 1.0) * 0.55 +
                    sin(2.0 * PI * 980.0 * i / sampleRate) * 0.45
                samples[i] = (raw.coerceIn(-1.0, 1.0) * env * Short.MAX_VALUE * 0.5).toInt().toShort()
            }
            playPcm(samples)
        }
    }

    private fun playPcm(samples: ShortArray) {
        try {
            val minBuffer = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(samples.size * 2)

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
                .setBufferSizeInBytes(minBuffer)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            track.write(samples, 0, samples.size)
            track.play()
            val sleepMs = (samples.size * 1000L / sampleRate) + 40L
            Thread.sleep(sleepMs)
            track.stop()
            track.release()
        } catch (_: Throwable) {
            // AudioTrack may be unavailable in headless unit tests
        }
    }
}
