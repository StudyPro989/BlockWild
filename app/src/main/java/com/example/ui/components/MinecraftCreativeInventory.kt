package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.block.BlockCategory
import com.example.engine.block.BlockType
import com.example.engine.block.GunCatalog
import com.example.engine.block.ItemType
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerInventory
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MossStoneSurface
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment

private enum class CreativeTab(val label: String) {
    ALL("All"),
    NATURAL("Natural"),
    WOOD("Timber"),
    MINERALS("Minerals"),
    BUILDING("Building"),
    SPECIAL("Special"),
    FIREARMS("Guns & Ammo"),
    GEAR_FOOD("Tools & Food")
}

/**
 * Minecraft-styled Creative Inventory Modal with Category Tabs, Search, 8-col Grid, Hotbar, and Trash Slot.
 */
@Composable
fun MinecraftCreativeInventoryModal(
    slots: List<ItemStack?>,
    selectedHotbarSlot: Int,
    onSwapSlots: (Int, Int) -> Unit,
    onAssignCreativeItemId: (Int, Int) -> Unit,
    onClearSlot: (Int) -> Unit,
    onSelectHotbarSlot: (Int) -> Unit,
    onClose: () -> Unit
) {
    var activeTab by remember { mutableStateOf(CreativeTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var pickedCreativeItemId by remember { mutableStateOf<Int?>(null) }
    var selectedHotbarForSwap by remember { mutableStateOf<Int?>(null) }

    val catalogIds = remember(activeTab, searchQuery) {
        val allIds = BlockType.placeableCatalog.map { it.id.toInt() } +
            ItemType.allNonBlockItems.map { it.id }
        allIds.filter { id ->
            val block = BlockType.fromItemId(id)
            val item = ItemType.fromId(id)
            val isGunOrAmmo = GunCatalog.isFirearm(item) || GunCatalog.isAmmoOrPowder(item)
            val tabOk = when (activeTab) {
                CreativeTab.ALL -> true
                CreativeTab.NATURAL -> block?.category == BlockCategory.NATURAL
                CreativeTab.WOOD -> block?.category == BlockCategory.WOOD
                CreativeTab.MINERALS -> block?.category == BlockCategory.MINERALS
                CreativeTab.BUILDING -> block?.category == BlockCategory.BUILDING
                CreativeTab.SPECIAL -> block?.category == BlockCategory.SPECIAL
                CreativeTab.FIREARMS -> isGunOrAmmo
                CreativeTab.GEAR_FOOD -> block == null && !isGunOrAmmo
            }
            val queryOk = searchQuery.isBlank() ||
                ItemType.displayNameFor(id).contains(searchQuery.trim(), ignoreCase = true)
            tabOk && queryOk
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center
    ) {
        MinecraftWindowCard(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = "Creative Catalog",
                            style = MaterialTheme.typography.titleLarge,
                            color = WarmParchment
                        )
                        if (pickedCreativeItemId != null) {
                            Surface(
                                color = MossEmerald.copy(alpha = 0.25f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, SunlitAmber)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    ItemIdIcon(itemId = pickedCreativeItemId!!, size = 18.dp)
                                    Text(
                                        text = "${ItemType.displayNameFor(pickedCreativeItemId!!)} → tap hotbar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SunlitAmber
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        color = McSlotRecessedBg,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, StoneBorder),
                        modifier = Modifier.width(190.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = null, tint = MutedLichen, modifier = Modifier.size(16.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text("Search items...", style = MaterialTheme.typography.labelSmall, color = MutedLichen)
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.labelMedium.copy(color = WarmParchment),
                                    cursorBrush = SolidColor(SunlitAmber),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_inventory_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = WarmParchment)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CreativeTab.entries.forEach { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MossEmerald),
                            modifier = Modifier.height(34.dp)
                        )
                    }
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    contentPadding = PaddingValues(2.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .weight(1f)
                        .background(MossStoneSurface, RoundedCornerShape(8.dp))
                        .border(1.dp, StoneBorder, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    items(catalogIds, key = { it }) { itemId ->
                        val picked = pickedCreativeItemId == itemId
                        MinecraftSlotBox(
                            stack = ItemStack(itemId, 1),
                            hideCount = true,
                            selected = picked,
                            accentAmber = picked,
                            onTap = {
                                onAssignCreativeItemId(itemId, selectedHotbarSlot)
                                pickedCreativeItemId = itemId
                                selectedHotbarForSwap = null
                            },
                            onLongPress = {
                                onAssignCreativeItemId(itemId, selectedHotbarSlot)
                                pickedCreativeItemId = itemId
                            },
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("creative_item_$itemId")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until PlayerInventory.HOTBAR_SIZE) {
                        val stack = slots.getOrNull(i)
                        val isHighlighted = selectedHotbarForSwap == i ||
                            (pickedCreativeItemId != null && selectedHotbarSlot == i)
                        MinecraftSlotBox(
                            stack = stack,
                            hideCount = true,
                            selected = isHighlighted || selectedHotbarSlot == i,
                            accentAmber = isHighlighted || selectedHotbarSlot == i,
                            slotNumberHint = i + 1,
                            onTap = {
                                val chosen = pickedCreativeItemId
                                if (chosen != null) {
                                    onAssignCreativeItemId(chosen, i)
                                    onSelectHotbarSlot(i)
                                    pickedCreativeItemId = null
                                } else if (selectedHotbarForSwap == null) {
                                    selectedHotbarForSwap = i
                                    onSelectHotbarSlot(i)
                                } else {
                                    onSwapSlots(selectedHotbarForSwap!!, i)
                                    selectedHotbarForSwap = null
                                }
                            },
                            onLongPress = {
                                onClearSlot(i)
                            },
                            modifier = Modifier
                                .size(46.dp)
                                .testTag("inv_hotbar_slot_$i")
                        )
                    }

                    Surface(
                        color = CrimsonHeart.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, CrimsonHeart.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .size(46.dp)
                            .clickable {
                                val idx = selectedHotbarForSwap ?: selectedHotbarSlot
                                onClearSlot(idx)
                                selectedHotbarForSwap = null
                                pickedCreativeItemId = null
                            }
                            .testTag("creative_trash_slot")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Clear Slot",
                                tint = CrimsonHeart
                            )
                        }
                    }
                }
            }
        }
    }
}
