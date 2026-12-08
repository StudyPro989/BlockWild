package com.example.engine.crafting

import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerInventory

enum class RecipeCategory(val label: String) {
    ESSENTIALS("Essentials"),
    TOOLS("Tools & Gear"),
    FIREARMS("Firearms"),
    STATIONS("Stations"),
    BUILDING("Building"),
    FOOD("Provisions")
}

data class Ingredient(
    val itemId: Int,
    val count: Int
) {
    val displayName: String get() = ItemType.displayNameFor(itemId)
}

data class CraftingRecipe(
    val id: String,
    val outputItemId: Int,
    val outputCount: Int,
    val ingredients: List<Ingredient>,
    val requiresWorkbench: Boolean,
    val category: RecipeCategory,
    val pattern: List<String>? = null,
    val keys: Map<Char, Int> = emptyMap(),
    val flexibleKeys: Map<Char, Set<Int>> = emptyMap()
) {
    val outputName: String get() = ItemType.displayNameFor(outputItemId)
    val isShapeless: Boolean get() = pattern == null
    val patternHeight: Int get() = pattern?.size ?: 0
    val patternWidth: Int get() = pattern?.maxOfOrNull { it.length } ?: 0

    /**
     * Returns a flattened 3x3 or 2x2 preview/fill grid of itemIds (0 = empty) for displaying in the Recipe Book
     * or auto-filling a crafting grid of size [gridWidth]x[gridWidth].
     */
    fun layoutForGrid(gridWidth: Int): List<Int> {
        val total = gridWidth * gridWidth
        val out = MutableList(total) { 0 }
        val p = pattern
        if (p != null) {
            if (p.size > gridWidth || patternWidth > gridWidth) return out
            for (r in p.indices) {
                val rowStr = p[r]
                for (c in rowStr.indices) {
                    val ch = rowStr[c]
                    if (ch != ' ') {
                        val id = keys[ch] ?: flexibleKeys[ch]?.firstOrNull() ?: 0
                        out[r * gridWidth + c] = id
                    }
                }
            }
        } else {
            var idx = 0
            for (ing in ingredients) {
                repeat(ing.count) {
                    if (idx < total) {
                        out[idx++] = ing.itemId
                    }
                }
            }
        }
        return out
    }
}

data class SmeltingRecipe(
    val inputItemId: Int,
    val outputItemId: Int,
    val cookSeconds: Float = 4.5f
) {
    val inputName: String get() = ItemType.displayNameFor(inputItemId)
    val outputName: String get() = ItemType.displayNameFor(outputItemId)
}

object RecipeDatabase {
    private val ANY_LOG_IDS = setOf(
        BlockType.OAK_LOG.id.toInt(),
        BlockType.PINE_LOG.id.toInt(),
        BlockType.JUNGLE_LOG.id.toInt()
    )

