package com.example.video

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.CanvasOverlay
import androidx.media3.effect.Contrast
import androidx.media3.effect.MatrixTransformation
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.fx.AuraAndParticlesRenderer
import com.example.fx.DragonFxPainter
import com.example.model.ActiveKiAttack
import com.example.model.EffectConfig
import com.example.model.KiAttackType
import com.example.model.TrackedFace
import com.example.model.VideoColorGrade
import com.example.model.VideoTransition
import com.google.common.collect.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

@OptIn(UnstableApi::class)
class VideoExportEngine(private val context: Context) {

    private var activeTransformer: Transformer? = null
    private var progressJob: Job? = null

    fun exportVideo(
        inputUri: Uri,
        outputFile: File,
        effectConfig: EffectConfig,
        kiAttack: KiAttackType?,
        colorGrade: VideoColorGrade,
        transition: VideoTransition,
        includeSyntheticAudioEffects: Boolean,
        scope: CoroutineScope,
        onProgress: (Float) -> Unit,
        onCompleted: (File) -> Unit,
        onError: (String) -> Unit,
    ) {
        cancel()

        val videoEffects = buildVideoEffects(
            effectConfig = effectConfig,
            kiAttack = kiAttack,
            colorGrade = colorGrade,
            transition = transition,
        )

        val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(inputUri))
            .setEffects(Effects(emptyList(), videoEffects))
            .build()

        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    progressJob?.cancel()
                    onProgress(1f)
                    onCompleted(outputFile)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    progressJob?.cancel()
                    onError(exportException.localizedMessage ?: "Export failed")
                }
            })
            .build()

        activeTransformer = transformer
        transformer.start(editedMediaItem, outputFile.absolutePath)

        val holder = ProgressHolder()
        progressJob = scope.launch(Dispatchers.Main) {
            while (isActive) {
                val state = transformer.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress((holder.progress / 100f).coerceIn(0f, 0.99f))
                }
                if (state == Transformer.PROGRESS_STATE_NOT_STARTED) {
                    break
                }
                delay(150L)
            }
        }
    }

    fun buildVideoEffects(
        effectConfig: EffectConfig,
        kiAttack: KiAttackType?,
        colorGrade: VideoColorGrade,
        transition: VideoTransition,
    ): List<Effect> {
        val effects = mutableListOf<Effect>()

        // 1. Anime Color Grading
        if (colorGrade != VideoColorGrade.NONE) {
            effects.add(
                RgbAdjustment.Builder()
                    .setRedScale(colorGrade.redScale)
                    .setGreenScale(colorGrade.greenScale)
                    .setBlueScale(colorGrade.blueScale)
                    .build()
            )
            if (colorGrade.contrast != 0f) {
                effects.add(Contrast(colorGrade.contrast))
            }
        }

        // 2. Warp Speed Zoom Transition during opening 0.7s
        if (transition == VideoTransition.SPEED_ZOOM) {
            effects.add(
                MatrixTransformation { presentationTimeUs ->
                    val matrix = Matrix()
                    val tSec = presentationTimeUs / 1_000_000f
                    if (tSec < 0.7f) {
                        val p = (tSec / 0.7f).coerceIn(0f, 1f)
                        val zoom = 1.45f - 0.45f * p
                        matrix.postScale(zoom, zoom)
                    }
                    matrix
                }
            )
        }

        // 3. Real-time animated Dragon Ball Aura + Ki Attack + Flash/Wipe Transitions via CanvasOverlay
        val overlay = object : CanvasOverlay(true) {
            private var videoW = 720f
            private var videoH = 1280f
            private val transitionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
            }

            override fun configure(videoSize: androidx.media3.common.util.Size) {
                super.configure(videoSize)
                videoW = videoSize.width.toFloat().coerceAtLeast(320f)
                videoH = videoSize.height.toFloat().coerceAtLeast(320f)
            }

            override fun onDraw(canvas: Canvas, presentationTimeUs: Long) {
                canvas.drawColor(Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
                val timeMs = presentationTimeUs / 1000L

                val attacks = if (kiAttack != null) {
                    val loopMs = kiAttack.durationMs + 600L
                    val localMs = timeMs % loopMs
                    listOf(
                        ActiveKiAttack(
                            instanceId = 1L,
                            type = kiAttack,
                            startTimeMs = timeMs - localMs,
                            originX = 0.5f,
                            originY = 0.62f,
                            targetX = 0.5f,
                            targetY = 0.28f,
                        )
                    )
                } else {
                    emptyList()
                }

                // Centered studio face hint when exporting standalone clips
                val studioAnchor = listOf(
                    TrackedFace(
                        trackingId = 0,
                        left = 0.34f,
                        top = 0.24f,
                        right = 0.66f,
                        bottom = 0.52f,
                        leftEye = null,
                        rightEye = null,
                        noseBase = null,
                        mouthCenter = null,
                    )
                )

                DragonFxPainter.renderFrame(
                    canvas = canvas,
                    width = videoW,
                    height = videoH,
                    nowMs = timeMs,
                    config = effectConfig,
                    faces = if (effectConfig.enableFaceTracking) studioAnchor else emptyList(),
                    activeAttacks = attacks,
                )

                // Opening cinematic transition overlays
                val tSec = presentationTimeUs / 1_000_000f
                when (transition) {
                    VideoTransition.FLASH_BURST -> {
                        if (tSec < 0.75f) {
                            val alpha = (1f - tSec / 0.75f).coerceIn(0f, 1f)
                            transitionPaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, alpha)
                            canvas.drawRect(0f, 0f, videoW, videoH, transitionPaint)
                        }
                    }
                    VideoTransition.ENERGY_WIPE -> {
                        if (tSec < 0.85f) {
                            val p = (tSec / 0.85f).coerceIn(0f, 1f)
                            val sweepX = videoW * p
                            transitionPaint.color = AuraAndParticlesRenderer.withAlpha(
                                effectConfig.effectivePrimaryColor(),
                                (1f - p) * 0.85f,
                            )
                            canvas.drawRect(sweepX - videoW * 0.12f, 0f, videoW, videoH, transitionPaint)
                        }
                    }
                    else -> Unit
                }
            }
        }

        effects.add(OverlayEffect(listOf<TextureOverlay>(overlay)))
        return effects
    }

    fun cancel() {
        progressJob?.cancel()
        progressJob = null
        runCatching { activeTransformer?.cancel() }
        activeTransformer = null
    }
}
