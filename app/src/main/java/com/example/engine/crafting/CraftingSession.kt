package com.example.engine.crafting

import com.example.engine.block.ItemType
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerInventory

sealed class SlotRef {
    data class Inventory(val index: Int) : SlotRef()
    data class CraftGrid(val index: Int) : SlotRef()
}

/**
 * Pure-Kotlin state machine implementing Minecraft-style inventory and 2x2 / 3x3 crafting grid interactions:
 * - Cursor stack pickup / merge / swap
 * - Long-press half-split pickup & single-item drop
 * - Touch-friendly "Place 1" and "Quick Move (Shift)" toggles
 * - Live shaped/shapeless recipe matching & output crafting
 * - Recipe Book auto-fill and ghost pattern preview
 */
class CraftingSession(
    val inventory: PlayerInventory,
    val gridWidth: Int
) {
    val gridSize: Int = gridWidth * gridWidth
    val craftGrid: Array<ItemStack?> = arrayOfNulls(gridSize)

    var cursorStack: ItemStack? = null
        private set
    var placeOneMode: Boolean = false
    var quickMoveMode: Boolean = false
    var previewRecipe: CraftingRecipe? = null
        private set

    fun currentMatch(): CraftingRecipe? =
        RecipeDatabase.findMatchingRecipe(craftGrid.toList(), gridWidth)

    fun getStack(ref: SlotRef): ItemStack? = when (ref) {
        is SlotRef.Inventory -> inventory.getSlot(ref.index)
        is SlotRef.CraftGrid -> craftGrid.getOrNull(ref.index)
    }

    private fun setStack(ref: SlotRef, stack: ItemStack?) {
        val normalized = if (stack != null && stack.count > 0) stack else null
        when (ref) {
            is SlotRef.Inventory -> inventory.setSlot(ref.index, normalized)
            is SlotRef.CraftGrid -> if (ref.index in craftGrid.indices) craftGrid[ref.index] = normalized
        }
    }

    private fun canMerge(a: ItemStack, b: ItemStack): Boolean =
        a.itemId == b.itemId && a.maxStack > 1 && a.durability < 0 && b.durability < 0

    fun tapSlot(ref: SlotRef) {
        if (ref is SlotRef.CraftGrid) previewRecipe = null

        if (quickMoveMode) {
            quickMoveSlot(ref)
            return
        }

        val slotStack = getStack(ref)
        val held = cursorStack

        if (held == null) {
            if (slotStack != null) {
                cursorStack = slotStack
                setStack(ref, null)
            }
            return
        }

        if (placeOneMode) {
            placeSingleFromCursor(ref)
            return
        }

        when {
            slotStack == null -> {
                setStack(ref, held)
                cursorStack = null
            }
            canMerge(slotStack, held) -> {
                val space = slotStack.maxStack - slotStack.count
                if (space > 0) {
                    val move = minOf(space, held.count)
                    setStack(ref, slotStack.copy(count = slotStack.count + move))
                    val rem = held.count - move
                    cursorStack = if (rem > 0) held.copy(count = rem) else null
                }
            }
            else -> {
                setStack(ref, held)
                cursorStack = slotStack
            }
        }
    }

    fun longPressSlot(ref: SlotRef) {
        if (ref is SlotRef.CraftGrid) previewRecipe = null
        val held = cursorStack
        if (held == null) {
            val slotStack = getStack(ref) ?: return
            if (slotStack.count <= 1) {
                cursorStack = slotStack
                setStack(ref, null)
            } else {
                val take = (slotStack.count + 1) / 2
                val leave = slotStack.count - take
                cursorStack = slotStack.copy(count = take)
                setStack(ref, slotStack.copy(count = leave))
            }
        } else {
            placeSingleFromCursor(ref)
        }
    }

    private fun placeSingleFromCursor(ref: SlotRef) {
        val held = cursorStack ?: return
        val slotStack = getStack(ref)
        if (slotStack == null) {
            setStack(ref, held.copy(count = 1))
            cursorStack = if (held.count > 1) held.copy(count = held.count - 1) else null
        } else if (canMerge(slotStack, held) && slotStack.count < slotStack.maxStack) {
            setStack(ref, slotStack.copy(count = slotStack.count + 1))
            cursorStack = if (held.count > 1) held.copy(count = held.count - 1) else null
        }
    }

    fun quickMoveSlot(ref: SlotRef) {
        when (ref) {
            is SlotRef.CraftGrid -> {
                val st = craftGrid.getOrNull(ref.index) ?: return
                if (inventory.addItem(st.itemId, st.count, st.durability)) {
                    craftGrid[ref.index] = null
                }
            }
            is SlotRef.Inventory -> {
                val st = inventory.getSlot(ref.index) ?: return
                val targetRange = if (ref.index < PlayerInventory.HOTBAR_SIZE) {
                    PlayerInventory.HOTBAR_SIZE until PlayerInventory.TOTAL_SLOTS
                } else {
                    0 until PlayerInventory.HOTBAR_SIZE
                }
                val leftover = moveIntoRange(st, targetRange)
                inventory.setSlot(ref.index, leftover)
            }
        }
    }

    private fun moveIntoRange(stack: ItemStack, range: IntRange): ItemStack? {
        var rem = stack.count
        if (stack.maxStack > 1 && stack.durability < 0) {
            for (i in range) {
                val existing = inventory.getSlot(i) ?: continue
                if (canMerge(existing, stack) && existing.count < existing.maxStack) {
                    val add = minOf(rem, existing.maxStack - existing.count)
                    inventory.setSlot(i, existing.copy(count = existing.count + add))
                    rem -= add
                    if (rem == 0) return null
                }
            }
        }
        for (i in range) {
            if (inventory.getSlot(i) == null) {
                inventory.setSlot(i, stack.copy(count = rem))
                return null
            }
        }
        return if (rem > 0) stack.copy(count = rem) else null
    }

    fun tapOutput(craftAll: Boolean = quickMoveMode): Boolean {
        val recipe = currentMatch() ?: return false
        val outId = recipe.outputItemId
        val outCount = recipe.outputCount
        val outMax = ItemType.maxStackFor(outId)
        val outDur = ItemType.fromId(outId)?.maxDurability ?: -1

        if (craftAll) {
            val maxTimes = RecipeDatabase.maxCraftableTimesInGrid(craftGrid.toList())
            if (maxTimes <= 0) return false
            var craftedAny = false
            repeat(maxTimes) {
                if (inventory.addItem(outId, outCount, outDur)) {
                    consumeOneFromGrid()
                    craftedAny = true
                } else {
                    return craftedAny
                }
            }
            return craftedAny
        }

        val held = cursorStack
        if (held == null) {
            cursorStack = ItemStack(outId, outCount, outDur)
            consumeOneFromGrid()
            return true
        }
        if (held.itemId == outId && outMax > 1 && outDur < 0 && held.count + outCount <= outMax) {
            cursorStack = held.copy(count = held.count + outCount)
            consumeOneFromGrid()
            return true
        }
        return false
    }

    private fun consumeOneFromGrid() {
        for (i in craftGrid.indices) {
            val st = craftGrid[i] ?: continue
            val next = st.count - 1
            craftGrid[i] = if (next > 0) st.copy(count = next) else null
        }
    }

    /**
     * Auto-fills the crafting grid from player inventory for [recipe] if it fits in [gridWidth]x[gridWidth].
     * If materials are insufficient, clears the grid and sets [previewRecipe] so the player sees the recipe layout.
     */
    fun selectRecipeFromBook(recipe: CraftingRecipe): Boolean {
        returnGridToInventory()
        returnCursorToInventory()

        if (recipe.patternHeight > gridWidth || recipe.patternWidth > gridWidth) {
            previewRecipe = recipe
            return false
        }

        val layout = recipe.layoutForGrid(gridWidth)
        // Verify we have enough items in inventory (considering flexibleKeys like ANY_LOG)
        val tempAvailable = HashMap<Int, Int>()
        for (i in 0 until PlayerInventory.TOTAL_SLOTS) {
            val s = inventory.getSlot(i) ?: continue
            tempAvailable[s.itemId] = (tempAvailable[s.itemId] ?: 0) + s.count
        }

        val resolvedIds = IntArray(gridSize)
        val pattern = recipe.pattern
        if (pattern != null) {
            for (r in pattern.indices) {
                val rowStr = pattern[r]
                for (c in rowStr.indices) {
                    val ch = rowStr[c]
                    if (ch == ' ') continue
                    val idx = r * gridWidth + c
                    val flex = recipe.flexibleKeys[ch]
                    val chosen = if (flex != null) {
                        flex.firstOrNull { (tempAvailable[it] ?: 0) > 0 }
                    } else {
                        val exact = recipe.keys[ch] ?: 0
                        if ((tempAvailable[exact] ?: 0) > 0) exact else null
                    }
                    if (chosen == null) {
                        previewRecipe = recipe
                        return false
                    }
                    tempAvailable[chosen] = (tempAvailable[chosen] ?: 0) - 1
                    resolvedIds[idx] = chosen
                }
            }
        } else {
            for (i in layout.indices) {
                val reqId = layout[i]
                if (reqId == 0) continue
                if ((tempAvailable[reqId] ?: 0) <= 0) {
                    previewRecipe = recipe
                    return false
                }
                tempAvailable[reqId] = (tempAvailable[reqId] ?: 0) - 1
                resolvedIds[i] = reqId
            }
        }

        // Pull 1 item per slot from inventory into craftGrid
        for (i in resolvedIds.indices) {
            val id = resolvedIds[i]
            if (id != 0 && inventory.removeItem(id, 1)) {
                craftGrid[i] = ItemStack(id, 1)
            }
        }
        previewRecipe = null
        return true
    }

    fun returnCursorToInventory() {
        val held = cursorStack ?: return
        if (inventory.addItem(held.itemId, held.count, held.durability)) {
            cursorStack = null
        }
    }

    fun clearGridToInventory() {
        returnGridToInventory()
        previewRecipe = null
    }

    fun returnGridToInventory() {
        for (i in craftGrid.indices) {
            val st = craftGrid[i] ?: continue
            if (inventory.addItem(st.itemId, st.count, st.durability)) {
                craftGrid[i] = null
            }
        }
    }

    fun close() {
        returnCursorToInventory()
        returnGridToInventory()
        previewRecipe = null
    }
}

