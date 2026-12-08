package com.example.fx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.model.ActiveKiAttack
import com.example.model.ActivePoseEffectState
import com.example.model.DetectedPosePattern
import com.example.model.EffectConfig
import com.example.model.KiAttackType
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import com.example.model.TrackedFace
import com.example.model.TransformationSequenceState
import com.example.model.TransformationStage
import com.example.pose.HandPointingUtils
import kotlin.math.min

object DragonFxPainter {

    private val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    fun renderFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        nowMs: Long,
        config: EffectConfig,
        faces: List<TrackedFace>,
        activeAttacks: List<ActiveKiAttack>,
        sequenceState: TransformationSequenceState = TransformationSequenceState(),
        bodyPose: TrackedBodyPose? = null,
        poseSettings: PoseTrackingSettings = PoseTrackingSettings(),
        poseEffectState: ActivePoseEffectState = ActivePoseEffectState(),
        voiceKiCharge: Float = 0f,
        voiceLoudness: Float = 0f,
    ) {
        if (width <= 0f || height <= 0f) return
        val timeSec = (nowMs % 100_000L) / 1000f

        val poseChargingLevel = if (poseEffectState.isPowerCharging) poseEffectState.chargeProgress else 0f
        val combinedCharge = maxOf(poseChargingLevel, voiceKiCharge.coerceIn(0f, 1f))
        val isChargingActive = poseEffectState.isPowerCharging || voiceKiCharge > 0.04f

        var effectiveConfig = config
        if (isChargingActive && !sequenceState.isRunning) {
            val minEnergy = (0.45f + combinedCharge * 0.75f).coerceAtMost(1.2f)
            val minGlow = (0.40f + combinedCharge * 0.70f).coerceAtMost(1.1f)
            val minParticles = (0.35f + combinedCharge * 0.85f).coerceAtMost(1.2f)
            val minLightning = if (combinedCharge > 0.35f) (combinedCharge - 0.35f) * 1.4f else 0f
            effectiveConfig = effectiveConfig.copy(
                energyIntensity = maxOf(effectiveConfig.energyIntensity, minEnergy),
                glowStrength = maxOf(effectiveConfig.glowStrength, minGlow),
                particleDensity = maxOf(effectiveConfig.particleDensity, minParticles),
                lightningIntensity = maxOf(effectiveConfig.lightningIntensity, minLightning),
            )
        }

        var intensityMult = if (isChargingActive) {
            1.15f + combinedCharge * 1.05f + voiceLoudness * 0.25f
        } else {
            1f
        }
        var lightningOverrideMult = if (isChargingActive && combinedCharge > 0.45f) {
            1.1f + (combinedCharge - 0.45f) * 2.1f
        } else {
            1f
        }
        var flashAlpha = 0f

        if (sequenceState.isRunning) {
            val targetConfig = EffectConfig.fromTransformation(sequenceState.targetForm)
            when (sequenceState.stage) {
                TransformationStage.IDLE -> Unit
                TransformationStage.STAGE_1_NORMAL -> intensityMult = 0.05f
                TransformationStage.STAGE_2_FLASH -> {
                    effectiveConfig = targetConfig
                    intensityMult = 0.3f
                    flashAlpha = (1f - sequenceState.stageProgress).coerceIn(0f, 0.92f)
                }
                TransformationStage.STAGE_3_SURGE -> {
                    effectiveConfig = targetConfig
                    intensityMult = 0.45f + sequenceState.stageProgress * 0.45f
                }
                TransformationStage.STAGE_4_AURA_EXPAND -> {
                    effectiveConfig = targetConfig
                    intensityMult = 0.9f + sequenceState.stageProgress * 0.5f
                }
                TransformationStage.STAGE_5_LIGHTNING -> {
                    effectiveConfig = targetConfig
                    intensityMult = 1.2f
                    lightningOverrideMult = 1.6f
                }
                TransformationStage.STAGE_6_ASCENDED -> {
                    effectiveConfig = targetConfig
                    intensityMult = 1.25f
                    flashAlpha = ((1f - sequenceState.stageProgress) * 0.55f).coerceIn(0f, 0.55f)
                }
            }
        }

        val primaryFace = faces.firstOrNull()
        val attach = if (bodyPose != null && poseSettings.enabled) poseSettings.attachmentStrength else 1f
        val bodyCx = bodyPose?.centerX ?: (primaryFace?.centerX ?: 0.5f)
        val bodyCy = bodyPose?.centerY ?: ((primaryFace?.centerY?.plus(0.18f)) ?: 0.58f).coerceAtMost(0.85f)

        val resolvedCx = 0.5f + (bodyCx - 0.5f) * attach
        val resolvedCy = 0.56f + (bodyCy - 0.56f) * attach

        val baseCenterX = resolvedCx * width + effectiveConfig.offsetX * width
        val baseCenterY = resolvedCy * height + effectiveConfig.offsetY * height
        val auraRadius = when {
            bodyPose != null -> maxOf(bodyPose.width * width, bodyPose.height * height) * 0.58f
            primaryFace != null -> primaryFace.width * width * 1.55f
            else -> min(width, height) * 0.36f
        } * effectiveConfig.scale

        // 1. Background anime effects
        AuraAndParticlesRenderer.drawBackgroundEffect(
            canvas = canvas,
            width = width,
            height = height,
            timeSec = timeSec,
            config = effectiveConfig,
            centerX = baseCenterX,
            centerY = baseCenterY,
            intensityMultiplier = intensityMult,
        )

        // 2. Body-following outline aura OR fallback centered aura
        if (bodyPose != null && poseSettings.enabled && poseSettings.bodyFollowingAura) {
            AuraAndParticlesRenderer.drawBodyOutlineAura(
                canvas = canvas,
                width = width,
                height = height,
                timeSec = timeSec,
                config = effectiveConfig,
                pose = bodyPose,
                attachmentStrength = attach,
                intensityMultiplier = intensityMult,
            )
        } else {
            AuraAndParticlesRenderer.drawAura(
                canvas = canvas,
                width = width,
                height = height,
                timeSec = timeSec,
                config = effectiveConfig,
                anchorX = baseCenterX,
                anchorY = baseCenterY,
                auraRadius = auraRadius,
                intensityMultiplier = intensityMult,
            )
        }

        // 3. Rising Glowing Particles (faster when body is moving!)
        val speedParticleMult = if (bodyPose != null) (1f + bodyPose.movementSpeed * 0.35f).coerceAtMost(1.7f) else 1f
        AuraAndParticlesRenderer.drawParticles(
            canvas = canvas,
            width = width,
            height = height,
            timeSec = timeSec,
            config = effectiveConfig,
            anchorX = baseCenterX,
            anchorY = baseCenterY,
            auraRadius = auraRadius,
            intensityMultiplier = intensityMult * speedParticleMult,
        )

        // 4. Bio-Lightning Bolts
        AuraAndParticlesRenderer.drawLightning(
            canvas = canvas,
            width = width,
            height = height,
            timeSec = timeSec,
            config = effectiveConfig,
            anchorX = baseCenterX,
            anchorY = baseCenterY,
            auraRadius = auraRadius,
            intensityMultiplier = intensityMult * lightningOverrideMult,
        )

        // 5. Face-tracked Anime Overlays
        faces.forEach { face ->
            AnimeFaceRenderer.drawFaceEffects(
                canvas = canvas,
                width = width,
                height = height,
                timeSec = timeSec,
                config = effectiveConfig,
                face = face,
                intensityMultiplier = intensityMult,
            )
        }

        // 6. Optional Full-Body Skeleton Overlay
        if (bodyPose != null && poseSettings.enabled && poseSettings.showSkeleton) {
            BodySkeletonRenderer.drawSkeleton(
                canvas = canvas,
                width = width,
                height = height,
                pose = bodyPose,
                settings = poseSettings,
                accentColor = effectiveConfig.effectivePrimaryColor(),
            )
        }

        // 7. Hand Tracking & Pose-Responsive Effects
        val spiritBombActive = activeAttacks.any {
            it.type == KiAttackType.SPIRIT_BOMB && (nowMs - it.startTimeMs) in 0L..it.type.durationMs
        }
        val kamehamehaActive = activeAttacks.any {
            it.type == KiAttackType.KAMEHAMEHA && (nowMs - it.startTimeMs) in 0L..it.type.durationMs
        }
        val suppressChargeOrb = (spiritBombActive && poseEffectState.activePattern == DetectedPosePattern.HANDS_RAISED) ||
            (kamehamehaActive && poseEffectState.activePattern == DetectedPosePattern.HANDS_TOGETHER)

        if (bodyPose != null && poseSettings.enabled) {
            HandEffectsRenderer.drawHandAndPoseEffects(
                canvas = canvas,
                width = width,
                height = height,
                timeSec = timeSec,
                config = effectiveConfig,
                pose = bodyPose,
                settings = poseSettings,
                poseEffectState = poseEffectState,
                suppressChargeOrb = suppressChargeOrb,
            )
        }

        // 8. Interactive Ki Attacks (aim Kamehameha live along hand pointing vector when followHands is enabled)
        val liveHandAim = if (bodyPose != null && poseSettings.enabled) {
            HandPointingUtils.resolveHandsAim(bodyPose, poseSettings.confidenceThreshold)
        } else {
            null
        }
        activeAttacks.forEach { attack ->
            val resolvedAttack = if (attack.followHands && attack.type == KiAttackType.KAMEHAMEHA && liveHandAim != null) {
                attack.copy(
                    originX = liveHandAim.origin.x,
                    originY = liveHandAim.origin.y,
                    targetX = liveHandAim.target.x,
                    targetY = liveHandAim.target.y,
                )
            } else {
                attack
            }
            KiAttackRenderer.drawKiAttack(
                canvas = canvas,
                width = width,
                height = height,
                nowMs = nowMs,
                attack = resolvedAttack,
            )
        }

        // 9. Transformation Screen Flash
        if (flashAlpha > 0.01f) {
            flashPaint.color = AuraAndParticlesRenderer.withAlpha(Color.WHITE, flashAlpha)
            canvas.drawRect(0f, 0f, width, height, flashPaint)
        }
    }
}
