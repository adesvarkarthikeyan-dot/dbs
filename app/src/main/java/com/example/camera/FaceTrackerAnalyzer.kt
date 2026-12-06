package com.example.camera

import android.annotation.SuppressLint
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.example.model.NormalizedPoint
import com.example.model.TrackedFace
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.face.FaceLandmark
import java.util.concurrent.atomic.AtomicBoolean

class FaceTrackerAnalyzer(
    private val isFrontCameraProvider: () -> Boolean,
    private val previewAspectProvider: () -> Float,
    private val onFacesDetected: (List<TrackedFace>) -> Unit,
) : ImageAnalysis.Analyzer {

    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)
            .enableTracking()
            .build()
    )

    private val isBusy = AtomicBoolean(false)

    @SuppressLint("UnsafeOptInUsageError")
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null || !isBusy.compareAndSet(false, true)) {
            imageProxy.close()
            return
        }

        val rotation = imageProxy.imageInfo.rotationDegrees
        val uprightW = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
        val uprightH = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
        val inputImage = InputImage.fromMediaImage(mediaImage, rotation)
        val isFront = isFrontCameraProvider()
        val viewAspect = previewAspectProvider().coerceAtLeast(0.1f)

        detector.process(inputImage)
            .addOnSuccessListener { faces ->
                val mapped = faces.map { face ->
                    mapFaceToNormalized(face, uprightW.toFloat(), uprightH.toFloat(), viewAspect, isFront)
                }
                onFacesDetected(mapped)
            }
            .addOnFailureListener {
                onFacesDetected(emptyList())
            }
            .addOnCompleteListener {
                isBusy.set(false)
                imageProxy.close()
            }
    }

    fun close() {
        runCatching { detector.close() }
    }

    private fun mapFaceToNormalized(
        face: Face,
        imgW: Float,
        imgH: Float,
        viewAspect: Float,
        isFront: Boolean,
    ): TrackedFace {
        val imgAspect = (imgW / imgH).coerceAtLeast(0.1f)

        // Match PreviewView ScaleType.FILL_CENTER cropping
        fun mapPoint(px: Float, py: Float): NormalizedPoint {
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
            return NormalizedPoint(nx.coerceIn(-0.2f, 1.2f), ny.coerceIn(-0.2f, 1.2f))
        }

        val box = face.boundingBox
        val topLeft = mapPoint(box.left.toFloat(), box.top.toFloat())
        val bottomRight = mapPoint(box.right.toFloat(), box.bottom.toFloat())

        val leftBound = minOf(topLeft.x, bottomRight.x)
        val rightBound = maxOf(topLeft.x, bottomRight.x)
        val topBound = minOf(topLeft.y, bottomRight.y)
        val bottomBound = maxOf(topLeft.y, bottomRight.y)

        fun landmark(type: Int): NormalizedPoint? {
            val pos = face.getLandmark(type)?.position ?: return null
            return mapPoint(pos.x, pos.y)
        }

        val rawLeftEye = landmark(FaceLandmark.LEFT_EYE)
        val rawRightEye = landmark(FaceLandmark.RIGHT_EYE)

        return TrackedFace(
            trackingId = face.trackingId ?: 0,
            left = leftBound,
            top = topBound,
            right = rightBound,
            bottom = bottomBound,
            leftEye = if (isFront) rawRightEye else rawLeftEye,
            rightEye = if (isFront) rawLeftEye else rawRightEye,
            noseBase = landmark(FaceLandmark.NOSE_BASE),
            mouthCenter = landmark(FaceLandmark.MOUTH_BOTTOM),
            headEulerAngleZ = if (isFront) -face.headEulerAngleZ else face.headEulerAngleZ,
        )
    }
}
