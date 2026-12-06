package com.example.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import androidx.camera.core.ImageProxy
import com.example.fx.DragonFxPainter
import com.example.model.ActiveKiAttack
import com.example.model.ActivePoseEffectState
import com.example.model.EffectConfig
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import com.example.model.TrackedFace
import com.example.model.TransformationSequenceState

object CameraPhotoCompositor {

    fun decodeAndComposite(
        imageProxy: ImageProxy,
        isFrontCamera: Boolean,
        config: EffectConfig,
        faces: List<TrackedFace>,
        activeAttacks: List<ActiveKiAttack>,
        sequenceState: TransformationSequenceState,
        bodyPose: TrackedBodyPose? = null,
        poseSettings: PoseTrackingSettings = PoseTrackingSettings(),
        poseEffectState: ActivePoseEffectState = ActivePoseEffectState(),
        nowMs: Long,
    ): Bitmap? {
        val buffer = imageProxy.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)

        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val rotation = imageProxy.imageInfo.rotationDegrees.toFloat()

        val matrix = Matrix().apply {
            if (rotation != 0f) postRotate(rotation)
            if (isFrontCamera) postScale(-1f, 1f)
        }

        val oriented = Bitmap.createBitmap(
            decoded,
            0,
            0,
            decoded.width,
            decoded.height,
            matrix,
            true,
        )
        if (oriented != decoded) {
            decoded.recycle()
        }

        val mutable = if (oriented.isMutable && oriented.config == Bitmap.Config.ARGB_8888) {
            oriented
        } else {
            oriented.copy(Bitmap.Config.ARGB_8888, true).also { oriented.recycle() }
        }

        val canvas = Canvas(mutable)
        DragonFxPainter.renderFrame(
            canvas = canvas,
            width = mutable.width.toFloat(),
            height = mutable.height.toFloat(),
            nowMs = nowMs,
            config = config,
            faces = faces,
            activeAttacks = activeAttacks,
            sequenceState = sequenceState,
            bodyPose = bodyPose,
            poseSettings = poseSettings,
            poseEffectState = poseEffectState,
        )
        return mutable
    }
}
