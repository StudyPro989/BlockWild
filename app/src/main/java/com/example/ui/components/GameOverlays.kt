package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.player.GameMode
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerInventory
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.HudGlass
import com.example.ui.theme.HudSlotBg
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MossStoneSurface
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.SlateTimber
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment

@Composable
fun InventoryModal(
    gameMode: GameMode,
    slots: List<ItemStack?>,
    selectedHotbarSlot: Int,
    onSwapSlots: (Int, Int) -> Unit,
    onAssignCreativeItemId: (Int, Int) -> Unit,
    onSelectHotbarSlot: (Int) -> Unit,
    onClose: () -> Unit
) {
    var selectedSlotForSwap by remember { mutableStateOf<Int?>(null) }
    var creativeCatalogItemId by remember { mutableStateOf<Int?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateTimber),
            border = BorderStroke(1.5.dp, StoneBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.inventory_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = WarmParchment
                        )
                        Text(
                            text = if (gameMode == GameMode.CREATIVE) {
                                stringResource(R.string.inventory_hotbar_hint)
                            } else {
                                "Tap any two slots to move or swap items"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedLichen
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_inventory_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_back), tint = WarmParchment)
                    }
                }

                // Hotbar Row (slots 0..7)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (i in 0 until PlayerInventory.HOTBAR_SIZE) {
                        val stack = slots.getOrNull(i)
                        val isHighlighted = selectedSlotForSwap == i || (creativeCatalogItemId != null && selectedHotbarSlot == i)
                        InventorySlotBox(
                            stack = stack,
                            selected = isHighlighted || selectedHotbarSlot == i,
                            accentAmber = isHighlighted,
                            onClick = {
                                val chosenId = creativeCatalogItemId
                                if (chosenId != null && gameMode == GameMode.CREATIVE) {
                                    onAssignCreativeItemId(chosenId, i)
                                    onSelectHotbarSlot(i)
                                    creativeCatalogItemId = null
                                } else if (selectedSlotForSwap == null) {
                                    selectedSlotForSwap = i
                                    onSelectHotbarSlot(i)
                                } else {
                                    onSwapSlots(selectedSlotForSwap!!, i)
                                    selectedSlotForSwap = null
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(58.dp)
                                .testTag("inv_hotbar_slot_$i")
                        )
                    }
                }

                // Pack Grid (Survival) OR Full Creative Block & Item Catalog (Creative)
                if (gameMode == GameMode.CREATIVE) {
                    val catalogIds = remember {
                        BlockType.placeableCatalog.map { it.id.toInt() } +
                            ItemType.allNonBlockItems.map { it.id }
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 116.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(catalogIds, key = { it }) { itemId ->
                            val picked = creativeCatalogItemId == itemId
                            Row(
                                modifier = Modifier
                                    .height(52.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) MossEmerald.copy(alpha = 0.35f) else MossStoneSurface)
                                    .border(
                                        1.dp,
                                        if (picked) SunlitAmber else StoneBorder,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        onAssignCreativeItemId(itemId, selectedHotbarSlot)
                                        creativeCatalogItemId = itemId
                                    }
                                    .padding(horizontal = 8.dp)
                                    .testTag("creative_item_$itemId"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ItemIdIcon(itemId = itemId, size = 26.dp)
                                Text(
                                    text = ItemType.displayNameFor(itemId),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = WarmParchment,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    val packIndices = remember { (PlayerInventory.HOTBAR_SIZE until PlayerInventory.TOTAL_SLOTS).toList() }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(8),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(packIndices) { slotIdx ->
                            val stack = slots.getOrNull(slotIdx)
                            val isChosen = selectedSlotForSwap == slotIdx
                            InventorySlotBox(
                                stack = stack,
                                selected = isChosen,
                                accentAmber = isChosen,
                                onClick = {
                                    if (selectedSlotForSwap == null) {
                                        if (stack != null) selectedSlotForSwap = slotIdx
                                    } else {
                                        onSwapSlots(selectedSlotForSwap!!, slotIdx)
                                        selectedSlotForSwap = null
                                    }
                                },
                                modifier = Modifier
                                    .height(58.dp)
                                    .testTag("inv_pack_slot_$slotIdx")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InventorySlotBox(
    stack: ItemStack?,
    selected: Boolean,
    accentAmber: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = when {
        accentAmber -> SunlitAmber
        selected -> MossEmerald
        else -> StoneBorder
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(HudSlotBg)
            .border(if (selected || accentAmber) 2.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center
    ) {
        if (stack != null) {
            ItemStackIcon(stack = stack, size = 28.dp)
            if (stack.maxStack > 1) {
                Text(
                    text = stack.count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = WarmParchment,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .background(HudGlass, RoundedCornerShape(4.dp))
                        .padding(horizontal = 3.dp)
                )
            }
        }
    }
}

@Composable
fun PauseModal(
    worldName: String,
    currentMode: GameMode,
    onResume: () -> Unit,
    onSaveWorld: () -> Unit,
    onToggleMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onExitToMenu: () -> Unit
) {
    val nextMode = if (currentMode == GameMode.SURVIVAL) GameMode.CREATIVE else GameMode.SURVIVAL
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.78f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateTimber),
            border = BorderStroke(1.5.dp, StoneBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(min = 320.dp, max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(R.string.pause_title), style = MaterialTheme.typography.headlineMedium)
                Text(worldName, style = MaterialTheme.typography.bodyMedium, color = SunlitAmber)

                Spacer(Modifier.height(4.dp))

                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = MossEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_resume_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_resume))
                }

                OutlinedButton(
                    onClick = onSaveWorld,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_save_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, tint = SunlitAmber)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_save_world), color = WarmParchment)
                }

                OutlinedButton(
                    onClick = onToggleMode,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_toggle_mode_button")
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = MossEmerald)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_toggle_mode, nextMode.label), color = WarmParchment)
                }

                OutlinedButton(
                    onClick = onOpenSettings,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, tint = MutedLichen)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_settings), color = WarmParchment)
                }

                OutlinedButton(
                    onClick = onExitToMenu,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("pause_exit_button")
                ) {
                    Icon(Icons.Filled.ExitToApp, contentDescription = null, tint = MutedLichen)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.pause_exit), color = WarmParchment)
                }
            }
        }
    }
}
