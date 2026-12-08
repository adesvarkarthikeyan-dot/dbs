package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.camera.core.ImageCapture
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.KiSoundEngine
import com.example.audio.VoiceKiChargeEvaluator
import com.example.audio.VoiceKiState
import com.example.data.DragonCamDatabase
import com.example.data.EffectPresetEntity
import com.example.data.MediaEntity
import com.example.data.MediaRepository
import com.example.model.ActiveKiAttack
import com.example.model.ActivePoseEffectState
import com.example.model.BackgroundEffectType
import com.example.model.EffectConfig
import com.example.model.KiAttackType
import com.example.model.PoseGestureAction
import com.example.model.PoseTrackingSettings
import com.example.model.TrackedBodyPose
import com.example.model.TrackedFace
import com.example.model.TransformationForm
import com.example.model.TransformationSequenceState
import com.example.model.TransformationStage
import com.example.model.VideoColorGrade
import com.example.model.VideoTransition
import com.example.pose.HandPointingUtils
import com.example.pose.PoseGestureRecognizer
import com.example.video.VideoExportEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class CameraUiState(
    val isFrontCamera: Boolean = true,
    val isVideoMode: Boolean = false,
    val isRecording: Boolean = false,
    val recordingSeconds: Int = 0,
    val flashMode: Int = ImageCapture.FLASH_MODE_OFF,
    val zoomRatio: Float = 1.0f,
    val minZoom: Float = 1.0f,
    val maxZoom: Float = 4.0f,
    val timerSeconds: Int = 0,
    val countdownRemaining: Int = 0,
    val showGrid: Boolean = true,
    val soundEnabled: Boolean = true,
    val statusBanner: String? = null,
)

data class StudioUiState(
    val sourceUri: Uri? = null,
    val sourceTitle: String = "Select a video to edit",
    val effectConfig: EffectConfig = EffectConfig.fromTransformation(TransformationForm.SSJ2),
    val kiAttack: KiAttackType? = KiAttackType.KAMEHAMEHA,
    val colorGrade: VideoColorGrade = VideoColorGrade.ANIME_VIBRANT,
    val transition: VideoTransition = VideoTransition.FLASH_BURST,
    val soundFxEnabled: Boolean = true,
    val isExporting: Boolean = false,
    val exportProgress: Float = 0f,
    val statusMessage: String? = null,
    val exportedItem: MediaEntity? = null,
)

class DragonCamViewModel(application: Application) : AndroidViewModel(application) {

    private val database = DragonCamDatabase.getInstance(application)
    private val repository = MediaRepository(application, database.dragonCamDao())
    val soundEngine = KiSoundEngine()
    val videoExportEngine = VideoExportEngine(application)

