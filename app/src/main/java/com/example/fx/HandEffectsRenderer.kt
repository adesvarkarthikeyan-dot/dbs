package com.example.fx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.ActivePoseEffectState
import com.example.model.DetectedPosePattern
import com.example.model.EffectConfig
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import com.example.model.TrackedHand
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object HandEffectsRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val trailPath = Path()

    fun drawHandAndPoseEffects(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        config: EffectConfig,
        pose: TrackedBodyPose,
        settings: PoseTrackingSettings,
        poseEffectState: ActivePoseEffectState,
        suppressChargeOrb: Boolean = false,
    ) {
        if (!settings.showHandEffects && poseEffectState.activePattern == DetectedPosePattern.NONE) return

        val unit = (min(width, height) / 720f).coerceAtLeast(0.75f)
        val primary = config.effectivePrimaryColor()
        val secondary = config.effectiveSecondaryColor()

        if (settings.showHandEffects) {
            pose.leftHand?.let { hand ->
                drawSingleHandEffects(canvas, width, height, timeSec, hand, primary, secondary, unit, seedOffset = 13)
            }
            pose.rightHand?.let { hand ->
                drawSingleHandEffects(canvas, width, height, timeSec, hand, primary, secondary, unit, seedOffset = 47)
            }
        }

        // Pose-specific charging energy anchored to detected hands / body
        val anchor = poseEffectState.chargeAnchor
        if (!suppressChargeOrb && anchor != null && poseEffectState.activePattern != DetectedPosePattern.NONE) {
            val cx = anchor.x * width
            val cy = anchor.y * height
            val p = poseEffectState.chargeProgress.coerceIn(0.1f, 1f)

            when (poseEffectState.activePattern) {
                DetectedPosePattern.HANDS_TOGETHER -> {
                    // Kamehameha energy sphere directly between both hands
                    val orbColor = 0xFF00E5FF.toInt()
                    val orbSecondary = 0xFF2979FF.toInt()
                    val radius = (38f + p * 66f) * unit
                    drawChargingSphere(canvas, cx, cy, radius, orbColor, orbSecondary, timeSec, unit)
                    // Connect palms to sphere with electric arcs
                    pose.leftHand?.let { lh ->
                        AuraAndParticlesRenderer.drawJaggedBolt(
                            canvas, lh.palmCenter.x * width, lh.palmCenter.y * height, cx, cy,
                            (timeSec * 18f).toInt() + 1, orbColor, 2.5f * unit, 14f * unit
                        )
                    }
                    pose.rightHand?.let { rh ->
                        AuraAndParticlesRenderer.drawJaggedBolt(
                            canvas, rh.palmCenter.x * width, rh.palmCenter.y * height, cx, cy,
                            (timeSec * 18f).toInt() + 9, orbColor, 2.5f * unit, 14f * unit
                        )
                    }
                }

                DetectedPosePattern.ARMS_EXTENDED -> {
                    // Final Flash twin golden flare
                    val gold = 0xFFFFEA00.toInt()
                    val orange = 0xFFFF9100.toInt()
                    val radius = (42f + p * 54f) * unit
                    drawChargingSphere(canvas, cx, cy, radius, gold, orange, timeSec, unit)
                    pose.leftHand?.let { lh ->
                        pose.rightHand?.let { rh ->
                            AuraAndParticlesRenderer.drawJaggedBolt(
                                canvas,
                                lh.palmCenter.x * width, lh.palmCenter.y * height,
                                rh.palmCenter.x * width, rh.palmCenter.y * height,
                                (timeSec * 20f).toInt(),
                                gold,
                                3.4f * unit,
                                22f * unit,
                            )
                        }
                    }
                }

                DetectedPosePattern.HANDS_RAISED -> {
                    // Spirit Bomb celestial sphere above raised hands
                    val spiritBlue = 0xFF40C4FF.toInt()
                    val spiritWhite = 0xFFE1F5FE.toInt()
                    val radius = (58f + p * 125f) * unit
                    drawChargingSphere(canvas, cx, cy, radius, spiritBlue, spiritWhite, timeSec, unit)
                    // Converging spirit motes
                    for (i in 0 until 14) {
                        val angle = i * (2.0 * PI / 14.0) + timeSec * 1.8
                        val dist = radius * (2.3f - ((timeSec * 1.4f + i * 0.2f) % 1f) * 1.4f)
                        fillPaint.color = AuraAndParticlesRenderer.withAlpha(spiritWhite, 0.85f)
                        canvas.drawCircle(
                            cx + cos(angle).toFloat() * dist,
                            cy + sin(angle).toFloat() * dist,
                            4.5f * unit,
                            fillPaint,
                        )
                    }
                }

                DetectedPosePattern.DIAGONAL_ARMS -> {
                    // Galick Gun violet surge
                    val violet = 0xFFD500F9.toInt()
                    val indigo = 0xFF7C4DFF.toInt()
                    drawChargingSphere(canvas, cx, cy, (40f + p * 58f) * unit, violet, indigo, timeSec, unit)
                }

                DetectedPosePattern.CROUCHING_CHARGE,
                DetectedPosePattern.JUMPING_BURST -> {
                    // Ground crater shockwave rings & rising power-up sparks around body
                    val ringY = pose.boundingBottom * height
                    val intensity = 0.55f + p * 0.45f
                    for (r in 0 until 4) {
                        val prog = ((timeSec * (1.5f + p * 1.4f) + r * 0.25f) % 1f)
                        val rx = (pose.width * width * (0.62f + p * 0.25f)) + prog * 130f * unit
                        val ry = rx * 0.22f
                        strokePaint.color = AuraAndParticlesRenderer.withAlpha(primary, (1f - prog) * 0.85f * intensity)
                        strokePaint.strokeWidth = ((5.5f + p * 2.5f) - prog * 3.5f) * unit
                        canvas.drawOval(cx - rx, ringY - ry, cx + rx, ringY + ry, strokePaint)
                    }
                    val sparkCount = (6 + (p * 12).toInt()).coerceAtMost(18)
                    val spreadW = pose.width * width * 0.9f
                    for (s in 0 until sparkCount) {
                        val life = ((timeSec * 1.9f + s * 0.17f) % 1f)
                        val sx = cx + sin(s * 2.3f) * spreadW * 0.5f
                        val sy = ringY - life * pose.height * height * (0.45f + p * 0.45f)
                        fillPaint.color = AuraAndParticlesRenderer.withAlpha(
                            if (s % 2 == 0) Color.WHITE else primary,
                            (1f - life) * 0.88f,
                        )
                        canvas.drawCircle(sx, sy, (2.6f + p * 2.4f) * unit, fillPaint)
                    }
                }

                DetectedPosePattern.NONE -> Unit
            }
        }
    }

    private fun drawSingleHandEffects(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        hand: TrackedHand,
        primary: Int,
        secondary: Int,
        unit: Float,
        seedOffset: Int,
    ) {
        val px = hand.palmCenter.x * width
        val py = hand.palmCenter.y * height
        val speedFactor = (1f + hand.speed * 0.55f).coerceIn(1f, 2.2f)
        val palmR = (30f * speedFactor + 5f * sin(timeSec * 12f)) * unit

        // 1. Glowing Palm Energy Ball
        fillPaint.shader = RadialGradient(
            px,
            py,
            palmR,
            intArrayOf(
                AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.92f),
                AuraAndParticlesRenderer.withAlpha(primary, 0.78f),
                AuraAndParticlesRenderer.withAlpha(secondary, 0.25f),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0.08f, 0.4f, 0.74f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(px, py, palmR, fillPaint)
        fillPaint.shader = null

        // 2. Finger-level sparks when index/pinky/thumb are tracked
        val tick = (timeSec * 16f).toInt() + seedOffset
        listOfNotNull(hand.indexTip, hand.pinkyTip, hand.thumbTip).forEachIndexed { idx, tip ->
            val tx = tip.x * width
            val ty = tip.y * height
            strokePaint.color = AuraAndParticlesRenderer.withAlpha(primary, 0.72f)
            strokePaint.strokeWidth = 2.4f * unit
            canvas.drawLine(px, py, tx, ty, strokePaint)
            if ((tick + idx) % 3 == 0) {
                AuraAndParticlesRenderer.drawJaggedBolt(
                    canvas, px, py, tx, ty, tick + idx * 7, primary, 1.8f * unit, 8f * unit
                )
            }
        }

        // 3. Swirling charging particles around hand
        for (i in 0 until 6) {
            val angle = timeSec * 5.2f + i * (2f * PI.toFloat() / 6f) + seedOffset
            val r = palmR * (0.85f + 0.35f * sin(timeSec * 4f + i))
            fillPaint.color = AuraAndParticlesRenderer.withAlpha(if (i % 2 == 0) Color.WHITE else primary, 0.8f)
            canvas.drawCircle(px + cos(angle) * r, py + sin(angle) * r, 3.2f * unit, fillPaint)
        }

        // 4. Motion Energy Trail behind moving hand
        if (hand.trail.size >= 2 && hand.speed > 0.12f) {
            trailPath.reset()
            hand.trail.forEachIndexed { idx, pt ->
                val x = pt.x * width
                val y = pt.y * height
                if (idx == 0) trailPath.moveTo(x, y) else trailPath.lineTo(x, y)
            }
            strokePaint.color = AuraAndParticlesRenderer.withAlpha(primary, 0.45f)
            strokePaint.strokeWidth = 14f * unit
            canvas.drawPath(trailPath, strokePaint)

            strokePaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.75f)
            strokePaint.strokeWidth = 4.5f * unit
            canvas.drawPath(trailPath, strokePaint)
        }
    }

    private fun drawChargingSphere(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        primary: Int,
        secondary: Int,
        timeSec: Float,
        unit: Float,
    ) {
        val pulseR = radius * (1f + 0.08f * sin(timeSec * 14f))
        fillPaint.shader = RadialGradient(
            cx,
            cy,
            pulseR.coerceAtLeast(4f),
            intArrayOf(
                Color.WHITE,
                AuraAndParticlesRenderer.withAlpha(primary, 0.90f),
                AuraAndParticlesRenderer.withAlpha(secondary, 0.38f),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0.12f, 0.46f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, pulseR, fillPaint)
        fillPaint.shader = null

        // Rotating energy ring
        strokePaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.72f)
        strokePaint.strokeWidth = 3f * unit
        canvas.drawCircle(cx, cy, pulseR * 0.74f, strokePaint)
    }
}
