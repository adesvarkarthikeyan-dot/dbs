package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import com.example.fx.DragonFxPainter
import com.example.model.ActiveKiAttack
import com.example.model.ActivePoseEffectState
import com.example.model.EffectConfig
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import com.example.model.TrackedFace
import com.example.model.TransformationSequenceState
import kotlinx.coroutines.isActive

@Composable
fun DragonFxCanvas(
    config: EffectConfig,
    faces: List<TrackedFace>,
    activeAttacks: List<ActiveKiAttack>,
    sequenceState: TransformationSequenceState = TransformationSequenceState(),
    bodyPose: TrackedBodyPose? = null,
    poseSettings: PoseTrackingSettings = PoseTrackingSettings(),
    poseEffectState: ActivePoseEffectState = ActivePoseEffectState(),
    voiceKiCharge: Float = 0f,
    voiceLoudness: Float = 0f,
    modifier: Modifier = Modifier,
) {
    var frameTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (isActive) {
            withFrameMillis {
                frameTimeMs = System.currentTimeMillis()
            }
        }
    }

    Canvas(modifier = modifier) {
        drawIntoCanvas { canvas ->
            DragonFxPainter.renderFrame(
                canvas = canvas.nativeCanvas,
                width = size.width,
                height = size.height,
                nowMs = frameTimeMs,
                config = config,
                faces = faces,
                activeAttacks = activeAttacks,
                sequenceState = sequenceState,
                bodyPose = bodyPose,
                poseSettings = poseSettings,
                poseEffectState = poseEffectState,
                voiceKiCharge = voiceKiCharge,
                voiceLoudness = voiceLoudness,
            )
        }
    }
}
