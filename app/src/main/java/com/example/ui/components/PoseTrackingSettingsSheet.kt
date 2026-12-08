package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.PoseGestureAction
import com.example.model.PosePerformanceQuality
import com.example.model.PoseTrackingSettings
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepVoid
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.GodCyan
import com.example.ui.theme.KiGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SaiyanOrange

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PoseTrackingSettingsSheet(
    settings: PoseTrackingSettings,
    voiceTransformEnabled: Boolean = true,
    voiceSensitivity: Float = 1.0f,
    onToggleVoiceTransform: (() -> Unit)? = null,
    onVoiceSensitivityChange: ((Float) -> Unit)? = null,
    onUpdate: ((PoseTrackingSettings) -> PoseTrackingSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = Color.White,
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("KI & TRACKING SETTINGS", style = MaterialTheme.typography.titleLarge, color = KiGold)
                        Text(
                            "Voice Shout Ki Detection, Pose & Gestures",
                            style = MaterialTheme.typography.labelSmall,
                            color = GodCyan,
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Settings", tint = Color.White)
                    }
                }
            }

            if (onToggleVoiceTransform != null && onVoiceSensitivityChange != null) {
                item {
                    SettingsGroupCard(title = "Voice Ki Transformation") {
                        PoseToggle(
                            label = "Shout / Loud Voice to Transform",
                            checked = voiceTransformEnabled,
                            tag = "voice_ki_enable_toggle",
                        ) { _ -> onToggleVoiceTransform() }

                        PoseSlider(
                            label = "Microphone Shout Sensitivity",
                            value = voiceSensitivity,
                            range = 0.4f..1.8f,
                            valueLabel = "${(voiceSensitivity * 100).toInt()}%",
                        ) { v -> onVoiceSensitivityChange(v) }
                    }
                }
            }

            // Core Toggles
            item {
                SettingsGroupCard(title = "Tracking Engine") {
                    PoseToggle("Enable Full-Body Pose Tracking", settings.enabled, "pose_enable_toggle") { v ->
                        onUpdate { it.copy(enabled = v) }
                    }
                    PoseToggle("Show Body Skeleton Overlay", settings.showSkeleton, "pose_skeleton_toggle") { v ->
                        onUpdate { it.copy(showSkeleton = v) }
                    }
                    PoseToggle("Body-Following Outline Aura", settings.bodyFollowingAura, "pose_aura_toggle") { v ->
                        onUpdate { it.copy(bodyFollowingAura = v) }
                    }
                    PoseToggle("Hand & Finger Ki Effects", settings.showHandEffects, "pose_hand_toggle") { v ->
                        onUpdate { it.copy(showHandEffects = v) }
                    }
                    PoseToggle("Anime Pose Gesture Controls", settings.gesturesEnabled, "pose_gesture_toggle") { v ->
                        onUpdate { it.copy(gesturesEnabled = v) }
                    }
                }
            }

            // Sliders
            item {
                SettingsGroupCard(title = "Precision & Smoothing") {
                    PoseSlider(
                        label = "Tracking Sensitivity",
                        value = settings.sensitivity,
                        range = 0.4f..1.5f,
                        valueLabel = "${(settings.sensitivity * 100).toInt()}%",
                    ) { v -> onUpdate { it.copy(sensitivity = v) } }

                    PoseSlider(
                        label = "Landmark Confidence Threshold",
                        value = settings.confidenceThreshold,
                        range = 0.25f..0.85f,
                        valueLabel = "${(settings.confidenceThreshold * 100).toInt()}%",
                    ) { v -> onUpdate { it.copy(confidenceThreshold = v) } }

                    PoseSlider(
                        label = "Effect Attachment Strength",
                        value = settings.attachmentStrength,
                        range = 0.2f..1.0f,
                        valueLabel = "${(settings.attachmentStrength * 100).toInt()}%",
                    ) { v -> onUpdate { it.copy(attachmentStrength = v) } }

                    PoseSlider(
                        label = "Tracking Smoothing (Anti-Flicker)",
                        value = settings.smoothing,
                        range = 0.1f..0.92f,
                        valueLabel = "${(settings.smoothing * 100).toInt()}%",
                    ) { v -> onUpdate { it.copy(smoothing = v) } }

                    PoseSlider(
                        label = "Gesture Cooldown",
                        value = settings.gestureCooldownMs / 1000f,
                        range = 0.6f..5.0f,
                        valueLabel = String.format("%.1fs", settings.gestureCooldownMs / 1000f),
                    ) { v -> onUpdate { it.copy(gestureCooldownMs = (v * 1000f).toLong()) } }

                    PoseSlider(
                        label = "Charging Transform Hold",
                        value = settings.chargingHoldDurationMs / 1000f,
                        range = 3.0f..15.0f,
                        valueLabel = "${(settings.chargingHoldDurationMs / 1000L)}s",
                    ) { v -> onUpdate { it.copy(chargingHoldDurationMs = (v.toLong() * 1000L).coerceIn(3000L, 15000L)) } }
                }
            }

            // Performance Quality
            item {
                SettingsGroupCard(title = "Performance Quality") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PosePerformanceQuality.entries) { quality ->
                            val active = settings.performanceQuality == quality
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) SaiyanOrange else ElevatedPanel,
                                border = BorderStroke(1.dp, if (active) KiGold else CardBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onUpdate { it.copy(performanceQuality = quality) } },
                            ) {
                                Text(
                                    text = quality.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) DeepVoid else Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Custom Gesture Mappings
            item {
                SettingsGroupCard(title = "Customizable Pose Actions") {
                    GestureBindingRow(
                        poseLabel = "Hands Together (Front)",
                        current = settings.handsTogetherAction,
                        onSelect = { act -> onUpdate { it.copy(handsTogetherAction = act) } },
                    )
                    GestureBindingRow(
                        poseLabel = "Arms Extended Wide",
                        current = settings.armsExtendedAction,
                        onSelect = { act -> onUpdate { it.copy(armsExtendedAction = act) } },
                    )
                    GestureBindingRow(
                        poseLabel = "Both Hands Raised",
                        current = settings.handsRaisedAction,
                        onSelect = { act -> onUpdate { it.copy(handsRaisedAction = act) } },
                    )
                    GestureBindingRow(
                        poseLabel = "Diagonal Side Stance",
                        current = settings.diagonalArmsAction,
                        onSelect = { act -> onUpdate { it.copy(diagonalArmsAction = act) } },
                    )
                    GestureBindingRow(
                        poseLabel = "Charging Position (Hold)",
                        current = settings.crouchingAction,
                        onSelect = { act -> onUpdate { it.copy(crouchingAction = act) } },
                    )
                    GestureBindingRow(
                        poseLabel = "Jumping Burst",
                        current = settings.jumpingAction,
                        onSelect = { act -> onUpdate { it.copy(jumpingAction = act) } },
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = DeepVoid,
        border = BorderStroke(1.dp, CardBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = KiGold)
            content()
        }
    }
}

@Composable
private fun PoseToggle(
    label: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = DeepVoid, checkedTrackColor = SaiyanOrange),
            modifier = Modifier.testTag(tag),
        )
    }
}

@Composable
private fun PoseSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Text(valueLabel, style = MaterialTheme.typography.labelSmall, color = GodCyan)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = KiGold, activeTrackColor = SaiyanOrange),
        )
    }
}

@Composable
private fun GestureBindingRow(
    poseLabel: String,
    current: PoseGestureAction,
    onSelect: (PoseGestureAction) -> Unit,
) {
    val options = PoseGestureAction.entries
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ElevatedPanel,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable {
                val nextIdx = (options.indexOf(current) + 1) % options.size
                onSelect(options[nextIdx])
            },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(poseLabel, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Text(current.displayName, style = MaterialTheme.typography.labelLarge, color = SaiyanOrange)
        }
    }
}
