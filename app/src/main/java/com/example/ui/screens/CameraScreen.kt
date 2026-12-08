package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.audio.VoiceKiDetector
import com.example.camera.CameraPhotoCompositor
import com.example.camera.UnifiedVisionAnalyzer
import com.example.model.TransformationForm
import com.example.ui.components.DragonFxCanvas
import com.example.ui.components.PoseTrackingSettingsSheet
import com.example.ui.theme.BeastCrimson
import com.example.ui.theme.DeepVoid
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.GodCyan
import com.example.ui.theme.KiGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SaiyanOrange
import com.example.ui.theme.ScouterGreen
import com.example.viewmodel.DragonCamViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

@Composable
fun CameraScreen(
    viewModel: DragonCamViewModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val cameraState by viewModel.cameraState.collectAsStateWithLifecycle()
    val effectConfig by viewModel.effectConfig.collectAsStateWithLifecycle()
    val trackedFaces by viewModel.trackedFaces.collectAsStateWithLifecycle()
    val trackedPose by viewModel.trackedPose.collectAsStateWithLifecycle()
    val poseSettings by viewModel.poseSettings.collectAsStateWithLifecycle()
    val poseEffectState by viewModel.poseEffectState.collectAsStateWithLifecycle()
    val activeAttacks by viewModel.activeAttacks.collectAsStateWithLifecycle()
    val favoriteAttacks by viewModel.favoriteAttacks.collectAsStateWithLifecycle()
    val sequenceState by viewModel.sequenceState.collectAsStateWithLifecycle()
    val voiceKiState by viewModel.voiceKiState.collectAsStateWithLifecycle()
    var showPoseSettings by remember { mutableStateOf(false) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionPrompt(
            onRequestPermission = {
                permissionLauncher.launch(
                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                )
            },
            modifier = modifier,
        )
        return
    }

    var previewAspect by remember { mutableFloatStateOf(9f / 16f) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var recordingForTransformSeq by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var captureFlashAlpha by remember { mutableFloatStateOf(0f) }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val visionAnalyzer = remember {
        UnifiedVisionAnalyzer(
            isFrontCameraProvider = { viewModel.cameraState.value.isFrontCamera },
            previewAspectProvider = { previewAspect },
            faceTrackingEnabledProvider = { viewModel.effectConfig.value.enableFaceTracking },
            poseSettingsProvider = { viewModel.poseSettings.value },
            onFacesDetected = { faces -> viewModel.updateTrackedFaces(faces) },
            onPoseDetected = { pose -> viewModel.updateTrackedPose(pose) },
        )
    }

    val voiceKiDetector = remember {
        VoiceKiDetector(
            onLoudnessSample = { loudness -> viewModel.updateAudioLoudness(loudness) },
            onListeningChanged = { listening -> viewModel.setVoiceListening(listening) },
        )
    }

    var isScreenResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isScreenResumed = true
                Lifecycle.Event.ON_PAUSE -> isScreenResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(hasAudioPermission, voiceKiState.voiceTransformEnabled, cameraState.isRecording, isScreenResumed) {
        if (hasAudioPermission && voiceKiState.voiceTransformEnabled && !cameraState.isRecording && isScreenResumed) {
            voiceKiDetector.start()
        } else {
            voiceKiDetector.stop()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            voiceKiDetector.stop()
            visionAnalyzer.close()
            cameraExecutor.shutdown()
        }
    }

    // Bind CameraX use cases when front/rear camera changes
    LaunchedEffect(cameraState.isFrontCamera) {
        visionAnalyzer.resetSmoothing()
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                val selector = if (cameraState.isFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                val fallbackSelector = if (provider.hasCamera(selector)) {
                    selector
                } else if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }

                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imgCap = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(cameraState.flashMode)
                    .build()

                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HD))
                    .build()
                val vidCap = VideoCapture.withOutput(recorder)

                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(cameraExecutor, visionAnalyzer) }

                provider.unbindAll()
                val cam = provider.bindToLifecycle(
                    lifecycleOwner,
                    fallbackSelector,
                    preview,
                    imgCap,
                    vidCap,
                    analysis,
                )
                boundCamera = cam
                imageCapture = imgCap
                videoCapture = vidCap
                cameraError = null

                cam.cameraInfo.zoomState.value?.let { zs ->
                    viewModel.updateZoomBounds(zs.minZoomRatio, zs.maxZoomRatio)
                }
            } catch (t: Throwable) {
                cameraError = t.localizedMessage ?: "Camera unavailable on this device"
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // Apply zoom and flash updates
    LaunchedEffect(cameraState.zoomRatio, boundCamera) {
        boundCamera?.cameraControl?.setZoomRatio(cameraState.zoomRatio)
    }
    LaunchedEffect(cameraState.flashMode, cameraState.isVideoMode, cameraState.isFrontCamera, boundCamera) {
        imageCapture?.flashMode = cameraState.flashMode
        val torchOn = cameraState.isVideoMode &&
            cameraState.flashMode == ImageCapture.FLASH_MODE_ON &&
            !cameraState.isFrontCamera &&
            boundCamera?.cameraInfo?.hasFlashUnit() == true
        boundCamera?.cameraControl?.enableTorch(torchOn)
    }

    fun capturePhotoNow() {
        val cap = imageCapture ?: run {
            viewModel.showCameraBanner("Camera capture not ready")
            return
        }
        viewModel.soundEngine.playShutterClick()
        captureFlashAlpha = 0.85f
        coroutineScope.launch {
            delay(130L)
            captureFlashAlpha = 0f
        }
        cap.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap = try {
                        CameraPhotoCompositor.decodeAndComposite(
                            imageProxy = image,
                            isFrontCamera = cameraState.isFrontCamera,
                            config = effectConfig,
                            faces = trackedFaces,
                            activeAttacks = activeAttacks,
                            sequenceState = sequenceState,
                            bodyPose = trackedPose,
                            poseSettings = poseSettings,
                            poseEffectState = poseEffectState,
                            nowMs = System.currentTimeMillis(),
                        )
                    } finally {
                        image.close()
                    }
                    if (bitmap != null) {
                        viewModel.savePhotoBitmap(bitmap)
                    } else {
                        viewModel.showCameraBanner("Failed to decode photo")
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    viewModel.showCameraBanner("Capture error: ${exception.message}")
                }
            },
        )
    }

    fun startVideoRecording(isTransformationSeq: Boolean) {
        val vidCap = videoCapture ?: run {
            viewModel.showCameraBanner("Video recorder not ready")
            return
        }
        if (activeRecording != null) return
        val outputFile: File = viewModel.createVideoOutputFile(
            if (isTransformationSeq) "DRAGON_TRANSFORM" else "DRAGON_VID"
        )
        recordingForTransformSeq = isTransformationSeq
        val outputOptions = FileOutputOptions.Builder(outputFile).build()
        var pending = vidCap.output.prepareRecording(context, outputOptions)
        if (hasAudioPermission) {
            @Suppress("MissingPermission")
            pending = pending.withAudioEnabled()
        }
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> viewModel.setRecordingState(true)
                is VideoRecordEvent.Finalize -> {
                    viewModel.setRecordingState(false)
                    activeRecording = null
                    if (!event.hasError()) {
                        viewModel.registerRecordedVideo(outputFile, recordingForTransformSeq)
                    } else {
                        viewModel.showCameraBanner("Video save error: ${event.error}")
                    }
                    recordingForTransformSeq = false
                }
            }
        }
    }

    fun stopVideoRecording() {
        activeRecording?.stop()
        activeRecording = null
    }

    fun triggerShutterWithTimer() {
        if (cameraState.isRecording) {
            stopVideoRecording()
            return
        }
        val timer = cameraState.timerSeconds
        if (timer <= 0) {
            if (cameraState.isVideoMode) startVideoRecording(false) else capturePhotoNow()
            return
        }
        coroutineScope.launch {
            for (sec in timer downTo 1) {
                viewModel.setCountdownRemaining(sec)
                viewModel.soundEngine.playTimerBeep(isFinal = sec == 1)
                delay(1000L)
            }
            viewModel.setCountdownRemaining(0)
            if (cameraState.isVideoMode) startVideoRecording(false) else capturePhotoNow()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DeepVoid)
            .onSizeChanged { size ->
                if (size.height > 0) {
                    previewAspect = size.width.toFloat() / size.height.toFloat()
                }
            },
    ) {
        // 1. Live CameraX Preview
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        if (cameraError != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(DeepVoid, ObsidianSurface, DeepVoid))
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Live FX Preview Active\n($cameraError)",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }

        // 2. Real-time Anime Transformation + Full-Body Pose + Hand FX + Ki Attack Canvas
        DragonFxCanvas(
            config = effectConfig,
            faces = trackedFaces,
            activeAttacks = activeAttacks,
            sequenceState = sequenceState,
            bodyPose = trackedPose,
            poseSettings = poseSettings,
            poseEffectState = poseEffectState,
            voiceKiCharge = voiceKiState.kiCharge,
            voiceLoudness = voiceKiState.loudness,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(favoriteAttacks) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width.toFloat()).coerceIn(0.05f, 0.95f)
                        val ny = (offset.y / size.height.toFloat()).coerceIn(0.05f, 0.95f)
                        val quick = favoriteAttacks.firstOrNull() ?: return@detectTapGestures
                        viewModel.triggerKiAttack(
                            type = quick,
                            originX = 0.5f,
                            originY = 0.70f,
                            targetX = nx,
                            targetY = ny,
                        )
                    }
                },
        )

        // 3. Camera Grid + Scouter Target Reticle
        if (cameraState.showGrid) {
            CameraGridOverlay(
                trackedFaceCount = trackedFaces.size,
                accentColor = Color(effectConfig.effectivePrimaryColor()),
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Shutter Flash Feedback
        if (captureFlashAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = captureFlashAlpha)),
            )
        }

        // Countdown Big Overlay
        if (cameraState.countdownRemaining > 0) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = cameraState.countdownRemaining.toString(),
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 96.sp),
                    color = KiGold,
                )
            }
        }

        // 4. Top Camera Toolbar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = DeepVoid.copy(alpha = 0.68f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = viewModel::cycleFlashMode,
                        modifier = Modifier.testTag("camera_flash_button"),
                    ) {
                        Icon(
                            imageVector = when (cameraState.flashMode) {
                                ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                                ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto
                                else -> Icons.Rounded.FlashOff
                            },
                            contentDescription = "Cycle Flash Mode",
                            tint = if (cameraState.flashMode == ImageCapture.FLASH_MODE_OFF) Color.White else KiGold,
                        )
                    }

                    IconButton(
                        onClick = viewModel::toggleGrid,
                        modifier = Modifier.testTag("camera_grid_button"),
                    ) {
                        Icon(
                            imageVector = if (cameraState.showGrid) Icons.Rounded.GridOn else Icons.Rounded.GridOff,
                            contentDescription = "Toggle Camera Grid",
                            tint = if (cameraState.showGrid) GodCyan else Color.White,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (cameraState.timerSeconds > 0) SaiyanOrange.copy(alpha = 0.25f) else Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = viewModel::cycleTimerSeconds)
                            .testTag("camera_timer_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Cycle Timer",
                                tint = if (cameraState.timerSeconds > 0) KiGold else Color.White,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = if (cameraState.timerSeconds == 0) "OFF" else "${cameraState.timerSeconds}s",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cameraState.timerSeconds > 0) KiGold else Color.White,
                            )
                        }
                    }

                    IconButton(
                        onClick = viewModel::toggleSound,
                        modifier = Modifier.testTag("camera_sound_button"),
                    ) {
                        Icon(
                            imageVector = if (cameraState.soundEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = "Toggle Sound Effects",
                            tint = if (cameraState.soundEnabled) ScouterGreen else Color.White.copy(alpha = 0.6f),
                        )
                    }

                    IconButton(
                        onClick = {
                            if (!hasAudioPermission) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            } else {
                                viewModel.toggleVoiceTransform()
                            }
                        },
                        modifier = Modifier.testTag("camera_voice_ki_button"),
                    ) {
                        Icon(
                            imageVector = if (hasAudioPermission && voiceKiState.voiceTransformEnabled) {
                                Icons.Rounded.Mic
                            } else {
                                Icons.Rounded.MicOff
                            },
                            contentDescription = "Toggle Voice Ki Shout Transformation",
                            tint = when {
                                voiceKiState.isShouting -> KiGold
                                hasAudioPermission && voiceKiState.voiceTransformEnabled -> GodCyan
                                else -> Color.White.copy(alpha = 0.6f)
                            },
                        )
                    }

                    IconButton(
                        onClick = { showPoseSettings = true },
                        modifier = Modifier.testTag("camera_pose_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Tracking & Ki Settings",
                            tint = if (poseSettings.enabled) GodCyan else Color.White.copy(alpha = 0.6f),
                        )
                    }

                    IconButton(
                        onClick = viewModel::toggleFrontCamera,
                        modifier = Modifier.testTag("camera_switch_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = "Switch Front or Rear Camera",
                            tint = Color.White,
                        )
                    }
                }
            }

            // Status / Recording / Sequence Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DeepVoid.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color(effectConfig.effectivePrimaryColor()).copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(effectConfig.effectivePrimaryColor())),
                        )
                        Text(
                            text = "${effectConfig.transformation.shortCode} • ${effectConfig.transformation.displayName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                }

                if (cameraState.isRecording) {
                    val mins = cameraState.recordingSeconds / 60
                    val secs = cameraState.recordingSeconds % 60
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BeastCrimson.copy(alpha = 0.88f),
                    ) {
                        Text(
                            text = String.format("● REC %02d:%02d", mins, secs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        )
                    }
                }
            }

            // Visual Ki Charging Meter when shouting into mic OR holding 10s charging stance
            val activeCharge = maxOf(
                voiceKiState.kiCharge,
                if (poseEffectState.isPowerCharging) poseEffectState.chargeProgress else 0f,
            )
            if (!sequenceState.isRunning && (activeCharge > 0.04f || voiceKiState.isShouting)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DeepVoid.copy(alpha = 0.80f),
                    border = BorderStroke(1.dp, if (voiceKiState.isShouting) KiGold else GodCyan),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (voiceKiState.kiCharge >= poseEffectState.chargeProgress) {
                                    "VOICE KI SURGE"
                                } else {
                                    "POWER CHARGING"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = KiGold,
                            )
                            Text(
                                text = "${(activeCharge * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { activeCharge.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = KiGold,
                            trackColor = ElevatedPanel,
                        )
                    }
                }
            }

            // 6-Stage Transformation Sequence Progress Banner
            if (sequenceState.isRunning) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = DeepVoid.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, KiGold),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${sequenceState.targetForm.displayName}: ${sequenceState.stage.title}",
                                style = MaterialTheme.typography.labelLarge,
                                color = KiGold,
                            )
                            IconButton(
                                onClick = {
                                    viewModel.cancelTransformationSequence()
                                    if (cameraState.isRecording) stopVideoRecording()
                                },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel Sequence", tint = Color.White)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = {
                                ((sequenceState.stage.stepIndex - 1 + sequenceState.stageProgress) / 6f)
                                    .coerceIn(0f, 1f)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = KiGold,
                            trackColor = ElevatedPanel,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = cameraState.statusBanner != null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                cameraState.statusBanner?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SaiyanOrange.copy(alpha = 0.92f),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelLarge,
                            color = DeepVoid,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // 5. Bottom / Side Controls (Portrait & Landscape Adaptive)
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .align(Alignment.CenterEnd)
                    .padding(end = 12.dp, top = 76.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    favoriteAttacks.take(4).forEach { attack ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = DeepVoid.copy(alpha = 0.74f),
                            border = BorderStroke(1.dp, attack.composePrimaryColor()),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.triggerKiAttack(attack) },
                        ) {
                            Text(
                                text = attack.shortName,
                                style = MaterialTheme.typography.labelSmall,
                                color = attack.composePrimaryColor(),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ModeTogglePill(
                        isVideoMode = cameraState.isVideoMode,
                        onToggle = viewModel::setVideoMode,
                    )
                    ShutterButton(
                        isVideoMode = cameraState.isVideoMode,
                        isRecording = cameraState.isRecording,
                        accentColor = Color(effectConfig.effectivePrimaryColor()),
                        onClick = ::triggerShutterWithTimer,
                    )
                    TransformSequenceButton(
                        isRunning = sequenceState.isRunning,
                        onClick = {
                            val target = if (effectConfig.transformation == TransformationForm.NORMAL) {
                                TransformationForm.SSJ1
                            } else {
                                effectConfig.transformation
                            }
                            viewModel.startTransformationSequence(
                                targetForm = target,
                                autoRecord = cameraState.isVideoMode,
                                onStartRecording = { startVideoRecording(true) },
                                onStopRecording = ::stopVideoRecording,
                            )
                        },
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, DeepVoid.copy(alpha = 0.88f))
                        )
                    )
                    .padding(bottom = 12.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Zoom Control Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1.0f, 1.5f, 2.0f, 3.0f)
                        .filter { it <= cameraState.maxZoom + 0.05f }
                        .forEach { presetZoom ->
                            val selected = kotlin.math.abs(cameraState.zoomRatio - presetZoom) < 0.15f
                            Surface(
                                shape = CircleShape,
                                color = if (selected) SaiyanOrange else DeepVoid.copy(alpha = 0.65f),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) KiGold else Color.White.copy(alpha = 0.25f),
                                ),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { viewModel.setZoomRatio(presetZoom) },
                            ) {
                                Text(
                                    text = "${presetZoom}x",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) DeepVoid else Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    Slider(
                        value = cameraState.zoomRatio,
                        onValueChange = viewModel::setZoomRatio,
                        valueRange = cameraState.minZoom..cameraState.maxZoom.coerceAtLeast(1.1f),
                        colors = SliderDefaults.colors(
                            thumbColor = KiGold,
                            activeTrackColor = SaiyanOrange,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp),
                    )
                }

                // Quick Ki Attack Buttons
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(favoriteAttacks, key = { it.id }) { attack ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = DeepVoid.copy(alpha = 0.78f),
                            border = BorderStroke(1.2.dp, attack.composePrimaryColor()),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { viewModel.triggerKiAttack(attack) }
                                .testTag("ki_trigger_${attack.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = attack.composePrimaryColor(),
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = attack.shortName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }

                // Super Saiyan Transformation Selector Ribbon
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(TransformationForm.entries, key = { it.id }) { form ->
                        val isSelected = effectConfig.transformation == form
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                form.composePrimaryColor().copy(alpha = 0.28f)
                            } else {
                                DeepVoid.copy(alpha = 0.7f)
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) form.composePrimaryColor() else Color.White.copy(alpha = 0.18f),
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.selectTransformation(form) }
                                .testTag("transform_chip_${form.id}"),
                        ) {
                            Text(
                                text = form.shortCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSelected) form.composePrimaryColor() else Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }

                // Main Shutter Row: Mode Toggle + Shutter + Transform Sequence
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ModeTogglePill(
                        isVideoMode = cameraState.isVideoMode,
                        onToggle = viewModel::setVideoMode,
                    )

                    ShutterButton(
                        isVideoMode = cameraState.isVideoMode,
                        isRecording = cameraState.isRecording,
                        accentColor = Color(effectConfig.effectivePrimaryColor()),
                        onClick = ::triggerShutterWithTimer,
                    )

                    TransformSequenceButton(
                        isRunning = sequenceState.isRunning,
                        onClick = {
                            val target = if (effectConfig.transformation == TransformationForm.NORMAL) {
                                TransformationForm.SSJ1
                            } else {
                                effectConfig.transformation
                            }
                            viewModel.startTransformationSequence(
                                targetForm = target,
                                autoRecord = cameraState.isVideoMode,
                                onStartRecording = { startVideoRecording(true) },
                                onStopRecording = ::stopVideoRecording,
                            )
                        },
                    )
                }
            }
        }

        if (showPoseSettings) {
            PoseTrackingSettingsSheet(
                settings = poseSettings,
                voiceTransformEnabled = voiceKiState.voiceTransformEnabled,
                voiceSensitivity = voiceKiState.sensitivity,
                onToggleVoiceTransform = { viewModel.toggleVoiceTransform() },
                onVoiceSensitivityChange = viewModel::setVoiceSensitivity,
                onUpdate = viewModel::updatePoseSettings,
                onDismiss = { showPoseSettings = false },
            )
        }
    }
}

