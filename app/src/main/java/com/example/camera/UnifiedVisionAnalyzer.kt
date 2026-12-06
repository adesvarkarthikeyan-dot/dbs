package com.example.camera

import android.annotation.SuppressLint
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.BodyLandmarkPoint
import com.example.model.BodyLandmarkType
import com.example.model.BodyPosture
import com.example.model.NormalizedPoint
import com.example.model.PosePerformanceQuality
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import com.example.model.TrackedFace
import com.example.model.TrackedHand
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseDetector
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.accurate.AccuratePoseDetectorOptions
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.hypot

class UnifiedVisionAnalyzer(
    private val isFrontCameraProvider: () -> Boolean,
    private val previewAspectProvider: () -> Float,
    private val faceTrackingEnabledProvider: () -> Boolean,
    private val poseSettingsProvider: () -> PoseTrackingSettings,
    private val onFacesDetected: (List<TrackedFace>) -> Unit,
    private val onPoseDetected: (TrackedBodyPose?) -> Unit,
) : ImageAnalysis.Analyzer {

    private val faceDetector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .enableTracking()
            .build()
    )

    private val fastPoseDetector: PoseDetector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
    )

    private val accuratePoseDetector: PoseDetector by lazy {
        PoseDetection.getClient(
            AccuratePoseDetectorOptions.Builder()
                .setDetectorMode(AccuratePoseDetectorOptions.STREAM_MODE)
                .build()
        )
    }

    private val isBusy = AtomicBoolean(false)
    private var lastAnalysisMs = 0L

    // EMA smoothing state
    private val smoothedLandmarks = HashMap<BodyLandmarkType, BodyLandmarkPoint>()
    private val leftHandTrail = ArrayDeque<NormalizedPoint>(12)
    private val rightHandTrail = ArrayDeque<NormalizedPoint>(12)
    private var prevTorsoCenter: NormalizedPoint? = null
    private var prevHipY: Float? = null
    private var prevTimestampMs: Long = 0L

    fun resetSmoothing() {
        smoothedLandmarks.clear()
        leftHandTrail.clear()
        rightHandTrail.clear()
        prevTorsoCenter = null
        prevHipY = null
        prevTimestampMs = 0L
    }

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null || !isBusy.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val nowMs = System.currentTimeMillis()
        val poseSettings = poseSettingsProvider()
        val faceEnabled = faceTrackingEnabledProvider()

        if (!faceEnabled && !poseSettings.enabled) {
            onFacesDetected(emptyList())
            onPoseDetected(null)
            isBusy.set(false)
            imageProxy.close()
            return
        }

        val minInterval = poseSettings.performanceQuality.analysisIntervalMs
        if (minInterval > 0L && nowMs - lastAnalysisMs < minInterval) {
            isBusy.set(false)
            imageProxy.close()
            return
        }
        lastAnalysisMs = nowMs

        val rotation = imageProxy.imageInfo.rotationDegrees
        val uprightW = (if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width).toFloat()
        val uprightH = (if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height).toFloat()
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
        val isFront = isFrontCameraProvider()
        val viewAspect = previewAspectProvider().coerceAtLeast(0.1f)

        val faceTask = if (faceEnabled) {
            faceDetector.process(inputImage)
        } else {
            Tasks.forResult(emptyList<Face>())
        }

        val poseDetector = if (poseSettings.performanceQuality == PosePerformanceQuality.ACCURATE) {
            accuratePoseDetector
        } else {
            fastPoseDetector
        }

        val poseTask = if (poseSettings.enabled) {
            poseDetector.process(inputImage)
        } else {
            Tasks.forResult<Pose?>(null)
        }

        Tasks.whenAllComplete(faceTask, poseTask)
            .addOnCompleteListener {
                try {
                    if (faceEnabled && faceTask.isSuccessful) {
                        val faces = faceTask.result.orEmpty()
                        // Pick primary / largest face first
                        val sortedFaces = faces.sortedByDescending {
                            it.boundingBox.width() * it.boundingBox.height()
                        }
                        onFacesDetected(
                            sortedFaces.map { face ->
                                mapFaceToNormalized(face, uprightW, uprightH, viewAspect, isFront)
                            }
                        )
                    } else if (!faceEnabled) {
                        onFacesDetected(emptyList())
                    }

                    if (poseSettings.enabled && poseTask.isSuccessful) {
                        val pose = poseTask.result
                        val mappedPose = pose?.let {
                            mapPoseToTrackedBody(
                                pose = it,
                                imgW = uprightW,
                                imgH = uprightH,
                                viewAspect = viewAspect,
                                isFront = isFront,
                                settings = poseSettings,
                                timestampMs = nowMs,
                            )
                        }
                        onPoseDetected(mappedPose)
                    } else if (!poseSettings.enabled) {
                        onPoseDetected(null)
                    }
                } finally {
                    isBusy.set(false)
                    imageProxy.close()
                }
            }
    }

    fun close() {
        runCatching { faceDetector.close() }
        runCatching { fastPoseDetector.close() }
        runCatching { accuratePoseDetector.close() }
    }

    private fun mapPoint(
        px: Float,
        py: Float,
        imgW: Float,
        imgH: Float,
        viewAspect: Float,
        isFront: Boolean,
    ): NormalizedPoint {
        val imgAspect = (imgW / imgH).coerceAtLeast(0.1f)
        var nx = px / imgW
        var ny = py / imgH
        if (imgAspect > viewAspect) {
            val scale = imgAspect / viewAspect
            nx = (nx - 0.5f) * scale + 0.5f
        } else {
            val scale = viewAspect / imgAspect
            ny = (ny - 0.5f) * scale + 0.5f
        }
        if (isFront) {
            nx = 1f - nx
        }
        return NormalizedPoint(nx.coerceIn(-0.25f, 1.25f), ny.coerceIn(-0.25f, 1.25f))
    }

    private fun mapFaceToNormalized(
        face: Face,
        imgW: Float,
        imgH: Float,
        viewAspect: Float,
        isFront: Boolean,
    ): TrackedFace {
        val box = face.boundingBox
        val topLeft = mapPoint(box.left.toFloat(), box.top.toFloat(), imgW, imgH, viewAspect, isFront)
        val bottomRight = mapPoint(box.right.toFloat(), box.bottom.toFloat(), imgW, imgH, viewAspect, isFront)

        fun landmark(type: Int): NormalizedPoint? {
            val pos = face.getLandmark(type)?.position ?: return null
            return mapPoint(pos.x, pos.y, imgW, imgH, viewAspect, isFront)
        }

        val rawLeftEye = landmark(FaceLandmark.LEFT_EYE)
        val rawRightEye = landmark(FaceLandmark.RIGHT_EYE)

        return TrackedFace(
            trackingId = face.trackingId ?: 0,
            left = minOf(topLeft.x, bottomRight.x),
            top = minOf(topLeft.y, bottomRight.y),
            right = maxOf(topLeft.x, bottomRight.x),
            bottom = maxOf(topLeft.y, bottomRight.y),
            leftEye = if (isFront) rawRightEye else rawLeftEye,
            rightEye = if (isFront) rawLeftEye else rawRightEye,
            noseBase = landmark(FaceLandmark.NOSE_BASE),
            mouthCenter = landmark(FaceLandmark.MOUTH_BOTTOM),
            headEulerAngleZ = if (isFront) -face.headEulerAngleZ else face.headEulerAngleZ,
        )
    }

    private fun mapPoseToTrackedBody(
        pose: Pose,
        imgW: Float,
        imgH: Float,
        viewAspect: Float,
        isFront: Boolean,
        settings: PoseTrackingSettings,
        timestampMs: Long,
    ): TrackedBodyPose? {
        val allRaw = pose.allPoseLandmarks
        if (allRaw.isEmpty()) return null

        val alpha = (1f - settings.smoothing).coerceIn(0.08f, 0.95f)
        val mapped = HashMap<BodyLandmarkType, BodyLandmarkPoint>(33)

        var minX = 1.5f
        var minY = 1.5f
        var maxX = -0.5f
        var maxY = -0.5f
        var confSum = 0f
        var visibleCount = 0

        for (raw in allRaw) {
            val type = mlKitTypeToBodyType(raw.landmarkType) ?: continue
            val norm = mapPoint(raw.position.x, raw.position.y, imgW, imgH, viewAspect, isFront)
            val conf = raw.inFrameLikelihood

            val prev = smoothedLandmarks[type]
            val smoothed = if (prev != null && conf >= settings.confidenceThreshold * 0.6f) {
                BodyLandmarkPoint(
                    x = prev.x + (norm.x - prev.x) * alpha,
                    y = prev.y + (norm.y - prev.y) * alpha,
                    z = prev.z + ((raw.position3D.z / imgW) - prev.z) * alpha,
                    confidence = prev.confidence + (conf - prev.confidence) * 0.45f,
                )
            } else {
                BodyLandmarkPoint(
                    x = norm.x,
                    y = norm.y,
                    z = raw.position3D.z / imgW,
                    confidence = conf,
                )
            }
            smoothedLandmarks[type] = smoothed
            mapped[type] = smoothed

            if (smoothed.confidence >= settings.confidenceThreshold &&
                smoothed.x in -0.05f..1.05f &&
                smoothed.y in -0.05f..1.05f
            ) {
                visibleCount++
                confSum += smoothed.confidence
                minX = minOf(minX, smoothed.x)
                minY = minOf(minY, smoothed.y)
                maxX = maxOf(maxX, smoothed.x)
                maxY = maxOf(maxY, smoothed.y)
            }
        }

        if (visibleCount < 4) {
            return null
        }

        val avgConf = confSum / visibleCount
        val dtSec = if (prevTimestampMs > 0L) ((timestampMs - prevTimestampMs) / 1000f).coerceAtLeast(0.016f) else 0.033f

        val leftShoulder = mapped[BodyLandmarkType.LEFT_SHOULDER]
        val rightShoulder = mapped[BodyLandmarkType.RIGHT_SHOULDER]
        val leftHip = mapped[BodyLandmarkType.LEFT_HIP]
        val rightHip = mapped[BodyLandmarkType.RIGHT_HIP]

        val torsoPoints = listOfNotNull(leftShoulder, rightShoulder, leftHip, rightHip)
            .filter { it.confidence >= settings.confidenceThreshold * 0.7f }
        val torsoCenter = if (torsoPoints.isNotEmpty()) {
            NormalizedPoint(
                x = torsoPoints.map { it.x }.average().toFloat(),
                y = torsoPoints.map { it.y }.average().toFloat(),
            )
        } else {
            NormalizedPoint((minX + maxX) * 0.5f, (minY + maxY) * 0.5f)
        }

        val bodySpeed = prevTorsoCenter?.let { prev ->
            hypot(torsoCenter.x - prev.x, torsoCenter.y - prev.y) / dtSec
        } ?: 0f

        val hipY = listOfNotNull(leftHip, rightHip)
            .filter { it.confidence >= settings.confidenceThreshold * 0.7f }
            .takeIf { it.isNotEmpty() }
            ?.map { it.y }
            ?.average()
            ?.toFloat()
        val hipVelY = if (hipY != null && prevHipY != null) (hipY - prevHipY!!) / dtSec else 0f

        prevTorsoCenter = torsoCenter
        prevHipY = hipY
        prevTimestampMs = timestampMs

        val posture = classifyPosture(mapped, settings.confidenceThreshold, hipVelY)

        val leftHand = buildTrackedHand(
            mapped = mapped,
            isLeft = true,
            minConf = settings.confidenceThreshold * 0.75f,
            dtSec = dtSec,
            trailBuffer = leftHandTrail,
        )
        val rightHand = buildTrackedHand(
            mapped = mapped,
            isLeft = false,
            minConf = settings.confidenceThreshold * 0.75f,
            dtSec = dtSec,
            trailBuffer = rightHandTrail,
        )

        return TrackedBodyPose(
            landmarks = mapped,
            boundingLeft = minX.coerceIn(0f, 1f),
            boundingTop = minY.coerceIn(0f, 1f),
            boundingRight = maxX.coerceIn(0f, 1f),
            boundingBottom = maxY.coerceIn(0f, 1f),
            leftHand = leftHand,
            rightHand = rightHand,
            posture = posture,
            movementSpeed = bodySpeed.coerceIn(0f, 5f),
            averageConfidence = avgConf,
            timestampMs = timestampMs,
        )
    }

    private fun buildTrackedHand(
        mapped: Map<BodyLandmarkType, BodyLandmarkPoint>,
        isLeft: Boolean,
        minConf: Float,
        dtSec: Float,
        trailBuffer: ArrayDeque<NormalizedPoint>,
    ): TrackedHand? {
        val wrist = mapped[if (isLeft) BodyLandmarkType.LEFT_WRIST else BodyLandmarkType.RIGHT_WRIST]
            ?.takeIf { it.confidence >= minConf } ?: return null
        val index = mapped[if (isLeft) BodyLandmarkType.LEFT_INDEX else BodyLandmarkType.RIGHT_INDEX]
            ?.takeIf { it.confidence >= minConf * 0.8f }
        val pinky = mapped[if (isLeft) BodyLandmarkType.LEFT_PINKY else BodyLandmarkType.RIGHT_PINKY]
            ?.takeIf { it.confidence >= minConf * 0.8f }
        val thumb = mapped[if (isLeft) BodyLandmarkType.LEFT_THUMB else BodyLandmarkType.RIGHT_THUMB]
            ?.takeIf { it.confidence >= minConf * 0.8f }

        val palmPoints = listOfNotNull(wrist, index, pinky)
        val palm = NormalizedPoint(
            x = palmPoints.map { it.x }.average().toFloat(),
            y = palmPoints.map { it.y }.average().toFloat(),
        )

        val prevPalm = trailBuffer.lastOrNull()
        val speed = if (prevPalm != null) hypot(palm.x - prevPalm.x, palm.y - prevPalm.y) / dtSec else 0f

        if (trailBuffer.size >= 10) trailBuffer.removeFirst()
        trailBuffer.addLast(palm)

        return TrackedHand(
            palmCenter = palm,
            wrist = wrist.toNormalizedPoint(),
            indexTip = index?.toNormalizedPoint(),
            pinkyTip = pinky?.toNormalizedPoint(),
            thumbTip = thumb?.toNormalizedPoint(),
            confidence = wrist.confidence,
            speed = speed.coerceIn(0f, 6f),
            trail = trailBuffer.toList(),
        )
    }

    private fun classifyPosture(
        mapped: Map<BodyLandmarkType, BodyLandmarkPoint>,
        threshold: Float,
        hipVelY: Float,
    ): BodyPosture {
        val lShoulder = mapped[BodyLandmarkType.LEFT_SHOULDER]?.takeIf { it.confidence >= threshold }
        val rShoulder = mapped[BodyLandmarkType.RIGHT_SHOULDER]?.takeIf { it.confidence >= threshold }
        val lHip = mapped[BodyLandmarkType.LEFT_HIP]?.takeIf { it.confidence >= threshold }
        val rHip = mapped[BodyLandmarkType.RIGHT_HIP]?.takeIf { it.confidence >= threshold }
        val lKnee = mapped[BodyLandmarkType.LEFT_KNEE]?.takeIf { it.confidence >= threshold }
        val rKnee = mapped[BodyLandmarkType.RIGHT_KNEE]?.takeIf { it.confidence >= threshold }
        val lAnkle = mapped[BodyLandmarkType.LEFT_ANKLE]?.takeIf { it.confidence >= threshold }
        val rAnkle = mapped[BodyLandmarkType.RIGHT_ANKLE]?.takeIf { it.confidence >= threshold }

        val shoulderY = listOfNotNull(lShoulder, rShoulder).takeIf { it.isNotEmpty() }?.map { it.y }?.average()?.toFloat()
        val hipY = listOfNotNull(lHip, rHip).takeIf { it.isNotEmpty() }?.map { it.y }?.average()?.toFloat()
        val kneeY = listOfNotNull(lKnee, rKnee).takeIf { it.isNotEmpty() }?.map { it.y }?.average()?.toFloat()
        val ankleY = listOfNotNull(lAnkle, rAnkle).takeIf { it.isNotEmpty() }?.map { it.y }?.average()?.toFloat()

        if (shoulderY == null && hipY == null) return BodyPosture.OUT_OF_FRAME
        if (hipY == null || kneeY == null) return BodyPosture.UPPER_BODY_ONLY

        // Jumping: rapid upward motion (negative Y velocity)
        if (hipVelY < -0.58f) {
            return BodyPosture.JUMPING
        }

        val torsoH = abs(hipY - (shoulderY ?: (hipY - 0.2f))).coerceAtLeast(0.08f)
        val thighDrop = (kneeY - hipY)
        val shinDrop = if (ankleY != null) (ankleY - kneeY) else torsoH * 0.8f

        // Crouching or sitting: knee is close to hip height (bent legs)
        return when {
            thighDrop < torsoH * 0.45f && shinDrop > torsoH * 0.4f -> BodyPosture.SITTING
            thighDrop < torsoH * 0.62f -> BodyPosture.CROUCHING
            else -> BodyPosture.STANDING
        }
    }

    private fun mlKitTypeToBodyType(type: Int): BodyLandmarkType? = when (type) {
        PoseLandmark.NOSE -> BodyLandmarkType.NOSE
        PoseLandmark.LEFT_EYE_INNER -> BodyLandmarkType.LEFT_EYE_INNER
        PoseLandmark.LEFT_EYE -> BodyLandmarkType.LEFT_EYE
        PoseLandmark.LEFT_EYE_OUTER -> BodyLandmarkType.LEFT_EYE_OUTER
        PoseLandmark.RIGHT_EYE_INNER -> BodyLandmarkType.RIGHT_EYE_INNER
        PoseLandmark.RIGHT_EYE -> BodyLandmarkType.RIGHT_EYE
        PoseLandmark.RIGHT_EYE_OUTER -> BodyLandmarkType.RIGHT_EYE_OUTER
        PoseLandmark.LEFT_EAR -> BodyLandmarkType.LEFT_EAR
        PoseLandmark.RIGHT_EAR -> BodyLandmarkType.RIGHT_EAR
        PoseLandmark.LEFT_MOUTH -> BodyLandmarkType.LEFT_MOUTH
        PoseLandmark.RIGHT_MOUTH -> BodyLandmarkType.RIGHT_MOUTH
        PoseLandmark.LEFT_SHOULDER -> BodyLandmarkType.LEFT_SHOULDER
        PoseLandmark.RIGHT_SHOULDER -> BodyLandmarkType.RIGHT_SHOULDER
        PoseLandmark.LEFT_ELBOW -> BodyLandmarkType.LEFT_ELBOW
        PoseLandmark.RIGHT_ELBOW -> BodyLandmarkType.RIGHT_ELBOW
        PoseLandmark.LEFT_WRIST -> BodyLandmarkType.LEFT_WRIST
        PoseLandmark.RIGHT_WRIST -> BodyLandmarkType.RIGHT_WRIST
        PoseLandmark.LEFT_PINKY -> BodyLandmarkType.LEFT_PINKY
        PoseLandmark.RIGHT_PINKY -> BodyLandmarkType.RIGHT_PINKY
        PoseLandmark.LEFT_INDEX -> BodyLandmarkType.LEFT_INDEX
        PoseLandmark.RIGHT_INDEX -> BodyLandmarkType.RIGHT_INDEX
        PoseLandmark.LEFT_THUMB -> BodyLandmarkType.LEFT_THUMB
        PoseLandmark.RIGHT_THUMB -> BodyLandmarkType.RIGHT_THUMB
        PoseLandmark.LEFT_HIP -> BodyLandmarkType.LEFT_HIP
        PoseLandmark.RIGHT_HIP -> BodyLandmarkType.RIGHT_HIP
        PoseLandmark.LEFT_KNEE -> BodyLandmarkType.LEFT_KNEE
        PoseLandmark.RIGHT_KNEE -> BodyLandmarkType.RIGHT_KNEE
        PoseLandmark.LEFT_ANKLE -> BodyLandmarkType.LEFT_ANKLE
        PoseLandmark.RIGHT_ANKLE -> BodyLandmarkType.RIGHT_ANKLE
        PoseLandmark.LEFT_HEEL -> BodyLandmarkType.LEFT_HEEL
        PoseLandmark.RIGHT_HEEL -> BodyLandmarkType.RIGHT_HEEL
        PoseLandmark.LEFT_FOOT_INDEX -> BodyLandmarkType.LEFT_FOOT_INDEX
        PoseLandmark.RIGHT_FOOT_INDEX -> BodyLandmarkType.RIGHT_FOOT_INDEX
        else -> null
    }
}
