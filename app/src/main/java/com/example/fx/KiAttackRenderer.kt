package com.example.fx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.ActiveKiAttack
import com.example.model.KiAttackType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

object KiAttackRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()

    fun drawKiAttack(
        canvas: Canvas,
        width: Float,
        height: Float,
        nowMs: Long,
        attack: ActiveKiAttack,
    ) {
        val elapsed = (nowMs - attack.startTimeMs).coerceAtLeast(0L)
        val duration = attack.type.durationMs
        if (elapsed > duration) return

        val progress = (elapsed.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        val ox = attack.originX * width
        val oy = attack.originY * height
        val tx = attack.targetX * width
        val ty = attack.targetY * height
        val primary = attack.type.primaryColor
        val secondary = attack.type.secondaryColor
        val unit = min(width, height) / 720f

        when (attack.type) {
            KiAttackType.KAMEHAMEHA,
            KiAttackType.FINAL_FLASH,
            KiAttackType.GALICK_GUN -> drawBeamWave(
                canvas, width, height, ox, oy, tx, ty, progress, primary, secondary, unit,
                isWide = attack.type == KiAttackType.FINAL_FLASH,
            )

            KiAttackType.SPECIAL_BEAM_CANNON -> drawSpecialBeamCannon(
                canvas, width, height, ox, oy, tx, ty, progress, primary, secondary, unit,
            )

            KiAttackType.SPIRIT_BOMB -> drawSpiritBomb(
                canvas, width, height, ox, progress, primary, secondary, unit,
            )

            KiAttackType.BIG_BANG_ATTACK -> drawBigBangAttack(
                canvas, width, height, ox, oy, progress, primary, secondary, unit,
            )

            KiAttackType.DESTRUCTO_DISC -> drawDestructoDisc(
                canvas, width, height, ox, oy, tx, ty, progress, primary, secondary, unit,
            )

            KiAttackType.ENERGY_BLAST -> drawEnergyBarrage(
                canvas, width, height, ox, oy, progress, primary, secondary, unit,
            )
        }
    }

    private fun drawBeamWave(
        canvas: Canvas,
        width: Float,
        height: Float,
        ox: Float,
        oy: Float,
        tx: Float,
        ty: Float,
        progress: Float,
        primary: Int,
        secondary: Int,
        unit: Float,
        isWide: Boolean,
    ) {
        val chargeEnd = 0.32f
        val fadeAlpha = if (progress > 0.85f) (1f - (progress - 0.85f) / 0.15f) else 1f

        if (progress < chargeEnd) {
            val cp = progress / chargeEnd
            val orbR = (35f + cp * 62f) * unit
            drawEnergyOrb(canvas, ox, oy, orbR, primary, secondary, fadeAlpha)
            // Converging charge rays
            for (i in 0 until 8) {
                val a = i * (PI / 4.0) + cp * 3.0
                val dist = orbR * (2.6f - cp * 1.4f)
                strokePaint.color = AuraAndParticlesRenderer.withAlpha(primary, 0.7f * cp)
                strokePaint.strokeWidth = 3.5f * unit
                canvas.drawLine(
                    ox + cos(a).toFloat() * dist,
                    oy + sin(a).toFloat() * dist,
                    ox + cos(a).toFloat() * orbR * 0.5f,
                    oy + sin(a).toFloat() * orbR * 0.5f,
                    strokePaint,
                )
            }
        } else {
            val fp = ((progress - chargeEnd) / (1f - chargeEnd)).coerceIn(0f, 1f)
            val beamLen = maxOf(width, height) * 1.45f * (fp * 2.2f).coerceAtMost(1f)
            val dx = tx - ox
            val dy = ty - oy
            val rawLen = hypot(dx, dy)
            val ux: Float
            val uy: Float
            if (rawLen < 2f) {
                ux = 0f
                uy = -1f
            } else {
                ux = dx / rawLen
                uy = dy / rawLen
            }
            val endX = ox + ux * beamLen
            val endY = oy + uy * beamLen
            val beamAngleDeg = (atan2(uy, ux) * 180.0 / PI).toFloat()

            val baseThick = (if (isWide) 135f else 95f) * unit * (0.75f + 0.35f * sin(fp * 22f))

            // Outer beam glow
            strokePaint.color = AuraAndParticlesRenderer.withAlpha(secondary, 0.42f * fadeAlpha)
            strokePaint.strokeWidth = baseThick * 1.75f
            canvas.drawLine(ox, oy, endX, endY, strokePaint)

            // Mid energy beam
            strokePaint.color = AuraAndParticlesRenderer.withAlpha(primary, 0.85f * fadeAlpha)
            strokePaint.strokeWidth = baseThick
            canvas.drawLine(ox, oy, endX, endY, strokePaint)

            // White-hot plasma core
            strokePaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.96f * fadeAlpha)
            strokePaint.strokeWidth = baseThick * 0.42f
            canvas.drawLine(ox, oy, endX, endY, strokePaint)

            // Origin flare sphere
            drawEnergyOrb(canvas, ox, oy, baseThick * 0.95f, primary, secondary, fadeAlpha)

            // Directional shockwave rings perpendicular to the blast vector
            for (r in 0..2) {
                val rp = ((fp * 2.5f + r * 0.33f) % 1f)
                val rx = ox + ux * beamLen * rp * 0.72f
                val ry = oy + uy * beamLen * rp * 0.72f
                val ringR = baseThick * (0.75f + rp * 0.85f)
                strokePaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, (1f - rp) * 0.72f * fadeAlpha)
                strokePaint.strokeWidth = 4f * unit
                canvas.save()
                canvas.translate(rx, ry)
                canvas.rotate(beamAngleDeg)
                canvas.drawOval(-ringR * 0.28f, -ringR, ringR * 0.28f, ringR, strokePaint)
                canvas.restore()
            }
        }
    }

    private fun drawSpecialBeamCannon(
        canvas: Canvas,
        width: Float,
        height: Float,
        ox: Float,
        oy: Float,
        tx: Float,
        ty: Float,
        progress: Float,
        primary: Int,
        secondary: Int,
        unit: Float,
    ) {
        val fadeAlpha = if (progress > 0.85f) (1f - (progress - 0.85f) / 0.15f) else 1f
        if (progress < 0.28f) {
            val cp = progress / 0.28f
            drawEnergyOrb(canvas, ox, oy, (22f + cp * 36f) * unit, primary, secondary, fadeAlpha)
            return
        }
        val fp = (progress - 0.28f) / 0.72f
        val beamLen = maxOf(width, height) * 1.3f * (fp * 2.5f).coerceAtMost(1f)
        val angle = atan2(ty - oy, tx - ox)
        val ux = cos(angle)
        val uy = sin(angle)
        val px = -uy
        val py = ux

        val endX = ox + ux * beamLen
        val endY = oy + uy * beamLen

        // Straight piercing laser core
        strokePaint.color = AuraAndParticlesRenderer.withAlpha(secondary, 0.65f * fadeAlpha)
        strokePaint.strokeWidth = 34f * unit
        canvas.drawLine(ox, oy, endX, endY, strokePaint)

        strokePaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.95f * fadeAlpha)
        strokePaint.strokeWidth = 14f * unit
        canvas.drawLine(ox, oy, endX, endY, strokePaint)

        // Corkscrew spiral around beam
        path.reset()
        val steps = 48
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val d = t * beamLen
            val amp = (38f + t * 24f) * unit
            val wave = sin(t * 24f - fp * 25f) * amp
            val sx = ox + ux * d + px * wave
            val sy = oy + uy * d + py * wave
            if (i == 0) path.moveTo(sx, sy) else path.lineTo(sx, sy)
        }
        strokePaint.color = AuraAndParticlesRenderer.withAlpha(primary, 0.9f * fadeAlpha)
        strokePaint.strokeWidth = 10f * unit
        canvas.drawPath(path, strokePaint)

        drawEnergyOrb(canvas, ox, oy, 46f * unit, primary, secondary, fadeAlpha)
    }

    private fun drawSpiritBomb(
        canvas: Canvas,
        width: Float,
        height: Float,
        cx: Float,
        progress: Float,
        primary: Int,
        secondary: Int,
        unit: Float,
    ) {
        val fadeAlpha = if (progress > 0.88f) (1f - (progress - 0.88f) / 0.12f) else 1f
        val grow = (progress * 1.8f).coerceAtMost(1f)
        val drop = if (progress > 0.68f) ((progress - 0.68f) / 0.32f) else 0f
        val orbX = cx
        val orbY = height * (0.24f + drop * 0.42f)
        val radius = (55f + grow * 165f) * unit

        // Converging spirit motes from edges of screen
        for (i in 0 until 24) {
            val a = i * (2 * PI / 24) + progress * 2.5
            val dist = (1f - ((progress * 2.2f + i * 0.13f) % 1f)) * maxOf(width, height) * 0.55f + radius * 0.7f
            val mx = orbX + cos(a).toFloat() * dist
            val my = orbY + sin(a).toFloat() * dist
            fillPaint.color = AuraAndParticlesRenderer.withAlpha(secondary, 0.85f * fadeAlpha)
            canvas.drawCircle(mx, my, 6f * unit, fillPaint)
        }

        drawEnergyOrb(canvas, orbX, orbY, radius, primary, secondary, fadeAlpha)

        if (drop > 0.4f) {
            val shockR = radius * (1f + (drop - 0.4f) * 2.4f)
            strokePaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, (1f - drop) * 0.9f)
            strokePaint.strokeWidth = 10f * unit
            canvas.drawCircle(orbX, orbY, shockR, strokePaint)
        }
    }

    private fun drawBigBangAttack(
        canvas: Canvas,
        width: Float,
        height: Float,
        ox: Float,
        oy: Float,
        progress: Float,
        primary: Int,
        secondary: Int,
        unit: Float,
    ) {
        val fadeAlpha = if (progress > 0.84f) (1f - (progress - 0.84f) / 0.16f) else 1f
        if (progress < 0.55f) {
            val p = progress / 0.55f
            val radius = (32f + p * 82f) * unit
            drawEnergyOrb(canvas, ox, oy, radius, primary, secondary, fadeAlpha)
        } else {
            val dp = (progress - 0.55f) / 0.45f
            val blastR = (90f + dp * maxOf(width, height) * 0.65f) * (1f)
            fillPaint.shader = RadialGradient(
                ox,
                oy,
                blastR,
                intArrayOf(
                    AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.9f * fadeAlpha),
                    AuraAndParticlesRenderer.withAlpha(primary, 0.7f * fadeAlpha),
                    AuraAndParticlesRenderer.withAlpha(secondary, 0.25f * fadeAlpha),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.35f, 0.75f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(ox, oy, blastR, fillPaint)
            fillPaint.shader = null
        }
    }

    private fun drawDestructoDisc(
        canvas: Canvas,
        width: Float,
        height: Float,
        ox: Float,
        oy: Float,
        tx: Float,
        ty: Float,
        progress: Float,
        primary: Int,
        secondary: Int,
        unit: Float,
    ) {
        val fadeAlpha = if (progress > 0.85f) (1f - (progress - 0.85f) / 0.15f) else 1f
        val launchP = if (progress < 0.35f) 0f else ((progress - 0.35f) / 0.65f)
        val dx = ox + (tx - ox) * launchP * 1.4f
        val dy = oy + (ty - oy) * launchP * 1.4f
        val rx = (95f + launchP * 40f) * unit
        val ry = rx * 0.24f

        canvas.save()
        canvas.translate(dx, dy)
        canvas.rotate(-12f)

        // Spinning outer energy glow
        fillPaint.shader = RadialGradient(
            0f,
            0f,
            rx * 1.2f,
            intArrayOf(
                AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.95f * fadeAlpha),
                AuraAndParticlesRenderer.withAlpha(primary, 0.85f * fadeAlpha),
                AuraAndParticlesRenderer.withAlpha(secondary, 0.2f * fadeAlpha),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0.1f, 0.55f, 0.82f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.scale(1f, ry / rx)
        canvas.drawCircle(0f, 0f, rx * 1.2f, fillPaint)
        fillPaint.shader = null

        // Razor teeth ring
        val spin = progress * 32f
        for (i in 0 until 12) {
            val a = i * (2 * PI / 12) + spin
            val sx = cos(a).toFloat() * rx * 0.92f
            val sy = sin(a).toFloat() * rx * 0.92f
            val ex = cos(a + 0.18).toFloat() * rx * 1.18f
            val ey = sin(a + 0.18).toFloat() * rx * 1.18f
            strokePaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, 0.92f * fadeAlpha)
            strokePaint.strokeWidth = 4f * unit
            canvas.drawLine(sx, sy, ex, ey, strokePaint)
        }
        canvas.restore()
    }

    private fun drawEnergyBarrage(
        canvas: Canvas,
        width: Float,
        height: Float,
        ox: Float,
        oy: Float,
        progress: Float,
        primary: Int,
        secondary: Int,
        unit: Float,
    ) {
        val bolts = 7
        for (i in 0 until bolts) {
            val start = i * 0.09f
            val localP = ((progress - start) / 0.52f).coerceIn(0f, 1f)
            if (localP <= 0f || localP >= 1f) continue
            val angle = -PI.toFloat() / 2f + ((i - 3) * 0.24f)
            val dist = localP * maxOf(width, height) * 0.65f
            val bx = ox + cos(angle) * dist
            val by = oy + sin(angle) * dist
            val alpha = if (localP > 0.78f) (1f - localP) / 0.22f else 1f
            drawEnergyOrb(canvas, bx, by, (28f + localP * 22f) * unit, primary, secondary, alpha)
        }
    }

    private fun drawEnergyOrb(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        primary: Int,
        secondary: Int,
        alpha: Float,
    ) {
        fillPaint.shader = RadialGradient(
            cx,
            cy,
            radius.coerceAtLeast(2f),
            intArrayOf(
                AuraAndParticlesRenderer.withAlpha(Color.WHITE, alpha),
                AuraAndParticlesRenderer.withAlpha(primary, 0.88f * alpha),
                AuraAndParticlesRenderer.withAlpha(secondary, 0.42f * alpha),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0.08f, 0.42f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(cx, cy, radius, fillPaint)
        fillPaint.shader = null
    }
}
