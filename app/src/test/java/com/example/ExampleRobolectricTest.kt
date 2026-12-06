package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ApplicationProvider
import com.example.fx.DragonFxPainter
import com.example.model.ActiveKiAttack
import com.example.model.BodyLandmarkPoint
import com.example.model.BodyLandmarkType
import com.example.model.BodyPosture
import com.example.model.DetectedPosePattern
import com.example.model.EffectConfig
import com.example.model.KiAttackType
import com.example.model.NormalizedPoint
import com.example.model.PoseGestureAction
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import com.example.model.TrackedFace
import com.example.model.TrackedHand
import com.example.model.TransformationForm
import com.example.model.TransformationSequenceState
import com.example.model.TransformationStage
import com.example.pose.PoseGestureRecognizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun appNameMatchesDragonCam() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Dragon Cam", appName)
    }

    @Test
    fun allTransformationsBodyAuraSkeletonAndHandEffectsRenderCleanly() {
        val bitmap = Bitmap.createBitmap(360, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val face = TrackedFace(
            trackingId = 1,
            left = 0.36f,
            top = 0.14f,
            right = 0.64f,
            bottom = 0.36f,
            leftEye = NormalizedPoint(0.44f, 0.23f),
            rightEye = NormalizedPoint(0.56f, 0.23f),
            noseBase = NormalizedPoint(0.50f, 0.27f),
            mouthCenter = NormalizedPoint(0.50f, 0.31f),
            headEulerAngleZ = 6f,
        )

        val pose = buildSamplePose(
            leftWrist = NormalizedPoint(0.46f, 0.50f),
            rightWrist = NormalizedPoint(0.54f, 0.50f),
            posture = BodyPosture.STANDING,
        )

        val now = 10_000L
        assertEquals(11, TransformationForm.entries.size)
        assertEquals(8, KiAttackType.entries.size)

        TransformationForm.entries.forEach { form ->
            val cfg = EffectConfig.fromTransformation(form)
            val attacks = KiAttackType.entries.mapIndexed { idx, type ->
                ActiveKiAttack(
                    instanceId = idx.toLong(),
                    type = type,
                    startTimeMs = now - 500L,
                )
            }
            DragonFxPainter.renderFrame(
                canvas = canvas,
                width = 360f,
                height = 640f,
                nowMs = now,
                config = cfg,
                faces = listOf(face),
                activeAttacks = attacks,
                sequenceState = TransformationSequenceState(
                    isRunning = true,
                    targetForm = form,
                    stage = TransformationStage.STAGE_5_LIGHTNING,
                    stageProgress = 0.5f,
                ),
                bodyPose = pose,
                poseSettings = PoseTrackingSettings(enabled = true, showSkeleton = true, showHandEffects = true),
            )
        }
        assertTrue(!bitmap.isRecycled)
        bitmap.recycle()
    }

    @Test
    fun poseGestureRecognizerDetectsKamehamehaSpiritBombFinalFlashAndCooldown() {
        val recognizer = PoseGestureRecognizer()
        val settings = PoseTrackingSettings(
            enabled = true,
            gesturesEnabled = true,
            sensitivity = 1.0f,
            gestureCooldownMs = 2000L,
        )

        // 1. Kamehameha pose: both hands together in front of torso
        val kamePose = buildSamplePose(
            leftWrist = NormalizedPoint(0.48f, 0.50f),
            rightWrist = NormalizedPoint(0.52f, 0.50f),
            posture = BodyPosture.STANDING,
        )
        val initialEval = recognizer.evaluate(kamePose, settings, nowMs = 1000L)
        assertEquals(DetectedPosePattern.HANDS_TOGETHER, initialEval.effectState.activePattern)
        assertNull(initialEval.triggeredAction)

        // Hold for >= 720ms triggers Kamehameha
        val triggeredEval = recognizer.evaluate(kamePose, settings, nowMs = 1800L)
        assertEquals(PoseGestureAction.KAMEHAMEHA, triggeredEval.triggeredAction)

        // Within cooldown window -> should not re-trigger immediately
        val cooldownEval = recognizer.evaluate(kamePose, settings, nowMs = 2600L)
        assertNull(cooldownEval.triggeredAction)

        // 2. Spirit Bomb pose: both hands raised above nose (y < 0.25)
        val spiritPose = buildSamplePose(
            leftWrist = NormalizedPoint(0.38f, 0.14f),
            rightWrist = NormalizedPoint(0.62f, 0.14f),
            posture = BodyPosture.STANDING,
        )
        recognizer.evaluate(spiritPose, settings, nowMs = 4000L)
        val spiritTriggered = recognizer.evaluate(spiritPose, settings, nowMs = 4800L)
        assertEquals(DetectedPosePattern.HANDS_RAISED, spiritTriggered.effectState.activePattern)
        assertEquals(PoseGestureAction.SPIRIT_BOMB, spiritTriggered.triggeredAction)

        // 3. Final Flash pose: arms extended wide at shoulder height
        val finalFlashPose = buildSamplePose(
            leftWrist = NormalizedPoint(0.14f, 0.40f),
            rightWrist = NormalizedPoint(0.86f, 0.40f),
            posture = BodyPosture.STANDING,
        )
        recognizer.evaluate(finalFlashPose, settings, nowMs = 7000L)
        val finalFlashTriggered = recognizer.evaluate(finalFlashPose, settings, nowMs = 7800L)
        assertEquals(DetectedPosePattern.ARMS_EXTENDED, finalFlashTriggered.effectState.activePattern)
        assertEquals(PoseGestureAction.FINAL_FLASH, finalFlashTriggered.triggeredAction)
    }

    private fun buildSamplePose(
        leftWrist: NormalizedPoint,
        rightWrist: NormalizedPoint,
        posture: BodyPosture,
    ): TrackedBodyPose {
        val landmarks = mapOf(
            BodyLandmarkType.NOSE to BodyLandmarkPoint(0.50f, 0.25f, 0f, 0.98f),
            BodyLandmarkType.LEFT_SHOULDER to BodyLandmarkPoint(0.40f, 0.39f, 0f, 0.96f),
            BodyLandmarkType.RIGHT_SHOULDER to BodyLandmarkPoint(0.60f, 0.39f, 0f, 0.96f),
            BodyLandmarkType.LEFT_ELBOW to BodyLandmarkPoint(0.33f, 0.48f, 0f, 0.94f),
            BodyLandmarkType.RIGHT_ELBOW to BodyLandmarkPoint(0.67f, 0.48f, 0f, 0.94f),
            BodyLandmarkType.LEFT_WRIST to BodyLandmarkPoint(leftWrist.x, leftWrist.y, 0f, 0.95f),
            BodyLandmarkType.RIGHT_WRIST to BodyLandmarkPoint(rightWrist.x, rightWrist.y, 0f, 0.95f),
            BodyLandmarkType.LEFT_INDEX to BodyLandmarkPoint(leftWrist.x - 0.01f, leftWrist.y - 0.02f, 0f, 0.9f),
            BodyLandmarkType.RIGHT_INDEX to BodyLandmarkPoint(rightWrist.x + 0.01f, rightWrist.y - 0.02f, 0f, 0.9f),
            BodyLandmarkType.LEFT_HIP to BodyLandmarkPoint(0.43f, 0.64f, 0f, 0.95f),
            BodyLandmarkType.RIGHT_HIP to BodyLandmarkPoint(0.57f, 0.64f, 0f, 0.95f),
            BodyLandmarkType.LEFT_KNEE to BodyLandmarkPoint(0.42f, 0.80f, 0f, 0.93f),
            BodyLandmarkType.RIGHT_KNEE to BodyLandmarkPoint(0.58f, 0.80f, 0f, 0.93f),
            BodyLandmarkType.LEFT_ANKLE to BodyLandmarkPoint(0.41f, 0.94f, 0f, 0.90f),
            BodyLandmarkType.RIGHT_ANKLE to BodyLandmarkPoint(0.59f, 0.94f, 0f, 0.90f),
        )
        return TrackedBodyPose(
            landmarks = landmarks,
            boundingLeft = 0.20f,
            boundingTop = 0.14f,
            boundingRight = 0.80f,
            boundingBottom = 0.95f,
            leftHand = TrackedHand(
                palmCenter = leftWrist,
                wrist = leftWrist,
                indexTip = NormalizedPoint(leftWrist.x - 0.01f, leftWrist.y - 0.02f),
                pinkyTip = null,
                thumbTip = null,
                confidence = 0.95f,
                speed = 0.4f,
                trail = listOf(leftWrist, NormalizedPoint(leftWrist.x + 0.02f, leftWrist.y + 0.02f)),
            ),
            rightHand = TrackedHand(
                palmCenter = rightWrist,
                wrist = rightWrist,
                indexTip = NormalizedPoint(rightWrist.x + 0.01f, rightWrist.y - 0.02f),
                pinkyTip = null,
                thumbTip = null,
                confidence = 0.95f,
                speed = 0.4f,
                trail = listOf(rightWrist, NormalizedPoint(rightWrist.x - 0.02f, rightWrist.y + 0.02f)),
            ),
            posture = posture,
            movementSpeed = 0.35f,
            averageConfidence = 0.94f,
            timestampMs = 1000L,
        )
    }
}