    val craftingRecipes: List<CraftingRecipe> = listOf(
        CraftingRecipe(
            id = "planks_oak",
            outputItemId = BlockType.PLANKS.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.OAK_LOG.id.toInt(), 1)),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS
        ),
        CraftingRecipe(
            id = "planks_pine",
            outputItemId = BlockType.PLANKS.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.PINE_LOG.id.toInt(), 1)),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS
        ),
        CraftingRecipe(
            id = "planks_jungle",
            outputItemId = BlockType.PLANKS.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.JUNGLE_LOG.id.toInt(), 1)),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS
        ),
        CraftingRecipe(
            id = "sticks",
            outputItemId = ItemType.STICK.id,
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.PLANKS.id.toInt(), 2)),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS,
            pattern = listOf("P", "P"),
            keys = mapOf('P' to BlockType.PLANKS.id.toInt())
        ),
        CraftingRecipe(
            id = "workbench",
            outputItemId = BlockType.CRAFTING_WORKBENCH.id.toInt(),
            outputCount = 1,
            ingredients = listOf(Ingredient(BlockType.PLANKS.id.toInt(), 4)),
            requiresWorkbench = false,
            category = RecipeCategory.STATIONS,
            pattern = listOf("PP", "PP"),
            keys = mapOf('P' to BlockType.PLANKS.id.toInt())
        ),
        CraftingRecipe(
            id = "lantern",
            outputItemId = BlockType.LANTERN.id.toInt(),
            outputCount = 2,
            ingredients = listOf(
                Ingredient(ItemType.COAL.id, 1),
                Ingredient(BlockType.PLANKS.id.toInt(), 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS,
            pattern = listOf("C", "P"),
            keys = mapOf(
                'C' to ItemType.COAL.id,
                'P' to BlockType.PLANKS.id.toInt()
            )
        ),
        CraftingRecipe(
            id = "furnace",
            outputItemId = BlockType.FURNACE.id.toInt(),
            outputCount = 1,
            ingredients = listOf(Ingredient(BlockType.COBBLESTONE.id.toInt(), 8)),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("CCC", "C C", "CCC"),
            keys = mapOf('C' to BlockType.COBBLESTONE.id.toInt())
        ),
        CraftingRecipe(
            id = "chest",
            outputItemId = BlockType.STORAGE_CHEST.id.toInt(),
            outputCount = 1,
            ingredients = listOf(Ingredient(BlockType.PLANKS.id.toInt(), 8)),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("PPP", "P P", "PPP"),
            keys = mapOf('P' to BlockType.PLANKS.id.toInt())
        ),
        CraftingRecipe(
            id = "campfire",
            outputItemId = BlockType.CAMPFIRE.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.OAK_LOG.id.toInt(), 2),
                Ingredient(ItemType.STICK.id, 3),
                Ingredient(ItemType.COAL.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf(" S ", "SCS", "L L"),
            keys = mapOf(
                'S' to ItemType.STICK.id,
                'C' to ItemType.COAL.id,
                'L' to BlockType.OAK_LOG.id.toInt()
            ),
            flexibleKeys = mapOf('L' to ANY_LOG_IDS)
        ),
        CraftingRecipe(
            id = "wood_pickaxe",
            outputItemId = ItemType.WOOD_PICKAXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.PLANKS.id.toInt(), 3),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("PPP", " S ", " S "),
            keys = mapOf(
                'P' to BlockType.PLANKS.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "stone_pickaxe",
            outputItemId = ItemType.STONE_PICKAXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.COBBLESTONE.id.toInt(), 3),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("CCC", " S ", " S "),
            keys = mapOf(
                'C' to BlockType.COBBLESTONE.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "copper_pickaxe",
            outputItemId = ItemType.COPPER_PICKAXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.COPPER_INGOT.id, 3),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("III", " S ", " S "),
            keys = mapOf(
                'I' to ItemType.COPPER_INGOT.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "ironstone_pickaxe",
            outputItemId = ItemType.IRONSTONE_PICKAXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 3),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("III", " S ", " S "),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "wood_axe",
            outputItemId = ItemType.WOOD_AXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.PLANKS.id.toInt(), 3),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("PP", "PS", " S"),
            keys = mapOf(
                'P' to BlockType.PLANKS.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "stone_axe",
            outputItemId = ItemType.STONE_AXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.COBBLESTONE.id.toInt(), 3),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("CC", "CS", " S"),
            keys = mapOf(
                'C' to BlockType.COBBLESTONE.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "flint_spear",
            outputItemId = ItemType.STONE_BLADE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.COBBLESTONE.id.toInt(), 2),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("C", "C", "S"),
            keys = mapOf(
                'C' to BlockType.COBBLESTONE.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "gilded_blade",
            outputItemId = ItemType.GILDED_BLADE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.GOLD_INGOT.id, 2),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("G", "G", "S"),
            keys = mapOf(
                'G' to ItemType.GOLD_INGOT.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "stone_bricks",
            outputItemId = BlockType.STONE_BRICKS.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.COBBLESTONE.id.toInt(), 4)),
            requiresWorkbench = false,
            category = RecipeCategory.BUILDING,
            pattern = listOf("CC", "CC"),
            keys = mapOf('C' to BlockType.COBBLESTONE.id.toInt())
        ),
        CraftingRecipe(
            id = "slate_tiles",
            outputItemId = BlockType.SLATE_TILES.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.STONE.id.toInt(), 4)),
            requiresWorkbench = false,
            category = RecipeCategory.BUILDING,
            pattern = listOf("SS", "SS"),
            keys = mapOf('S' to BlockType.STONE.id.toInt())
        ),
        CraftingRecipe(
            id = "sunstone_blocks",
            outputItemId = BlockType.SANDSTONE.id.toInt(),
            outputCount = 2,
            ingredients = listOf(Ingredient(BlockType.SAND.id.toInt(), 4)),
            requiresWorkbench = false,
            category = RecipeCategory.BUILDING,
            pattern = listOf("SS", "SS"),
            keys = mapOf('S' to BlockType.SAND.id.toInt())
        ),
        CraftingRecipe(
            id = "thatch_roof",
            outputItemId = BlockType.THATCH_ROOF.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.PLANKS.id.toInt(), 2)),
            requiresWorkbench = false,
            category = RecipeCategory.BUILDING,
            pattern = listOf("PP"),
            keys = mapOf('P' to BlockType.PLANKS.id.toInt())
        ),
        CraftingRecipe(
            id = "ancient_monolith",
            outputItemId = BlockType.ANCIENT_STONE.id.toInt(),
            outputCount = 4,
            ingredients = listOf(
                Ingredient(BlockType.STONE_BRICKS.id.toInt(), 3),
                Ingredient(BlockType.SWAMP_MOSS.id.toInt(), 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.BUILDING,
            pattern = listOf("BB", "BM"),
            keys = mapOf(
                'B' to BlockType.STONE_BRICKS.id.toInt(),
                'M' to BlockType.SWAMP_MOSS.id.toInt()
            )
        ),
        CraftingRecipe(
            id = "berry_ration",
            outputItemId = ItemType.TRAIL_BREAD.id,
            outputCount = 1,
            ingredients = listOf(Ingredient(ItemType.WILD_BERRIES.id, 3)),
            requiresWorkbench = false,
            category = RecipeCategory.FOOD
        ),
        CraftingRecipe(
            id = "lumen_broth",
            outputItemId = ItemType.MUSHROOM_STEW.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.GLOW_SHROOM.id.toInt(), 1),
                Ingredient(BlockType.SHROOM_CAP.id.toInt(), 1),
                Ingredient(BlockType.PLANKS.id.toInt(), 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.FOOD
        ),
        CraftingRecipe(
            id = "cinder_pickaxe",
            outputItemId = ItemType.CINDER_PICKAXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.CINDER_INGOT.id, 3),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("III", " S ", " S "),
            keys = mapOf(
                'I' to ItemType.CINDER_INGOT.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "void_blade",
            outputItemId = ItemType.VOID_BLADE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.VOID_SHARD.id, 2),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("V", "V", "S"),
            keys = mapOf(
                'V' to ItemType.VOID_SHARD.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "tide_bricks",
            outputItemId = BlockType.TIDE_BRICK.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.ABYSSAL_STONE.id.toInt(), 4)),
            requiresWorkbench = false,
            category = RecipeCategory.BUILDING,
            pattern = listOf("AA", "AA"),
            keys = mapOf('A' to BlockType.ABYSSAL_STONE.id.toInt())
        ),
        CraftingRecipe(
            id = "sunken_lantern",
            outputItemId = BlockType.SUNKEN_LANTERN.id.toInt(),
            outputCount = 2,
            ingredients = listOf(
                Ingredient(BlockType.TIDE_BRICK.id.toInt(), 1),
                Ingredient(ItemType.TIDE_PEARL.id, 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS,
            pattern = listOf("T", "P"),
            keys = mapOf(
                'T' to BlockType.TIDE_BRICK.id.toInt(),
                'P' to ItemType.TIDE_PEARL.id
            )
        ),
        CraftingRecipe(
            id = "glow_kelp_roll",
            outputItemId = ItemType.GLOW_KELP_ROLL.id,
            outputCount = 1,
            ingredients = listOf(Ingredient(BlockType.KELP_FROND.id.toInt(), 3)),
            requiresWorkbench = false,
            category = RecipeCategory.FOOD
        ),
        CraftingRecipe(
            id = "ashen_portal",
            outputItemId = BlockType.ASHEN_PORTAL.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.STONE_BRICKS.id.toInt(), 4),
                Ingredient(ItemType.AMBER_SHARD.id, 2),
                Ingredient(ItemType.COAL.id, 2),
                Ingredient(BlockType.LANTERN.id.toInt(), 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("BAB", "SCS", "BAB"),
            keys = mapOf(
                'B' to BlockType.STONE_BRICKS.id.toInt(),
                'A' to ItemType.AMBER_SHARD.id,
                'S' to ItemType.COAL.id,
                'C' to BlockType.LANTERN.id.toInt()
            )
        ),
        CraftingRecipe(
            id = "drowned_portal",
            outputItemId = BlockType.DROWNED_PORTAL.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.STONE_BRICKS.id.toInt(), 4),
                Ingredient(ItemType.CORAL_PEARL.id, 4),
                Ingredient(ItemType.CRYSTAL_SHARD.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("BPB", "PCP", "BPB"),
            keys = mapOf(
                'B' to BlockType.STONE_BRICKS.id.toInt(),
                'P' to ItemType.CORAL_PEARL.id,
                'C' to ItemType.CRYSTAL_SHARD.id
            )
        ),
        CraftingRecipe(
            id = "void_portal",
            outputItemId = BlockType.VOID_PORTAL.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.ANCIENT_STONE.id.toInt(), 4),
                Ingredient(ItemType.CINDER_INGOT.id, 2),
                Ingredient(ItemType.AMBER_SHARD.id, 2),
                Ingredient(ItemType.CRYSTAL_SHARD.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("MXM", "ACA", "MXM"),
            keys = mapOf(
                'M' to BlockType.ANCIENT_STONE.id.toInt(),
                'X' to ItemType.CINDER_INGOT.id,
                'A' to ItemType.AMBER_SHARD.id,
                'C' to ItemType.CRYSTAL_SHARD.id
            )
        ),
        CraftingRecipe(
            id = "return_portal",
            outputItemId = BlockType.RETURN_PORTAL.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.PLANKS.id.toInt(), 4),
                Ingredient(BlockType.STONE_BRICKS.id.toInt(), 4),
                Ingredient(ItemType.COAL.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("PBP", "BCB", "PBP"),
            keys = mapOf(
                'P' to BlockType.PLANKS.id.toInt(),
                'B' to BlockType.STONE_BRICKS.id.toInt(),
                'C' to ItemType.COAL.id
            )
        ),
        CraftingRecipe(
            id = "elder_altar",
            outputItemId = BlockType.ELDER_ALTAR.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.OAK_LOG.id.toInt(), 4),
                Ingredient(BlockType.STONE_BRICKS.id.toInt(), 4),
                Ingredient(ItemType.AMBER_SHARD.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("LBL", "BAB", "LBL"),
            keys = mapOf(
                'L' to BlockType.OAK_LOG.id.toInt(),
                'B' to BlockType.STONE_BRICKS.id.toInt(),
                'A' to ItemType.AMBER_SHARD.id
            ),
            flexibleKeys = mapOf('L' to ANY_LOG_IDS)
        ),
        CraftingRecipe(
            id = "cinder_altar",
            outputItemId = BlockType.CINDER_ALTAR.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.BASALT.id.toInt(), 4),
                Ingredient(ItemType.CINDER_INGOT.id, 4),
                Ingredient(ItemType.COAL.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("BIB", "ICI", "BIB"),
            keys = mapOf(
                'B' to BlockType.BASALT.id.toInt(),
                'I' to ItemType.CINDER_INGOT.id,
                'C' to ItemType.COAL.id
            )
        ),
        CraftingRecipe(
            id = "tide_altar",
            outputItemId = BlockType.TIDE_ALTAR.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.TIDE_BRICK.id.toInt(), 4),
                Ingredient(ItemType.TIDE_PEARL.id, 4),
                Ingredient(ItemType.CORAL_PEARL.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("TPT", "PCP", "TPT"),
            keys = mapOf(
                'T' to BlockType.TIDE_BRICK.id.toInt(),
                'P' to ItemType.TIDE_PEARL.id,
                'C' to ItemType.CORAL_PEARL.id
            )
        ),
        CraftingRecipe(
            id = "void_altar",
            outputItemId = BlockType.VOID_ALTAR.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(BlockType.VOID_STONE.id.toInt(), 4),
                Ingredient(ItemType.VOID_SHARD.id, 4),
                Ingredient(ItemType.CRYSTAL_SHARD.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS,
            pattern = listOf("VSV", "SCS", "VSV"),
            keys = mapOf(
                'V' to BlockType.VOID_STONE.id.toInt(),
                'S' to ItemType.VOID_SHARD.id,
                'C' to ItemType.CRYSTAL_SHARD.id
            )
        ),
        CraftingRecipe(
            id = "elder_greataxe",
            outputItemId = ItemType.ELDER_GREATAXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.ELDER_HEART.id, 1),
                Ingredient(BlockType.OAK_LOG.id.toInt(), 2),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("LH", "LS", " S"),
            keys = mapOf(
                'H' to ItemType.ELDER_HEART.id,
                'L' to BlockType.OAK_LOG.id.toInt(),
                'S' to ItemType.STICK.id
            ),
            flexibleKeys = mapOf('L' to ANY_LOG_IDS)
        ),
        CraftingRecipe(
            id = "titan_hammer",
            outputItemId = ItemType.TITAN_HAMMER.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.TITAN_EMBER.id, 1),
                Ingredient(ItemType.CINDER_INGOT.id, 2),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("CEC", " S ", " S "),
            keys = mapOf(
                'E' to ItemType.TITAN_EMBER.id,
                'C' to ItemType.CINDER_INGOT.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "tide_trident",
            outputItemId = ItemType.TIDE_TRIDENT.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.ABYSSAL_CREST.id, 1),
                Ingredient(ItemType.TIDE_PEARL.id, 2),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("PCP", " S ", " S "),
            keys = mapOf(
                'C' to ItemType.ABYSSAL_CREST.id,
                'P' to ItemType.TIDE_PEARL.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "voidwing_edge",
            outputItemId = ItemType.VOIDWING_EDGE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.VOID_CROWN.id, 1),
                Ingredient(ItemType.VOID_SHARD.id, 2),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS,
            pattern = listOf("V", "C", "S"),
            keys = mapOf(
                'V' to ItemType.VOID_SHARD.id,
                'C' to ItemType.VOID_CROWN.id,
                'S' to ItemType.STICK.id
            )
        ),

        // Gunpowder, Ammunition & Complete Firearms Arsenal
        CraftingRecipe(
            id = "gunpowder",
            outputItemId = ItemType.GUNPOWDER.id,
            outputCount = 4,
            ingredients = listOf(
                Ingredient(ItemType.COAL.id, 1),
                Ingredient(BlockType.SAND.id.toInt(), 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.FIREARMS
        ),
        CraftingRecipe(
            id = "bullet_ammo",
            outputItemId = ItemType.BULLET_AMMO.id,
            outputCount = 12,
            ingredients = listOf(
                Ingredient(ItemType.COPPER_INGOT.id, 1),
                Ingredient(ItemType.IRONSTONE_INGOT.id, 1),
                Ingredient(ItemType.GUNPOWDER.id, 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("CI", "G "),
            keys = mapOf(
                'C' to ItemType.COPPER_INGOT.id,
                'I' to ItemType.IRONSTONE_INGOT.id,
                'G' to ItemType.GUNPOWDER.id
            )
        ),
        CraftingRecipe(
            id = "shotgun_shells",
            outputItemId = ItemType.SHOTGUN_SHELLS.id,
            outputCount = 8,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 1),
                Ingredient(ItemType.COPPER_INGOT.id, 1),
                Ingredient(ItemType.GUNPOWDER.id, 2)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("IG", "CG"),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'C' to ItemType.COPPER_INGOT.id,
                'G' to ItemType.GUNPOWDER.id
            )
        ),
        CraftingRecipe(
            id = "explosive_shells",
            outputItemId = ItemType.EXPLOSIVE_SHELLS.id,
            outputCount = 4,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 2),
                Ingredient(ItemType.GUNPOWDER.id, 2),
                Ingredient(ItemType.COAL.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf(" I ", "GCG", " I "),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'G' to ItemType.GUNPOWDER.id,
                'C' to ItemType.COAL.id
            )
        ),
        CraftingRecipe(
            id = "energy_cells",
            outputItemId = ItemType.ENERGY_CELLS.id,
            outputCount = 8,
            ingredients = listOf(
                Ingredient(ItemType.AMBER_SHARD.id, 2),
                Ingredient(ItemType.COPPER_INGOT.id, 2),
                Ingredient(ItemType.CRYSTAL_SHARD.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf(" A ", "CRC", " A "),
            keys = mapOf(
                'A' to ItemType.AMBER_SHARD.id,
                'C' to ItemType.COPPER_INGOT.id,
                'R' to ItemType.CRYSTAL_SHARD.id
            )
        ),
        CraftingRecipe(
            id = "flintlock_pistol",
            outputItemId = ItemType.FLINTLOCK_PISTOL.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 2),
                Ingredient(BlockType.PLANKS.id.toInt(), 1),
                Ingredient(ItemType.COAL.id, 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("II", "PC"),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'P' to BlockType.PLANKS.id.toInt(),
                'C' to ItemType.COAL.id
            )
        ),
        CraftingRecipe(
            id = "revolver",
            outputItemId = ItemType.REVOLVER.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 3),
                Ingredient(ItemType.COPPER_INGOT.id, 1),
                Ingredient(ItemType.GOLD_INGOT.id, 1),
                Ingredient(BlockType.PLANKS.id.toInt(), 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("III", "CG ", " P "),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'C' to ItemType.COPPER_INGOT.id,
                'G' to ItemType.GOLD_INGOT.id,
                'P' to BlockType.PLANKS.id.toInt()
            )
        ),
        CraftingRecipe(
            id = "shotgun",
            outputItemId = ItemType.SHOTGUN.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 3),
                Ingredient(ItemType.COPPER_INGOT.id, 1),
                Ingredient(BlockType.PLANKS.id.toInt(), 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("III", "C P", " P "),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'C' to ItemType.COPPER_INGOT.id,
                'P' to BlockType.PLANKS.id.toInt()
            )
        ),
        CraftingRecipe(
            id = "smg",
            outputItemId = ItemType.SMG.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 4),
                Ingredient(ItemType.COPPER_INGOT.id, 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("III", "IC ", " S "),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'C' to ItemType.COPPER_INGOT.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "assault_rifle",
            outputItemId = ItemType.ASSAULT_RIFLE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 4),
                Ingredient(ItemType.GOLD_INGOT.id, 1),
                Ingredient(ItemType.COPPER_INGOT.id, 1),
                Ingredient(BlockType.PLANKS.id.toInt(), 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("III", "IGC", "P S"),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'G' to ItemType.GOLD_INGOT.id,
                'C' to ItemType.COPPER_INGOT.id,
                'P' to BlockType.PLANKS.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "sniper_rifle",
            outputItemId = ItemType.SNIPER_RIFLE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.CRYSTAL_SHARD.id, 1),
                Ingredient(ItemType.IRONSTONE_INGOT.id, 3),
                Ingredient(BlockType.PLANKS.id.toInt(), 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf(" R ", "III", "P S"),
            keys = mapOf(
                'R' to ItemType.CRYSTAL_SHARD.id,
                'I' to ItemType.IRONSTONE_INGOT.id,
                'P' to BlockType.PLANKS.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "lmg",
            outputItemId = ItemType.LMG.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 6),
                Ingredient(ItemType.STICK.id, 2),
                Ingredient(ItemType.COPPER_INGOT.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("III", "III", "SCS"),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'S' to ItemType.STICK.id,
                'C' to ItemType.COPPER_INGOT.id
            )
        ),
        CraftingRecipe(
            id = "grenade_launcher",
            outputItemId = ItemType.GRENADE_LAUNCHER.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 4),
                Ingredient(ItemType.GUNPOWDER.id, 1),
                Ingredient(BlockType.PLANKS.id.toInt(), 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("II ", "IGI", "P S"),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'G' to ItemType.GUNPOWDER.id,
                'P' to BlockType.PLANKS.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "rocket_launcher",
            outputItemId = ItemType.ROCKET_LAUNCHER.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.IRONSTONE_INGOT.id, 3),
                Ingredient(ItemType.CINDER_INGOT.id, 2),
                Ingredient(ItemType.GUNPOWDER.id, 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("III", "XCX", " S "),
            keys = mapOf(
                'I' to ItemType.IRONSTONE_INGOT.id,
                'X' to ItemType.CINDER_INGOT.id,
                'C' to ItemType.GUNPOWDER.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "flamethrower",
            outputItemId = ItemType.FLAMETHROWER.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.CINDER_INGOT.id, 3),
                Ingredient(ItemType.IRONSTONE_INGOT.id, 2),
                Ingredient(ItemType.COAL.id, 1),
                Ingredient(BlockType.PLANKS.id.toInt(), 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("XXI", "XCI", "P S"),
            keys = mapOf(
                'X' to ItemType.CINDER_INGOT.id,
                'I' to ItemType.IRONSTONE_INGOT.id,
                'C' to ItemType.COAL.id,
                'P' to BlockType.PLANKS.id.toInt(),
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "plasma_rifle",
            outputItemId = ItemType.PLASMA_RIFLE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.CRYSTAL_SHARD.id, 1),
                Ingredient(ItemType.AMBER_SHARD.id, 2),
                Ingredient(ItemType.IRONSTONE_INGOT.id, 1),
                Ingredient(ItemType.COPPER_INGOT.id, 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf(" R ", "AIA", "C S"),
            keys = mapOf(
                'R' to ItemType.CRYSTAL_SHARD.id,
                'A' to ItemType.AMBER_SHARD.id,
                'I' to ItemType.IRONSTONE_INGOT.id,
                'C' to ItemType.COPPER_INGOT.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "laser_raygun",
            outputItemId = ItemType.LASER_RAYGUN.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.VOID_SHARD.id, 1),
                Ingredient(ItemType.CRYSTAL_SHARD.id, 2),
                Ingredient(ItemType.IRONSTONE_INGOT.id, 1),
                Ingredient(ItemType.CINDER_INGOT.id, 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.FIREARMS,
            pattern = listOf(" V ", "RIR", "X S"),
            keys = mapOf(
                'V' to ItemType.VOID_SHARD.id,
                'R' to ItemType.CRYSTAL_SHARD.id,
                'I' to ItemType.IRONSTONE_INGOT.id,
                'X' to ItemType.CINDER_INGOT.id,
                'S' to ItemType.STICK.id
            )
        ),

        // Wildlife Drop Recipes
        CraftingRecipe(
            id = "honey_ration",
            outputItemId = ItemType.TRAIL_BREAD.id,
            outputCount = 3,
            ingredients = listOf(
                Ingredient(ItemType.HONEYCOMB.id, 1),
                Ingredient(ItemType.WILD_BERRIES.id, 2)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.FOOD
        ),
        CraftingRecipe(
            id = "gel_lantern",
            outputItemId = BlockType.LANTERN.id.toInt(),
            outputCount = 2,
            ingredients = listOf(
                Ingredient(ItemType.SLIME_GEL.id, 1),
                Ingredient(ItemType.STICK.id, 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS,
            pattern = listOf("G", "S"),
            keys = mapOf(
                'G' to ItemType.SLIME_GEL.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "fleece_campfire",
            outputItemId = BlockType.CAMPFIRE.id.toInt(),
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.WOOL_TUFT.id, 2),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.STATIONS,
            pattern = listOf("WW", "SS"),
            keys = mapOf(
                'W' to ItemType.WOOL_TUFT.id,
                'S' to ItemType.STICK.id
            )
        ),
        CraftingRecipe(
            id = "pelt_amber_lantern",
            outputItemId = BlockType.LANTERN.id.toInt(),
            outputCount = 4,
            ingredients = listOf(
                Ingredient(ItemType.ANIMAL_HIDE.id, 1),
                Ingredient(ItemType.AMBER_SHARD.id, 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS,
            pattern = listOf("HA"),
            keys = mapOf(
                'H' to ItemType.ANIMAL_HIDE.id,
                'A' to ItemType.AMBER_SHARD.id
            )
        ),
        CraftingRecipe(
            id = "gel_gunpowder",
            outputItemId = ItemType.GUNPOWDER.id,
            outputCount = 3,
            ingredients = listOf(
                Ingredient(ItemType.SLIME_GEL.id, 1),
                Ingredient(ItemType.COAL.id, 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.FIREARMS
        ),
        CraftingRecipe(
            id = "feathered_buckshot",
            outputItemId = ItemType.SHOTGUN_SHELLS.id,
            outputCount = 6,
            ingredients = listOf(
                Ingredient(ItemType.FEATHER.id, 1),
                Ingredient(ItemType.COPPER_INGOT.id, 1),
                Ingredient(ItemType.GUNPOWDER.id, 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.FIREARMS,
            pattern = listOf("F ", "CG"),
            keys = mapOf(
                'F' to ItemType.FEATHER.id,
                'C' to ItemType.COPPER_INGOT.id,
                'G' to ItemType.GUNPOWDER.id
            )
        )
    )

    val smeltingRecipes: List<SmeltingRecipe> = listOf(
        SmeltingRecipe(BlockType.COPPER_ORE.id.toInt(), ItemType.COPPER_INGOT.id),
        SmeltingRecipe(BlockType.IRONSTONE_ORE.id.toInt(), ItemType.IRONSTONE_INGOT.id),
        SmeltingRecipe(BlockType.GOLD_ORE.id.toInt(), ItemType.GOLD_INGOT.id),
        SmeltingRecipe(BlockType.CINDER_ORE.id.toInt(), ItemType.CINDER_INGOT.id, cookSeconds = 5.0f),
        SmeltingRecipe(ItemType.RAW_MEAT.id, ItemType.COOKED_MEAT.id, cookSeconds = 3.5f),
        SmeltingRecipe(BlockType.SAND.id.toInt(), BlockType.GLASS.id.toInt(), cookSeconds = 4.0f),
        SmeltingRecipe(BlockType.COBBLESTONE.id.toInt(), BlockType.STONE.id.toInt(), cookSeconds = 4.0f)
    )

    fun findSmeltingRecipe(inputItemId: Int): SmeltingRecipe? =
        smeltingRecipes.firstOrNull { it.inputItemId == inputItemId }

    private fun acceptedIdsForIngredient(recipe: CraftingRecipe, itemId: Int): Set<Int> {
        for ((ch, flexIds) in recipe.flexibleKeys) {
            if (recipe.keys[ch] == itemId) return flexIds
        }
        return setOf(itemId)
    }

    fun canCraft(recipe: CraftingRecipe, inventory: PlayerInventory): Boolean {
        return recipe.ingredients.all { ing ->
            val accepted = acceptedIdsForIngredient(recipe, ing.itemId)
            accepted.sumOf { inventory.countItem(it) } >= ing.count
        }
    }

    fun craft(recipe: CraftingRecipe, inventory: PlayerInventory): Boolean {
        if (!canCraft(recipe, inventory)) return false
        for (ing in recipe.ingredients) {
            val accepted = acceptedIdsForIngredient(recipe, ing.itemId)
            var remaining = ing.count
            for (candidateId in accepted) {
                if (remaining <= 0) break
                val have = inventory.countItem(candidateId)
                if (have > 0) {
                    val take = minOf(have, remaining)
                    if (inventory.removeItem(candidateId, take)) {
                        remaining -= take
                    }
                }
            }
            if (remaining > 0) return false
        }
        inventory.addItem(recipe.outputItemId, recipe.outputCount)
        return true
    }

    /**
     * Minecraft-style 2x2 / 3x3 crafting grid matcher.
     * Supports translated shaped patterns (trimmed to bounding box), horizontally mirrored shaped patterns,
     * and shapeless ingredient combinations anywhere on the grid.
     */
    fun findMatchingRecipe(grid: List<ItemStack?>, gridWidth: Int): CraftingRecipe? {
        if (grid.size != gridWidth * gridWidth) return null
        var minR = gridWidth
        var maxR = -1
        var minC = gridWidth
        var maxC = -1
        val itemCountsInSlots = mutableListOf<Int>()

        for (r in 0 until gridWidth) {
            for (c in 0 until gridWidth) {
                val st = grid[r * gridWidth + c]
                if (st != null && st.count > 0) {
                    if (r < minR) minR = r
                    if (r > maxR) maxR = r
                    if (c < minC) minC = c
                    if (c > maxC) maxC = c
                    itemCountsInSlots.add(st.itemId)
                }
            }
        }

        if (maxR < minR || maxC < minC) return null
        val subH = maxR - minR + 1
        val subW = maxC - minC + 1

        // 1) Shaped recipes first
        for (recipe in craftingRecipes) {
            val pattern = recipe.pattern ?: continue
            val pH = recipe.patternHeight
            val pW = recipe.patternWidth
            if (pH > gridWidth || pW > gridWidth) continue
            if (pH != subH || pW != subW) continue

            if (matchesShaped(recipe, pattern, grid, gridWidth, minR, minC, subH, subW, mirror = false) ||
                matchesShaped(recipe, pattern, grid, gridWidth, minR, minC, subH, subW, mirror = true)
            ) {
                return recipe
            }
        }

        // 2) Shapeless recipes
        val slotCounts = itemCountsInSlots.groupingBy { it }.eachCount()
        for (recipe in craftingRecipes) {
            if (!recipe.isShapeless) continue
            val totalRequiredSlots = recipe.ingredients.sumOf { it.count }
            if (totalRequiredSlots != itemCountsInSlots.size) continue
            val matchesAll = recipe.ingredients.all { ing ->
                (slotCounts[ing.itemId] ?: 0) == ing.count
            }
            if (matchesAll) return recipe
        }
        return null
    }

    private fun matchesShaped(
        recipe: CraftingRecipe,
        pattern: List<String>,
        grid: List<ItemStack?>,
        gridWidth: Int,
        minR: Int,
        minC: Int,
        subH: Int,
        subW: Int,
        mirror: Boolean
    ): Boolean {
        for (dr in 0 until subH) {
            val rowStr = pattern[dr]
            for (dc in 0 until subW) {
                val patternCol = if (mirror) (subW - 1 - dc) else dc
                val ch = if (patternCol < rowStr.length) rowStr[patternCol] else ' '
                val cellItem = grid[(minR + dr) * gridWidth + (minC + dc)]?.itemId ?: 0
                if (ch == ' ') {
                    if (cellItem != 0) return false
                } else {
                    val flex = recipe.flexibleKeys[ch]
                    if (flex != null) {
                        if (cellItem !in flex) return false
                    } else {
                        val expectedId = recipe.keys[ch] ?: return false
                        if (cellItem != expectedId) return false
                    }
                }
            }
        }
        return true
    }

    fun maxCraftableTimesInGrid(grid: List<ItemStack?>): Int {
        var minStack = Int.MAX_VALUE
        var hasItem = false
        for (st in grid) {
            if (st != null && st.count > 0) {
                hasItem = true
                if (st.count < minStack) minStack = st.count
            }
        }
        return if (hasItem) minStack else 0
    }
}
