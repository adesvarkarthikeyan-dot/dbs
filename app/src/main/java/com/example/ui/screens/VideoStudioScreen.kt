package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.example.model.ActiveKiAttack
import com.example.model.EffectConfig
import com.example.model.KiAttackType
import com.example.model.MediaType
import com.example.model.NormalizedPoint
import com.example.model.TrackedFace
import com.example.model.TransformationForm
import com.example.model.VideoColorGrade
import com.example.model.VideoTransition
import com.example.ui.components.DragonFxCanvas
import com.example.ui.theme.BeastCrimson
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepVoid
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.GodCyan
import com.example.ui.theme.KiGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SaiyanOrange
import com.example.ui.theme.ScouterGreen
import com.example.viewmodel.DragonCamViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun VideoStudioScreen(
    viewModel: DragonCamViewModel,
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val allMedia by viewModel.mediaItems.collectAsStateWithLifecycle()
    val recordedVideos = remember(allMedia) {
        allMedia.filter { it.mediaType == MediaType.VIDEO.id }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.loadVideoIntoStudio(uri, "Imported Video Clip")
        }
    }

    val exoPlayer = remember(studioState.sourceUri) {
        studioState.sourceUri?.let { uri ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(uri))
                repeatMode = Player.REPEAT_MODE_ALL
                prepare()
                playWhenReady = true
            }
        }
    }

    DisposableEffect(exoPlayer) {
        onDispose {
            exoPlayer?.release()
        }
    }

    // Periodic Ki attack preview pulse in Video Studio
    var previewAttackTimeMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(studioState.kiAttack) {
        while (isActive && studioState.kiAttack != null) {
            previewAttackTimeMs = System.currentTimeMillis()
            delay((studioState.kiAttack?.durationMs ?: 2000L) + 600L)
        }
    }

    val previewAttacks = remember(studioState.kiAttack, previewAttackTimeMs) {
        studioState.kiAttack?.let { attack ->
            listOf(
                ActiveKiAttack(
                    instanceId = previewAttackTimeMs,
                    type = attack,
                    startTimeMs = previewAttackTimeMs,
                    originX = 0.5f,
                    originY = 0.65f,
                    targetX = 0.5f,
                    targetY = 0.25f,
                )
            )
        } ?: emptyList()
    }

    val studioDemoFaces = remember {
        listOf(
            TrackedFace(
                trackingId = 0,
                left = 0.36f,
                top = 0.22f,
                right = 0.64f,
                bottom = 0.54f,
                leftEye = NormalizedPoint(0.44f, 0.36f),
                rightEye = NormalizedPoint(0.56f, 0.36f),
                noseBase = NormalizedPoint(0.50f, 0.43f),
                mouthCenter = NormalizedPoint(0.50f, 0.50f),
            )
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxSize()
            .background(DeepVoid)
            .statusBarsPadding(),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("VIDEO STUDIO", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(
                        text = studioState.sourceTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = GodCyan,
                    )
                }
                OutlinedButton(
                    onClick = {
                        videoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    modifier = Modifier.testTag("studio_import_video_button"),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("IMPORT")
                }
            }
        }

        // Video Preview Viewport
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(ObsidianSurface),
                contentAlignment = Alignment.Center,
            ) {
                if (exoPlayer != null) {
                    AndroidView(
                        factory = { ctx ->
                            PlayerView(ctx).apply {
                                player = exoPlayer
                                useController = true
                            }
                        },
                        update = { view ->
                            if (view.player != exoPlayer) view.player = exoPlayer
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(20.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = null,
                            tint = SaiyanOrange,
                            modifier = Modifier.size(48.dp),
                        )
                        Text(
                            text = "Record a video on Camera or Import from Device",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Live Effect Overlay Preview
                DragonFxCanvas(
                    config = studioState.effectConfig,
                    faces = if (studioState.effectConfig.enableFaceTracking) studioDemoFaces else emptyList(),
                    activeAttacks = previewAttacks,
                    modifier = Modifier.fillMaxSize(),
                )

                // Color Grade Preview Tint Indicator
                if (studioState.colorGrade != VideoColorGrade.NONE) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DeepVoid.copy(alpha = 0.78f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "GRADE: ${studioState.colorGrade.displayName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = KiGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        // Recorded Dragon Cam Clips Shelf
        if (recordedVideos.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "YOUR DRAGON CAM CLIPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = KiGold,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(recordedVideos, key = { it.id }) { clip ->
                            val isCurrent = studioState.sourceUri?.path == clip.filePath
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isCurrent) SaiyanOrange.copy(alpha = 0.25f) else ObsidianSurface,
                                border = BorderStroke(1.dp, if (isCurrent) SaiyanOrange else CardBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.loadVideoIntoStudio(
                                            uri = Uri.fromFile(File(clip.filePath)),
                                            title = clip.title,
                                            transformationId = clip.transformationId,
                                        )
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = KiGold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(clip.title, style = MaterialTheme.typography.labelLarge, color = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transformation Aura Selector
        item {
            StudioSelectorSection(title = "1. Transformation Aura Overlay") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(TransformationForm.entries, key = { it.id }) { form ->
                        val active = studioState.effectConfig.transformation == form
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) form.composePrimaryColor().copy(alpha = 0.28f) else ElevatedPanel,
                            border = BorderStroke(1.dp, if (active) form.composePrimaryColor() else CardBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    viewModel.updateStudioState {
                                        it.copy(effectConfig = EffectConfig.fromTransformation(form))
                                    }
                                },
                        ) {
                            Text(
                                text = form.shortCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) form.composePrimaryColor() else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Energy / Ki Attack Overlay Selector
        item {
            StudioSelectorSection(title = "2. Ki Attack Energy Overlay") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        val active = studioState.kiAttack == null
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) SaiyanOrange else ElevatedPanel,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.updateStudioState { it.copy(kiAttack = null) } },
                        ) {
                            Text(
                                text = "None",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) DeepVoid else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                    items(KiAttackType.entries, key = { it.id }) { attack ->
                        val active = studioState.kiAttack == attack
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) attack.composePrimaryColor().copy(alpha = 0.28f) else ElevatedPanel,
                            border = BorderStroke(1.dp, if (active) attack.composePrimaryColor() else CardBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.updateStudioState { it.copy(kiAttack = attack) } },
                        ) {
                            Text(
                                text = attack.shortName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) attack.composePrimaryColor() else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Anime Color Grading Selector
        item {
            StudioSelectorSection(title = "3. Anime Color Grading") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(VideoColorGrade.entries, key = { it.id }) { grade ->
                        val active = studioState.colorGrade == grade
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) GodCyan else ElevatedPanel,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.updateStudioState { it.copy(colorGrade = grade) } },
                        ) {
                            Text(
                                text = grade.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) DeepVoid else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }
            }
        }

        // Cinematic Transitions & Sound FX
        item {
            StudioSelectorSection(title = "4. Cinematic Intro Transition & Sound FX") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(VideoTransition.entries, key = { it.id }) { trans ->
                            val active = studioState.transition == trans
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (active) KiGold else ElevatedPanel,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { viewModel.updateStudioState { it.copy(transition = trans) } },
                            ) {
                                Text(
                                    text = trans.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) DeepVoid else Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Play Anime Power-Up SFX", style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Switch(
                            checked = studioState.soundFxEnabled,
                            onCheckedChange = { enabled ->
                                viewModel.updateStudioState { it.copy(soundFxEnabled = enabled) }
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = DeepVoid, checkedTrackColor = SaiyanOrange),
                        )
                    }
                }
            }
        }

        // Export Progress & Action Button
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (studioState.isExporting) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, KiGold),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Exporting MP4 (${(studioState.exportProgress * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = KiGold,
                                )
                                OutlinedButton(
                                    onClick = viewModel::cancelStudioExport,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                ) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Cancel")
                                }
                            }
                            LinearProgressIndicator(
                                progress = { studioState.exportProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = SaiyanOrange,
                                trackColor = ElevatedPanel,
                            )
                        }
                    }
                }

                studioState.statusMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (studioState.exportedItem != null) ScouterGreen.copy(alpha = 0.16f) else BeastCrimson.copy(alpha = 0.18f),
                        border = BorderStroke(
                            1.dp,
                            if (studioState.exportedItem != null) ScouterGreen else BeastCrimson,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(msg, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
                            if (studioState.exportedItem != null) {
                                Button(
                                    onClick = onOpenGallery,
                                    colors = ButtonDefaults.buttonColors(containerColor = ScouterGreen, contentColor = DeepVoid),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text("VIEW")
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = viewModel::exportStudioVideo,
                    enabled = studioState.sourceUri != null && !studioState.isExporting,
                    colors = ButtonDefaults.buttonColors(containerColor = SaiyanOrange, contentColor = DeepVoid),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("studio_export_mp4_button"),
                ) {
                    Icon(Icons.Rounded.FileDownload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("EXPORT ANIME VIDEO (MP4)", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun StudioSelectorSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, tint = KiGold, modifier = Modifier.size(16.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
            content()
        }
    }
}
