package com.example

import com.example.audio.VoiceKiChargeEvaluator
import com.example.model.BodyLandmarkPoint
import com.example.model.BodyLandmarkType
import com.example.model.BodyPosture
import com.example.model.DetectedPosePattern
import com.example.model.NormalizedPoint
import com.example.model.PoseGestureAction
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import com.example.model.TrackedHand
import com.example.pose.HandPointingUtils
import com.example.pose.PoseGestureRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun poseTrackingSkeletonHiddenByDefaultAndChargingHoldIsTenSeconds() {
        val defaults = PoseTrackingSettings()
        assertFalse(defaults.showSkeleton)
        assertEquals(10_000L, defaults.chargingHoldDurationMs)
        assertEquals(PoseGestureAction.TRANSFORM_BURST, defaults.crouchingAction)
    }

    @Test
    fun chargingPositionTransformsAfterTenSecondsHold() {
        val recognizer = PoseGestureRecognizer()
        val settings = PoseTrackingSettings()
        val chargingPose = buildPose(
            posture = BodyPosture.CROUCHING,
            leftElbow = NormalizedPoint(0.32f, 0.48f),
            rightElbow = NormalizedPoint(0.68f, 0.48f),
            leftWrist = NormalizedPoint(0.38f, 0.46f),
            rightWrist = NormalizedPoint(0.62f, 0.46f),
            leftIndex = NormalizedPoint(0.40f, 0.44f),
            rightIndex = NormalizedPoint(0.60f, 0.44f),
        )

        val startEval = recognizer.evaluate(chargingPose, settings, nowMs = 1_000L)
        assertEquals(DetectedPosePattern.CROUCHING_CHARGE, startEval.effectState.activePattern)
        assertTrue(startEval.effectState.isPowerCharging)
        assertNull(startEval.triggeredAction)

        // At 9.5 seconds, still charging — must NOT transform yet
        val nineSecEval = recognizer.evaluate(chargingPose, settings, nowMs = 10_500L)
        assertEquals(DetectedPosePattern.CROUCHING_CHARGE, nineSecEval.effectState.activePattern)
        assertTrue(nineSecEval.effectState.chargeProgress >= 0.9f)
        assertNull(nineSecEval.triggeredAction)

        // At 10.0+ seconds held continuously -> transforms!
        val tenSecEval = recognizer.evaluate(chargingPose, settings, nowMs = 11_050L)
        assertEquals(PoseGestureAction.TRANSFORM_BURST, tenSecEval.triggeredAction)
    }

    @Test
    fun kamehamehaBlastsInDirectionHandsArePointed() {
        val recognizer = PoseGestureRecognizer()
        val settings = PoseTrackingSettings()

        // Pointing both hands toward the RIGHT side of screen
        val pointRightPose = buildPose(
            posture = BodyPosture.STANDING,
            leftElbow = NormalizedPoint(0.38f, 0.48f),
            rightElbow = NormalizedPoint(0.40f, 0.50f),
            leftWrist = NormalizedPoint(0.51f, 0.47f),
            rightWrist = NormalizedPoint(0.53f, 0.49f),
            leftIndex = NormalizedPoint(0.57f, 0.46f),
            rightIndex = NormalizedPoint(0.59f, 0.48f),
        )
        val rightAim = HandPointingUtils.resolveHandsAim(pointRightPose)
        assertNotNull(rightAim)
        assertTrue(rightAim!!.directionX > 0.8f)
        assertTrue(rightAim.target.x > rightAim.origin.x)

        recognizer.evaluate(pointRightPose, settings, nowMs = 1_000L)
        val rightTrigger = recognizer.evaluate(pointRightPose, settings, nowMs = 1_800L)
        assertEquals(PoseGestureAction.KAMEHAMEHA, rightTrigger.triggeredAction)
        assertTrue(rightTrigger.triggerTarget.x > rightTrigger.triggerOrigin.x)

        // Pointing both hands toward the LEFT side of screen
        val pointLeftPose = buildPose(
            posture = BodyPosture.STANDING,
            leftElbow = NormalizedPoint(0.60f, 0.48f),
            rightElbow = NormalizedPoint(0.62f, 0.50f),
            leftWrist = NormalizedPoint(0.47f, 0.47f),
            rightWrist = NormalizedPoint(0.49f, 0.49f),
            leftIndex = NormalizedPoint(0.41f, 0.46f),
            rightIndex = NormalizedPoint(0.43f, 0.48f),
        )
        val leftAim = HandPointingUtils.resolveHandsAim(pointLeftPose)
        assertNotNull(leftAim)
        assertTrue(leftAim!!.directionX < -0.8f)
        assertTrue(leftAim.target.x < leftAim.origin.x)
    }

    @Test
    fun loudMicrophoneShoutChargesKiAndTriggersTransformation() {
        val evaluator = VoiceKiChargeEvaluator(cooldownMs = 4000L)

        // Quiet background noise should not charge Ki
        var now = 1000L
        repeat(10) {
            val quiet = evaluator.evaluate(
                normalizedLoudness = 0.10f,
                sensitivity = 1.0f,
                dtMs = 50L,
                nowMs = now,
                isTransforming = false,
            )
            assertFalse(quiet.isShouting)
            assertFalse(quiet.shouldTransform)
            assertEquals(0f, quiet.kiCharge, 0.001f)
            now += 50L
        }

        // Loud shout builds Ki and triggers transformation once full
        var triggered = false
        var peakCharge = 0f
        repeat(45) {
            val res = evaluator.evaluate(
                normalizedLoudness = 0.88f,
                sensitivity = 1.0f,
                dtMs = 50L,
                nowMs = now,
                isTransforming = false,
            )
            peakCharge = maxOf(peakCharge, res.kiCharge)
            if (res.shouldTransform) {
                triggered = true
            }
            now += 50L
        }
        assertTrue(peakCharge > 0.5f)
        assertTrue(triggered)
    }

    private fun buildPose(
        posture: BodyPosture,
        leftElbow: NormalizedPoint,
        rightElbow: NormalizedPoint,
        leftWrist: NormalizedPoint,
        rightWrist: NormalizedPoint,
        leftIndex: NormalizedPoint,
        rightIndex: NormalizedPoint,
    ): TrackedBodyPose {
        val landmarks = mapOf(
            BodyLandmarkType.NOSE to BodyLandmarkPoint(0.50f, 0.25f, 0f, 0.98f),
            BodyLandmarkType.LEFT_SHOULDER to BodyLandmarkPoint(0.40f, 0.39f, 0f, 0.96f),
            BodyLandmarkType.RIGHT_SHOULDER to BodyLandmarkPoint(0.60f, 0.39f, 0f, 0.96f),
            BodyLandmarkType.LEFT_ELBOW to BodyLandmarkPoint(leftElbow.x, leftElbow.y, 0f, 0.95f),
            BodyLandmarkType.RIGHT_ELBOW to BodyLandmarkPoint(rightElbow.x, rightElbow.y, 0f, 0.95f),
            BodyLandmarkType.LEFT_WRIST to BodyLandmarkPoint(leftWrist.x, leftWrist.y, 0f, 0.95f),
            BodyLandmarkType.RIGHT_WRIST to BodyLandmarkPoint(rightWrist.x, rightWrist.y, 0f, 0.95f),
            BodyLandmarkType.LEFT_INDEX to BodyLandmarkPoint(leftIndex.x, leftIndex.y, 0f, 0.92f),
            BodyLandmarkType.RIGHT_INDEX to BodyLandmarkPoint(rightIndex.x, rightIndex.y, 0f, 0.92f),
            BodyLandmarkType.LEFT_HIP to BodyLandmarkPoint(0.43f, 0.64f, 0f, 0.95f),
            BodyLandmarkType.RIGHT_HIP to BodyLandmarkPoint(0.57f, 0.64f, 0f, 0.95f),
        )
        return TrackedBodyPose(
            landmarks = landmarks,
            boundingLeft = 0.25f,
            boundingTop = 0.16f,
            boundingRight = 0.75f,
            boundingBottom = 0.92f,
            leftHand = TrackedHand(
                palmCenter = leftWrist,
                wrist = leftWrist,
                indexTip = leftIndex,
                pinkyTip = null,
                thumbTip = null,
                confidence = 0.95f,
            ),
            rightHand = TrackedHand(
                palmCenter = rightWrist,
                wrist = rightWrist,
                indexTip = rightIndex,
                pinkyTip = null,
                thumbTip = null,
                confidence = 0.95f,
            ),
            posture = posture,
            movementSpeed = 0.1f,
            averageConfidence = 0.95f,
            timestampMs = 1000L,
        )
    }
}
