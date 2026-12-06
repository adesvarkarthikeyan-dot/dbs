package com.example.fx

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.model.BodyLandmarkType
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import kotlin.math.min

object BodySkeletonRenderer {

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val jointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00FF85.toInt()
        textSize = 28f
        isFakeBoldText = true
    }

    private val torsoEdges = listOf(
        BodyLandmarkType.LEFT_SHOULDER to BodyLandmarkType.RIGHT_SHOULDER,
        BodyLandmarkType.LEFT_SHOULDER to BodyLandmarkType.LEFT_HIP,
        BodyLandmarkType.RIGHT_SHOULDER to BodyLandmarkType.RIGHT_HIP,
        BodyLandmarkType.LEFT_HIP to BodyLandmarkType.RIGHT_HIP,
    )

    private val armEdges = listOf(
        BodyLandmarkType.LEFT_SHOULDER to BodyLandmarkType.LEFT_ELBOW,
        BodyLandmarkType.LEFT_ELBOW to BodyLandmarkType.LEFT_WRIST,
        BodyLandmarkType.LEFT_WRIST to BodyLandmarkType.LEFT_INDEX,
        BodyLandmarkType.LEFT_WRIST to BodyLandmarkType.LEFT_PINKY,
        BodyLandmarkType.LEFT_WRIST to BodyLandmarkType.LEFT_THUMB,
        BodyLandmarkType.RIGHT_SHOULDER to BodyLandmarkType.RIGHT_ELBOW,
        BodyLandmarkType.RIGHT_ELBOW to BodyLandmarkType.RIGHT_WRIST,
        BodyLandmarkType.RIGHT_WRIST to BodyLandmarkType.RIGHT_INDEX,
        BodyLandmarkType.RIGHT_WRIST to BodyLandmarkType.RIGHT_PINKY,
        BodyLandmarkType.RIGHT_WRIST to BodyLandmarkType.RIGHT_THUMB,
    )

    private val legEdges = listOf(
        BodyLandmarkType.LEFT_HIP to BodyLandmarkType.LEFT_KNEE,
        BodyLandmarkType.LEFT_KNEE to BodyLandmarkType.LEFT_ANKLE,
        BodyLandmarkType.LEFT_ANKLE to BodyLandmarkType.LEFT_HEEL,
        BodyLandmarkType.LEFT_ANKLE to BodyLandmarkType.LEFT_FOOT_INDEX,
        BodyLandmarkType.RIGHT_HIP to BodyLandmarkType.RIGHT_KNEE,
        BodyLandmarkType.RIGHT_KNEE to BodyLandmarkType.RIGHT_ANKLE,
        BodyLandmarkType.RIGHT_ANKLE to BodyLandmarkType.RIGHT_HEEL,
        BodyLandmarkType.RIGHT_ANKLE to BodyLandmarkType.RIGHT_FOOT_INDEX,
    )

    private val headEdges = listOf(
        BodyLandmarkType.LEFT_EAR to BodyLandmarkType.LEFT_EYE,
        BodyLandmarkType.LEFT_EYE to BodyLandmarkType.NOSE,
        BodyLandmarkType.NOSE to BodyLandmarkType.RIGHT_EYE,
        BodyLandmarkType.RIGHT_EYE to BodyLandmarkType.RIGHT_EAR,
        BodyLandmarkType.LEFT_MOUTH to BodyLandmarkType.RIGHT_MOUTH,
    )

    fun drawSkeleton(
        canvas: Canvas,
        width: Float,
        height: Float,
        pose: TrackedBodyPose,
        settings: PoseTrackingSettings,
        accentColor: Int,
    ) {
        if (!settings.showSkeleton) return
        val threshold = settings.confidenceThreshold
        val unit = (min(width, height) / 720f).coerceAtLeast(0.75f)

        // 1. Body Bounding Region (Scouter corner brackets)
        val bl = pose.boundingLeft * width
        val bt = pose.boundingTop * height
        val br = pose.boundingRight * width
        val bb = pose.boundingBottom * height
        val bracket = min(br - bl, bb - bt).coerceAtLeast(36f) * 0.18f

        linePaint.color = AuraAndParticlesRenderer.withAlpha(0xFF00FF85.toInt(), 0.72f)
        linePaint.strokeWidth = 2.6f * unit
        // Top-left
        canvas.drawLine(bl, bt, bl + bracket, bt, linePaint)
        canvas.drawLine(bl, bt, bl, bt + bracket, linePaint)
        // Top-right
        canvas.drawLine(br, bt, br - bracket, bt, linePaint)
        canvas.drawLine(br, bt, br, bt + bracket, linePaint)
        // Bottom-left
        canvas.drawLine(bl, bb, bl + bracket, bb, linePaint)
        canvas.drawLine(bl, bb, bl, bb - bracket, linePaint)
        // Bottom-right
        canvas.drawLine(br, bb, br - bracket, bb, linePaint)
        canvas.drawLine(br, bb, br, bb - bracket, linePaint)

        textPaint.textSize = 22f * unit
        val label = "${pose.posture.label.uppercase()} • ${(pose.averageConfidence * 100).toInt()}%"
        canvas.drawText(label, bl + 8f * unit, (bt - 10f * unit).coerceAtLeast(28f * unit), textPaint)

        // 2. Connecting Skeleton Lines
        drawEdgeGroup(canvas, width, height, pose, torsoEdges, threshold, 0xFF00E5FF.toInt(), 4.2f * unit)
        drawEdgeGroup(canvas, width, height, pose, armEdges, threshold, 0xFFFFD600.toInt(), 3.8f * unit)
        drawEdgeGroup(canvas, width, height, pose, legEdges, threshold, accentColor, 4.0f * unit)
        drawEdgeGroup(canvas, width, height, pose, headEdges, threshold * 0.8f, 0xFFE2E8F0.toInt(), 2.6f * unit)

        // 3. Joint Points
        pose.landmarks.forEach { (type, pt) ->
            if (pt.confidence < threshold * 0.75f) return@forEach
            val px = pt.x * width
            val py = pt.y * height
            val isHand = type == BodyLandmarkType.LEFT_WRIST || type == BodyLandmarkType.RIGHT_WRIST ||
                type == BodyLandmarkType.LEFT_INDEX || type == BodyLandmarkType.RIGHT_INDEX
            val radius = (if (isHand) 7.5f else 5.5f) * unit
            jointPaint.color = if (isHand) 0xFFFFD600.toInt() else 0xFF00E5FF.toInt()
            canvas.drawCircle(px, py, radius, jointPaint)
            jointPaint.color = Color.WHITE
            canvas.drawCircle(px, py, radius * 0.45f, jointPaint)
        }
    }

    private fun drawEdgeGroup(
        canvas: Canvas,
        width: Float,
        height: Float,
        pose: TrackedBodyPose,
        edges: List<Pair<BodyLandmarkType, BodyLandmarkType>>,
        threshold: Float,
        color: Int,
        strokeWidth: Float,
    ) {
        linePaint.strokeWidth = strokeWidth
        edges.forEach { (aType, bType) ->
            val a = pose.landmark(aType, threshold * 0.7f) ?: return@forEach
            val b = pose.landmark(bType, threshold * 0.7f) ?: return@forEach
            val avgConf = (a.confidence + b.confidence) * 0.5f
            linePaint.color = AuraAndParticlesRenderer.withAlpha(color, avgConf.coerceIn(0.35f, 0.92f))
            canvas.drawLine(a.x * width, a.y * height, b.x * width, b.y * height, linePaint)
        }
    }
}
