package com.example.fx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.EffectConfig
import com.example.model.NormalizedPoint
import com.example.model.TrackedFace
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

object AnimeFaceRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    fun drawFaceEffects(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        config: EffectConfig,
        face: TrackedFace,
        intensityMultiplier: Float = 1f,
    ) {
        if (!config.enableFaceTracking) return
        val intensity = (config.energyIntensity * intensityMultiplier).coerceIn(0f, 1.5f)
        if (intensity <= 0.02f && config.transformation.hairSpikesCount == 0) return

        val faceCx = face.centerX * width
        val faceCy = face.centerY * height
        val faceW = face.width * width
        val faceH = face.height * height

        val eyeColor = config.transformation.eyeColor
        val auraColor = config.effectivePrimaryColor()
        val hairColor = if (config.useCustomAuraColor) config.customAuraColor else config.transformation.hairColor

        // 1. Anime-style face lighting & rim facial glow
        if (config.enableFacialGlow && intensity > 0.05f) {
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

        // 2. Super Saiyan Hair Overlay anchored to top of forehead & rotated by head roll
        if (config.enableSaiyanHair && config.transformation.hairSpikesCount > 0) {
            drawSaiyanHair(
                canvas = canvas,
                faceCx = faceCx,
                faceTop = face.top * height,
                faceW = faceW,
                faceH = faceH,
                headRollDeg = face.headEulerAngleZ,
                hairColor = hairColor,
                highlightColor = auraColor,
                spikesCount = config.transformation.hairSpikesCount,
                lengthScale = config.transformation.hairLengthScale,
                timeSec = timeSec * config.animationSpeed,
            )
        }

        // 3. Glowing Anime Eyes, Electric Eyes, and Energy Eyebrows
        val leftEye = face.leftEye?.let { NormalizedPoint(it.x * width, it.y * height) }
            ?: NormalizedPoint(faceCx - faceW * 0.21f, faceCy - faceH * 0.11f)
        val rightEye = face.rightEye?.let { NormalizedPoint(it.x * width, it.y * height) }
            ?: NormalizedPoint(faceCx + faceW * 0.21f, faceCy - faceH * 0.11f)

        val eyeRadius = (faceW * 0.085f).coerceAtLeast(6f)

        if (config.enableEnergyEyebrows && intensity > 0.05f) {
            drawEnergyEyebrow(canvas, leftEye.x, leftEye.y - eyeRadius * 1.65f, eyeRadius * 2.2f, true, hairColor, auraColor)
            drawEnergyEyebrow(canvas, rightEye.x, rightEye.y - eyeRadius * 1.65f, eyeRadius * 2.2f, false, hairColor, auraColor)
        }

        if (config.enableGlowingEyes && intensity > 0.05f) {
            drawGlowingEye(canvas, leftEye.x, leftEye.y, eyeRadius, eyeColor, timeSec)
            drawGlowingEye(canvas, rightEye.x, rightEye.y, eyeRadius, eyeColor, timeSec)
        }

        if (config.enableElectricEyes && (config.lightningIntensity > 0.25f || intensityMultiplier > 1f)) {
            val tick = (timeSec * 15f).toInt()
            AuraAndParticlesRenderer.drawJaggedBolt(
                canvas = canvas,
                sx = leftEye.x,
                sy = leftEye.y,
                ex = leftEye.x - eyeRadius * 2.4f,
                ey = leftEye.y - eyeRadius * 1.5f,
                seed = tick + 11,
                color = eyeColor,
                coreWidth = (eyeRadius * 0.18f).coerceAtLeast(1.5f),
                jitter = eyeRadius * 0.65f,
            )
            AuraAndParticlesRenderer.drawJaggedBolt(
                canvas = canvas,
                sx = rightEye.x,
                sy = rightEye.y,
                ex = rightEye.x + eyeRadius * 2.4f,
                ey = rightEye.y - eyeRadius * 1.5f,
                seed = tick + 29,
                color = eyeColor,
                coreWidth = (eyeRadius * 0.18f).coerceAtLeast(1.5f),
                jitter = eyeRadius * 0.65f,
            )
        }
    }

    private fun drawGlowingEye(
        canvas: Canvas,
        ex: Float,
        ey: Float,
        radius: Float,
        eyeColor: Int,
        timeSec: Float,
    ) {
        val pulse = 1f + 0.12f * sin(timeSec * 10f)
        val glowR = radius * 2.3f * pulse
        fillPaint.shader = RadialGradient(
            ex,
            ey,
            glowR,
            intArrayOf(
                Color.WHITE,
                AuraAndParticlesRenderer.withAlpha(eyeColor, 0.92f),
                AuraAndParticlesRenderer.withAlpha(eyeColor, 0.35f),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0.0f, 0.3f, 0.62f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(ex, ey, glowR, fillPaint)
        fillPaint.shader = null

        // Sharp horizontal anime iris flare streak
        strokePaint.color = AuraAndParticlesRenderer.withAlpha(eyeColor, 0.85f)
        strokePaint.strokeWidth = radius * 0.35f
        canvas.drawLine(ex - radius * 2.5f, ey, ex + radius * 2.5f, ey, strokePaint)
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = radius * 0.18f
        canvas.drawLine(ex - radius * 1.6f, ey, ex + radius * 1.6f, ey, strokePaint)
    }

    private fun drawEnergyEyebrow(
        canvas: Canvas,
        bx: Float,
        by: Float,
        span: Float,
        isLeft: Boolean,
        browColor: Int,
        glowColor: Int,
    ) {
        val dir = if (isLeft) 1f else -1f
        path.reset()
        // Fierce downward-angled Saiyan brow toward nose bridge
        path.moveTo(bx - dir * span * 0.62f, by - span * 0.16f)
        path.lineTo(bx + dir * span * 0.52f, by + span * 0.18f)
        path.lineTo(bx + dir * span * 0.45f, by + span * 0.32f)
        path.lineTo(bx - dir * span * 0.68f, by - span * 0.02f)
        path.close()

        strokePaint.color = AuraAndParticlesRenderer.withAlpha(glowColor, 0.6f)
        strokePaint.strokeWidth = span * 0.22f
        canvas.drawPath(path, strokePaint)

        fillPaint.color = AuraAndParticlesRenderer.withAlpha(browColor, 0.94f)
        canvas.drawPath(path, fillPaint)
    }

    private fun drawSaiyanHair(
        canvas: Canvas,
        faceCx: Float,
        faceTop: Float,
        faceW: Float,
        faceH: Float,
        headRollDeg: Float,
        hairColor: Int,
        highlightColor: Int,
        spikesCount: Int,
        lengthScale: Float,
        timeSec: Float,
    ) {
        canvas.save()
        canvas.rotate(-headRollDeg, faceCx, faceTop + faceH * 0.25f)

        val crownY = faceTop + faceH * 0.04f
        val halfSpan = faceW * 0.72f
        val baseSpikeH = faceH * 0.56f * lengthScale

        // Back mane (extra long flowing spikes for SSJ3 / Beast)
        if (lengthScale > 1.3f) {
            path.reset()
            path.moveTo(faceCx - halfSpan * 0.85f, crownY + faceH * 0.12f)
            path.lineTo(faceCx - halfSpan * 1.15f, crownY + faceH * 1.05f)
            path.lineTo(faceCx - halfSpan * 0.65f, crownY + faceH * 0.82f)
            path.lineTo(faceCx - halfSpan * 0.35f, crownY + faceH * 1.15f)
            path.lineTo(faceCx, crownY + faceH * 0.90f)
            path.lineTo(faceCx + halfSpan * 0.35f, crownY + faceH * 1.15f)
            path.lineTo(faceCx + halfSpan * 0.65f, crownY + faceH * 0.82f)
            path.lineTo(faceCx + halfSpan * 1.15f, crownY + faceH * 1.05f)
            path.lineTo(faceCx + halfSpan * 0.85f, crownY + faceH * 0.12f)
            path.close()
            fillPaint.color = AuraAndParticlesRenderer.withAlpha(hairColor, 0.78f)
            canvas.drawPath(path, fillPaint)
        }

        // Main upward golden/divine spiky crown silhouette
        path.reset()
        path.moveTo(faceCx - halfSpan * 0.9f, crownY + faceH * 0.14f)
        val total = spikesCount.coerceAtLeast(5)
        for (i in 0 until total) {
            val t = i.toFloat() / (total - 1)
            val norm = (t - 0.5f) * 2f // -1..1
            val sway = sin(timeSec * 8f + i * 1.4f) * faceW * 0.025f
            val tipX = faceCx + norm * halfSpan * 1.08f + sway
            val arch = 1f - abs(norm) * 0.32f
            val spikeHeight = baseSpikeH * arch * (if (i % 2 == 0) 1.08f else 0.84f)
            val tipY = crownY - spikeHeight

            val valleyX = faceCx + (norm + 1f / total) * halfSpan * 0.88f
            val valleyY = crownY - faceH * 0.08f

            path.lineTo(tipX, tipY)
            if (i < total - 1) {
                path.lineTo(valleyX, valleyY)
            }
        }
        path.lineTo(faceCx + halfSpan * 0.9f, crownY + faceH * 0.14f)
        // Forehead bangs
        path.lineTo(faceCx + faceW * 0.28f, crownY + faceH * 0.18f)
        path.lineTo(faceCx + faceW * 0.10f, crownY + faceH * 0.05f)
        path.lineTo(faceCx, crownY + faceH * 0.22f)
        path.lineTo(faceCx - faceW * 0.12f, crownY + faceH * 0.05f)
        path.lineTo(faceCx - faceW * 0.28f, crownY + faceH * 0.18f)
        path.close()

        // Outer luminous rim
        strokePaint.color = AuraAndParticlesRenderer.withAlpha(highlightColor, 0.75f)
        strokePaint.strokeWidth = (faceW * 0.035f).coerceAtLeast(3f)
        canvas.drawPath(path, strokePaint)

        // Hair fill
        fillPaint.color = AuraAndParticlesRenderer.withAlpha(hairColor, 0.86f)
        canvas.drawPath(path, fillPaint)

        // Inner highlights
        strokePaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.45f)
        strokePaint.strokeWidth = (faceW * 0.015f).coerceAtLeast(1.5f)
        canvas.drawPath(path, strokePaint)

        canvas.restore()
    }
}
