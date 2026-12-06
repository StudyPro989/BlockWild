package com.example.engine.crafting

import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.player.PlayerInventory

enum class RecipeCategory(val label: String) {
    ESSENTIALS("Essentials"),
    TOOLS("Tools & Gear"),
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
    val category: RecipeCategory
) {
    val outputName: String get() = ItemType.displayNameFor(outputItemId)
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
            id = "sticks",
            outputItemId = ItemType.STICK.id,
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.PLANKS.id.toInt(), 2)),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS
        ),
        CraftingRecipe(
            id = "workbench",
            outputItemId = BlockType.CRAFTING_WORKBENCH.id.toInt(),
            outputCount = 1,
            ingredients = listOf(Ingredient(BlockType.PLANKS.id.toInt(), 4)),
            requiresWorkbench = false,
            category = RecipeCategory.STATIONS
        ),
        CraftingRecipe(
            id = "furnace",
            outputItemId = BlockType.FURNACE.id.toInt(),
            outputCount = 1,
            ingredients = listOf(Ingredient(BlockType.COBBLESTONE.id.toInt(), 8)),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS
        ),
        CraftingRecipe(
            id = "chest",
            outputItemId = BlockType.STORAGE_CHEST.id.toInt(),
            outputCount = 1,
            ingredients = listOf(Ingredient(BlockType.PLANKS.id.toInt(), 8)),
            requiresWorkbench = true,
            category = RecipeCategory.STATIONS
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
            requiresWorkbench = false,
            category = RecipeCategory.STATIONS
        ),
        CraftingRecipe(
            id = "lantern",
            outputItemId = BlockType.LANTERN.id.toInt(),
            outputCount = 2,
            ingredients = listOf(
                Ingredient(BlockType.PLANKS.id.toInt(), 1),
                Ingredient(ItemType.COAL.id, 1)
            ),
            requiresWorkbench = false,
            category = RecipeCategory.ESSENTIALS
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
            category = RecipeCategory.TOOLS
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
            category = RecipeCategory.TOOLS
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
            category = RecipeCategory.TOOLS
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
            category = RecipeCategory.TOOLS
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
            category = RecipeCategory.TOOLS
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
            category = RecipeCategory.TOOLS
        ),
        CraftingRecipe(
            id = "stone_bricks",
            outputItemId = BlockType.STONE_BRICKS.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.COBBLESTONE.id.toInt(), 4)),
            requiresWorkbench = true,
            category = RecipeCategory.BUILDING
        ),
        CraftingRecipe(
            id = "slate_tiles",
            outputItemId = BlockType.SLATE_TILES.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.STONE.id.toInt(), 4)),
            requiresWorkbench = true,
            category = RecipeCategory.BUILDING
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
            id = "copper_pickaxe",
            outputItemId = ItemType.COPPER_PICKAXE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.COPPER_INGOT.id, 3),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS
        ),
        CraftingRecipe(
            id = "gilded_blade",
            outputItemId = ItemType.GILDED_BLADE.id,
            outputCount = 1,
            ingredients = listOf(
                Ingredient(ItemType.GOLD_INGOT.id, 2),
                Ingredient(ItemType.STICK.id, 2)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.TOOLS
        ),
        CraftingRecipe(
            id = "sunstone_blocks",
            outputItemId = BlockType.SANDSTONE.id.toInt(),
            outputCount = 2,
            ingredients = listOf(Ingredient(BlockType.SAND.id.toInt(), 4)),
            requiresWorkbench = false,
            category = RecipeCategory.BUILDING
        ),
        CraftingRecipe(
            id = "thatch_roof",
            outputItemId = BlockType.THATCH_ROOF.id.toInt(),
            outputCount = 4,
            ingredients = listOf(Ingredient(BlockType.PLANKS.id.toInt(), 2)),
            requiresWorkbench = true,
            category = RecipeCategory.BUILDING
        ),
        CraftingRecipe(
            id = "ancient_monolith",
            outputItemId = BlockType.ANCIENT_STONE.id.toInt(),
            outputCount = 4,
            ingredients = listOf(
                Ingredient(BlockType.STONE_BRICKS.id.toInt(), 3),
                Ingredient(BlockType.SWAMP_MOSS.id.toInt(), 1)
            ),
            requiresWorkbench = true,
            category = RecipeCategory.BUILDING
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
        )
    )

    val smeltingRecipes: List<SmeltingRecipe> = listOf(
        SmeltingRecipe(BlockType.COPPER_ORE.id.toInt(), ItemType.COPPER_INGOT.id),
        SmeltingRecipe(BlockType.IRONSTONE_ORE.id.toInt(), ItemType.IRONSTONE_INGOT.id),
        SmeltingRecipe(BlockType.GOLD_ORE.id.toInt(), ItemType.GOLD_INGOT.id),
        SmeltingRecipe(ItemType.RAW_MEAT.id, ItemType.COOKED_MEAT.id, cookSeconds = 3.5f),
        SmeltingRecipe(BlockType.SAND.id.toInt(), BlockType.GLASS.id.toInt(), cookSeconds = 4.0f),
        SmeltingRecipe(BlockType.COBBLESTONE.id.toInt(), BlockType.STONE.id.toInt(), cookSeconds = 4.0f)
    )

    fun findSmeltingRecipe(inputItemId: Int): SmeltingRecipe? =
        smeltingRecipes.firstOrNull { it.inputItemId == inputItemId }

    fun canCraft(recipe: CraftingRecipe, inventory: PlayerInventory): Boolean {
        return recipe.ingredients.all { ing ->
            inventory.countItem(ing.itemId) >= ing.count
        }
    }

    fun craft(recipe: CraftingRecipe, inventory: PlayerInventory): Boolean {
        if (!canCraft(recipe, inventory)) return false
        for (ing in recipe.ingredients) {
            if (!inventory.removeItem(ing.itemId, ing.count)) return false
        }
        inventory.addItem(recipe.outputItemId, recipe.outputCount)
        return true
    }
}
