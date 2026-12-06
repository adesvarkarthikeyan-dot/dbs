package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.BodyLandmarkPoint
import com.example.model.BodyLandmarkType
import com.example.model.BodyPosture
import com.example.model.BackgroundEffectType
import com.example.model.EffectConfig
import com.example.model.NormalizedPoint
import com.example.model.TrackedBodyPose
import com.example.model.TrackedFace
import com.example.model.TrackedHand
import com.example.model.TransformationForm
import com.example.ui.components.DragonFxCanvas
import com.example.ui.components.PoseTrackingSettingsSheet
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepVoid
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.GodCyan
import com.example.ui.theme.KiGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SaiyanOrange
import com.example.ui.theme.ScouterGreen
import com.example.viewmodel.DragonCamViewModel

private enum class TransformTab(val label: String) {
    FORMS("Transformations"),
    EDITOR("Effect Editor"),
    PRESETS("Presets"),
}

@Composable
fun TransformationsScreen(
    viewModel: DragonCamViewModel,
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectConfig by viewModel.effectConfig.collectAsStateWithLifecycle()
    val poseSettings by viewModel.poseSettings.collectAsStateWithLifecycle()
    val presets by viewModel.savedPresets.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showPoseSettings by remember { mutableStateOf(false) }
    var presetNameInput by remember { mutableStateOf("") }

    val demoFace = remember {
        listOf(
            TrackedFace(
                trackingId = 1,
                left = 0.40f,
                top = 0.14f,
                right = 0.60f,
                bottom = 0.36f,
                leftEye = NormalizedPoint(0.45f, 0.23f),
                rightEye = NormalizedPoint(0.55f, 0.23f),
                noseBase = NormalizedPoint(0.50f, 0.27f),
                mouthCenter = NormalizedPoint(0.50f, 0.32f),
            )
        )
    }

    val demoBodyPose = remember {
        val lm = mapOf(
            BodyLandmarkType.NOSE to BodyLandmarkPoint(0.50f, 0.25f),
            BodyLandmarkType.LEFT_SHOULDER to BodyLandmarkPoint(0.40f, 0.40f),
            BodyLandmarkType.RIGHT_SHOULDER to BodyLandmarkPoint(0.60f, 0.40f),
            BodyLandmarkType.LEFT_ELBOW to BodyLandmarkPoint(0.32f, 0.56f),
            BodyLandmarkType.RIGHT_ELBOW to BodyLandmarkPoint(0.68f, 0.56f),
            BodyLandmarkType.LEFT_WRIST to BodyLandmarkPoint(0.36f, 0.70f),
            BodyLandmarkType.RIGHT_WRIST to BodyLandmarkPoint(0.64f, 0.70f),
            BodyLandmarkType.LEFT_HIP to BodyLandmarkPoint(0.43f, 0.66f),
            BodyLandmarkType.RIGHT_HIP to BodyLandmarkPoint(0.57f, 0.66f),
            BodyLandmarkType.LEFT_KNEE to BodyLandmarkPoint(0.42f, 0.82f),
            BodyLandmarkType.RIGHT_KNEE to BodyLandmarkPoint(0.58f, 0.82f),
            BodyLandmarkType.LEFT_ANKLE to BodyLandmarkPoint(0.41f, 0.94f),
            BodyLandmarkType.RIGHT_ANKLE to BodyLandmarkPoint(0.59f, 0.94f),
        )
        TrackedBodyPose(
            landmarks = lm,
            boundingLeft = 0.32f,
            boundingTop = 0.18f,
            boundingRight = 0.68f,
            boundingBottom = 0.95f,
            leftHand = TrackedHand(NormalizedPoint(0.36f, 0.70f), NormalizedPoint(0.36f, 0.70f), null, null, null, 0.95f),
            rightHand = TrackedHand(NormalizedPoint(0.64f, 0.70f), NormalizedPoint(0.64f, 0.70f), null, null, null, 0.95f),
            posture = BodyPosture.STANDING,
            movementSpeed = 0.1f,
            averageConfidence = 0.96f,
            timestampMs = 0L,
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DeepVoid)
            .statusBarsPadding(),
    ) {
        // Live Animated Preview Stage
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.radialGradient(
                        listOf(
                            Color(effectConfig.effectivePrimaryColor()).copy(alpha = 0.22f),
                            ObsidianSurface,
                            DeepVoid,
                        )
                    )
                ),
        ) {
            DragonFxCanvas(
                config = effectConfig,
                faces = demoFace,
                activeAttacks = emptyList(),
                bodyPose = if (poseSettings.enabled) demoBodyPose else null,
                poseSettings = poseSettings,
                modifier = Modifier.fillMaxSize(),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
            ) {
                Text(
                    text = effectConfig.transformation.displayName.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color(effectConfig.effectivePrimaryColor()),
                )
                Text(
                    text = "POWER LEVEL: ${effectConfig.transformation.powerLevel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ScouterGreen,
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { showPoseSettings = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("forms_pose_settings_button"),
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("POSE FX", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onOpenCamera,
                    colors = ButtonDefaults.buttonColors(containerColor = SaiyanOrange, contentColor = DeepVoid),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("use_transformation_camera_button"),
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("USE ON CAMERA", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        if (showPoseSettings) {
            PoseTrackingSettingsSheet(
                settings = poseSettings,
                onUpdate = viewModel::updatePoseSettings,
                onDismiss = { showPoseSettings = false },
            )
        }

        // Sub-tab switcher: Transformations | Effect Editor | Presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TransformTab.entries.forEachIndexed { idx, tab ->
                val active = selectedTab == idx
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) SaiyanOrange else ElevatedPanel,
                    border = BorderStroke(1.dp, if (active) KiGold else CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { selectedTab = idx }
                        .testTag("transform_subtab_${tab.name.lowercase()}"),
                ) {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (active) DeepVoid else Color.White,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(vertical = 10.dp, horizontal = 8.dp)
                            .align(Alignment.CenterVertically),
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(TransformationForm.entries, key = { it.id }) { form ->
                        val isSelected = effectConfig.transformation == form
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) {
                                form.composePrimaryColor().copy(alpha = 0.16f)
                            } else {
                                ObsidianSurface
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) form.composePrimaryColor() else CardBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { viewModel.selectTransformation(form) }
                                .testTag("form_card_${form.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    Color.White,
                                                    form.composePrimaryColor(),
                                                    form.composeSecondaryColor().copy(alpha = 0.4f),
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = form.shortCode.take(4),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = DeepVoid,
                                    )
                                }

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = form.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isSelected) form.composePrimaryColor() else Color.White,
                                    )
                                    Text(
                                        text = form.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "PL: ${form.powerLevel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ScouterGreen,
                                    )
                                }

                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Active Transformation",
                                        tint = KiGold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                EffectEditorPanel(
                    config = effectConfig,
                    onUpdate = viewModel::updateEffectConfig,
                    onReset = { viewModel.selectTransformation(effectConfig.transformation, playSound = false) },
                    onSavePreset = {
                        presetNameInput = "${effectConfig.transformation.shortCode} Custom"
                        showSaveDialog = true
                    },
                )
            }

            2 -> {
                if (presets.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = GodCyan,
                                modifier = Modifier.size(48.dp),
                            )
                            Text(
                                text = "No Custom Presets Yet",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                            Text(
                                text = "Customize aura color, lightning, particles, and positioning in the Effect Editor, then save your custom build here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            OutlinedButton(onClick = { selectedTab = 1 }) {
                                Text("OPEN EFFECT EDITOR")
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(presets, key = { it.id }) { preset ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = ObsidianSurface,
                                border = BorderStroke(1.dp, Color(preset.auraColorHex).copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { viewModel.applyPreset(preset) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.auraColorHex)),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = preset.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                        )
                                        Text(
                                            text = "Energy ${(preset.energyIntensity * 100).toInt()}% • Lightning ${(preset.lightningIntensity * 100).toInt()}% • Speed ${preset.animationSpeed}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(onClick = { viewModel.deletePreset(preset.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Delete Preset",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            title = { Text("Save Custom Aura Preset") },
            text = {
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCustomPreset(presetNameInput)
                        showSaveDialog = false
                        selectedTab = 2
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun EffectEditorPanel(
    config: EffectConfig,
    onUpdate: ((EffectConfig) -> EffectConfig) -> Unit,
    onReset: () -> Unit,
    onSavePreset: () -> Unit,
) {
    val auraPalette = remember {
        listOf(
            0xFFFFD600.toInt(),
            0xFFFF6D00.toInt(),
            0xFFFF1744.toInt(),
            0xFF00E5FF.toInt(),
            0xFF2962FF.toInt(),
            0xFFAA00FF.toInt(),
            0xFF00E676.toInt(),
            0xFFF8FAFC.toInt(),
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset")
                }
                Button(
                    onClick = onSavePreset,
                    colors = ButtonDefaults.buttonColors(containerColor = GodCyan, contentColor = DeepVoid),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_preset_button"),
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Preset")
                }
            }
        }

        // Aura Color Swatches
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Aura Color", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(auraPalette) { hex ->
                            val selected = config.effectivePrimaryColor() == hex
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .clickable {
                                        onUpdate { it.copy(useCustomAuraColor = true, customAuraColor = hex) }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(DeepVoid),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Core Sliders
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Energy & Dynamics", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    EditorSlider("Energy Intensity", config.energyIntensity, 0f..1.5f) { v ->
                        onUpdate { it.copy(energyIntensity = v) }
                    }
                    EditorSlider("Lightning Intensity", config.lightningIntensity, 0f..1.5f) { v ->
                        onUpdate { it.copy(lightningIntensity = v) }
                    }
                    EditorSlider("Glow Strength", config.glowStrength, 0f..1.5f) { v ->
                        onUpdate { it.copy(glowStrength = v) }
                    }
                    EditorSlider("Particle Density", config.particleDensity, 0f..1.5f) { v ->
                        onUpdate { it.copy(particleDensity = v) }
                    }
                    EditorSlider("Animation Speed", config.animationSpeed, 0.3f..2.4f, suffix = "x") { v ->
                        onUpdate { it.copy(animationSpeed = v) }
                    }
                }
            }
        }

        // Background Effects
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Background Effect", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BackgroundEffectType.entries) { bg ->
                            val selected = config.backgroundEffect == bg
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) SaiyanOrange else ElevatedPanel,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onUpdate { it.copy(backgroundEffect = bg) } },
                            ) {
                                Text(
                                    text = bg.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) DeepVoid else Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Effect Positioning
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Effect Positioning & Scale", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    EditorSlider("Horizontal Offset", config.offsetX, -0.35f..0.35f) { v ->
                        onUpdate { it.copy(offsetX = v) }
                    }
                    EditorSlider("Vertical Offset", config.offsetY, -0.35f..0.35f) { v ->
                        onUpdate { it.copy(offsetY = v) }
                    }
                    EditorSlider("Aura Scale", config.scale, 0.5f..1.8f, suffix = "x") { v ->
                        onUpdate { it.copy(scale = v) }
                    }
                }
            }
        }

        // Anime Face FX Toggles
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, CardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Anime Face Tracking Overlays", style = MaterialTheme.typography.titleMedium, color = Color.White)
                    FaceToggleRow("ML Kit Face Tracking", config.enableFaceTracking) { v ->
                        onUpdate { it.copy(enableFaceTracking = v) }
                    }
                    FaceToggleRow("Glowing Anime Eyes", config.enableGlowingEyes) { v ->
                        onUpdate { it.copy(enableGlowingEyes = v) }
                    }
                    FaceToggleRow("Super Saiyan Hair Overlay", config.enableSaiyanHair) { v ->
                        onUpdate { it.copy(enableSaiyanHair = v) }
                    }
                    FaceToggleRow("Energy Eyebrows", config.enableEnergyEyebrows) { v ->
                        onUpdate { it.copy(enableEnergyEyebrows = v) }
                    }
                    FaceToggleRow("Facial Rim Glow", config.enableFacialGlow) { v ->
                        onUpdate { it.copy(enableFacialGlow = v) }
                    }
                    FaceToggleRow("Electric Eye Arcs", config.enableElectricEyes) { v ->
                        onUpdate { it.copy(enableElectricEyes = v) }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    suffix: String = "%",
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            val display = if (suffix == "%") "${(value * 100).toInt()}%" else String.format("%.2f%s", value, suffix)
            Text(display, style = MaterialTheme.typography.labelSmall, color = KiGold)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = KiGold,
                activeTrackColor = SaiyanOrange,
            ),
        )
    }
}

@Composable
private fun FaceToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DeepVoid,
                checkedTrackColor = SaiyanOrange,
            ),
        )
    }
}