@Composable
private fun CameraGridOverlay(
    trackedFaceCount: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val gridColor = Color.White.copy(alpha = 0.22f)
        // Rule of thirds
        drawLine(gridColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 1.5f)
        drawLine(gridColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth = 1.5f)
        drawLine(gridColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 1.5f)
        drawLine(gridColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth = 1.5f)

        // Center Scouter crosshair
        val cx = w * 0.5f
        val cy = h * 0.45f
        val reticleColor = if (trackedFaceCount > 0) ScouterGreen.copy(alpha = 0.45f) else accentColor.copy(alpha = 0.35f)
        drawCircle(reticleColor, radius = 26f, center = Offset(cx, cy), style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
    }
}

@Composable
private fun ModeTogglePill(
    isVideoMode: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ElevatedPanel.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
    ) {
        Row(modifier = Modifier.padding(4.dp)) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (!isVideoMode) SaiyanOrange else Color.Transparent,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggle(false) }
                    .testTag("mode_photo_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "Photo Mode",
                    tint = if (!isVideoMode) DeepVoid else Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isVideoMode) SaiyanOrange else Color.Transparent,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onToggle(true) }
                    .testTag("mode_video_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Video Mode",
                    tint = if (isVideoMode) DeepVoid else Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ShutterButton(
    isVideoMode: Boolean,
    isRecording: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(74.dp)
            .clip(CircleShape)
            .border(
                width = 3.5.dp,
                brush = Brush.sweepGradient(listOf(accentColor, KiGold, GodCyan, accentColor)),
                shape = CircleShape,
            )
            .padding(6.dp)
            .clip(CircleShape)
            .background(
                when {
                    isRecording -> BeastCrimson
                    isVideoMode -> BeastCrimson.copy(alpha = 0.9f)
                    else -> Color.White
                }
            )
            .clickable(onClick = onClick)
            .testTag("camera_shutter_button"),
        contentAlignment = Alignment.Center,
    ) {
        if (isRecording) {
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = "Stop Recording",
                tint = Color.White,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@Composable
private fun TransformSequenceButton(
    isRunning: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isRunning) KiGold else SaiyanOrange.copy(alpha = 0.25f),
        border = BorderStroke(1.5.dp, KiGold),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !isRunning, onClick = onClick)
            .testTag("transform_sequence_button"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Start 6-Stage Transformation Sequence",
                tint = if (isRunning) DeepVoid else KiGold,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = if (isRunning) "LIVE" else "POWER UP",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isRunning) DeepVoid else KiGold,
            )
        }
    }
}

@Composable
private fun CameraPermissionPrompt(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(DeepVoid, ObsidianSurface, DeepVoid)))
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianSurface,
            border = BorderStroke(1.dp, SaiyanOrange.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = KiGold,
                    modifier = Modifier.size(56.dp),
                )
                Text(
                    text = "Activate Dragon Scouter Camera",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Grant Camera & Microphone access to project real-time Super Saiyan auras, face-tracked anime eyes & hair, and record transformation videos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onRequestPermission,
                    colors = ButtonDefaults.buttonColors(containerColor = SaiyanOrange, contentColor = DeepVoid),
                    modifier = Modifier.testTag("grant_camera_permission_button"),
                ) {
                    Text("ENABLE CAMERA", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
