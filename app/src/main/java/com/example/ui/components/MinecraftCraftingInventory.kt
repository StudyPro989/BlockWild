package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.block.ItemType
import com.example.engine.crafting.CraftingRecipe
import com.example.engine.crafting.CraftingSession
import com.example.engine.crafting.RecipeCategory
import com.example.engine.crafting.RecipeDatabase
import com.example.engine.crafting.SlotRef
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerInventory
import com.example.engine.player.PlayerSkin
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.DeepObsidian
import com.example.ui.theme.HarvestGold
import com.example.ui.theme.MossEmerald
import com.example.ui.theme.MossStoneSurface
import com.example.ui.theme.MutedLichen
import com.example.ui.theme.StoneBorder
import com.example.ui.theme.SunlitAmber
import com.example.ui.theme.WarmParchment

/**
 * Minecraft-styled Survival Inventory (Player Skin Portrait + 2x2 Crafting + Recipe Book + Pack/Hotbar)
 * OR 3x3 Crafting Table Workbench (Recipe Book + 3x3 Grid -> Output + Pack/Hotbar).
 */
@Composable
fun MinecraftCraftingInventoryModal(
    isWorkbench: Boolean,
    openRecipeBookInitially: Boolean,
    inventory: PlayerInventory,
    inventorySnapshot: List<ItemStack?>,
    selectedHotbarSlot: Int,
    health: Int,
    hunger: Int,
    selectedSkin: PlayerSkin = PlayerSkin.RANGER,
    onSelectHotbarSlot: (Int) -> Unit,
    onInventoryMutated: () -> Unit,
    onOpenSkinWardrobe: () -> Unit = {},
    onClose: () -> Unit
) {
    val gridWidth = if (isWorkbench) 3 else 2
    val session = remember(inventory, gridWidth) { CraftingSession(inventory, gridWidth) }
    var uiVersion by remember { mutableIntStateOf(0) }
    var showRecipeBook by remember(isWorkbench, openRecipeBookInitially) {
        mutableStateOf(openRecipeBookInitially)
    }
    var selectedCategory by remember { mutableStateOf<RecipeCategory?>(null) }
    var onlyCraftable by remember { mutableStateOf(false) }

    DisposableEffect(session) {
        onDispose {
            session.close()
            onInventoryMutated()
        }
    }

    fun refresh() {
        uiVersion++
        onInventoryMutated()
    }

    val versionSnap = uiVersion + inventorySnapshot.size
    val cursor = remember(versionSnap) { session.cursorStack }
    val matchedRecipe = remember(versionSnap) { session.currentMatch() }
    val previewRecipe = remember(versionSnap) { session.previewRecipe }
    val previewLayout = remember(previewRecipe, gridWidth) {
        previewRecipe?.layoutForGrid(gridWidth) ?: emptyList()
    }
    val placeOne = remember(versionSnap) { session.placeOneMode }
    val quickMove = remember(versionSnap) { session.quickMoveMode }
    val maxCraftCount = remember(versionSnap) {
        if (matchedRecipe != null) RecipeDatabase.maxCraftableTimesInGrid(session.craftGrid.toList()) else 0
    }
    val hasGridItems = remember(versionSnap) { session.craftGrid.any { it != null } }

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
                .widthIn(max = if (showRecipeBook) 880.dp else 560.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header: Title + Held Cursor Banner + +1 / SHIFT / Recipe Book / Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isWorkbench) "Crafting Table" else "Inventory",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = WarmParchment,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        HeldCursorBanner(
                            cursor = cursor,
                            emptyHint = "Tap move • Hold ½ / 1",
                            onReturnCursor = {
                                session.returnCursorToInventory()
                                refresh()
                            },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TouchModeTogglePill(
                            label = "+1",
                            active = placeOne,
                            accent = SunlitAmber,
                            onClick = {
                                session.placeOneMode = !session.placeOneMode
                                if (session.placeOneMode) session.quickMoveMode = false
                                refresh()
                            },
                            modifier = Modifier.testTag("place_one_toggle")
                        )
                        TouchModeTogglePill(
                            label = "SHIFT",
                            active = quickMove,
                            accent = MossEmerald,
                            onClick = {
                                session.quickMoveMode = !session.quickMoveMode
                                if (session.quickMoveMode) session.placeOneMode = false
                                refresh()
                            },
                            modifier = Modifier.testTag("quick_move_toggle")
                        )
                        IconButton(
                            onClick = { showRecipeBook = !showRecipeBook },
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (showRecipeBook) MossEmerald else McSlotRecessedBg)
                                .border(1.5.dp, if (showRecipeBook) SunlitAmber else StoneBorder, RoundedCornerShape(6.dp))
                                .testTag("recipe_book_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MenuBook,
                                contentDescription = "Toggle Recipe Book",
                                tint = WarmParchment
                            )
                        }
                        IconButton(
                            onClick = {
                                session.close()
                                refresh()
                                onClose()
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag(if (isWorkbench) "close_crafting_button" else "close_inventory_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = WarmParchment)
                        }
                    }
                }

                // Body: Optional Left Recipe Book Drawer + Right Character/Crafting & Pack/Hotbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AnimatedVisibility(visible = showRecipeBook) {
                        RecipeBookPanel(
                            isWorkbench = isWorkbench,
                            inventory = inventory,
                            uiVersion = versionSnap,
                            selectedCategory = selectedCategory,
                            onlyCraftable = onlyCraftable,
                            onSelectCategory = { selectedCategory = it },
                            onToggleOnlyCraftable = { onlyCraftable = !onlyCraftable },
                            onPickRecipe = { recipe ->
                                session.selectRecipeFromBook(recipe)
                                refresh()
                            },
                            modifier = Modifier
                                .width(270.dp)
                                .fillMaxHeight()
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Top Crafting Stage (Player Skin Portrait + 2x2 OR 3x3 Workbench Grid)
                        Surface(
                            color = MossStoneSurface.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, StoneBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (!isWorkbench) {
                                    ExplorerStatusMiniPanel(
                                        skin = selectedSkin,
                                        health = health,
                                        hunger = hunger,
                                        heldItem = inventory.getSlot(selectedHotbarSlot),
                                        onOpenSkinWardrobe = onOpenSkinWardrobe,
                                        modifier = Modifier.weight(0.46f)
                                    )
                                } else {
                                    Column(
                                        modifier = Modifier.weight(0.32f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "3×3 Bench",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = WarmParchment
                                        )
                                        Text(
                                            text = if (matchedRecipe != null) {
                                                "${matchedRecipe.outputName} ×${matchedRecipe.outputCount}"
                                            } else if (previewRecipe != null) {
                                                "Ghost: ${previewRecipe.outputName}"
                                            } else {
                                                "Tap recipes left or place materials"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (matchedRecipe != null) MossEmerald else MutedLichen,
                                            maxLines = 2
                                        )
                                    }
                                }

                                // Crafting Grid -> Arrow -> Output Slot
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (!isWorkbench) {
                                            Text(
                                                text = "Crafting",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MutedLichen
                                            )
                                        }
                                        val cellSize = if (isWorkbench) 40.dp else 44.dp
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            for (r in 0 until gridWidth) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    for (c in 0 until gridWidth) {
                                                        val idx = r * gridWidth + c
                                                        val stack = session.craftGrid.getOrNull(idx)
                                                        val ghostId = if (stack == null) previewLayout.getOrNull(idx) ?: 0 else 0
                                                        MinecraftSlotBox(
                                                            stack = stack,
                                                            ghostItemId = ghostId,
                                                            selected = false,
                                                            accentAmber = false,
                                                            onTap = {
                                                                session.tapSlot(SlotRef.CraftGrid(idx))
                                                                refresh()
                                                            },
                                                            onLongPress = {
                                                                session.longPressSlot(SlotRef.CraftGrid(idx))
                                                                refresh()
                                                            },
                                                            modifier = Modifier
                                                                .size(cellSize)
                                                                .testTag("craft_grid_slot_$idx")
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = null,
                                            tint = if (matchedRecipe != null) SunlitAmber else MutedLichen,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        if (hasGridItems || previewRecipe != null) {
                                            Surface(
                                                color = McSlotRecessedBg,
                                                shape = RoundedCornerShape(6.dp),
                                                border = BorderStroke(1.dp, StoneBorder),
                                                modifier = Modifier
                                                    .clickable {
                                                        session.clearGridToInventory()
                                                        refresh()
                                                    }
                                                    .testTag("craft_clear_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ClearAll,
                                                    contentDescription = "Clear Grid",
                                                    tint = MutedLichen,
                                                    modifier = Modifier
                                                        .padding(4.dp)
                                                        .size(16.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Output Slot + Craft All Badge
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        val previewOutput = matchedRecipe?.let {
                                            ItemStack(it.outputItemId, it.outputCount, ItemType.fromId(it.outputItemId)?.maxDurability ?: -1)
                                        }
                                        MinecraftSlotBox(
                                            stack = previewOutput,
                                            ghostItemId = if (previewOutput == null) (previewRecipe?.outputItemId ?: 0) else 0,
                                            selected = matchedRecipe != null,
                                            accentAmber = matchedRecipe != null,
                                            onTap = {
                                                if (session.tapOutput(craftAll = session.quickMoveMode)) {
                                                    refresh()
                                                }
                                            },
                                            onLongPress = {
                                                if (session.tapOutput(craftAll = true)) {
                                                    refresh()
                                                }
                                            },
                                            modifier = Modifier
                                                .size(54.dp)
                                                .testTag("craft_output_slot")
                                        )
                                        if (matchedRecipe != null && maxCraftCount >= 1) {
                                            Surface(
                                                color = MossEmerald,
                                                shape = RoundedCornerShape(5.dp),
                                                modifier = Modifier
                                                    .clickable {
                                                        if (session.tapOutput(craftAll = true)) {
                                                            refresh()
                                                        }
                                                    }
                                                    .testTag("craft_all_button")
                                            ) {
                                                Text(
                                                    text = if (maxCraftCount > 1) "Craft ×$maxCraftCount" else "Take",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WarmParchment,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Pack Storage (3x8 square slots: slots 8..31)
                        MinecraftSquareGrid(
                            rows = 3,
                            columns = PlayerInventory.HOTBAR_SIZE,
                            maxSlotSize = 46.dp,
                            spacing = 4.dp
                        ) { r, c, slotSize ->
                            val slotIdx = PlayerInventory.HOTBAR_SIZE + r * PlayerInventory.HOTBAR_SIZE + c
                            val stack = session.getStack(SlotRef.Inventory(slotIdx))
                            MinecraftSlotBox(
                                stack = stack,
                                selected = false,
                                accentAmber = false,
                                onTap = {
                                    session.tapSlot(SlotRef.Inventory(slotIdx))
                                    refresh()
                                },
                                onLongPress = {
                                    session.longPressSlot(SlotRef.Inventory(slotIdx))
                                    refresh()
                                },
                                modifier = Modifier
                                    .size(slotSize)
                                    .testTag("inv_pack_slot_$slotIdx")
                            )
                        }

                        HorizontalDivider(color = StoneBorder, thickness = 1.dp)

                        // Hotbar Row (1x8 square slots: slots 0..7)
                        MinecraftSquareGrid(
                            rows = 1,
                            columns = PlayerInventory.HOTBAR_SIZE,
                            maxSlotSize = 46.dp,
                            spacing = 4.dp
                        ) { _, col, slotSize ->
                            val stack = session.getStack(SlotRef.Inventory(col))
                            val isActiveHotbar = selectedHotbarSlot == col
                            MinecraftSlotBox(
                                stack = stack,
                                selected = isActiveHotbar,
                                accentAmber = isActiveHotbar,
                                slotNumberHint = col + 1,
                                onTap = {
                                    onSelectHotbarSlot(col)
                                    session.tapSlot(SlotRef.Inventory(col))
                                    refresh()
                                },
                                onLongPress = {
                                    onSelectHotbarSlot(col)
                                    session.longPressSlot(SlotRef.Inventory(col))
                                    refresh()
                                },
                                modifier = Modifier
                                    .size(slotSize)
                                    .testTag("inv_hotbar_slot_$col")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeBookPanel(
    isWorkbench: Boolean,
    inventory: PlayerInventory,
    uiVersion: Int,
    selectedCategory: RecipeCategory?,
    onlyCraftable: Boolean,
    onSelectCategory: (RecipeCategory?) -> Unit,
    onToggleOnlyCraftable: () -> Unit,
    onPickRecipe: (CraftingRecipe) -> Unit,
    modifier: Modifier = Modifier
) {
    val recipes = remember(isWorkbench, selectedCategory, onlyCraftable, uiVersion) {
        RecipeDatabase.craftingRecipes.filter { r ->
            val stationFit = isWorkbench || !r.requiresWorkbench
            val catOk = selectedCategory == null || r.category == selectedCategory
            val craftOk = !onlyCraftable || RecipeDatabase.canCraft(r, inventory)
            stationFit && catOk && craftOk
        }
    }

    Surface(
        color = MossStoneSurface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, StoneBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recipe Book",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = WarmParchment
                )
                TouchModeTogglePill(
                    label = if (onlyCraftable) "Craftable" else "All",
                    active = onlyCraftable,
                    accent = MossEmerald,
                    onClick = onToggleOnlyCraftable
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { onSelectCategory(null) },
                    label = { Text("All", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MossEmerald),
                    modifier = Modifier.height(32.dp)
                )
                RecipeCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MossEmerald),
                        modifier = Modifier.height(32.dp)
                    )
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("recipe_book_list")
            ) {
                items(recipes, key = { it.id }) { recipe ->
                    val canCraft = RecipeDatabase.canCraft(recipe, inventory)
                    Surface(
                        color = if (canCraft) McSlotRecessedBg else DeepObsidian.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(7.dp),
                        border = BorderStroke(
                            1.dp,
                            if (canCraft) MossEmerald.copy(alpha = 0.8f) else CrimsonHeart.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPickRecipe(recipe) }
                            .testTag("recipe_book_item_${recipe.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ItemIdIcon(itemId = recipe.outputItemId, size = 26.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${recipe.outputName} ×${recipe.outputCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (canCraft) WarmParchment else MutedLichen,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    recipe.ingredients.take(3).forEach { ing ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            ItemIdIcon(itemId = ing.itemId, size = 12.dp)
                                            Text(
                                                text = "×${ing.count}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (canCraft) MossEmerald else CrimsonHeart.copy(alpha = 0.85f)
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
    }
}

@Composable
private fun ExplorerStatusMiniPanel(
    skin: PlayerSkin,
    health: Int,
    hunger: Int,
    heldItem: ItemStack?,
    onOpenSkinWardrobe: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Interactive Tappable Voxel Skin Portrait (opens Skin Wardrobe!)
        Box(
            modifier = Modifier
                .size(width = 62.dp, height = 88.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(McSlotRecessedBg)
                .border(1.5.dp, SunlitAmber.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                .clickable(onClick = onOpenSkinWardrobe)
                .testTag("open_skin_wardrobe_button"),
            contentAlignment = Alignment.Center
        ) {
            PlayerSkinPreviewCanvas(
                skin = skin,
                heldItemId = heldItem?.itemId ?: 0,
                modifier = Modifier.size(width = 48.dp, height = 74.dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(DeepObsidian.copy(alpha = 0.85f))
                    .padding(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Checkroom,
                    contentDescription = "Change Player Skin",
                    tint = SunlitAmber,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = skin.displayName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = WarmParchment,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "HP $health/20 • Food $hunger/20",
                style = MaterialTheme.typography.labelSmall,
                color = HarvestGold
            )
            Text(
                text = heldItem?.let { "Hand: ${it.displayName}" } ?: "Hand: Empty",
                style = MaterialTheme.typography.labelSmall,
                color = MutedLichen,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap portrait for skins",
                style = MaterialTheme.typography.labelSmall,
                color = SunlitAmber.copy(alpha = 0.88f)
            )
        }
    }
}
