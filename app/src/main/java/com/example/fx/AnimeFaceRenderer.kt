package com.example.fx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.EffectConfig
import com.example.model.TrackedFace

object AnimeFaceRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    fun drawFaceEffects(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        config: EffectConfig,
        face: TrackedFace,
        intensityMultiplier: Float = 1f,
    ) {
        if (!config.enableFaceTracking || !config.enableFacialGlow) return
        val intensity = (config.energyIntensity * intensityMultiplier).coerceIn(0f, 1.5f)
        if (intensity <= 0.05f) return

        val faceCx = face.centerX * width
        val faceCy = face.centerY * height
        val faceW = face.width * width
        val faceH = face.height * height
        val auraColor = config.effectivePrimaryColor()

        // Anime-style face lighting & rim facial glow
        val glowRadius = maxOf(faceW, faceH) * 0.92f
        fillPaint.shader = RadialGradient(
            faceCx,
            faceCy,
            glowRadius,
            intArrayOf(
                AuraAndParticlesRenderer.withAlpha(auraColor, 0.24f * intensity.coerceAtMost(1.2f)),
                AuraAndParticlesRenderer.withAlpha(auraColor, 0.10f * intensity.coerceAtMost(1.2f)),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0.15f, 0.6f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(faceCx, faceCy, glowRadius, fillPaint)
        fillPaint.shader = null
    }
}
