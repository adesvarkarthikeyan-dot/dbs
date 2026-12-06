package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.data.MediaEntity
import com.example.model.MediaType
import com.example.model.TransformationForm
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepVoid
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.GodCyan
import com.example.ui.theme.KiGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SaiyanOrange
import com.example.ui.theme.ScouterGreen
import com.example.viewmodel.DragonCamViewModel
import kotlinx.coroutines.launch
import java.io.File

private enum class GalleryFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    STUDIO("Studio"),
}

@Composable
fun GalleryScreen(
    viewModel: DragonCamViewModel,
    onOpenCamera: () -> Unit,
    onEditInStudio: (MediaEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allMedia by viewModel.mediaItems.collectAsStateWithLifecycle()
    var filterIdx by remember { mutableIntStateOf(0) }
    var inspectingItem by remember { mutableStateOf<MediaEntity?>(null) }

    val filtered = remember(allMedia, filterIdx) {
        when (filterIdx) {
            1 -> allMedia.filter { it.mediaType == MediaType.PHOTO.id }
            2 -> allMedia.filter { it.mediaType == MediaType.VIDEO.id }
            3 -> allMedia.filter { it.isExportedFromStudio }
            else -> allMedia
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DeepVoid)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("DRAGON GALLERY", style = MaterialTheme.typography.headlineMedium, color = Color.White)
                Text(
                    text = "${allMedia.size} local captures stored",
                    style = MaterialTheme.typography.labelSmall,
                    color = ScouterGreen,
                )
            }
        }

        // Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GalleryFilter.entries.forEachIndexed { idx, filter ->
                val active = filterIdx == idx
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) SaiyanOrange else ElevatedPanel,
                    border = BorderStroke(1.dp, if (active) KiGold else CardBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { filterIdx = idx }
                        .testTag("gallery_filter_${filter.name.lowercase()}"),
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) DeepVoid else Color.White,
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        tint = GodCyan,
                        modifier = Modifier.size(56.dp),
                    )
                    Text(
                        text = "No Dragon Cam Captures Yet",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Text(
                        text = "Snap Super Saiyan photos or record transformation videos in Camera to build your local anime vault.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onOpenCamera,
                        colors = ButtonDefaults.buttonColors(containerColor = SaiyanOrange, contentColor = DeepVoid),
                        modifier = Modifier.testTag("gallery_empty_camera_button"),
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("OPEN CAMERA")
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(156.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(filtered, key = { it.id }) { item ->
                    val form = TransformationForm.fromId(item.transformationId)
                    val isVideo = item.mediaType == MediaType.VIDEO.id

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, form.composePrimaryColor().copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.82f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { inspectingItem = item }
                            .testTag("gallery_item_${item.id}"),
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            val thumbSource = item.thumbnailPath?.let { File(it) } ?: File(item.filePath)
                            AsyncImage(
                                model = thumbSource,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Transparent, DeepVoid.copy(alpha = 0.9f))
                                        )
                                    ),
                            )

                            if (isVideo) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(DeepVoid.copy(alpha = 0.72f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Play Video",
                                        tint = KiGold,
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = DeepVoid.copy(alpha = 0.78f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(8.dp),
                            ) {
                                Text(
                                    text = form.shortCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = form.composePrimaryColor(),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp),
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1,
                                )
                                if (isVideo && item.durationMs > 0L) {
                                    val secs = (item.durationMs / 1000L).toInt()
                                    Text(
                                        text = String.format("%02d:%02d", secs / 60, secs % 60),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GodCyan,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingItem?.let { item ->
        MediaInspectorDialog(
            item = item,
            onDismiss = { inspectingItem = null },
            onSaveToDevice = {
                scope.launch {
                    val ok = viewModel.saveToDeviceGallery(item)
                    Toast.makeText(
                        context,
                        if (ok) "Saved to Device Gallery" else "Could not export to Device Gallery",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onShare = {
                viewModel.buildShareIntent(item)?.let { intent ->
                    context.startActivity(android.content.Intent.createChooser(intent, "Share Dragon Cam Media"))
                }
            },
            onEditInStudio = {
                inspectingItem = null
                onEditInStudio(item)
            },
            onDelete = {
                viewModel.deleteMedia(item)
                inspectingItem = null
            },
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun MediaInspectorDialog(
    item: MediaEntity,
    onDismiss: () -> Unit,
    onSaveToDevice: () -> Unit,
    onShare: () -> Unit,
    onEditInStudio: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val isVideo = item.mediaType == MediaType.VIDEO.id
    val exoPlayer = remember(item.id) {
        if (isVideo) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(item.filePath))))
                repeatMode = Player.REPEAT_MODE_ALL
                prepare()
                playWhenReady = true
            }
        } else null
    }

    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer?.release() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(DeepVoid),
            color = DeepVoid,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(item.title, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close Viewer", tint = Color.White)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(ObsidianSurface),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isVideo && exoPlayer != null) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = true
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        AsyncImage(
                            model = File(item.filePath),
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onSaveToDevice,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", modifier = Modifier.size(18.dp))
                    }
                }

                if (isVideo) {
                    Button(
                        onClick = onEditInStudio,
                        colors = ButtonDefaults.buttonColors(containerColor = SaiyanOrange, contentColor = DeepVoid),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.MovieCreation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("EDIT IN VIDEO STUDIO", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
