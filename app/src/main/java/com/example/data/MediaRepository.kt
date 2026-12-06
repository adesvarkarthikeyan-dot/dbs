package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.model.EffectConfig
import com.example.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MediaRepository(
    private val context: Context,
    private val dao: DragonCamDao,
) {
    private val mediaDir: File by lazy {
        File(context.filesDir, "dragon_cam_media").apply { mkdirs() }
    }

    val allMedia: Flow<List<MediaEntity>> = dao.observeAllMedia()
    val allPresets: Flow<List<EffectPresetEntity>> = dao.observePresets()

    fun createNewVideoFile(prefix: String = "DRAGON_VID"): File {
        return File(mediaDir, "${prefix}_${System.currentTimeMillis()}.mp4")
    }

    suspend fun saveCompositedPhoto(
        bitmap: Bitmap,
        transformationId: String,
        kiAttackId: String?,
        title: String,
    ): MediaEntity = withContext(Dispatchers.IO) {
        val file = File(mediaDir, "DRAGON_IMG_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }
        val entity = MediaEntity(
            filePath = file.absolutePath,
            thumbnailPath = file.absolutePath,
            mediaType = MediaType.PHOTO.id,
            title = title,
            transformationId = transformationId,
            kiAttackId = kiAttackId,
        )
        val id = dao.insertMedia(entity)
        entity.copy(id = id)
    }

    suspend fun registerRecordedVideo(
        videoFile: File,
        transformationId: String,
        kiAttackId: String?,
        title: String,
        isExportedFromStudio: Boolean = false,
    ): MediaEntity = withContext(Dispatchers.IO) {
        var durationMs = 0L
        var thumbPath: String? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(videoFile.absolutePath)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            if (frame != null) {
                val thumbFile = File(mediaDir, "THUMB_${System.currentTimeMillis()}.jpg")
                FileOutputStream(thumbFile).use { out ->
                    frame.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                thumbPath = thumbFile.absolutePath
            }
        } catch (_: Throwable) {
            // Fallback if frame extraction fails
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }

        val entity = MediaEntity(
            filePath = videoFile.absolutePath,
            thumbnailPath = thumbPath,
            mediaType = MediaType.VIDEO.id,
            title = title,
            transformationId = transformationId,
            kiAttackId = kiAttackId,
            durationMs = durationMs,
            isExportedFromStudio = isExportedFromStudio,
        )
        val id = dao.insertMedia(entity)
        entity.copy(id = id)
    }

    suspend fun deleteMedia(item: MediaEntity) = withContext(Dispatchers.IO) {
        runCatching { File(item.filePath).delete() }
        item.thumbnailPath?.let { path ->
            if (path != item.filePath) runCatching { File(path).delete() }
        }
        dao.deleteMediaById(item.id)
    }

    suspend fun saveToDeviceGallery(item: MediaEntity): Boolean = withContext(Dispatchers.IO) {
        val file = File(item.filePath)
        if (!file.exists()) return@withContext false
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext false
        }
        val isVideo = item.mediaType == MediaType.VIDEO.id
        val collection = if (isVideo) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
            put(MediaStore.MediaColumns.MIME_TYPE, if (isVideo) "video/mp4" else "image/jpeg")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                if (isVideo) "${Environment.DIRECTORY_MOVIES}/DragonCam" else "${Environment.DIRECTORY_PICTURES}/DragonCam",
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri: Uri = resolver.insert(collection, values) ?: return@withContext false
        return@withContext try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (_: Throwable) {
            resolver.delete(uri, null, null)
            false
        }
    }

    fun buildShareIntent(item: MediaEntity): Intent? {
        val file = File(item.filePath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val mime = if (item.mediaType == MediaType.VIDEO.id) "video/mp4" else "image/jpeg"
        return Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun savePreset(name: String, config: EffectConfig) = withContext(Dispatchers.IO) {
        dao.insertPreset(
            EffectPresetEntity(
                name = name.trim().ifEmpty { config.transformation.displayName },
                transformationId = config.transformation.id,
                auraColorHex = config.effectivePrimaryColor(),
                useCustomColor = config.useCustomAuraColor,
                energyIntensity = config.energyIntensity,
                lightningIntensity = config.lightningIntensity,
                glowStrength = config.glowStrength,
                particleDensity = config.particleDensity,
                backgroundEffectId = config.backgroundEffect.id,
                animationSpeed = config.animationSpeed,
            )
        )
    }

    suspend fun deletePreset(id: Long) = withContext(Dispatchers.IO) {
        dao.deletePresetById(id)
    }
}
