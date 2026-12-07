package com.example.pose

import com.example.model.ActivePoseEffectState
import com.example.model.BodyLandmarkPoint
import com.example.model.BodyLandmarkType
import com.example.model.BodyPosture
import com.example.model.DetectedPosePattern
import com.example.model.NormalizedPoint
import com.example.model.PoseGestureAction
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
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
    private var lastChargeSeenMs: Long = 0L

    fun evaluate(
        pose: TrackedBodyPose?,
        settings: PoseTrackingSettings,
        nowMs: Long,
    ): PoseGestureEvaluation {
        if (pose == null || !settings.enabled || !settings.gesturesEnabled) {
            activePattern = DetectedPosePattern.NONE
            lastChargeSeenMs = 0L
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
        val headLimitY = nose?.y ?: (shoulderMidY - shoulderWidth * 0.35f)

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
            // 2. Kamehameha: Both hands brought close together — aimed in hand pointing direction
            else if (handDist < shoulderWidth * 0.72f * sens &&
                handsMid.y > headLimitY &&
                abs(handsMid.x - shoulderMidX) < shoulderWidth * 0.55f &&
                settings.handsTogetherAction != PoseGestureAction.NONE
            ) {
                detected = DetectedPosePattern.HANDS_TOGETHER
                val aim = HandPointingUtils.resolveHandsAim(pose, threshold)
                chargeAnchor = aim?.origin ?: handsMid
                mappedAction = settings.handsTogetherAction
                origin = aim?.origin ?: handsMid
                target = aim?.target ?: NormalizedPoint(handsMid.x, (handsMid.y - 0.35f).coerceAtLeast(0.1f))
            }
            // 3. Galick Gun: Both hands close together angled to side of torso
            else if (handDist < shoulderWidth * 0.90f * sens &&
                abs(handsMid.x - shoulderMidX) >= shoulderWidth * 0.40f &&
                settings.diagonalArmsAction != PoseGestureAction.NONE
            ) {
                detected = DetectedPosePattern.DIAGONAL_ARMS
                val aim = HandPointingUtils.resolveHandsAim(pose, threshold)
                chargeAnchor = aim?.origin ?: handsMid
                mappedAction = settings.diagonalArmsAction
                origin = aim?.origin ?: handsMid
                target = aim?.target ?: run {
                    val dirX = if (handsMid.x < shoulderMidX) 0.88f else 0.12f
                    NormalizedPoint(dirX, (handsMid.y - 0.24f).coerceAtLeast(0.12f))
                }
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

        // 6. Charging Position (Crouching OR Braced DBZ Power-Up Stance -> 10s Transform)
        val inChargingPose = detected == DetectedPosePattern.NONE &&
            settings.crouchingAction != PoseGestureAction.NONE &&
            isChargingStance(pose, shoulderWidth, shoulderMidY, headLimitY, threshold, sens)

        if (inChargingPose) {
            detected = DetectedPosePattern.CROUCHING_CHARGE
            chargeAnchor = NormalizedPoint(pose.centerX, pose.centerY)
            mappedAction = settings.crouchingAction
            lastChargeSeenMs = nowMs
        } else if (activePattern == DetectedPosePattern.CROUCHING_CHARGE &&
            detected == DetectedPosePattern.NONE &&
            settings.crouchingAction != PoseGestureAction.NONE &&
            lastChargeSeenMs > 0L &&
            (nowMs - lastChargeSeenMs) <= CHARGE_LOSS_GRACE_MS
        ) {
            // Preserve 10-second charging timer across brief 1-2 frame landmark flickers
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
            DetectedPosePattern.CROUCHING_CHARGE -> settings.chargingHoldDurationMs.coerceAtLeast(1000L)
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
            patternHoldStartMs = nowMs
        }

        val isChargingActive = detected == DetectedPosePattern.CROUCHING_CHARGE ||
            detected == DetectedPosePattern.HANDS_TOGETHER

        return PoseGestureEvaluation(
            effectState = ActivePoseEffectState(
                activePattern = detected,
                chargeAnchor = chargeAnchor,
                chargeProgress = progress,
                isPowerCharging = isChargingActive,
                lastTriggeredLabel = triggered?.displayName,
            ),
            triggeredAction = triggered,
            triggerOrigin = origin,
            triggerTarget = target,
        )
    }

    private fun isChargingStance(
        pose: TrackedBodyPose,
        shoulderWidth: Float,
        shoulderMidY: Float,
        headLimitY: Float,
        threshold: Float,
        sens: Float,
    ): Boolean {
        if (pose.posture == BodyPosture.CROUCHING) return true

        // Upper-body DBZ power-charging stance: elbows bent/braced with fists/hands held at chest/waist
        val lShoulder = pose.landmark(BodyLandmarkType.LEFT_SHOULDER, threshold * 0.6f) ?: return false
        val rShoulder = pose.landmark(BodyLandmarkType.RIGHT_SHOULDER, threshold * 0.6f) ?: return false
        val lElbow = pose.landmark(BodyLandmarkType.LEFT_ELBOW, threshold * 0.6f) ?: return false
        val rElbow = pose.landmark(BodyLandmarkType.RIGHT_ELBOW, threshold * 0.6f) ?: return false
        val lWrist = pose.landmark(BodyLandmarkType.LEFT_WRIST, threshold * 0.6f) ?: return false
        val rWrist = pose.landmark(BodyLandmarkType.RIGHT_WRIST, threshold * 0.6f) ?: return false

        val handDist = hypot(lWrist.x - rWrist.x, lWrist.y - rWrist.y)
        if (handDist < shoulderWidth * 0.58f * sens || handDist > shoulderWidth * 1.85f) return false
        if (lWrist.y < headLimitY || rWrist.y < headLimitY) return false

        val torsoBottomY = (shoulderMidY + shoulderWidth * 1.9f).coerceAtMost(0.95f)
        if (lWrist.y > torsoBottomY || rWrist.y > torsoBottomY) return false

        val leftAngle = elbowAngleDeg(lShoulder, lElbow, lWrist)
        val rightAngle = elbowAngleDeg(rShoulder, rElbow, rWrist)
        val leftBraced = leftAngle < 142f && lWrist.y <= lElbow.y + shoulderWidth * 0.28f
        val rightBraced = rightAngle < 142f && rWrist.y <= rElbow.y + shoulderWidth * 0.28f

        return leftBraced && rightBraced
    }

    private fun elbowAngleDeg(
        shoulder: BodyLandmarkPoint,
        elbow: BodyLandmarkPoint,
        wrist: BodyLandmarkPoint,
    ): Float {
        val v1x = shoulder.x - elbow.x
        val v1y = shoulder.y - elbow.y
        val v2x = wrist.x - elbow.x
        val v2y = wrist.y - elbow.y
        val m1 = hypot(v1x, v1y)
        val m2 = hypot(v2x, v2y)
        if (m1 < 0.005f || m2 < 0.005f) return 180f
        val dot = ((v1x * v2x + v1y * v2y) / (m1 * m2)).coerceIn(-1f, 1f)
        return (acos(dot) * 180f / PI.toFloat())
    }

    fun reset() {
        activePattern = DetectedPosePattern.NONE
        patternHoldStartMs = 0L
        lastTriggerTimeMs = 0L
        lastChargeSeenMs = 0L
    }

    private companion object {
        const val CHARGE_LOSS_GRACE_MS = 450L
    }
}
