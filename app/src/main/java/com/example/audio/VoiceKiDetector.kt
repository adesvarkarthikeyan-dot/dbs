package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.log10
import kotlin.math.sqrt

data class VoiceKiState(
    val voiceTransformEnabled: Boolean = true,
    val isListening: Boolean = false,
    val loudness: Float = 0f,
    val kiCharge: Float = 0f,
    val isShouting: Boolean = false,
    val sensitivity: Float = 1.0f,
)

data class VoiceKiEvalResult(
    val smoothedLoudness: Float,
    val kiCharge: Float,
    val isShouting: Boolean,
    val shouldTransform: Boolean,
)

/**
 * Pure Kotlin state machine converting normalized mic loudness [0..1] into a charging Ki meter
 * that triggers transformation when sustained loud speech or shouting fills the meter.
 */
class VoiceKiChargeEvaluator(
    private val cooldownMs: Long = 4500L,
) {
    private var smoothedLoudness = 0f
    private var kiCharge = 0f
    private var lastTransformMs = 0L

    fun evaluate(
        normalizedLoudness: Float,
        sensitivity: Float,
        dtMs: Long,
        nowMs: Long,
        isTransforming: Boolean,
    ): VoiceKiEvalResult {
        val clamped = normalizedLoudness.coerceIn(0f, 1f)
        smoothedLoudness = (smoothedLoudness * 0.55f + clamped * 0.45f).coerceIn(0f, 1f)

        val threshold = (0.34f / sensitivity.coerceIn(0.4f, 1.8f)).coerceIn(0.14f, 0.72f)
        val cooldownElapsed = lastTransformMs == 0L || (nowMs - lastTransformMs >= cooldownMs)
        val dtSec = (dtMs.coerceIn(10L, 500L)) / 1000f

        var shouldTransform = false
        val isShouting = smoothedLoudness >= threshold

        if (isTransforming || !cooldownElapsed) {
            kiCharge = (kiCharge - 0.8f * dtSec).coerceAtLeast(0f)
        } else if (isShouting) {
            val excess = ((smoothedLoudness - threshold) / (1f - threshold).coerceAtLeast(0.1f))
                .coerceIn(0.15f, 1.4f)
            // Sustained loud speech (~2s) or intense shout (~1.0s) fills Ki to 100%
            val ratePerSec = 0.40f + excess * 0.68f
            kiCharge = (kiCharge + ratePerSec * dtSec).coerceIn(0f, 1f)
            if (kiCharge >= 1f) {
                shouldTransform = true
                kiCharge = 0f
                lastTransformMs = nowMs
            }
        } else {
            kiCharge = (kiCharge - 0.30f * dtSec).coerceAtLeast(0f)
        }

        return VoiceKiEvalResult(
            smoothedLoudness = smoothedLoudness,
            kiCharge = kiCharge,
            isShouting = isShouting && !isTransforming && cooldownElapsed,
            shouldTransform = shouldTransform,
        )
    }

    fun reset() {
        smoothedLoudness = 0f
        kiCharge = 0f
    }
}

class VoiceKiDetector(
    private val onLoudnessSample: (Float) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var captureJob: Job? = null
    @Volatile
    private var audioRecord: AudioRecord? = null

    @SuppressLint("MissingPermission")
    fun start() {
        if (captureJob?.isActive == true) return
        captureJob = scope.launch {
            val sampleRate = 16000
            val minBuf = AudioRecord.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            )
            if (minBuf <= 0) {
                onListeningChanged(false)
                return@launch
            }
            val bufferSize = maxOf(minBuf, 2048)
            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize,
                )
            } catch (_: Throwable) {
                onListeningChanged(false)
                return@launch
            }

            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder.release() }
                onListeningChanged(false)
                return@launch
            }

            audioRecord = recorder
            val pcm = ShortArray(1024)
            try {
                recorder.startRecording()
                onListeningChanged(true)
                while (isActive) {
                    val read = recorder.read(pcm, 0, pcm.size)
                    if (read > 0) {
                        var sumSq = 0.0
                        for (i in 0 until read) {
                            val s = pcm[i].toDouble()
                            sumSq += s * s
                        }
                        val rms = sqrt(sumSq / read).coerceAtLeast(1.0)
                        // Convert 16-bit PCM RMS (max 32767) to dBFS and map [-56 dB .. -6 dB] -> [0..1]
                        val dbfs = (20.0 * log10(rms / 32767.0)).toFloat()
                        val normalized = ((dbfs + 56f) / 50f).coerceIn(0f, 1f)
                        onLoudnessSample(normalized)
                    }
                }
            } catch (_: Throwable) {
                // Gracefully exit if mic is preempted or stopped
            } finally {
                onListeningChanged(false)
                onLoudnessSample(0f)
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                if (audioRecord === recorder) {
                    audioRecord = null
                }
            }
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        audioRecord?.let { rec ->
            runCatching { rec.stop() }
            runCatching { rec.release() }
        }
        audioRecord = null
        onListeningChanged(false)
    }
}
