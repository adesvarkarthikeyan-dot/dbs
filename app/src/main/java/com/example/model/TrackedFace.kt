package com.example.model

data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

data class TrackedFace(
    val trackingId: Int,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val leftEye: NormalizedPoint?,
    val rightEye: NormalizedPoint?,
    val noseBase: NormalizedPoint?,
    val mouthCenter: NormalizedPoint?,
    val headEulerAngleZ: Float = 0f,
) {
    val centerX: Float get() = (left + right) * 0.5f
    val centerY: Float get() = (top + bottom) * 0.5f
    val width: Float get() = (right - left).coerceAtLeast(0.05f)
    val height: Float get() = (bottom - top).coerceAtLeast(0.05f)
}
