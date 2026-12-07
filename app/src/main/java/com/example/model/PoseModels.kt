package com.example.model

enum class BodyLandmarkType {
    NOSE,
    LEFT_EYE_INNER,
    LEFT_EYE,
    LEFT_EYE_OUTER,
    RIGHT_EYE_INNER,
    RIGHT_EYE,
    RIGHT_EYE_OUTER,
    LEFT_EAR,
    RIGHT_EAR,
    LEFT_MOUTH,
    RIGHT_MOUTH,
    LEFT_SHOULDER,
    RIGHT_SHOULDER,
    LEFT_ELBOW,
    RIGHT_ELBOW,
    LEFT_WRIST,
    RIGHT_WRIST,
    LEFT_PINKY,
    RIGHT_PINKY,
    LEFT_INDEX,
    RIGHT_INDEX,
    LEFT_THUMB,
    RIGHT_THUMB,
    LEFT_HIP,
    RIGHT_HIP,
    LEFT_KNEE,
    RIGHT_KNEE,
    LEFT_ANKLE,
    RIGHT_ANKLE,
    LEFT_HEEL,
    RIGHT_HEEL,
    LEFT_FOOT_INDEX,
    RIGHT_FOOT_INDEX,
}

data class BodyLandmarkPoint(
    val x: Float,
    val y: Float,
    val z: Float = 0f,
    val confidence: Float = 1f,
) {
    fun toNormalizedPoint(): NormalizedPoint = NormalizedPoint(x, y)
}

enum class BodyPosture(val label: String) {
    OUT_OF_FRAME("Out of Frame"),
    UPPER_BODY_ONLY("Upper Body"),
    STANDING("Standing"),
    CROUCHING("Crouching"),
    SITTING("Sitting"),
    JUMPING("Jumping"),
}

data class TrackedHand(
    val palmCenter: NormalizedPoint,
    val wrist: NormalizedPoint,
    val indexTip: NormalizedPoint?,
    val pinkyTip: NormalizedPoint?,
    val thumbTip: NormalizedPoint?,
    val confidence: Float,
    val speed: Float = 0f,
    val trail: List<NormalizedPoint> = emptyList(),
)

data class TrackedBodyPose(
    val landmarks: Map<BodyLandmarkType, BodyLandmarkPoint>,
    val boundingLeft: Float,
    val boundingTop: Float,
    val boundingRight: Float,
    val boundingBottom: Float,
    val leftHand: TrackedHand?,
    val rightHand: TrackedHand?,
    val posture: BodyPosture,
    val movementSpeed: Float,
    val averageConfidence: Float,
    val timestampMs: Long,
) {
    val centerX: Float get() = (boundingLeft + boundingRight) * 0.5f
    val centerY: Float get() = (boundingTop + boundingBottom) * 0.5f
    val width: Float get() = (boundingRight - boundingLeft).coerceAtLeast(0.08f)
    val height: Float get() = (boundingBottom - boundingTop).coerceAtLeast(0.12f)

    fun landmark(type: BodyLandmarkType, minConfidence: Float = 0.4f): BodyLandmarkPoint? {
        return landmarks[type]?.takeIf { it.confidence >= minConfidence }
    }
}

enum class PosePerformanceQuality(val label: String, val analysisIntervalMs: Long) {
    FAST("Fast (Stream)", 0L),
    BALANCED("Balanced", 16L),
    ACCURATE("Accurate (High Precision)", 24L),
}

enum class PoseGestureAction(
    val id: String,
    val displayName: String,
) {
    NONE("none", "Disabled"),
    KAMEHAMEHA("kamehameha", "Kamehameha"),
    FINAL_FLASH("final_flash", "Final Flash"),
    SPIRIT_BOMB("spirit_bomb", "Spirit Bomb"),
    GALICK_GUN("galick_gun", "Galick Gun"),
    BIG_BANG_ATTACK("big_bang", "Big Bang Attack"),
    DESTRUCTO_DISC("destructo_disc", "Destructo Disc"),
    POWER_CHARGING("power_charging", "Power Charging Aura"),
    TRANSFORM_BURST("transform_burst", "Super Saiyan Burst"),
}

enum class DetectedPosePattern(val displayName: String) {
    NONE("None"),
    HANDS_TOGETHER("Kamehameha Charge"),
    ARMS_EXTENDED("Final Flash Stance"),
    HANDS_RAISED("Spirit Bomb Raise"),
    DIAGONAL_ARMS("Galick Gun Stance"),
    CROUCHING_CHARGE("Power Charging"),
    JUMPING_BURST("Transformation Jump"),
}

data class PoseTrackingSettings(
    val enabled: Boolean = true,
    val showSkeleton: Boolean = false,
    val showHandEffects: Boolean = true,
    val bodyFollowingAura: Boolean = true,
    val sensitivity: Float = 1.0f,
    val confidenceThreshold: Float = 0.50f,
    val attachmentStrength: Float = 0.90f,
    val smoothing: Float = 0.65f,
    val gestureCooldownMs: Long = 2200L,
    val chargingHoldDurationMs: Long = 10_000L,
    val performanceQuality: PosePerformanceQuality = PosePerformanceQuality.BALANCED,
    val gesturesEnabled: Boolean = true,
    val handsTogetherAction: PoseGestureAction = PoseGestureAction.KAMEHAMEHA,
    val armsExtendedAction: PoseGestureAction = PoseGestureAction.FINAL_FLASH,
    val handsRaisedAction: PoseGestureAction = PoseGestureAction.SPIRIT_BOMB,
    val diagonalArmsAction: PoseGestureAction = PoseGestureAction.GALICK_GUN,
    val crouchingAction: PoseGestureAction = PoseGestureAction.TRANSFORM_BURST,
    val jumpingAction: PoseGestureAction = PoseGestureAction.TRANSFORM_BURST,
)

data class ActivePoseEffectState(
    val activePattern: DetectedPosePattern = DetectedPosePattern.NONE,
    val chargeAnchor: NormalizedPoint? = null,
    val chargeProgress: Float = 0f,
    val isPowerCharging: Boolean = false,
    val lastTriggeredLabel: String? = null,
)
