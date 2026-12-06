package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.KiAttackType
import com.example.ui.components.DragonFxCanvas
import com.example.ui.theme.CardBorder
import com.example.ui.theme.DeepVoid
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.KiGold
import com.example.ui.theme.ObsidianSurface
import com.example.viewmodel.DragonCamViewModel

@Composable
fun KiAttacksScreen(
    viewModel: DragonCamViewModel,
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val effectConfig by viewModel.effectConfig.collectAsStateWithLifecycle()
    val activeAttacks by viewModel.activeAttacks.collectAsStateWithLifecycle()
    val favoriteAttacks by viewModel.favoriteAttacks.collectAsStateWithLifecycle()
    var selectedAttack by remember { mutableStateOf(KiAttackType.KAMEHAMEHA) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DeepVoid)
            .statusBarsPadding(),
    ) {
        // Interactive Ki Attack Test Arena
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF0D1426),
                            selectedAttack.composeSecondaryColor().copy(alpha = 0.22f),
                            DeepVoid,
                        )
                    )
                )
                .pointerInput(selectedAttack) {
                    detectTapGestures { offset ->
                        val nx = (offset.x / size.width.toFloat()).coerceIn(0.08f, 0.92f)
                        val ny = (offset.y / size.height.toFloat()).coerceIn(0.08f, 0.92f)
                        viewModel.triggerKiAttack(
                            type = selectedAttack,
                            originX = 0.5f,
                            originY = 0.78f,
                            targetX = nx,
                            targetY = ny,
                        )
                    }
                }
                .testTag("ki_attack_arena"),
        ) {
            DragonFxCanvas(
                config = effectConfig,
                faces = emptyList(),
                activeAttacks = activeAttacks,
                modifier = Modifier.fillMaxSize(),
            )

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(14.dp),
            ) {
                Text(
                    text = selectedAttack.displayName.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = selectedAttack.composePrimaryColor(),
                )
                Text(
                    text = "Tap anywhere in the arena to aim & fire",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { viewModel.triggerKiAttack(selectedAttack) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = selectedAttack.composePrimaryColor(),
                        contentColor = DeepVoid,
                    ),
                    modifier = Modifier.testTag("fire_selected_ki_button"),
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("FIRE!", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onOpenCamera,
                    colors = ButtonDefaults.buttonColors(containerColor = ElevatedPanel, contentColor = Color.White),
                ) {
                    Text("CAMERA HUD", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Text(
            text = "SIGNATURE KI ARSENAL (PIN UP TO 5 TO CAMERA)",
            style = MaterialTheme.typography.labelSmall,
            color = KiGold,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(KiAttackType.entries, key = { it.id }) { attack ->
                val isSelected = selectedAttack == attack
                val isPinned = favoriteAttacks.contains(attack)

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isSelected) attack.composePrimaryColor().copy(alpha = 0.14f) else ObsidianSurface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) attack.composePrimaryColor() else CardBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            selectedAttack = attack
                            viewModel.triggerKiAttack(attack)
                        }
                        .testTag("ki_card_${attack.id}"),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        listOf(Color.White, attack.composePrimaryColor(), attack.composeSecondaryColor())
                                    )
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = DeepVoid,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = attack.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) attack.composePrimaryColor() else Color.White,
                            )
                            Text(
                                text = attack.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { viewModel.toggleFavoriteAttack(attack) },
                            modifier = Modifier.testTag("pin_ki_${attack.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (isPinned) "Pinned to Camera" else "Pin to Camera",
                                tint = if (isPinned) KiGold else Color.White.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }
        }
    }
}