    val mediaItems: StateFlow<List<MediaEntity>> = repository.allMedia.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    val savedPresets: StateFlow<List<EffectPresetEntity>> = repository.allPresets.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
    )

    private val _effectConfig = MutableStateFlow(EffectConfig.fromTransformation(TransformationForm.SSJ1))
    val effectConfig: StateFlow<EffectConfig> = _effectConfig.asStateFlow()

    private val _trackedFaces = MutableStateFlow<List<TrackedFace>>(emptyList())
    val trackedFaces: StateFlow<List<TrackedFace>> = _trackedFaces.asStateFlow()

    private val _activeAttacks = MutableStateFlow<List<ActiveKiAttack>>(emptyList())
    val activeAttacks: StateFlow<List<ActiveKiAttack>> = _activeAttacks.asStateFlow()

    private val _favoriteAttacks = MutableStateFlow(
        listOf(
            KiAttackType.KAMEHAMEHA,
            KiAttackType.FINAL_FLASH,
            KiAttackType.SPIRIT_BOMB,
            KiAttackType.DESTRUCTO_DISC,
        )
    )
    val favoriteAttacks: StateFlow<List<KiAttackType>> = _favoriteAttacks.asStateFlow()

    private val _cameraState = MutableStateFlow(CameraUiState())
    val cameraState: StateFlow<CameraUiState> = _cameraState.asStateFlow()

    private val _sequenceState = MutableStateFlow(TransformationSequenceState())
    val sequenceState: StateFlow<TransformationSequenceState> = _sequenceState.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _poseSettings = MutableStateFlow(PoseTrackingSettings())
    val poseSettings: StateFlow<PoseTrackingSettings> = _poseSettings.asStateFlow()

    private val _trackedPose = MutableStateFlow<TrackedBodyPose?>(null)
    val trackedPose: StateFlow<TrackedBodyPose?> = _trackedPose.asStateFlow()

    private val _poseEffectState = MutableStateFlow(ActivePoseEffectState())
    val poseEffectState: StateFlow<ActivePoseEffectState> = _poseEffectState.asStateFlow()

    private val _voiceKiState = MutableStateFlow(VoiceKiState())
    val voiceKiState: StateFlow<VoiceKiState> = _voiceKiState.asStateFlow()

    private val poseGestureRecognizer = PoseGestureRecognizer()
    private val voiceKiEvaluator = VoiceKiChargeEvaluator()

    private var sequenceJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var attackInstanceCounter = 1L
    private var lastAudioEvalMs = 0L

    init {
        // Periodically prune expired Ki attacks
        viewModelScope.launch {
            while (isActive) {
                delay(250L)
                val now = System.currentTimeMillis()
                _activeAttacks.update { list ->
                    list.filter { now - it.startTimeMs <= it.type.durationMs + 150L }
                }
            }
        }
    }

    fun selectTransformation(form: TransformationForm, playSound: Boolean = true) {
        _effectConfig.value = EffectConfig.fromTransformation(form)
        if (playSound && form != TransformationForm.NORMAL) {
            soundEngine.playPowerUpBurst(form.isDivine)
        }
    }

    fun updateEffectConfig(transform: (EffectConfig) -> EffectConfig) {
        _effectConfig.update(transform)
    }

    fun updateTrackedFaces(faces: List<TrackedFace>) {
        _trackedFaces.value = faces
    }

    fun updateTrackedPose(pose: TrackedBodyPose?) {
        _trackedPose.value = pose
        val nowMs = System.currentTimeMillis()
        val eval = poseGestureRecognizer.evaluate(pose, _poseSettings.value, nowMs)
        _poseEffectState.value = eval.effectState

        when (val action = eval.triggeredAction) {
            null, PoseGestureAction.NONE -> Unit
            PoseGestureAction.KAMEHAMEHA -> {
                triggerKiAttack(
                    type = KiAttackType.KAMEHAMEHA,
                    originX = eval.triggerOrigin.x,
                    originY = eval.triggerOrigin.y,
                    targetX = eval.triggerTarget.x,
                    targetY = eval.triggerTarget.y,
                    followHands = true,
                )
                showCameraBanner("KAMEHAMEHA!")
            }
            PoseGestureAction.FINAL_FLASH -> {
                triggerKiAttack(KiAttackType.FINAL_FLASH, eval.triggerOrigin.x, eval.triggerOrigin.y, eval.triggerTarget.x, eval.triggerTarget.y)
                showCameraBanner("FINAL FLASH!")
            }
            PoseGestureAction.SPIRIT_BOMB -> {
                if (triggerKiAttack(KiAttackType.SPIRIT_BOMB, eval.triggerOrigin.x, eval.triggerOrigin.y, eval.triggerTarget.x, eval.triggerTarget.y)) {
                    showCameraBanner("SPIRIT BOMB!")
                }
            }
            PoseGestureAction.GALICK_GUN -> {
                triggerKiAttack(KiAttackType.GALICK_GUN, eval.triggerOrigin.x, eval.triggerOrigin.y, eval.triggerTarget.x, eval.triggerTarget.y)
                showCameraBanner("GALICK GUN!")
            }
            PoseGestureAction.BIG_BANG_ATTACK -> {
                triggerKiAttack(KiAttackType.BIG_BANG_ATTACK, eval.triggerOrigin.x, eval.triggerOrigin.y, eval.triggerTarget.x, eval.triggerTarget.y)
                showCameraBanner("BIG BANG ATTACK!")
            }
            PoseGestureAction.DESTRUCTO_DISC -> {
                triggerKiAttack(KiAttackType.DESTRUCTO_DISC, eval.triggerOrigin.x, eval.triggerOrigin.y, eval.triggerTarget.x, eval.triggerTarget.y)
                showCameraBanner("DESTRUCTO DISC!")
            }
            PoseGestureAction.POWER_CHARGING -> {
                soundEngine.playPowerUpBurst(false)
                showCameraBanner("POWER CHARGING!")
            }
            PoseGestureAction.TRANSFORM_BURST -> {
                triggerAscensionTransformation("TRANSFORMING")
            }
        }
    }

    private fun triggerAscensionTransformation(bannerPrefix: String) {
        if (_sequenceState.value.isRunning) return
        val current = _effectConfig.value.transformation
        val allForms = TransformationForm.entries
        val nextIdx = allForms.indexOf(current) + 1
        val nextForm = when {
            current == TransformationForm.NORMAL -> TransformationForm.SSJ1
            nextIdx < allForms.size -> allForms[nextIdx]
            else -> TransformationForm.SSJ1
        }
        startTransformationSequence(
            targetForm = nextForm,
            autoRecord = false,
            skipNormalStage = true,
            onStartRecording = {},
            onStopRecording = {},
        )
        showCameraBanner("$bannerPrefix: ${nextForm.displayName.uppercase()}!")
    }

    fun updateAudioLoudness(normalizedLoudness: Float, nowMs: Long = System.currentTimeMillis()) {
        val currentVoice = _voiceKiState.value
        if (!currentVoice.voiceTransformEnabled) return

        val dtMs = if (lastAudioEvalMs == 0L) 40L else (nowMs - lastAudioEvalMs).coerceIn(16L, 250L)
        lastAudioEvalMs = nowMs

        val eval = voiceKiEvaluator.evaluate(
            normalizedLoudness = normalizedLoudness,
            sensitivity = currentVoice.sensitivity,
            dtMs = dtMs,
            nowMs = nowMs,
            isTransforming = _sequenceState.value.isRunning,
        )

        _voiceKiState.update {
            it.copy(
                loudness = eval.smoothedLoudness,
                kiCharge = eval.kiCharge,
                isShouting = eval.isShouting,
            )
        }

        if (eval.shouldTransform) {
            triggerAscensionTransformation("KI AWAKENED")
        }
    }

    fun setVoiceListening(listening: Boolean) {
        _voiceKiState.update {
            if (listening) it.copy(isListening = true)
            else it.copy(isListening = false, loudness = 0f, isShouting = false)
        }
    }

    fun toggleVoiceTransform() {
        _voiceKiState.update { state ->
            val next = !state.voiceTransformEnabled
            if (!next) {
                voiceKiEvaluator.reset()
                state.copy(voiceTransformEnabled = false, isListening = false, loudness = 0f, kiCharge = 0f, isShouting = false)
            } else {
                state.copy(voiceTransformEnabled = true)
            }
        }
    }

    fun setVoiceSensitivity(sensitivity: Float) {
        _voiceKiState.update { it.copy(sensitivity = sensitivity.coerceIn(0.4f, 1.8f)) }
    }

    fun updatePoseSettings(transform: (PoseTrackingSettings) -> PoseTrackingSettings) {
        _poseSettings.update(transform)
        if (!_poseSettings.value.enabled) {
            _trackedPose.value = null
            _poseEffectState.value = ActivePoseEffectState()
            poseGestureRecognizer.reset()
        }
    }

    fun toggleSkeletonVisibility() {
        _poseSettings.update { it.copy(showSkeleton = !it.showSkeleton) }
    }

    fun triggerKiAttack(
        type: KiAttackType,
        originX: Float = 0.5f,
        originY: Float = 0.64f,
        targetX: Float = 0.5f,
        targetY: Float = 0.30f,
        followHands: Boolean = false,
    ): Boolean {
        val now = System.currentTimeMillis()
        if (type == KiAttackType.SPIRIT_BOMB) {
            val spiritBombAlreadyActive = _activeAttacks.value.any {
                it.type == KiAttackType.SPIRIT_BOMB && (now - it.startTimeMs) in 0L..it.type.durationMs
            }
            if (spiritBombAlreadyActive) {
                return false
            }
        }

        val face = _trackedFaces.value.firstOrNull()
        val isDefaultTrigger = originX == 0.5f && originY == 0.64f && targetX == 0.5f && targetY == 0.30f
        val handAim = if (type == KiAttackType.KAMEHAMEHA && isDefaultTrigger) {
            HandPointingUtils.resolveHandsAim(_trackedPose.value, _poseSettings.value.confidenceThreshold)
        } else {
            null
        }

        val resolvedOriginX = handAim?.origin?.x ?: if (originX == 0.5f && face != null) face.centerX else originX
        val resolvedOriginY = handAim?.origin?.y ?: if (originY == 0.64f && face != null) (face.bottom + 0.14f).coerceAtMost(0.86f) else originY
        val resolvedTargetX = handAim?.target?.x ?: targetX
        val resolvedTargetY = handAim?.target?.y ?: targetY
        val resolvedFollowHands = followHands || (type == KiAttackType.KAMEHAMEHA && isDefaultTrigger)

        val instance = ActiveKiAttack(
            instanceId = attackInstanceCounter++,
            type = type,
            startTimeMs = now,
            originX = resolvedOriginX,
            originY = resolvedOriginY,
            targetX = resolvedTargetX,
            targetY = resolvedTargetY,
            followHands = resolvedFollowHands,
        )
        _activeAttacks.update { current -> (current + instance).takeLast(4) }
        soundEngine.playKiAttackSound(type)
        return true
    }

    fun toggleFavoriteAttack(type: KiAttackType) {
        _favoriteAttacks.update { current ->
            if (current.contains(type)) {
                if (current.size > 1) current - type else current
            } else {
                (current + type).takeLast(5)
            }
        }
    }

    fun toggleFrontCamera() {
        _cameraState.update { it.copy(isFrontCamera = !it.isFrontCamera, zoomRatio = 1.0f) }
        _trackedFaces.value = emptyList()
    }

    fun setVideoMode(videoMode: Boolean) {
        if (_cameraState.value.isRecording) return
        _cameraState.update { it.copy(isVideoMode = videoMode) }
    }

    fun cycleFlashMode() {
        _cameraState.update { state ->
            val next = when (state.flashMode) {
                ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                else -> ImageCapture.FLASH_MODE_OFF
            }
            state.copy(flashMode = next)
        }
    }

    fun setZoomRatio(zoom: Float) {
        _cameraState.update { state ->
            state.copy(zoomRatio = zoom.coerceIn(state.minZoom, state.maxZoom))
        }
    }

    fun updateZoomBounds(minZoom: Float, maxZoom: Float) {
        _cameraState.update { state ->
            state.copy(
                minZoom = minZoom.coerceAtLeast(1.0f),
                maxZoom = maxZoom.coerceIn(1.0f, 8.0f),
                zoomRatio = state.zoomRatio.coerceIn(minZoom.coerceAtLeast(1.0f), maxZoom.coerceIn(1.0f, 8.0f)),
            )
        }
    }

    fun cycleTimerSeconds() {
        _cameraState.update { state ->
            val next = when (state.timerSeconds) {
                0 -> 3
                3 -> 5
                5 -> 10
                else -> 0
            }
            state.copy(timerSeconds = next)
        }
    }

    fun toggleGrid() {
        _cameraState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun toggleSound() {
        val next = !_cameraState.value.soundEnabled
        soundEngine.isEnabled = next
        _cameraState.update { it.copy(soundEnabled = next) }
    }

    fun setCountdownRemaining(seconds: Int) {
        _cameraState.update { it.copy(countdownRemaining = seconds) }
    }

    fun setRecordingState(recording: Boolean) {
        _cameraState.update { it.copy(isRecording = recording, recordingSeconds = 0) }
        recordingTimerJob?.cancel()
        if (recording) {
            recordingTimerJob = viewModelScope.launch {
                while (isActive) {
                    delay(1000L)
                    _cameraState.update { it.copy(recordingSeconds = it.recordingSeconds + 1) }
                }
            }
        }
    }

    fun showCameraBanner(message: String) {
        _cameraState.update { it.copy(statusBanner = message) }
        viewModelScope.launch {
            delay(2600L)
            _cameraState.update { state ->
                if (state.statusBanner == message) state.copy(statusBanner = null) else state
            }
        }
    }

    fun startTransformationSequence(
        targetForm: TransformationForm,
        autoRecord: Boolean,
        skipNormalStage: Boolean = false,
        onStartRecording: () -> Unit,
        onStopRecording: () -> Unit,
    ) {
        sequenceJob?.cancel()
        val resolvedTarget = if (targetForm == TransformationForm.NORMAL) TransformationForm.SSJ1 else targetForm

        sequenceJob = viewModelScope.launch {
            if (autoRecord && !_cameraState.value.isRecording) {
                onStartRecording()
            }

            val stages = if (skipNormalStage) {
                listOf(
                    TransformationStage.STAGE_2_FLASH,
                    TransformationStage.STAGE_3_SURGE,
                    TransformationStage.STAGE_4_AURA_EXPAND,
                    TransformationStage.STAGE_5_LIGHTNING,
                    TransformationStage.STAGE_6_ASCENDED,
                )
            } else {
                listOf(
                    TransformationStage.STAGE_1_NORMAL,
                    TransformationStage.STAGE_2_FLASH,
                    TransformationStage.STAGE_3_SURGE,
                    TransformationStage.STAGE_4_AURA_EXPAND,
                    TransformationStage.STAGE_5_LIGHTNING,
                    TransformationStage.STAGE_6_ASCENDED,
                )
            }

            for (stage in stages) {
                when (stage) {
                    TransformationStage.STAGE_2_FLASH -> soundEngine.playTransformationFlash()
                    TransformationStage.STAGE_3_SURGE -> soundEngine.playPowerUpBurst(false)
                    TransformationStage.STAGE_5_LIGHTNING -> soundEngine.playLightningCrackle()
                    TransformationStage.STAGE_6_ASCENDED -> soundEngine.playPowerUpBurst(resolvedTarget.isDivine)
                    else -> Unit
                }

                val steps = (stage.durationMs / 40L).toInt().coerceAtLeast(1)
                for (s in 0..steps) {
                    val progress = s.toFloat() / steps.toFloat()
                    _sequenceState.value = TransformationSequenceState(
                        isRunning = true,
                        targetForm = resolvedTarget,
                        stage = stage,
                        stageProgress = progress,
                        autoRecord = autoRecord,
                    )
                    delay(40L)
                }
            }

            _effectConfig.value = EffectConfig.fromTransformation(resolvedTarget)
            _sequenceState.value = TransformationSequenceState(isRunning = false, targetForm = resolvedTarget)

            if (autoRecord) {
                delay(250L)
                onStopRecording()
            }
            showCameraBanner("${resolvedTarget.displayName} Transformation Complete!")
        }
    }

    fun cancelTransformationSequence() {
        sequenceJob?.cancel()
        _sequenceState.value = TransformationSequenceState(isRunning = false)
    }

    fun createVideoOutputFile(prefix: String = "DRAGON_VID"): File = repository.createNewVideoFile(prefix)

    fun savePhotoBitmap(bitmap: Bitmap) {
        viewModelScope.launch {
            val cfg = _effectConfig.value
            val latestAttack = _activeAttacks.value.lastOrNull()?.type
            repository.saveCompositedPhoto(
                bitmap = bitmap,
                transformationId = cfg.transformation.id,
                kiAttackId = latestAttack?.id,
                title = "${cfg.transformation.shortCode} Snapshot",
            )
            showCameraBanner("Saved ${cfg.transformation.shortCode} photo to Gallery")
        }
    }

    fun registerRecordedVideo(videoFile: File, isTransformationSeq: Boolean = false) {
        viewModelScope.launch {
            val cfg = _effectConfig.value
            val latestAttack = _activeAttacks.value.lastOrNull()?.type
            val title = if (isTransformationSeq) {
                "${cfg.transformation.shortCode} Transformation"
            } else {
                "${cfg.transformation.shortCode} Video"
            }
            val item = repository.registerRecordedVideo(
                videoFile = videoFile,
                transformationId = cfg.transformation.id,
                kiAttackId = latestAttack?.id,
                title = title,
            )
            // Automatically offer it in Studio too if Studio has no video selected yet
            if (_studioState.value.sourceUri == null) {
                _studioState.update {
                    it.copy(
                        sourceUri = Uri.fromFile(File(item.filePath)),
                        sourceTitle = item.title,
                    )
                }
            }
            showCameraBanner("Saved video to Gallery")
        }
    }

    fun saveCustomPreset(name: String) {
        viewModelScope.launch {
            repository.savePreset(name, _effectConfig.value)
        }
    }

    fun applyPreset(preset: EffectPresetEntity) {
        val form = TransformationForm.fromId(preset.transformationId)
        _effectConfig.value = EffectConfig(
            transformation = form,
            useCustomAuraColor = preset.useCustomColor,
            customAuraColor = preset.auraColorHex,
            energyIntensity = preset.energyIntensity,
            lightningIntensity = preset.lightningIntensity,
            glowStrength = preset.glowStrength,
            particleDensity = preset.particleDensity,
            backgroundEffect = BackgroundEffectType.fromId(preset.backgroundEffectId),
            animationSpeed = preset.animationSpeed,
        )
    }

    fun deletePreset(id: Long) {
        viewModelScope.launch { repository.deletePreset(id) }
    }

    fun deleteMedia(item: MediaEntity) {
        viewModelScope.launch { repository.deleteMedia(item) }
    }

    suspend fun saveToDeviceGallery(item: MediaEntity): Boolean = repository.saveToDeviceGallery(item)

    fun buildShareIntent(item: MediaEntity) = repository.buildShareIntent(item)

    // Video Studio methods
    fun loadVideoIntoStudio(uri: Uri, title: String, transformationId: String? = null) {
        val form = transformationId?.let { TransformationForm.fromId(it) } ?: _studioState.value.effectConfig.transformation
        _studioState.update {
            it.copy(
                sourceUri = uri,
                sourceTitle = title,
                effectConfig = EffectConfig.fromTransformation(form),
                statusMessage = null,
                exportedItem = null,
            )
        }
    }

    fun updateStudioState(transform: (StudioUiState) -> StudioUiState) {
        _studioState.update(transform)
    }

    fun exportStudioVideo() {
        val state = _studioState.value
        val uri = state.sourceUri ?: return
        if (state.isExporting) return

        val outFile = repository.createNewVideoFile("DRAGON_STUDIO")
        _studioState.update { it.copy(isExporting = true, exportProgress = 0f, statusMessage = "Rendering anime effects...") }

        if (state.soundFxEnabled) {
            soundEngine.playPowerUpBurst(state.effectConfig.transformation.isDivine)
        }

        videoExportEngine.exportVideo(
            inputUri = uri,
            outputFile = outFile,
            effectConfig = state.effectConfig,
            kiAttack = state.kiAttack,
            colorGrade = state.colorGrade,
            transition = state.transition,
            includeSyntheticAudioEffects = state.soundFxEnabled,
            scope = viewModelScope,
            onProgress = { prog ->
                _studioState.update { it.copy(exportProgress = prog) }
            },
            onCompleted = { file ->
                viewModelScope.launch {
                    val saved = repository.registerRecordedVideo(
                        videoFile = file,
                        transformationId = state.effectConfig.transformation.id,
                        kiAttackId = state.kiAttack?.id,
                        title = "${state.effectConfig.transformation.shortCode} Studio Edit",
                        isExportedFromStudio = true,
                    )
                    _studioState.update {
                        it.copy(
                            isExporting = false,
                            exportProgress = 1f,
                            statusMessage = "Export complete! Saved to Gallery.",
                            exportedItem = saved,
                        )
                    }
                }
            },
            onError = { err ->
                _studioState.update {
                    it.copy(
                        isExporting = false,
                        exportProgress = 0f,
                        statusMessage = "Export error: $err",
                    )
                }
            },
        )
    }

    fun cancelStudioExport() {
        videoExportEngine.cancel()
        _studioState.update { it.copy(isExporting = false, exportProgress = 0f, statusMessage = "Export cancelled") }
    }

    override fun onCleared() {
        super.onCleared()
        videoExportEngine.cancel()
    }
}
