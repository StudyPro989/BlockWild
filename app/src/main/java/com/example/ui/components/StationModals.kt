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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.engine.block.ItemType
import com.example.engine.crafting.BlockPosKey
import com.example.engine.crafting.ChestState
import com.example.engine.crafting.CraftingRecipe
import com.example.engine.crafting.RecipeCategory
import com.example.engine.crafting.RecipeDatabase
import com.example.engine.creature.CreatureManager
import com.example.engine.creature.CreatureSpecies
import com.example.engine.creature.NpcProfession
import com.example.engine.creature.TraderOffer
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerInventory
import com.example.engine.world.WorldEngine
import com.example.ui.theme.CrimsonHeart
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
fun CraftingModal(
    isWorkbench: Boolean,
    inventory: PlayerInventory,
    inventorySnapshot: List<ItemStack?>,
    onCraft: (CraftingRecipe) -> Unit,
    onClose: () -> Unit
) {
    var selectedCategory by remember { mutableStateOf<RecipeCategory?>(null) }
    val recipes = remember(selectedCategory, isWorkbench) {
        RecipeDatabase.craftingRecipes.filter { r ->
            selectedCategory == null || r.category == selectedCategory
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateTimber),
            border = BorderStroke(1.5.dp, StoneBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isWorkbench) "Workbench Crafting" else "Hand Crafting",
                            style = MaterialTheme.typography.headlineMedium,
                            color = WarmParchment
                        )
                        Text(
                            text = if (isWorkbench) {
                                "All frontier tools, stations, and masonry unlocked"
                            } else {
                                "Craft Planks & a Workbench to unlock tools and furnaces"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedLichen
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_crafting_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = WarmParchment)
                    }
                }

                // Category filter strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MossEmerald),
                        modifier = Modifier.height(40.dp)
                    )
                    RecipeCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MossEmerald),
                            modifier = Modifier.height(40.dp)
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(recipes, key = { it.id }) { recipe ->
                        val stationOk = isWorkbench || !recipe.requiresWorkbench
                        val hasMaterials = RecipeDatabase.canCraft(recipe, inventory)
                        val craftable = stationOk && hasMaterials

                        Surface(
                            color = MossStoneSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (craftable) MossEmerald.copy(alpha = 0.7f) else StoneBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ItemIdIcon(itemId = recipe.outputItemId, size = 32.dp)
                                    Column {
                                        Text(
                                            text = "${recipe.outputName} ×${recipe.outputCount}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WarmParchment
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState())
                                        ) {
                                            recipe.ingredients.forEach { ing ->
                                                val have = inventorySnapshot
                                                    .filterNotNull()
                                                    .filter { it.itemId == ing.itemId }
                                                    .sumOf { it.count }
                                                val ok = have >= ing.count
                                                Text(
                                                    text = "${ing.displayName} $have/${ing.count}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (ok) MossEmerald else CrimsonHeart
                                                )
                                            }
                                            if (!stationOk) {
                                                Text(
                                                    text = "• Needs Workbench",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SunlitAmber
                                                )
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onCraft(recipe) },
                                    enabled = craftable,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MossEmerald,
                                        disabledContainerColor = HudSlotBg
                                    ),
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("craft_btn_${recipe.id}")
                                ) {
                                    Text("Craft")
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
fun FurnaceModal(
    pos: BlockPosKey,
    engine: WorldEngine,
    tickVersion: Int,
    inventorySlots: List<ItemStack?>,
    onClose: () -> Unit
) {
    // Re-read furnace state whenever tickVersion updates
    val furnace = remember(pos, tickVersion) { engine.containers.getOrCreateFurnace(pos) }
    val fuelFrac = if (furnace.fuelMax > 0f) (furnace.fuelRemaining / furnace.fuelMax).coerceIn(0f, 1f) else 0f
    val cookFrac = if (furnace.cookDuration > 0f) (furnace.cookProgress / furnace.cookDuration).coerceIn(0f, 1f) else 0f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateTimber),
            border = BorderStroke(1.5.dp, StoneBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 780.dp)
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
                        Text("Stone Furnace", style = MaterialTheme.typography.headlineMedium, color = WarmParchment)
                        Text("Tap ore/meat in your pack to smelt, or coal/wood to stoke fuel", style = MaterialTheme.typography.bodyMedium, color = MutedLichen)
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_furnace_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = WarmParchment)
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Left: Furnace Slots & Live Progress
                    Surface(
                        color = MossStoneSurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StoneBorder),
                        modifier = Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FurnaceSlotBox(
                                    label = "Input",
                                    stack = furnace.input,
                                    onClick = {},
                                    modifier = Modifier.testTag("furnace_input_slot")
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.width(86.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (fuelFrac > 0f) SunlitAmber else MutedLichen
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { cookFrac },
                                        color = SunlitAmber,
                                        trackColor = DeepObsidian,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                FurnaceSlotBox(
                                    label = "Output",
                                    stack = furnace.output,
                                    highlight = furnace.output != null,
                                    onClick = { engine.collectFurnaceOutput(pos) },
                                    modifier = Modifier.testTag("furnace_output_slot")
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                FurnaceSlotBox(
                                    label = "Fuel",
                                    stack = furnace.fuel,
                                    onClick = {},
                                    modifier = Modifier.testTag("furnace_fuel_slot")
                                )
                                Column(modifier = Modifier.width(140.dp)) {
                                    Text(
                                        text = if (fuelFrac > 0f) "Burning (${furnace.fuelRemaining.toInt()}s)" else "Needs Coal / Wood",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (fuelFrac > 0f) SunlitAmber else MutedLichen
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { fuelFrac },
                                        color = CrimsonHeart,
                                        trackColor = DeepObsidian,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    // Right: Pack items to tap-load
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(6),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(0.55f)
                    ) {
                        items(PlayerInventory.TOTAL_SLOTS) { idx ->
                            val stack = inventorySlots.getOrNull(idx)
                            val isSmeltable = stack != null && RecipeDatabase.findSmeltingRecipe(stack.itemId) != null
                            val isFuel = stack != null && ItemType.fuelDurationFor(stack.itemId) > 0f
                            InventorySlotBox(
                                stack = stack,
                                selected = isSmeltable || isFuel,
                                accentAmber = isFuel && !isSmeltable,
                                onClick = {
                                    if (isSmeltable) {
                                        engine.insertFurnaceInput(pos, idx)
                                    } else if (isFuel) {
                                        engine.insertFurnaceFuel(pos, idx)
                                    }
                                },
                                modifier = Modifier.height(52.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FurnaceSlotBox(
    label: String,
    stack: ItemStack?,
    highlight: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedLichen)
        Spacer(Modifier.height(4.dp))
        InventorySlotBox(
            stack = stack,
            selected = highlight,
            accentAmber = highlight,
            onClick = onClick,
            modifier = modifier.size(56.dp)
        )
    }
}

@Composable
fun ChestModal(
    pos: BlockPosKey,
    engine: WorldEngine,
    tickVersion: Int,
    inventorySlots: List<ItemStack?>,
    onClose: () -> Unit
) {
    val chest = remember(pos, tickVersion) { engine.containers.getOrCreateChest(pos) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(18.dp),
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
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Timber Storage Chest", style = MaterialTheme.typography.headlineMedium, color = WarmParchment)
                        Text("Tap a chest slot to take, or tap your pack to store", style = MaterialTheme.typography.bodyMedium, color = MutedLichen)
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_chest_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = WarmParchment)
                    }
                }

                Text("Chest Contents", style = MaterialTheme.typography.labelSmall, color = SunlitAmber)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(114.dp)
                ) {
                    items(ChestState.CHEST_SIZE) { cIdx ->
                        InventorySlotBox(
                            stack = chest.slots.getOrNull(cIdx),
                            selected = false,
                            accentAmber = false,
                            onClick = { engine.withdrawFromChest(pos, cIdx) },
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("chest_slot_$cIdx")
                        )
                    }
                }

                Text("Your Pack", style = MaterialTheme.typography.labelSmall, color = MossEmerald)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(8),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(PlayerInventory.TOTAL_SLOTS) { pIdx ->
                        InventorySlotBox(
                            stack = inventorySlots.getOrNull(pIdx),
                            selected = false,
                            accentAmber = false,
                            onClick = { engine.depositToChest(pos, pIdx) },
                            modifier = Modifier.height(50.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RespawnModal(
    worldName: String,
    onRespawn: () -> Unit,
    onExitToMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.86f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateTimber),
            border = BorderStroke(1.5.dp, CrimsonHeart),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(min = 320.dp, max = 420.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Fallen in the Frontier", style = MaterialTheme.typography.headlineMedium, color = CrimsonHeart)
                Text(
                    text = "You collapsed in $worldName. Respawn at camp with full health and rations.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedLichen
                )
                Button(
                    onClick = onRespawn,
                    colors = ButtonDefaults.buttonColors(containerColor = MossEmerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("respawn_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Respawn")
                }
                OutlinedButton(
                    onClick = onExitToMenu,
                    border = BorderStroke(1.dp, StoneBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Exit to Main Menu", color = WarmParchment)
                }
            }
        }
    }
}

@Composable
fun NpcDialogueAndTradeModal(
    species: CreatureSpecies,
    profession: NpcProfession,
    inventorySlots: List<ItemStack?>,
    onTrade: (TraderOffer) -> Boolean,
    onClose: () -> Unit
) {
    val isTrader = species == CreatureSpecies.TRADER
    val offers = remember(species, profession) {
        if (isTrader) CreatureManager.TRADER_OFFERS
        else CreatureManager.TRADER_OFFERS.take(3)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepObsidian.copy(alpha = 0.80f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = SlateTimber),
            border = BorderStroke(1.5.dp, SunlitAmber),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profession.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = WarmParchment
                        )
                        Text(
                            text = "\"${profession.greeting}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SunlitAmber
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_npc_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = WarmParchment)
                    }
                }

                Text(
                    text = if (isTrader) "Caravan Barter Offers" else "Settlement Supplies",
                    style = MaterialTheme.typography.labelSmall,
                    color = MossEmerald
                )

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(offers, key = { it.id }) { offer ->
                        val have = inventorySlots
                            .filterNotNull()
                            .filter { it.itemId == offer.costItemId }
                            .sumOf { it.count }
                        val canAfford = have >= offer.costCount

                        Surface(
                            color = MossStoneSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (canAfford) MossEmerald.copy(alpha = 0.75f) else StoneBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ItemIdIcon(itemId = offer.costItemId, size = 28.dp)
                                    Column {
                                        Text(
                                            text = "${ItemType.displayNameFor(offer.costItemId)} $have/${offer.costCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (canAfford) MossEmerald else CrimsonHeart
                                        )
                                        Text(
                                            text = "→ ${ItemType.displayNameFor(offer.rewardItemId)} ×${offer.rewardCount}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WarmParchment
                                        )
                                    }
                                    ItemIdIcon(itemId = offer.rewardItemId, size = 28.dp)
                                }
                                Button(
                                    onClick = { onTrade(offer) },
                                    enabled = canAfford,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = SunlitAmber,
                                        contentColor = DeepObsidian,
                                        disabledContainerColor = HudSlotBg
                                    ),
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("trade_btn_${offer.id}")
                                ) {
                                    Text("Trade")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
