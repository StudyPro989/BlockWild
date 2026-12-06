package com.example.engine.crafting

import com.example.engine.block.ItemType
import com.example.engine.player.ItemStack
import java.util.concurrent.ConcurrentHashMap

data class BlockPosKey(val x: Int, val y: Int, val z: Int)

class ChestState(
    val slots: Array<ItemStack?> = arrayOfNulls(CHEST_SIZE)
) {
    companion object {
        const val CHEST_SIZE = 16
    }
}

class FurnaceState(
    var input: ItemStack? = null,
    var fuel: ItemStack? = null,
    var output: ItemStack? = null,
    var fuelRemaining: Float = 0f,
    var fuelMax: Float = 1f,
    var cookProgress: Float = 0f,
    var cookDuration: Float = 4.5f
) {
    fun tick(dt: Float): Boolean {
        var changed = false
        if (fuelRemaining > 0f) {
            fuelRemaining = (fuelRemaining - dt).coerceAtLeast(0f)
            changed = true
        }

        val currentIn = input
        val recipe = if (currentIn != null) RecipeDatabase.findSmeltingRecipe(currentIn.itemId) else null
        val canStackOutput = recipe != null && (
            output == null ||
                (output!!.itemId == recipe.outputItemId && output!!.count < ItemType.maxStackFor(recipe.outputItemId))
            )

        if (recipe != null && canStackOutput) {
            cookDuration = recipe.cookSeconds
            if (fuelRemaining <= 0f) {
                val fuelStack = fuel
                if (fuelStack != null) {
                    val burnSec = ItemType.fuelDurationFor(fuelStack.itemId)
                    if (burnSec > 0f) {
                        fuelRemaining = burnSec
                        fuelMax = burnSec
                        val rem = fuelStack.count - 1
                        fuel = if (rem > 0) fuelStack.copy(count = rem) else null
                        changed = true
                    }
                }
            }

            if (fuelRemaining > 0f) {
                cookProgress += dt
                changed = true
                if (cookProgress >= cookDuration) {
                    cookProgress = 0f
                    val remIn = currentIn!!.count - 1
                    input = if (remIn > 0) currentIn.copy(count = remIn) else null
                    val out = output
                    output = if (out == null) {
                        ItemStack(recipe.outputItemId, 1)
                    } else {
                        out.copy(count = out.count + 1)
                    }
                }
            } else {
                if (cookProgress > 0f) {
                    cookProgress = 0f
                    changed = true
                }
            }
        } else {
            if (cookProgress > 0f) {
                cookProgress = 0f
                changed = true
            }
        }
        return changed
    }
}

class ContainerManager {
    val chests = ConcurrentHashMap<BlockPosKey, ChestState>()
    val furnaces = ConcurrentHashMap<BlockPosKey, FurnaceState>()

    fun getOrCreateChest(pos: BlockPosKey): ChestState =
        chests.computeIfAbsent(pos) { ChestState() }

    fun getOrCreateFurnace(pos: BlockPosKey): FurnaceState =
        furnaces.computeIfAbsent(pos) { FurnaceState() }

    fun removeContainerAt(pos: BlockPosKey): List<ItemStack> {
        val drops = mutableListOf<ItemStack>()
        chests.remove(pos)?.slots?.forEach { if (it != null) drops.add(it) }
        furnaces.remove(pos)?.let { f ->
            f.input?.let { drops.add(it) }
            f.fuel?.let { drops.add(it) }
            f.output?.let { drops.add(it) }
        }
        return drops
    }

    fun tickAllFurnaces(dt: Float): Boolean {
        var anyChanged = false
        for (f in furnaces.values) {
            if (f.tick(dt)) anyChanged = true
        }
        return anyChanged
    }
}
