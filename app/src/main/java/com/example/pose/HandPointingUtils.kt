package com.example.pose

import com.example.model.BodyLandmarkType
import com.example.model.NormalizedPoint
import com.example.model.TrackedBodyPose
import com.example.model.TrackedHand
import kotlin.math.hypot

data class HandAimVector(
    val origin: NormalizedPoint,
    val target: NormalizedPoint,
    val directionX: Float,
    val directionY: Float,
)

object HandPointingUtils {

    /**
     * Resolves the origin (between/at tracked hands) and the 2D screen-space pointing direction
     * where the user's hands/forearms are aimed.
     */
    fun resolveHandsAim(
        pose: TrackedBodyPose?,
        minConfidence: Float = 0.45f,
    ): HandAimVector? {
        if (pose == null) return null
        val leftHand = pose.leftHand
        val rightHand = pose.rightHand
        if (leftHand == null && rightHand == null) return null

        val origin = when {
            leftHand != null && rightHand != null -> NormalizedPoint(
                x = (leftHand.palmCenter.x + rightHand.palmCenter.x) * 0.5f,
                y = (leftHand.palmCenter.y + rightHand.palmCenter.y) * 0.5f,
            )
            leftHand != null -> leftHand.palmCenter
            else -> rightHand!!.palmCenter
        }

        var sumX = 0f
        var sumY = 0f

        fun accumulateSide(hand: TrackedHand?, elbowType: BodyLandmarkType) {
            if (hand == null) return
            val wrist = hand.wrist

            // 1. Hand / finger orientation (wrist -> average finger tips)
            val tips = listOfNotNull(hand.indexTip, hand.pinkyTip)
            if (tips.isNotEmpty()) {
                val fx = tips.map { it.x }.average().toFloat() - wrist.x
                val fy = tips.map { it.y }.average().toFloat() - wrist.y
                val fLen = hypot(fx, fy)
                if (fLen > 0.012f) {
                    sumX += (fx / fLen) * 0.62f
                    sumY += (fy / fLen) * 0.62f
                }
            }

            // 2. Forearm thrust axis (elbow -> wrist)
            val elbow = pose.landmark(elbowType, minConfidence * 0.65f)
            if (elbow != null) {
                val ax = wrist.x - elbow.x
                val ay = wrist.y - elbow.y
                val aLen = hypot(ax, ay)
                if (aLen > 0.018f) {
                    sumX += (ax / aLen) * 0.48f
                    sumY += (ay / aLen) * 0.48f
                }
            }
        }

        accumulateSide(leftHand, BodyLandmarkType.LEFT_ELBOW)
        accumulateSide(rightHand, BodyLandmarkType.RIGHT_ELBOW)

        // Fallback to torso-to-hands vector if fingers & elbows yield near-zero 2D projection
        if (hypot(sumX, sumY) < 0.08f) {
            val lShoulder = pose.landmark(BodyLandmarkType.LEFT_SHOULDER, minConfidence * 0.55f)
            val rShoulder = pose.landmark(BodyLandmarkType.RIGHT_SHOULDER, minConfidence * 0.55f)
            if (lShoulder != null || rShoulder != null) {
                val sx = listOfNotNull(lShoulder?.x, rShoulder?.x).average().toFloat()
                val sy = listOfNotNull(lShoulder?.y, rShoulder?.y).average().toFloat()
                val tx = origin.x - sx
                val ty = origin.y - sy
                val tLen = hypot(tx, ty)
                if (tLen > 0.04f) {
                    sumX = tx / tLen
                    sumY = ty / tLen
                }
            }
        }

        val mag = hypot(sumX, sumY)
        val dx: Float
        val dy: Float
        if (mag > 0.02f) {
            dx = sumX / mag
            dy = sumY / mag
        } else {
            dx = 0f
            dy = -1f
        }

        val target = NormalizedPoint(
            x = origin.x + dx * 0.55f,
            y = origin.y + dy * 0.55f,
        )

        return HandAimVector(
            origin = origin,
            target = target,
            directionX = dx,
            directionY = dy,
        )
    }
}
