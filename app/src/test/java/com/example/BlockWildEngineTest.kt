package com.example

import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.crafting.FurnaceState
import com.example.engine.crafting.RecipeDatabase
import com.example.engine.creature.CreatureAiState
import com.example.engine.creature.CreatureEntity
import com.example.engine.creature.CreatureManager
import com.example.engine.creature.CreatureSpecies
import com.example.engine.player.GameMode
import com.example.engine.player.Difficulty
import com.example.engine.player.InputSnapshot
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerController
import com.example.engine.player.PlayerInventory
import com.example.engine.player.VoxelRaycast
import com.example.engine.world.ChunkCoord
import com.example.engine.world.ChunkData
import com.example.engine.world.ChunkMesher
import com.example.engine.world.StructureGenerator
import com.example.engine.world.SurfaceBiome
import com.example.engine.world.WorldGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockWildEngineTest {

    @Test
    fun `world generator is deterministic for identical seed and generates bedrock`() {
        val gen1 = WorldGenerator(123456L)
        val gen2 = WorldGenerator(123456L)
        val c1 = ChunkData(ChunkCoord(0, 0))
        val c2 = ChunkData(ChunkCoord(0, 0))

        gen1.generateChunk(c1)
        gen2.generateChunk(c2)

        assertTrue(c1.isGenerated)
        assertEquals(BlockType.BEDROCK.id, c1.getBlock(4, 0, 4))
        assertTrue(c1.blocks.contentEquals(c2.blocks))
    }

    @Test
    fun `greedy mesher builds non-empty culled geometry for generated chunk`() {
        val gen = WorldGenerator(42L)
        val chunk = ChunkData(ChunkCoord(0, 0))
        gen.generateChunk(chunk)

        val mesh = ChunkMesher.buildMesh(chunk, null, null, null, null, enableAmbientOcclusion = true)
        assertTrue(mesh.opaqueIndices.isNotEmpty())
        assertTrue(mesh.opaqueVertices.isNotEmpty())
    }

    @Test
    fun `raycast hits target block and returns adjacent placement face normal`() {
        val hit = VoxelRaycast.cast(
            originX = 0.5f,
            originY = 5.5f,
            originZ = 0.5f,
            dirX = 1f,
            dirY = 0f,
            dirZ = 0f,
            maxDistance = 6f
        ) { bx, by, bz ->
            if (bx == 3 && by == 5 && bz == 0) BlockType.STONE else BlockType.AIR
        }

        assertNotNull(hit)
        assertEquals(3, hit!!.blockX)
        assertEquals(5, hit.blockY)
        assertEquals(0, hit.blockZ)
        assertEquals(-1, hit.normalX)
        assertEquals(0, hit.normalY)
        assertEquals(0, hit.normalZ)
    }

    @Test
    fun `player AABB stops against solid wall and stands on ground`() {
        val player = PlayerController(x = 1.5f, y = 10.0f, z = 1.5f, yawRad = 1.5707964f) // facing +X
        val getBlock: (Int, Int, Int) -> BlockType = { bx, by, bz ->
            when {
                by <= 9 -> BlockType.STONE
                bx == 3 && by in 10..12 && bz in 0..3 -> BlockType.STONE
                else -> BlockType.AIR
            }
        }

        repeat(40) {
            player.stepPhysics(
                dt = 0.02f,
                input = InputSnapshot(moveForward = 1f),
                mode = GameMode.SURVIVAL,
                difficulty = Difficulty.STANDARD,
                getBlock = getBlock,
                onRespawn = {}
            )
        }

        // Player halfWidth is 0.30, wall starts at x = 3.0 -> player x must stay <= 2.71
        assertTrue("Expected player stopped before wall at x=3, got ${player.x}", player.x <= 2.71f)
        assertTrue("Expected player grounded on y=10, got ${player.y}", player.y in 9.99f..10.05f)
    }

    @Test
    fun `inventory add consume and json roundtrip preserves stacks`() {
        val inv = PlayerInventory.createStarterInventory(GameMode.SURVIVAL)
        assertTrue(inv.addBlock(BlockType.AMBER_CRYSTAL.id, 3))

        val json = inv.toJson()
        val restored = PlayerInventory.fromJson(json, GameMode.SURVIVAL)

        val amberSlot = restored.slots.indexOfFirst { it?.itemId == BlockType.AMBER_CRYSTAL.id.toInt() }
        assertTrue(amberSlot >= 0)
        assertEquals(3, restored.getSlot(amberSlot)?.count)

        val consumed = restored.consumeFromSlot(amberSlot, isCreative = false)
        assertEquals(BlockType.AMBER_CRYSTAL, consumed)
        assertEquals(2, restored.getSlot(amberSlot)?.count)
    }

    @Test
    fun `crafting chain converts oak logs to planks sticks and timber pickaxe`() {
        val inv = PlayerInventory()
        assertTrue(inv.addItem(BlockType.OAK_LOG.id.toInt(), 2))

        val planksRecipe = RecipeDatabase.craftingRecipes.first { it.id == "planks_oak" }
        val sticksRecipe = RecipeDatabase.craftingRecipes.first { it.id == "sticks" }
        val pickaxeRecipe = RecipeDatabase.craftingRecipes.first { it.id == "wood_pickaxe" }

        assertFalse(RecipeDatabase.canCraft(pickaxeRecipe, inv))
        assertTrue(RecipeDatabase.craft(planksRecipe, inv))
        assertTrue(RecipeDatabase.craft(planksRecipe, inv))
        assertEquals(8, inv.countItem(BlockType.PLANKS.id.toInt()))

        assertTrue(RecipeDatabase.craft(sticksRecipe, inv))
        assertEquals(4, inv.countItem(ItemType.STICK.id))
        assertEquals(6, inv.countItem(BlockType.PLANKS.id.toInt()))

        assertTrue(RecipeDatabase.craft(pickaxeRecipe, inv))
        assertEquals(1, inv.countItem(ItemType.WOOD_PICKAXE.id))
        val pickSlot = inv.slots.first { it?.itemId == ItemType.WOOD_PICKAXE.id }!!
        assertEquals(ItemType.WOOD_PICKAXE.maxDurability, pickSlot.durability)
    }

    @Test
    fun `furnace consumes fuel and smelts ironstone ore and raw meat`() {
        val furnace = FurnaceState(
            input = ItemStack(BlockType.IRONSTONE_ORE.id.toInt(), 1),
            fuel = ItemStack(ItemType.COAL.id, 1)
        )
        repeat(50) {
            furnace.tick(0.1f)
        }
        assertEquals(null, furnace.input)
        assertEquals(ItemType.IRONSTONE_INGOT.id, furnace.output?.itemId)
        assertEquals(1, furnace.output?.count)

        furnace.output = null
        furnace.input = ItemStack(ItemType.RAW_MEAT.id, 1)
        repeat(40) {
            furnace.tick(0.1f)
        }
        assertEquals(null, furnace.input)
        assertEquals(ItemType.COOKED_MEAT.id, furnace.output?.itemId)
        assertEquals(1, furnace.output?.count)
    }

    @Test
    fun `damaging creature triggers flee and yields meat drops on defeat`() {
        val manager = CreatureManager(99L)
        val buck = CreatureEntity(
            id = 1,
            species = CreatureSpecies.MOSSBUCK,
            x = 5f,
            y = 20f,
            z = 5f
        )

        val firstHitDrops = manager.damageCreature(buck, damage = 4, attackerX = 3f, attackerZ = 5f)
        assertTrue(firstHitDrops.isEmpty())
        assertEquals(CreatureAiState.FLEE, buck.aiState)
        assertEquals(6, buck.health)

        val lethalDrops = manager.damageCreature(buck, damage = 7, attackerX = 3f, attackerZ = 5f)
        assertTrue(lethalDrops.isNotEmpty())
        assertEquals(ItemType.RAW_MEAT.id, lethalDrops.first().itemId)
        assertTrue(lethalDrops.first().count in 1..2)
    }

    @Test
    fun `world generator produces diverse biomes across regional coordinates`() {
        val gen = WorldGenerator(777777L)
        val foundBiomes = mutableSetOf<SurfaceBiome>()
        for (x in -1600..1600 step 128) {
            for (z in -1600..1600 step 128) {
                val h = gen.sampleHeight(x, z)
                foundBiomes.add(gen.sampleBiome(x, z, h))
            }
        }
        assertTrue("Expected at least 5 distinct biomes, got $foundBiomes", foundBiomes.size >= 5)
    }

    @Test
    fun `structure generator resolves terrain-aware landmarks and populates chest loot`() {
        val gen = WorldGenerator(13579L)
        var foundLoot = false
        for (rz in -3..3) {
            for (rx in -3..3) {
                val anchor = StructureGenerator.resolveStructureInRegion(rx, rz, gen) ?: continue
                val cx = ChunkData.worldToChunk(anchor.centerX)
                val cz = ChunkData.worldToChunk(anchor.centerZ)
                for (dz in -1..1) {
                    for (dx in -1..1) {
                        val chunk = ChunkData(ChunkCoord(cx + dx, cz + dz))
                        val (chests, _) = gen.generateChunk(chunk)
                        if (chests.isNotEmpty()) {
                            foundLoot = true
                            assertTrue(chests.first().items.isNotEmpty())
                        }
                    }
                }
                if (foundLoot) break
            }
            if (foundLoot) break
        }
        assertTrue("Expected at least one structure with chest loot in nearby regions", foundLoot)
    }

    @Test
    fun `caravan trader barter removes cost items and grants reward`() {
        val inv = PlayerInventory()
        val offer = CreatureManager.TRADER_OFFERS.first { it.id == "trade_copper_pick" }
        assertTrue(inv.addItem(offer.costItemId, offer.costCount))

        assertTrue(inv.removeItem(offer.costItemId, offer.costCount))
        assertTrue(inv.addItem(offer.rewardItemId, offer.rewardCount))
        assertEquals(0, inv.countItem(offer.costItemId))
        assertEquals(offer.rewardCount, inv.countItem(offer.rewardItemId))
    }
}
