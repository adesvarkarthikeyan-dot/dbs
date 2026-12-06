package com.example.fx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import com.example.model.BackgroundEffectType
import com.example.model.EffectConfig
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object AuraAndParticlesRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()

    fun drawBackgroundEffect(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        config: EffectConfig,
        centerX: Float,
        centerY: Float,
        intensityMultiplier: Float = 1f,
    ) {
        val strength = (config.energyIntensity * intensityMultiplier).coerceIn(0f, 1.5f)
        if (strength <= 0.02f) return
        val primary = config.effectivePrimaryColor()
        val secondary = config.effectiveSecondaryColor()
        val speed = config.animationSpeed

        when (config.backgroundEffect) {
            BackgroundEffectType.NONE -> Unit
            BackgroundEffectType.DARK_VOID -> {
                val radius = maxOf(width, height) * 0.72f
                fillPaint.shader = RadialGradient(
                    centerX,
                    centerY,
                    radius,
                    intArrayOf(
                        Color.TRANSPARENT,
                        withAlpha(Color.BLACK, (0.35f * strength).coerceAtMost(0.65f)),
                        withAlpha(Color.BLACK, (0.72f * strength).coerceAtMost(0.88f)),
                    ),
                    floatArrayOf(0.25f, 0.62f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, width, height, fillPaint)
                fillPaint.shader = null
            }

            BackgroundEffectType.SPEED_LINES -> {
                val lineCount = (38 * strength.coerceAtLeast(0.4f)).toInt().coerceIn(12, 64)
                val maxR = maxOf(width, height) * 0.85f
                val minR = min(width, height) * 0.20f
                for (i in 0 until lineCount) {
                    val angle = (i * 2.0 * PI / lineCount) + sin(timeSec * speed * 2.2 + i) * 0.04
                    val phase = ((timeSec * speed * 3.1f + i * 0.37f) % 1f)
                    val inner = minR + phase * (maxR * 0.25f)
                    val outer = inner + maxR * (0.28f + (i % 3) * 0.14f)
                    val color = if (i % 2 == 0) primary else secondary
                    strokePaint.color = withAlpha(color, (0.34f * (1f - phase) * strength).coerceIn(0f, 0.7f))
                    strokePaint.strokeWidth = (1.5f + (i % 3) * 1.4f) * (width / 720f).coerceAtLeast(0.8f)
                    canvas.drawLine(
                        centerX + cos(angle).toFloat() * inner,
                        centerY + sin(angle).toFloat() * inner,
                        centerX + cos(angle).toFloat() * outer,
                        centerY + sin(angle).toFloat() * outer,
                        strokePaint,
                    )
                }
            }

            BackgroundEffectType.ENERGY_VORTEX -> {
                val rings = 5
                val baseR = min(width, height) * 0.24f
                for (r in 0 until rings) {
                    val prog = ((timeSec * speed * 0.75f + r.toFloat() / rings) % 1f)
                    val radius = baseR + prog * min(width, height) * 0.55f
                    strokePaint.color = withAlpha(
                        if (r % 2 == 0) primary else secondary,
                        ((1f - prog) * 0.32f * strength).coerceIn(0f, 0.6f),
                    )
                    strokePaint.strokeWidth = (6f - prog * 4f) * (width / 720f).coerceAtLeast(0.8f)
                    canvas.drawCircle(centerX, centerY, radius, strokePaint)
                }
            }

            BackgroundEffectType.COSMIC_RIFT -> {
                val radius = maxOf(width, height) * 0.75f
                fillPaint.shader = RadialGradient(
                    centerX,
                    centerY,
                    radius,
                    intArrayOf(
                        withAlpha(primary, 0.12f * strength),
                        withAlpha(secondary, 0.28f * strength),
                        withAlpha(0xFF04060E.toInt(), 0.75f * strength.coerceAtMost(1f)),
                    ),
                    floatArrayOf(0.15f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(0f, 0f, width, height, fillPaint)
                fillPaint.shader = null
            }
        }
    }

    fun drawAura(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        config: EffectConfig,
        anchorX: Float,
        anchorY: Float,
        auraRadius: Float,
        intensityMultiplier: Float = 1f,
    ) {
        val energy = (config.energyIntensity * intensityMultiplier).coerceIn(0f, 1.8f)
        if (energy <= 0.02f) return

        val primary = config.effectivePrimaryColor()
        val secondary = config.effectiveSecondaryColor()
        val glow = (config.glowStrength * intensityMultiplier).coerceIn(0f, 1.6f)
        val speed = config.animationSpeed

        // 1. Soft atmospheric radial aura bloom
        if (glow > 0.05f) {
            val bloomRadius = auraRadius * (1.45f + 0.12f * sin(timeSec * speed * 8f))
            fillPaint.shader = RadialGradient(
                anchorX,
                anchorY,
                bloomRadius,
                intArrayOf(
                    withAlpha(Color.WHITE, (0.28f * glow).coerceAtMost(0.55f)),
                    withAlpha(primary, (0.42f * glow).coerceAtMost(0.65f)),
                    withAlpha(secondary, (0.20f * glow).coerceAtMost(0.4f)),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0.08f, 0.42f, 0.75f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(anchorX, anchorY, bloomRadius, fillPaint)
            fillPaint.shader = null
        }

        // 2. Jagged rising flame aura layers (outer -> mid -> inner core)
        drawFlameLayer(
            canvas = canvas,
            cx = anchorX,
            cy = anchorY,
            rx = auraRadius * 0.92f,
            ry = auraRadius * 1.38f,
            spikes = 16,
            timeSec = timeSec * speed,
            color = withAlpha(secondary, (0.34f * energy).coerceAtMost(0.62f)),
            strokeColor = withAlpha(primary, (0.65f * energy).coerceAtMost(0.9f)),
            strokeWidth = (4.5f * (width / 720f)).coerceAtLeast(2f),
            phaseOffset = 0f,
        )

        drawFlameLayer(
            canvas = canvas,
            cx = anchorX,
            cy = anchorY - auraRadius * 0.06f,
            rx = auraRadius * 0.72f,
            ry = auraRadius * 1.15f,
            spikes = 14,
            timeSec = timeSec * speed * 1.35f,
            color = withAlpha(primary, (0.36f * energy).coerceAtMost(0.68f)),
            strokeColor = withAlpha(Color.WHITE, (0.72f * energy).coerceAtMost(0.92f)),
            strokeWidth = (3f * (width / 720f)).coerceAtLeast(1.5f),
            phaseOffset = 1.7f,
        )

        // 3. Expanding vertical energy waves
        val waveStrength = config.transformation.defaultWaves * energy
        if (waveStrength > 0.1f) {
            val waveCount = 3
            for (w in 0 until waveCount) {
                val p = ((timeSec * speed * 1.2f + w.toFloat() / waveCount) % 1f)
                val wy = anchorY + auraRadius * 0.65f - p * auraRadius * 1.4f
                val wrx = auraRadius * (0.55f + p * 0.65f)
                val wry = wrx * 0.24f
                strokePaint.color = withAlpha(primary, ((1f - p) * 0.48f * waveStrength).coerceIn(0f, 0.75f))
                strokePaint.strokeWidth = ((1f - p) * 5f + 1.5f) * (width / 720f).coerceAtLeast(0.8f)
                canvas.drawOval(
                    anchorX - wrx,
                    wy - wry,
                    anchorX + wrx,
                    wy + wry,
                    strokePaint,
                )
            }
        }
    }

    fun drawBodyOutlineAura(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        config: EffectConfig,
        pose: com.example.model.TrackedBodyPose,
        attachmentStrength: Float,
        intensityMultiplier: Float = 1f,
    ) {
        val energy = (config.energyIntensity * intensityMultiplier).coerceIn(0f, 1.9f)
        if (energy <= 0.02f) return
        val primary = config.effectivePrimaryColor()
        val secondary = config.effectiveSecondaryColor()
        val glow = (config.glowStrength * intensityMultiplier).coerceIn(0f, 1.7f)
        val speedBoost = (1f + pose.movementSpeed * 0.45f).coerceIn(1f, 2.0f)
        val unit = (min(width, height) / 720f).coerceAtLeast(0.75f)

        val cx = pose.centerX * width + config.offsetX * width
        val cy = pose.centerY * height + config.offsetY * height
        val rx = (pose.width * width * 0.68f).coerceAtLeast(75f * unit) * config.scale
        val ry = (pose.height * height * 0.62f).coerceAtLeast(110f * unit) * config.scale

        // Soft body-centered glow
        if (glow > 0.05f) {
            val bloomR = maxOf(rx, ry) * 1.25f
            fillPaint.shader = RadialGradient(
                cx,
                cy,
                bloomR,
                intArrayOf(
                    withAlpha(Color.WHITE, (0.20f * glow).coerceAtMost(0.45f)),
                    withAlpha(primary, (0.38f * glow).coerceAtMost(0.62f)),
                    withAlpha(secondary, (0.16f * glow).coerceAtMost(0.35f)),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0.1f, 0.46f, 0.78f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawCircle(cx, cy, bloomR, fillPaint)
            fillPaint.shader = null
        }

        // Limb-following luminous aura capsules along torso, arms, and legs
        val limbChains = listOf(
            listOf(
                com.example.model.BodyLandmarkType.LEFT_WRIST,
                com.example.model.BodyLandmarkType.LEFT_ELBOW,
                com.example.model.BodyLandmarkType.LEFT_SHOULDER,
                com.example.model.BodyLandmarkType.RIGHT_SHOULDER,
                com.example.model.BodyLandmarkType.RIGHT_ELBOW,
                com.example.model.BodyLandmarkType.RIGHT_WRIST,
            ),
            listOf(
                com.example.model.BodyLandmarkType.LEFT_ANKLE,
                com.example.model.BodyLandmarkType.LEFT_KNEE,
                com.example.model.BodyLandmarkType.LEFT_HIP,
                com.example.model.BodyLandmarkType.LEFT_SHOULDER,
                com.example.model.BodyLandmarkType.NOSE,
                com.example.model.BodyLandmarkType.RIGHT_SHOULDER,
                com.example.model.BodyLandmarkType.RIGHT_HIP,
                com.example.model.BodyLandmarkType.RIGHT_KNEE,
                com.example.model.BodyLandmarkType.RIGHT_ANKLE,
            ),
        )

        val flicker = 0.92f + 0.08f * sin(timeSec * config.animationSpeed * 12f * speedBoost)
        val auraThick = (48f * unit * config.scale * attachmentStrength).coerceAtLeast(22f)

        limbChains.forEach { chain ->
            path.reset()
            var started = false
            chain.forEach { lmType ->
                val pt = pose.landmark(lmType, 0.35f) ?: return@forEach
                val px = pt.x * width + config.offsetX * width
                val py = pt.y * height + config.offsetY * height
                if (!started) {
                    path.moveTo(px, py)
                    started = true
                } else {
                    path.lineTo(px, py)
                }
            }
            if (started) {
                strokePaint.color = withAlpha(secondary, (0.28f * energy * flicker).coerceAtMost(0.55f))
                strokePaint.strokeWidth = auraThick * 1.45f
                canvas.drawPath(path, strokePaint)

                strokePaint.color = withAlpha(primary, (0.42f * energy * flicker).coerceAtMost(0.75f))
                strokePaint.strokeWidth = auraThick * 0.85f
                canvas.drawPath(path, strokePaint)
            }
        }

        // Outer flame envelope sculpted around body bounds
        drawFlameLayer(
            canvas = canvas,
            cx = cx,
            cy = cy,
            rx = rx,
            ry = ry,
            spikes = 18,
            timeSec = timeSec * config.animationSpeed * speedBoost,
            color = withAlpha(secondary, (0.24f * energy).coerceAtMost(0.52f)),
            strokeColor = withAlpha(primary, (0.68f * energy).coerceAtMost(0.92f)),
            strokeWidth = (4.2f * unit).coerceAtLeast(2f),
            phaseOffset = 0.4f,
        )

        drawFlameLayer(
            canvas = canvas,
            cx = cx,
            cy = cy - ry * 0.05f,
            rx = rx * 0.80f,
            ry = ry * 0.86f,
            spikes = 14,
            timeSec = timeSec * config.animationSpeed * speedBoost * 1.25f,
            color = withAlpha(primary, (0.24f * energy).coerceAtMost(0.54f)),
            strokeColor = withAlpha(Color.WHITE, (0.66f * energy).coerceAtMost(0.90f)),
            strokeWidth = (2.6f * unit).coerceAtLeast(1.4f),
            phaseOffset = 2.1f,
        )
    }

    private fun drawFlameLayer(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        rx: Float,
        ry: Float,
        spikes: Int,
        timeSec: Float,
        color: Int,
        strokeColor: Int,
        strokeWidth: Float,
        phaseOffset: Float,
    ) {
        path.reset()
        val steps = spikes * 2
        for (i in 0..steps) {
            val angle = -PI.toFloat() / 2f + (i.toFloat() / steps) * (2f * PI.toFloat())
            val isPeak = i % 2 == 0
            val flicker = sin(timeSec * 11f + i * 1.9f + phaseOffset) * 0.14f +
                cos(timeSec * 7f - i * 2.3f) * 0.08f
            // Flames stretch taller near the top (-PI/2)
            val upwardBias = (-sin(angle)).coerceAtLeast(0f) * 0.28f
            val rFactor = if (isPeak) 1.05f + flicker + upwardBias else 0.74f + flicker * 0.5f
            val x = cx + cos(angle) * rx * rFactor
            val y = cy + sin(angle) * ry * rFactor
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()

        fillPaint.color = color
        canvas.drawPath(path, fillPaint)

        strokePaint.color = strokeColor
        strokePaint.strokeWidth = strokeWidth
        canvas.drawPath(path, strokePaint)
    }

    fun drawParticles(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        config: EffectConfig,
        anchorX: Float,
        anchorY: Float,
        auraRadius: Float,
        intensityMultiplier: Float = 1f,
    ) {
        val density = (config.particleDensity * intensityMultiplier).coerceIn(0f, 1.8f)
        if (density <= 0.02f) return
        val primary = config.effectivePrimaryColor()
        val secondary = config.effectiveSecondaryColor()
        val speed = config.animationSpeed

        val count = (36 * density).toInt().coerceIn(6, 76)
        val unit = (width / 720f).coerceAtLeast(0.75f)
        for (i in 0 until count) {
            val seed = i * 1.6180339f
            val life = ((timeSec * speed * (0.45f + (i % 5) * 0.14f) + seed) % 1f)
            val horizontalSpread = sin(seed * 13.7f) * auraRadius * 1.1f
            val sway = sin(timeSec * 5f + seed * 7f) * 18f * unit
            val px = anchorX + horizontalSpread + sway
            val py = (anchorY + auraRadius * 0.9f) - life * (auraRadius * 2.1f)
            val alpha = (sin(life * PI.toFloat()) * 0.9f * density.coerceAtMost(1.2f)).coerceIn(0f, 1f)
            val radius = ((2.2f + (i % 4) * 1.4f) * (1f - life * 0.45f)) * unit
            val col = when {
                i % 5 == 0 -> Color.WHITE
                i % 2 == 0 -> primary
                else -> secondary
            }
            fillPaint.color = withAlpha(col, alpha)
            canvas.drawCircle(px, py, radius, fillPaint)

            // Upward ember streak for fast particles
            if (i % 3 == 0) {
                strokePaint.color = withAlpha(col, alpha * 0.55f)
                strokePaint.strokeWidth = radius * 0.85f
                canvas.drawLine(px, py, px, py + 18f * unit, strokePaint)
            }
        }
    }

    fun drawLightning(
        canvas: Canvas,
        width: Float,
        height: Float,
        timeSec: Float,
        config: EffectConfig,
        anchorX: Float,
        anchorY: Float,
        auraRadius: Float,
        intensityMultiplier: Float = 1f,
    ) {
        val intensity = (config.lightningIntensity * intensityMultiplier).coerceIn(0f, 1.8f)
        if (intensity <= 0.04f) return
        val primary = config.effectivePrimaryColor()
        val boltColor = if (config.transformation.id == "beast") 0xFFFF1744.toInt() else primary
        val unit = (width / 720f).coerceAtLeast(0.75f)

        val boltCount = (4 + (intensity * 6).toInt()).coerceIn(2, 14)
        // Quantize time slightly for authentic anime crackling frame cadence (~16 fps)
        val quantizedTick = (timeSec * config.animationSpeed * 16f).toInt()

        for (b in 0 until boltCount) {
            val hash = quantizedTick * 31 + b * 97
            // Only show a subset of bolts each tick for flickering realism
            if ((hash and 3) == 0 && intensity < 0.85f) continue

            val startAngle = ((hash % 360) / 180f) * PI.toFloat()
            val startR = auraRadius * (0.35f + ((hash shr 2) % 40) / 100f)
            val endR = auraRadius * (0.95f + ((hash shr 4) % 45) / 100f)
            val endAngle = startAngle + ((((hash shr 6) % 40) - 20) / 180f) * PI.toFloat()

            val sx = anchorX + cos(startAngle) * startR
            val sy = anchorY + sin(startAngle) * startR
            val ex = anchorX + cos(endAngle) * endR
            val ey = anchorY + sin(endAngle) * endR

            drawJaggedBolt(
                canvas = canvas,
                sx = sx,
                sy = sy,
                ex = ex,
                ey = ey,
                seed = hash,
                color = boltColor,
                coreWidth = (2.6f * intensity.coerceAtMost(1.3f)) * unit,
                jitter = auraRadius * 0.14f,
            )
        }
    }

    fun drawJaggedBolt(
        canvas: Canvas,
        sx: Float,
        sy: Float,
        ex: Float,
        ey: Float,
        seed: Int,
        color: Int,
        coreWidth: Float,
        jitter: Float,
    ) {
        val segments = 5
        path.reset()
        path.moveTo(sx, sy)
        var lastX = sx
        var lastY = sy
        for (s in 1 until segments) {
            val t = s.toFloat() / segments
            val bx = sx + (ex - sx) * t
            val by = sy + (ey - sy) * t
            val h = ((seed * 1103515245 + s * 12345) ushr 16) and 0xFF
            val h2 = ((seed * 214013 + s * 2531011) ushr 16) and 0xFF
            val ox = ((h / 255f) - 0.5f) * 2f * jitter
            val oy = ((h2 / 255f) - 0.5f) * 2f * jitter
            val nx = bx + ox
            val ny = by + oy
            path.lineTo(nx, ny)
            lastX = nx
            lastY = ny
        }
        path.lineTo(ex, ey)

        // Outer electric halo
        strokePaint.color = withAlpha(color, 0.55f)
        strokePaint.strokeWidth = coreWidth * 3.1f
        canvas.drawPath(path, strokePaint)

        // Inner white-hot core
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = coreWidth
        canvas.drawPath(path, strokePaint)

        // Small fork branch
        if ((seed and 1) == 0) {
            strokePaint.color = withAlpha(color, 0.7f)
            strokePaint.strokeWidth = coreWidth * 1.3f
            canvas.drawLine(lastX, lastY, lastX + jitter * 0.6f, lastY - jitter * 0.5f, strokePaint)
        }
    }

    fun withAlpha(color: Int, alpha: Float): Int {
        val a = (alpha.coerceIn(0f, 1f) * 255f).toInt().coerceIn(0, 255)
        return (color and 0x00FFFFFF) or (a shl 24)
    }
}
