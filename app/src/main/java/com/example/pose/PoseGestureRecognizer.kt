package com.example.pose

import com.example.model.ActivePoseEffectState
import com.example.model.BodyLandmarkType
import com.example.model.BodyPosture
import com.example.model.DetectedPosePattern
import com.example.model.NormalizedPoint
import com.example.model.PoseGestureAction
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import kotlin.math.abs
import kotlin.math.hypot

data class PoseGestureEvaluation(
    val effectState: ActivePoseEffectState,
    val triggeredAction: PoseGestureAction? = null,
    val triggerOrigin: NormalizedPoint = NormalizedPoint(0.5f, 0.58f),
    val triggerTarget: NormalizedPoint = NormalizedPoint(0.5f, 0.28f),
)

class PoseGestureRecognizer {

    private var activePattern: DetectedPosePattern = DetectedPosePattern.NONE
    private var patternHoldStartMs: Long = 0L
    private var lastTriggerTimeMs: Long = 0L

    fun evaluate(
        pose: TrackedBodyPose?,
        settings: PoseTrackingSettings,
        nowMs: Long,
    ): PoseGestureEvaluation {
        if (pose == null || !settings.enabled || !settings.gesturesEnabled) {
            activePattern = DetectedPosePattern.NONE
            return PoseGestureEvaluation(ActivePoseEffectState())
        }

        val threshold = settings.confidenceThreshold
        val sens = settings.sensitivity.coerceIn(0.35f, 1.6f)

        val lShoulder = pose.landmark(BodyLandmarkType.LEFT_SHOULDER, threshold * 0.7f)
        val rShoulder = pose.landmark(BodyLandmarkType.RIGHT_SHOULDER, threshold * 0.7f)
        val nose = pose.landmark(BodyLandmarkType.NOSE, threshold * 0.6f)
        val leftHand = pose.leftHand
        val rightHand = pose.rightHand

        val shoulderWidth = if (lShoulder != null && rShoulder != null) {
            hypot(lShoulder.x - rShoulder.x, lShoulder.y - rShoulder.y).coerceAtLeast(0.10f)
        } else {
            pose.width * 0.55f
        }
        val shoulderMidY = listOfNotNull(lShoulder?.y, rShoulder?.y)
            .takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: (pose.boundingTop + pose.height * 0.22f)
        val shoulderMidX = listOfNotNull(lShoulder?.x, rShoulder?.x)
            .takeIf { it.isNotEmpty() }?.average()?.toFloat() ?: pose.centerX

        var detected = DetectedPosePattern.NONE
        var chargeAnchor: NormalizedPoint? = null
        var mappedAction = PoseGestureAction.NONE
        var origin = NormalizedPoint(shoulderMidX, shoulderMidY + 0.08f)
        var target = NormalizedPoint(shoulderMidX, (shoulderMidY - 0.3f).coerceAtLeast(0.12f))

        if (leftHand != null && rightHand != null) {
            val lp = leftHand.palmCenter
            val rp = rightHand.palmCenter
            val handDist = hypot(lp.x - rp.x, lp.y - rp.y)
            val handsMid = NormalizedPoint((lp.x + rp.x) * 0.5f, (lp.y + rp.y) * 0.5f)
            val headLimitY = nose?.y ?: (shoulderMidY - shoulderWidth * 0.35f)

            // 1. Spirit Bomb: Both hands raised above head
            if (lp.y < headLimitY && rp.y < headLimitY && settings.handsRaisedAction != PoseGestureAction.NONE) {
                detected = DetectedPosePattern.HANDS_RAISED
                chargeAnchor = NormalizedPoint(
                    handsMid.x,
                    (minOf(lp.y, rp.y) - shoulderWidth * 0.45f).coerceAtLeast(0.08f),
                )
                mappedAction = settings.handsRaisedAction
                origin = chargeAnchor
                target = NormalizedPoint(handsMid.x, 0.75f)
            }
            // 2. Kamehameha: Both hands brought close together near torso/chest/hip
            else if (handDist < shoulderWidth * 0.72f * sens &&
                handsMid.y > headLimitY &&
                abs(handsMid.x - shoulderMidX) < shoulderWidth * 0.55f &&
                settings.handsTogetherAction != PoseGestureAction.NONE
            ) {
                detected = DetectedPosePattern.HANDS_TOGETHER
                chargeAnchor = handsMid
                mappedAction = settings.handsTogetherAction
                origin = handsMid
                target = NormalizedPoint(handsMid.x, (handsMid.y - 0.35f).coerceAtLeast(0.1f))
            }
            // 3. Galick Gun: Both hands close together angled to side of torso
            else if (handDist < shoulderWidth * 0.90f * sens &&
                abs(handsMid.x - shoulderMidX) >= shoulderWidth * 0.40f &&
                settings.diagonalArmsAction != PoseGestureAction.NONE
            ) {
                detected = DetectedPosePattern.DIAGONAL_ARMS
                chargeAnchor = handsMid
                mappedAction = settings.diagonalArmsAction
                origin = handsMid
                val dirX = if (handsMid.x < shoulderMidX) 0.88f else 0.12f
                target = NormalizedPoint(dirX, (handsMid.y - 0.24f).coerceAtLeast(0.12f))
            }
            // 4. Final Flash: Both arms extended wide/forward near shoulder level
            else if (handDist > shoulderWidth * (1.75f / sens) &&
                abs(lp.y - shoulderMidY) < shoulderWidth * 0.95f &&
                abs(rp.y - shoulderMidY) < shoulderWidth * 0.95f &&
                settings.armsExtendedAction != PoseGestureAction.NONE
            ) {
                detected = DetectedPosePattern.ARMS_EXTENDED
                chargeAnchor = handsMid
                mappedAction = settings.armsExtendedAction
                origin = handsMid
                target = NormalizedPoint(handsMid.x, 0.25f)
            }
        }

        // 5. Jumping: Transformation Burst
        if (detected == DetectedPosePattern.NONE &&
            pose.posture == BodyPosture.JUMPING &&
            settings.jumpingAction != PoseGestureAction.NONE
        ) {
            detected = DetectedPosePattern.JUMPING_BURST
            chargeAnchor = NormalizedPoint(pose.centerX, pose.centerY)
            mappedAction = settings.jumpingAction
        }

        // 6. Crouching: Power Charging
        val isCrouchingCharge = pose.posture == BodyPosture.CROUCHING &&
            settings.crouchingAction != PoseGestureAction.NONE
        if (detected == DetectedPosePattern.NONE && isCrouchingCharge) {
            detected = DetectedPosePattern.CROUCHING_CHARGE
            chargeAnchor = NormalizedPoint(pose.centerX, pose.centerY)
            mappedAction = settings.crouchingAction
        }

        if (detected != activePattern) {
            activePattern = detected
            patternHoldStartMs = nowMs
        }

        val holdMs = if (detected == DetectedPosePattern.NONE) 0L else (nowMs - patternHoldStartMs)
        val requiredHoldMs = when (detected) {
            DetectedPosePattern.JUMPING_BURST -> 80L
            DetectedPosePattern.CROUCHING_CHARGE -> 450L
            else -> (720f / sens).toLong().coerceIn(320L, 1200L)
        }
        val progress = if (detected == DetectedPosePattern.NONE) 0f else (holdMs.toFloat() / requiredHoldMs).coerceIn(0f, 1f)

        var triggered: PoseGestureAction? = null
        val cooldownElapsed = lastTriggerTimeMs == 0L || (nowMs - lastTriggerTimeMs >= settings.gestureCooldownMs)
        if (detected != DetectedPosePattern.NONE &&
            mappedAction != PoseGestureAction.NONE &&
            holdMs >= requiredHoldMs &&
            cooldownElapsed
        ) {
            triggered = mappedAction
            lastTriggerTimeMs = nowMs
            // Reset hold start so continuous stance cleanly re-arms after cooldown
            patternHoldStartMs = nowMs
        }

        return PoseGestureEvaluation(
            effectState = ActivePoseEffectState(
                activePattern = detected,
                chargeAnchor = chargeAnchor,
                chargeProgress = progress,
                isPowerCharging = isCrouchingCharge || detected == DetectedPosePattern.HANDS_TOGETHER,
                lastTriggeredLabel = triggered?.displayName,
            ),
            triggeredAction = triggered,
            triggerOrigin = origin,
            triggerTarget = target,
        )
    }

    fun reset() {
        activePattern = DetectedPosePattern.NONE
        patternHoldStartMs = 0L
        lastTriggerTimeMs = 0L
    }
}
