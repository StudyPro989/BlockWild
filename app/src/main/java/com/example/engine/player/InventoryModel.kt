package com.example.engine.player

import com.example.engine.block.BlockType
import com.example.engine.block.ItemKind
import com.example.engine.block.ItemType

enum class GameMode(val label: String) {
    SURVIVAL("Survival"),
    CREATIVE("Creative")
}

enum class Difficulty(val label: String, val damageMultiplier: Float) {
    PEACEFUL("Peaceful", 0f),
    STANDARD("Standard", 1f),
    HARD("Hard", 1.5f)
}

data class ItemStack(
    val itemId: Int,
    val count: Int,
    val durability: Int = -1
) {
    val blockType: BlockType? get() = BlockType.fromItemId(itemId)
    val itemType: ItemType? get() = ItemType.fromId(itemId)
    val displayName: String get() = ItemType.displayNameFor(itemId)
    val maxStack: Int get() = ItemType.maxStackFor(itemId)
    val isFood: Boolean get() = itemType?.kind == ItemKind.FOOD
}

class PlayerInventory(
    val slots: Array<ItemStack?> = arrayOfNulls(TOTAL_SLOTS)
) {
    fun getSlot(index: Int): ItemStack? = if (index in slots.indices) slots[index] else null

    fun setSlot(index: Int, stack: ItemStack?) {
        if (index in slots.indices) {
            slots[index] = if (stack != null && stack.count > 0) stack else null
        }
    }

    fun addItem(itemId: Int, amount: Int = 1, durability: Int = -1): Boolean {
        if (itemId <= 0 || amount <= 0) return false
        val maxStack = ItemType.maxStackFor(itemId)
        val initialDur = if (durability >= 0) durability else (ItemType.fromId(itemId)?.maxDurability ?: -1)
        var remaining = amount

        if (maxStack > 1) {
            for (i in slots.indices) {
                val existing = slots[i]
                if (existing != null && existing.itemId == itemId && existing.count < maxStack) {
                    val add = minOf(remaining, maxStack - existing.count)
                    slots[i] = existing.copy(count = existing.count + add)
                    remaining -= add
                    if (remaining == 0) return true
                }
            }
        }

        for (i in slots.indices) {
            if (slots[i] == null) {
                val add = minOf(remaining, maxStack)
                slots[i] = ItemStack(itemId, add, initialDur)
                remaining -= add
                if (remaining == 0) return true
            }
        }
        return remaining < amount
    }

    fun addBlock(blockId: Byte, amount: Int = 1): Boolean = addItem(blockId.toInt() and 0xFF, amount)

    fun countItem(itemId: Int): Int {
        var total = 0
        for (s in slots) {
            if (s != null && s.itemId == itemId) total += s.count
        }
        return total
    }

    fun removeItem(itemId: Int, amount: Int): Boolean {
        if (countItem(itemId) < amount) return false
        var remaining = amount
        for (i in slots.indices) {
            val s = slots[i] ?: continue
            if (s.itemId == itemId) {
                if (s.count <= remaining) {
                    remaining -= s.count
                    slots[i] = null
                } else {
                    slots[i] = s.copy(count = s.count - remaining)
                    remaining = 0
                }
                if (remaining == 0) return true
            }
        }
        return true
    }

    fun consumeFromSlot(slotIndex: Int, isCreative: Boolean): BlockType? {
        val stack = getSlot(slotIndex) ?: return null
        val block = stack.blockType ?: return null
        if (block == BlockType.AIR || block == BlockType.WATER) return null
        if (!isCreative) {
            val nextCount = stack.count - 1
            slots[slotIndex] = if (nextCount > 0) stack.copy(count = nextCount) else null
        }
        return block
    }

    fun consumeFoodFromSlot(slotIndex: Int): ItemType? {
        val stack = getSlot(slotIndex) ?: return null
        val food = stack.itemType ?: return null
        if (food.kind != ItemKind.FOOD) return null
        val nextCount = stack.count - 1
        slots[slotIndex] = if (nextCount > 0) stack.copy(count = nextCount) else null
        return food
    }

    fun damageToolInSlot(slotIndex: Int): Boolean {
        val stack = getSlot(slotIndex) ?: return false
        if (stack.durability <= 0) return false
        val nextDur = stack.durability - 1
        if (nextDur <= 0) {
            slots[slotIndex] = null
            return true // tool broke
        } else {
            slots[slotIndex] = stack.copy(durability = nextDur)
            return false
        }
    }

    fun swapSlots(a: Int, b: Int) {
        if (a !in slots.indices || b !in slots.indices || a == b) return
        val tmp = slots[a]
        slots[a] = slots[b]
        slots[b] = tmp
    }

    fun toJson(): String {
        val sb = StringBuilder()
        var first = true
        for (i in slots.indices) {
            val s = slots[i]
            if (s != null) {
                if (!first) sb.append(';')
                first = false
                sb.append(i)
                    .append(':').append(s.itemId)
                    .append(':').append(s.count)
                    .append(':').append(s.durability)
            }
        }
        return sb.toString()
    }

    fun snapshot(): List<ItemStack?> = slots.toList()

    companion object {
        const val HOTBAR_SIZE = 8
        const val TOTAL_SLOTS = 32
        const val MAX_STACK = 64

        fun createStarterInventory(mode: GameMode): PlayerInventory {
            val inv = PlayerInventory()
            if (mode == GameMode.CREATIVE) {
                val defaults = listOf(
                    BlockType.GRASS,
                    BlockType.STONE,
                    BlockType.OAK_LOG,
                    BlockType.PLANKS,
                    BlockType.STONE_BRICKS,
                    BlockType.GLASS,
                    BlockType.LANTERN,
                    BlockType.CRAFTING_WORKBENCH
                )
                defaults.forEachIndexed { idx, block ->
                    inv.setSlot(idx, ItemStack(block.id.toInt(), 64))
                }
            } else {
                inv.setSlot(0, ItemStack(ItemType.WOOD_PICKAXE.id, 1, ItemType.WOOD_PICKAXE.maxDurability))
                inv.setSlot(1, ItemStack(BlockType.PLANKS.id.toInt(), 12))
                inv.setSlot(2, ItemStack(BlockType.COBBLESTONE.id.toInt(), 8))
                inv.setSlot(3, ItemStack(ItemType.TRAIL_BREAD.id, 3))
                inv.setSlot(4, ItemStack(BlockType.LANTERN.id.toInt(), 4))
                inv.setSlot(5, ItemStack(BlockType.OAK_LOG.id.toInt(), 4))
            }
            return inv
        }

        fun fromJson(json: String, fallbackMode: GameMode): PlayerInventory {
            if (json.isBlank()) return createStarterInventory(fallbackMode)
            return try {
                val inv = PlayerInventory()
                val entries = json.split(';')
                for (entry in entries) {
                    if (entry.isBlank()) continue
                    val parts = entry.split(':')
                    if (parts.size < 3) continue
                    val slot = parts[0].toInt()
                    val id = parts[1].toInt()
                    val count = parts[2].toInt()
                    val dur = if (parts.size >= 4) parts[3].toInt() else (ItemType.fromId(id)?.maxDurability ?: -1)
                    if (slot in 0 until TOTAL_SLOTS && count > 0) {
                        inv.setSlot(slot, ItemStack(id, count, dur))
                    }
                }
                inv
            } catch (_: Exception) {
                createStarterInventory(fallbackMode)
            }
        }
    }
}