sealed class ChestSlotRef {
    data class Chest(val index: Int) : ChestSlotRef()
    data class Inventory(val index: Int) : ChestSlotRef()
}

/**
 * Pure-Kotlin state machine implementing Minecraft-style Chest container interactions:
 * - Cursor stack pickup / merge / swap across Chest (0..15) & Inventory (0..31)
 * - Long-press half-split pickup & single-item drop
 * - Touch-friendly "+1" (place single) and "SHIFT" (quick move between chest <-> pack/hotbar)
 * - Quick-Stack matching items from Pack/Hotbar into Chest & Sort Chest
 */
class ChestSession(
    val chest: ChestState,
    val inventory: PlayerInventory
) {
    var cursorStack: ItemStack? = null
        private set
    var placeOneMode: Boolean = false
    var quickMoveMode: Boolean = false

    fun getStack(ref: ChestSlotRef): ItemStack? = when (ref) {
        is ChestSlotRef.Chest -> chest.slots.getOrNull(ref.index)
        is ChestSlotRef.Inventory -> inventory.getSlot(ref.index)
    }

    private fun setStack(ref: ChestSlotRef, stack: ItemStack?) {
        val normalized = if (stack != null && stack.count > 0) stack else null
        when (ref) {
            is ChestSlotRef.Chest -> if (ref.index in chest.slots.indices) chest.slots[ref.index] = normalized
            is ChestSlotRef.Inventory -> inventory.setSlot(ref.index, normalized)
        }
    }

    private fun canMerge(a: ItemStack, b: ItemStack): Boolean =
        a.itemId == b.itemId && a.maxStack > 1 && a.durability < 0 && b.durability < 0

    fun tapSlot(ref: ChestSlotRef) {
        if (quickMoveMode) {
            quickMoveSlot(ref)
            return
        }

        val slotStack = getStack(ref)
        val held = cursorStack

        if (held == null) {
            if (slotStack != null) {
                cursorStack = slotStack
                setStack(ref, null)
            }
            return
        }

        if (placeOneMode) {
            placeSingleFromCursor(ref)
            return
        }

        when {
            slotStack == null -> {
                setStack(ref, held)
                cursorStack = null
            }
            canMerge(slotStack, held) -> {
                val space = slotStack.maxStack - slotStack.count
                if (space > 0) {
                    val move = minOf(space, held.count)
                    setStack(ref, slotStack.copy(count = slotStack.count + move))
                    val rem = held.count - move
                    cursorStack = if (rem > 0) held.copy(count = rem) else null
                }
            }
            else -> {
                setStack(ref, held)
                cursorStack = slotStack
            }
        }
    }

    fun longPressSlot(ref: ChestSlotRef) {
        val held = cursorStack
        if (held == null) {
            val slotStack = getStack(ref) ?: return
            if (slotStack.count <= 1) {
                cursorStack = slotStack
                setStack(ref, null)
            } else {
                val take = (slotStack.count + 1) / 2
                val leave = slotStack.count - take
                cursorStack = slotStack.copy(count = take)
                setStack(ref, slotStack.copy(count = leave))
            }
        } else {
            placeSingleFromCursor(ref)
        }
    }

    private fun placeSingleFromCursor(ref: ChestSlotRef) {
        val held = cursorStack ?: return
        val slotStack = getStack(ref)
        if (slotStack == null) {
            setStack(ref, held.copy(count = 1))
            cursorStack = if (held.count > 1) held.copy(count = held.count - 1) else null
        } else if (canMerge(slotStack, held) && slotStack.count < slotStack.maxStack) {
            setStack(ref, slotStack.copy(count = slotStack.count + 1))
            cursorStack = if (held.count > 1) held.copy(count = held.count - 1) else null
        }
    }

    fun quickMoveSlot(ref: ChestSlotRef) {
        when (ref) {
            is ChestSlotRef.Chest -> {
                val st = chest.slots.getOrNull(ref.index) ?: return
                val leftover = moveIntoInventory(st)
                chest.slots[ref.index] = leftover
            }
            is ChestSlotRef.Inventory -> {
                val st = inventory.getSlot(ref.index) ?: return
                val leftover = moveIntoChest(st)
                inventory.setSlot(ref.index, leftover)
            }
        }
    }

    private fun moveIntoChest(stack: ItemStack): ItemStack? {
        var rem = stack.count
        if (stack.maxStack > 1 && stack.durability < 0) {
            for (i in chest.slots.indices) {
                val existing = chest.slots[i] ?: continue
                if (canMerge(existing, stack) && existing.count < existing.maxStack) {
                    val add = minOf(rem, existing.maxStack - existing.count)
                    chest.slots[i] = existing.copy(count = existing.count + add)
                    rem -= add
                    if (rem == 0) return null
                }
            }
        }
        for (i in chest.slots.indices) {
            if (chest.slots[i] == null) {
                chest.slots[i] = stack.copy(count = rem)
                return null
            }
        }
        return if (rem > 0) stack.copy(count = rem) else null
    }

    private fun moveIntoInventory(stack: ItemStack): ItemStack? {
        var rem = stack.count
        // Prefer merging into hotbar first, then pack, then placing in pack first or hotbar
        val order = (PlayerInventory.HOTBAR_SIZE until PlayerInventory.TOTAL_SLOTS) +
            (0 until PlayerInventory.HOTBAR_SIZE)
        if (stack.maxStack > 1 && stack.durability < 0) {
            for (i in order) {
                val existing = inventory.getSlot(i) ?: continue
                if (canMerge(existing, stack) && existing.count < existing.maxStack) {
                    val add = minOf(rem, existing.maxStack - existing.count)
                    inventory.setSlot(i, existing.copy(count = existing.count + add))
                    rem -= add
                    if (rem == 0) return null
                }
            }
        }
        for (i in order) {
            if (inventory.getSlot(i) == null) {
                inventory.setSlot(i, stack.copy(count = rem))
                return null
            }
        }
        return if (rem > 0) stack.copy(count = rem) else null
    }

    /**
     * Quick-stacks items from player Pack (slots 8..31) into existing stacks in the chest.
     */
    fun quickStackFromPack(): Int {
        val chestItemIds = chest.slots.filterNotNull().map { it.itemId }.toSet()
        if (chestItemIds.isEmpty()) return 0
        var movedTypes = 0
        for (idx in PlayerInventory.HOTBAR_SIZE until PlayerInventory.TOTAL_SLOTS) {
            val st = inventory.getSlot(idx) ?: continue
            if (st.itemId in chestItemIds) {
                val leftover = moveIntoChest(st)
                if (leftover == null || leftover.count < st.count) {
                    movedTypes++
                    inventory.setSlot(idx, leftover)
                }
            }
        }
        return movedTypes
    }

    fun sortChest() {
        val items = chest.slots.filterNotNull().toMutableList()
        if (items.isEmpty()) return
        val merged = mutableListOf<ItemStack>()
        for (st in items) {
            if (st.maxStack > 1 && st.durability < 0) {
                var rem = st.count
                for (i in merged.indices) {
                    val existing = merged[i]
                    if (canMerge(existing, st) && existing.count < existing.maxStack) {
                        val add = minOf(rem, existing.maxStack - existing.count)
                        merged[i] = existing.copy(count = existing.count + add)
                        rem -= add
                        if (rem == 0) break
                    }
                }
                if (rem > 0) merged.add(st.copy(count = rem))
            } else {
                merged.add(st)
            }
        }
        merged.sortWith(compareBy<ItemStack> { it.itemId }.thenByDescending { it.count })
        for (i in chest.slots.indices) {
            chest.slots[i] = merged.getOrNull(i)
        }
    }

    fun returnCursorToInventory() {
        val held = cursorStack ?: return
        val leftover = moveIntoInventory(held)
        if (leftover == null) {
            cursorStack = null
        } else {
            val chestLeftover = moveIntoChest(leftover)
            cursorStack = chestLeftover
        }
    }

    fun close() {
        returnCursorToInventory()
    }
}
