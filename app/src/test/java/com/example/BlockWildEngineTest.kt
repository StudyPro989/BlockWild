package com.example

import com.example.engine.audio.SoundEffect
import com.example.engine.audio.SoundSynth
import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.crafting.ChestSession
import com.example.engine.crafting.ChestSlotRef
import com.example.engine.crafting.ChestState
import com.example.engine.crafting.FurnaceState
import com.example.engine.crafting.RecipeDatabase
import com.example.engine.creature.CreatureAiState
import com.example.engine.creature.CreatureEntity
import com.example.engine.creature.CreatureManager
import com.example.engine.creature.CreatureSpecies
import com.example.engine.multiplayer.LanProtocol
import com.example.engine.multiplayer.RemotePlayerState
import com.example.engine.multiplayer.WifiLanGuard
import com.example.engine.player.GameMode
import com.example.engine.player.Difficulty
import com.example.engine.player.InputSnapshot
import com.example.engine.player.ItemStack
import com.example.engine.player.PlayerController
import com.example.engine.player.PlayerInventory
import com.example.engine.player.PlayerSkin
import com.example.engine.player.VoxelRaycast
import com.example.engine.world.ChunkCoord
import com.example.engine.world.ChunkData
import com.example.engine.world.ChunkMesher
import com.example.engine.world.StructureGenerator
import com.example.engine.world.SurfaceBiome
import com.example.engine.world.WorldDimension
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

    @Test
    fun `2x2 and 3x3 shaped mirrored and shapeless crafting recipes match accurately`() {
        val planks = ItemStack(BlockType.PLANKS.id.toInt(), 1)
        val stick = ItemStack(ItemType.STICK.id, 1)
        val log = ItemStack(BlockType.OAK_LOG.id.toInt(), 1)

        // 2x2: single oak log anywhere -> planks_oak
        val logGrid = listOf(null, null, null, log)
        assertEquals("planks_oak", RecipeDatabase.findMatchingRecipe(logGrid, 2)?.id)

        // 2x2: vertical planks -> sticks; horizontal planks -> thatch_roof
        val stickGrid = listOf(null, planks, null, planks)
        assertEquals("sticks", RecipeDatabase.findMatchingRecipe(stickGrid, 2)?.id)
        val thatchGrid = listOf(planks, planks, null, null)
        assertEquals("thatch_roof", RecipeDatabase.findMatchingRecipe(thatchGrid, 2)?.id)

        // 2x2: 4 planks -> workbench
        val benchGrid = listOf(planks, planks, planks, planks)
        assertEquals("workbench", RecipeDatabase.findMatchingRecipe(benchGrid, 2)?.id)

        // 3x3: wood pickaxe
        val pickGrid = listOf(
            planks, planks, planks,
            null, stick, null,
            null, stick, null
        )
        assertEquals("wood_pickaxe", RecipeDatabase.findMatchingRecipe(pickGrid, 3)?.id)

        // 3x3: mirrored wood axe (left-facing vs right-facing)
        val axeNormal = listOf(
            planks, planks, null,
            planks, stick, null,
            null, stick, null
        )
        val axeMirrored = listOf(
            null, planks, planks,
            null, stick, planks,
            null, stick, null
        )
        assertEquals("wood_axe", RecipeDatabase.findMatchingRecipe(axeNormal, 3)?.id)
        assertEquals("wood_axe", RecipeDatabase.findMatchingRecipe(axeMirrored, 3)?.id)
    }

    @Test
    fun `crafting session handles split pickup, single placement, recipe autofill, and close return`() {
        val inv = PlayerInventory()
        inv.setSlot(0, ItemStack(BlockType.PLANKS.id.toInt(), 8))

        val session = com.example.engine.crafting.CraftingSession(inv, gridWidth = 2)
        // Long press hotbar slot 0 -> splits half (4 on cursor, 4 in slot)
        session.longPressSlot(com.example.engine.crafting.SlotRef.Inventory(0))
        assertEquals(4, session.cursorStack?.count)
        assertEquals(4, inv.getSlot(0)?.count)

        // Enable +1 mode and spread 4 planks into 2x2 grid to form Workbench
        session.placeOneMode = true
        for (idx in 0..3) {
            session.tapSlot(com.example.engine.crafting.SlotRef.CraftGrid(idx))
        }
        assertEquals(null, session.cursorStack)
        assertEquals("workbench", session.currentMatch()?.id)

        // Take crafted workbench onto cursor, then close -> returns workbench to inventory
        assertTrue(session.tapOutput())
        assertEquals(BlockType.CRAFTING_WORKBENCH.id.toInt(), session.cursorStack?.itemId)
        session.close()
        assertEquals(null, session.cursorStack)
        assertEquals(1, inv.countItem(BlockType.CRAFTING_WORKBENCH.id.toInt()))
        assertEquals(4, inv.countItem(BlockType.PLANKS.id.toInt()))
    }

    @Test
    fun `phase 4 dimension generators produce unique terrain and safe return portals`() {
        val ashen = WorldGenerator(54321L, WorldDimension.ASHEN_DEPTHS)
        val voidDim = WorldGenerator(54321L, WorldDimension.VOID_EXPANSE)
        val drowned = WorldGenerator(54321L, WorldDimension.DROWNED_KINGDOM)

        val ashenChunk = ChunkData(ChunkCoord(0, 0))
        val voidChunk = ChunkData(ChunkCoord(0, 0))
        val drownedChunk = ChunkData(ChunkCoord(0, 0))

        ashen.generateChunk(ashenChunk)
        voidDim.generateChunk(voidChunk)
        drowned.generateChunk(drownedChunk)

        // Return portals are placed at (10, spawnPadY + 1, 8) -> i.e. (10, safeY, 8)
        assertEquals(BlockType.RETURN_PORTAL.id, ashenChunk.getBlock(10, ashen.findSafeSpawnY(8, 8), 8))
        assertEquals(BlockType.RETURN_PORTAL.id, voidChunk.getBlock(10, voidDim.findSafeSpawnY(8, 8), 8))
        assertEquals(BlockType.RETURN_PORTAL.id, drownedChunk.getBlock(10, drowned.findSafeSpawnY(8, 8), 8))

        // Verify signature blocks in each dimension
        var hasBasalt = false
        var hasVoidStone = false
        var hasAbyssal = false
        for (i in ashenChunk.blocks.indices) {
            if (ashenChunk.blocks[i] == BlockType.BASALT.id) hasBasalt = true
            if (voidChunk.blocks[i] == BlockType.VOID_STONE.id) hasVoidStone = true
            if (drownedChunk.blocks[i] == BlockType.ABYSSAL_STONE.id) hasAbyssal = true
        }
        assertTrue(hasBasalt)
        assertTrue(hasVoidStone)
        assertTrue(hasAbyssal)
    }

    @Test
    fun `phase 4 portal recipes, cinder smelting, and void blade crafting match`() {
        val inv = PlayerInventory()
        inv.addItem(BlockType.STONE_BRICKS.id.toInt(), 4)
        inv.addItem(ItemType.AMBER_SHARD.id, 2)
        inv.addItem(ItemType.COAL.id, 2)
        inv.addItem(BlockType.LANTERN.id.toInt(), 1)

        val ashenPortalRecipe = RecipeDatabase.craftingRecipes.first { it.id == "ashen_portal" }
        assertTrue(RecipeDatabase.craft(ashenPortalRecipe, inv))
        assertEquals(1, inv.countItem(BlockType.ASHEN_PORTAL.id.toInt()))

        val furnace = FurnaceState(
            input = ItemStack(BlockType.CINDER_ORE.id.toInt(), 1),
            fuel = ItemStack(ItemType.COAL.id, 1)
        )
        repeat(60) { furnace.tick(0.1f) }
        assertEquals(ItemType.CINDER_INGOT.id, furnace.output?.itemId)

        val voidShard = ItemStack(ItemType.VOID_SHARD.id, 1)
        val stick = ItemStack(ItemType.STICK.id, 1)
        val voidBladeGrid = listOf(
            null, voidShard, null,
            null, voidShard, null,
            null, stick, null
        )
        assertEquals("void_blade", RecipeDatabase.findMatchingRecipe(voidBladeGrid, 3)?.id)
    }

    @Test
    fun `player skins resolve by id and provide valid normalized rgb palettes`() {
        assertEquals(6, PlayerSkin.entries.size)
        assertEquals(PlayerSkin.VOID_WANDERER, PlayerSkin.fromId("void_wanderer"))
        assertEquals(PlayerSkin.RANGER, PlayerSkin.fromId("unknown_id"))

        for (skin in PlayerSkin.entries) {
            val (r, g, b) = skin.rgb(skin.tunicColor)
            assertTrue(r in 0f..1f)
            assertTrue(g in 0f..1f)
            assertTrue(b in 0f..1f)
        }
    }

    @Test
    fun `chest session handles half split, shift quick move, quick stack, sort, and close`() {
        val chest = ChestState()
        chest.slots[0] = ItemStack(BlockType.PLANKS.id.toInt(), 10)
        chest.slots[2] = ItemStack(BlockType.STONE.id.toInt(), 4)
        chest.slots[3] = ItemStack(BlockType.PLANKS.id.toInt(), 6)

        val inv = PlayerInventory()
        inv.setSlot(8, ItemStack(BlockType.PLANKS.id.toInt(), 12)) // in pack
        inv.setSlot(9, ItemStack(ItemType.COAL.id, 5)) // in pack

        val session = ChestSession(chest, inv)
        // Quick-stack planks from pack into chest (already has planks)
        val movedTypes = session.quickStackFromPack()
        assertEquals(1, movedTypes)
        assertEquals(null, inv.getSlot(8))
        assertEquals(28, chest.slots.filterNotNull().filter { it.itemId == BlockType.PLANKS.id.toInt() }.sumOf { it.count })

        // Sort chest -> merges partial planks stacks and packs slots cleanly
        session.sortChest()
        assertEquals(2, chest.slots.count { it != null })

        // Half-split from chest slot 0
        session.longPressSlot(ChestSlotRef.Chest(0))
        assertNotNull(session.cursorStack)
        val cursorCount = session.cursorStack!!.count
        assertTrue(cursorCount > 0)

        // Shift quick-move coal from pack slot 9 into chest
        session.quickMoveMode = true
        session.tapSlot(ChestSlotRef.Inventory(9))
        assertEquals(null, inv.getSlot(9))
        assertEquals(5, chest.slots.filterNotNull().first { it.itemId == ItemType.COAL.id }.count)

        // Close returns held cursor item back to inventory
        session.close()
        assertEquals(null, session.cursorStack)
        assertEquals(cursorCount, inv.countItem(BlockType.STONE.id.toInt()) + inv.countItem(BlockType.PLANKS.id.toInt()))
    }

    @Test
    fun `phase 5 bosses summon, raycast, enrage at half health, telegraph specials, and drop trophies`() {
        val manager = CreatureManager(31415L)
        val boss = manager.summonBoss(
            species = CreatureSpecies.ELDERROOT,
            x = 12.5f,
            y = 40f,
            z = 8.5f
        )

        val hud = manager.activeBossNear(playerX = 12.5f, playerY = 40f, playerZ = 14.5f)
        assertNotNull(hud)
        assertEquals("Elderroot", hud!!.name)
        assertEquals(140, hud.maxHealth)
        assertFalse(hud.isEnraged)

        // Multi-height boss raycast should hit upper boss torso (y + ~2.4)
        val hitUpper = manager.raycastCreature(
            ox = 12.5f,
            oy = 42.3f,
            oz = 13.0f,
            dx = 0f,
            dy = 0f,
            dz = -1f,
            maxDist = 8f
        )
        assertEquals(boss.id, hitUpper?.id)

        // Drop boss to <= 50% HP -> enters Phase 2 enraged state
        manager.damageCreature(boss, damage = 75, attackerX = 12.5f, attackerZ = 14.5f)
        assertTrue(boss.isPhase2)
        val enragedHud = manager.activeBossNear(playerX = 12.5f, playerY = 40f, playerZ = 14.5f)
        assertTrue(enragedHud!!.isEnraged)

        // Step AI across special cooldown + charge windup on flat stone floor to trigger special telegraph & unleash
        val flatFloor: (Int, Int, Int) -> BlockType = { _, by, _ ->
            if (by < 40) BlockType.STONE else BlockType.AIR
        }
        val bossEvents = mutableListOf<String>()
        var damageTaken = 0
        repeat(120) {
            manager.update(
                dt = 0.05f,
                playerX = 12.5f,
                playerY = 40f,
                playerZ = 11.2f,
                isNight = false,
                difficulty = Difficulty.STANDARD,
                isSurvival = true,
                maxCreatures = 12,
                dimension = WorldDimension.OVERLAND,
                biomeAt = { _, _ -> SurfaceBiome.FOREST },
                nearestVillage = { _, _ -> null },
                getBlock = flatFloor,
                onPlayerAttacked = { dmg, _, _, _ -> damageTaken += dmg },
                onBossEvent = { msg -> bossEvents.add(msg) }
            )
        }
        assertTrue(bossEvents.any { it.contains("channels") })
        assertTrue(bossEvents.any { it.contains("unleashes") })
        assertTrue(damageTaken > 0)

        // Defeat all 4 bosses and verify signature trophy drops
        val elderDrops = manager.damageCreature(boss, damage = 100, attackerX = 12.5f, attackerZ = 14.5f)
        assertTrue(elderDrops.any { it.itemId == ItemType.ELDER_HEART.id && it.count == 1 })

        val titan = manager.summonBoss(CreatureSpecies.CINDER_TITAN, 0f, 40f, 0f)
        val titanDrops = manager.damageCreature(titan, damage = 500, attackerX = 2f, attackerZ = 0f)
        assertTrue(titanDrops.any { it.itemId == ItemType.TITAN_EMBER.id && it.count == 1 })

        val tide = manager.summonBoss(CreatureSpecies.TIDE_SOVEREIGN, 0f, 40f, 0f)
        val tideDrops = manager.damageCreature(tide, damage = 500, attackerX = 2f, attackerZ = 0f)
        assertTrue(tideDrops.any { it.itemId == ItemType.ABYSSAL_CREST.id && it.count == 1 })

        val voidwing = manager.summonBoss(CreatureSpecies.VOIDWING, 0f, 50f, 0f)
        val voidDrops = manager.damageCreature(voidwing, damage = 500, attackerX = 2f, attackerZ = 0f)
        assertTrue(voidDrops.any { it.itemId == ItemType.VOID_CROWN.id && it.count == 1 })
    }

    @Test
    fun `phase 5 boss altar and legendary relic recipes match and craft cleanly`() {
        val inv = PlayerInventory()
        inv.addItem(BlockType.PINE_LOG.id.toInt(), 4)
        inv.addItem(BlockType.STONE_BRICKS.id.toInt(), 4)
        inv.addItem(ItemType.AMBER_SHARD.id, 1)

        val elderAltarRecipe = RecipeDatabase.craftingRecipes.first { it.id == "elder_altar" }
        assertTrue(RecipeDatabase.canCraft(elderAltarRecipe, inv))
        assertTrue(RecipeDatabase.craft(elderAltarRecipe, inv))
        assertEquals(1, inv.countItem(BlockType.ELDER_ALTAR.id.toInt()))

        // Verify 3x3 pattern matching for Cinder Altar and Legendary Voidwing Blade
        val basalt = ItemStack(BlockType.BASALT.id.toInt(), 1)
        val cinder = ItemStack(ItemType.CINDER_INGOT.id, 1)
        val coal = ItemStack(ItemType.COAL.id, 1)
        val cinderAltarGrid = listOf(
            basalt, cinder, basalt,
            cinder, coal, cinder,
            basalt, cinder, basalt
        )
        assertEquals("cinder_altar", RecipeDatabase.findMatchingRecipe(cinderAltarGrid, 3)?.id)

        val voidShard = ItemStack(ItemType.VOID_SHARD.id, 1)
        val voidCrown = ItemStack(ItemType.VOID_CROWN.id, 1)
        val stick = ItemStack(ItemType.STICK.id, 1)
        val voidwingEdgeGrid = listOf(
            null, voidShard, null,
            null, voidCrown, null,
            null, stick, null
        )
        assertEquals("voidwing_edge", RecipeDatabase.findMatchingRecipe(voidwingEdgeGrid, 3)?.id)
    }

    @Test
    fun `phase 6 procedural audio synthesizer produces valid non-silent PCM waveforms`() {
        for (effect in com.example.engine.audio.SoundEffect.entries) {
            val samples = com.example.engine.audio.SoundSynth.synthesizeSfx(effect)
            assertTrue("Expected non-empty PCM for $effect", samples.size > 100)
            assertTrue("Expected audible energy for $effect", samples.any { kotlin.math.abs(it.toInt()) > 150 })
        }

        val ambientBuf = ShortArray(2048)
        val nextPhase = com.example.engine.audio.SoundSynth.fillAmbientChunk(
            out = ambientBuf,
            phaseSeconds = 1.2,
            dimension = WorldDimension.OVERLAND,
            rainIntensity = 0.8f,
            isBossActive = true,
            isInWater = false,
            rng = kotlin.random.Random(42L)
        )
        assertTrue(nextPhase > 1.2)
        assertTrue(ambientBuf.any { kotlin.math.abs(it.toInt()) > 50 })
    }

    @Test
    fun `phase 6 weather engine adapts per biome and dimension, emits lightning and particles`() {
        val weather = com.example.engine.world.WeatherEngine(999L)
        weather.forceWeather(com.example.engine.world.WeatherType.STORM, durationSeconds = 40f)

        // Desert stays clear even if storm active
        weather.update(dt = 0.5f, enabled = true, dimension = WorldDimension.OVERLAND, biome = SurfaceBiome.DESERT)
        assertEquals(com.example.engine.world.WeatherType.CLEAR, weather.currentWeather)

        // Snow mountains convert rain/storm to snowfall
        weather.update(dt = 1.0f, enabled = true, dimension = WorldDimension.OVERLAND, biome = SurfaceBiome.SNOW_MOUNTAINS)
        assertEquals(com.example.engine.world.WeatherType.SNOW, weather.currentWeather)
        assertTrue(weather.intensity > 0.2f)

        // Temperate forest triggers storm & lightning callback
        var thunderFired = false
        repeat(40) {
            weather.update(
                dt = 0.5f,
                enabled = true,
                dimension = WorldDimension.OVERLAND,
                biome = SurfaceBiome.FOREST,
                onLightningStrike = { thunderFired = true }
            )
        }
        assertEquals(com.example.engine.world.WeatherType.STORM, weather.currentWeather)
        assertTrue(thunderFired)

        // Dimensions override weather appropriately
        weather.update(dt = 0.5f, enabled = true, dimension = WorldDimension.ASHEN_DEPTHS, biome = SurfaceBiome.FOREST)
        assertEquals(com.example.engine.world.WeatherType.ASH_FALL, weather.currentWeather)

        weather.update(dt = 0.5f, enabled = true, dimension = WorldDimension.VOID_EXPANSE, biome = SurfaceBiome.FOREST)
        assertEquals(com.example.engine.world.WeatherType.VOID_SPORES, weather.currentWeather)

        weather.update(dt = 0.5f, enabled = true, dimension = WorldDimension.DROWNED_KINGDOM, biome = SurfaceBiome.FOREST)
        assertEquals(com.example.engine.world.WeatherType.ABYSSAL_BUBBLES, weather.currentWeather)

        // Block break particles spawn and fade out smoothly
        weather.emitBlockBreak(4, 20, 4, BlockType.STONE, count = 10)
        assertEquals(10, weather.snapshotParticles().size)
        repeat(30) {
            weather.update(dt = 0.05f, enabled = false, dimension = WorldDimension.OVERLAND, biome = SurfaceBiome.FOREST)
        }
        assertEquals(0, weather.snapshotParticles().size)
    }

    @Test
    fun `phase 6 player controller triggers footsteps, landing dip, and sprint fov boost`() {
        val player = PlayerController(x = 5.5f, y = 24f, z = 5.5f, yawRad = 0f)
        val floorBlock: (Int, Int, Int) -> BlockType = { _, by, _ ->
            if (by < 20) BlockType.STONE else BlockType.AIR
        }

        // Fall from height -> triggers landing dip + footstep
        repeat(45) {
            player.stepPhysics(
                dt = 0.02f,
                input = InputSnapshot(),
                mode = GameMode.SURVIVAL,
                difficulty = Difficulty.STANDARD,
                getBlock = floorBlock,
                onRespawn = {}
            )
        }
        assertTrue(player.isGrounded)
        assertTrue(player.consumeFootstep())

        // Sprinting forward triggers FOV boost and walk step cadence
        repeat(30) {
            player.stepPhysics(
                dt = 0.02f,
                input = InputSnapshot(moveForward = 1f),
                mode = GameMode.SURVIVAL,
                difficulty = Difficulty.STANDARD,
                getBlock = floorBlock,
                onRespawn = {}
            )
        }
        assertTrue(player.isSprinting)
        assertTrue(player.dynamicFovOffset > 1.0f)
        assertTrue(player.consumeFootstep())
    }

    @Test
    fun `every weapon and tool has a unique multi-part 3d model and 16x16 sprite image`() {
        val gearItems = ItemType.entries.filter {
            it.kind == com.example.engine.block.ItemKind.WEAPON || it.kind == com.example.engine.block.ItemKind.TOOL
        }
        assertTrue(gearItems.size >= 14)

        val seenModelSignatures = mutableSetOf<String>()
        val seenSpritePixels = mutableSetOf<Int>()

        for (item in gearItems) {
            val parts = com.example.engine.render.WeaponModels3D.partsFor(item)
            assertTrue("Expected multi-part 3D model (>= 6 parts) for $item", parts.size >= 6)
            val modelSignature = parts.joinToString("|") {
                "${it.ox},${it.oy},${it.sx},${it.sy},${it.argb}"
            }
            assertTrue("Duplicate 3D model for $item", seenModelSignatures.add(modelSignature))

            val spec = com.example.ui.components.WeaponSpriteImages.specFor(item)
            assertTrue("Missing sprite spec for $item", spec != null)
            assertEquals("Expected 16 rows for $item", 16, spec!!.rows.size)
            for (row in spec.rows) {
                assertEquals("Expected 16 columns in row '$row' for $item", 16, row.length)
                for (ch in row) {
                    if (ch != '.') {
                        assertTrue("Missing palette entry '$ch' for $item", spec.palette.containsKey(ch))
                    }
                }
            }
            val pixels = spec.toArgbPixels()
            assertTrue("Expected opaque pixels in sprite for $item", pixels.count { it != 0 } >= 32)
            assertTrue("Duplicate sprite pixels for $item", seenSpritePixels.add(pixels.contentHashCode()))
        }
    }

    @Test
    fun `gamepad input handler applies stick deadzone and maps console buttons and triggers`() {
        assertEquals(0f, com.example.engine.player.GamepadInputHandler.applyDeadzone(0.10f), 0.001f)
        assertEquals(0f, com.example.engine.player.GamepadInputHandler.applyDeadzone(-0.15f), 0.001f)
        assertEquals(1f, com.example.engine.player.GamepadInputHandler.applyDeadzone(1.0f), 0.001f)
        assertTrue(com.example.engine.player.GamepadInputHandler.applyDeadzone(0.58f) > 0.4f)

        val handler = com.example.engine.player.GamepadInputHandler()
        var jumped = false
        var breaking = false
        var primaryTaps = 0
        var sneaks = 0
        var hotbarDeltaSum = 0
        var invOpened = 0
        var craftOpened = 0
        var pauses = 0

        val actions = object : com.example.engine.player.ConsoleControllerActions {
            override fun onPrimaryActionTap() { primaryTaps++ }
            override fun onJumpChanged(held: Boolean) { jumped = held }
            override fun onBreakChanged(held: Boolean) { breaking = held }
            override fun onSneakToggle() { sneaks++ }
            override fun onHotbarStep(delta: Int) { hotbarDeltaSum += delta }
            override fun onHotbarSelect(slot: Int) {}
            override fun onOpenInventory() { invOpened++ }
            override fun onOpenCrafting() { craftOpened++ }
            override fun onToggleCamera() {}
            override fun onToggleFlight() {}
            override fun onPauseOrBack() { pauses++ }
        }

        // Gameplay active: A jump, B sneak, LB/RB hotbar, X craft, Y inventory, Start pause
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_A, true, 0, true, actions))
        assertTrue(jumped)
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_A, false, 0, true, actions))
        assertTrue(!jumped)

        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_B, true, 0, true, actions))
        assertEquals(1, sneaks)
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_R1, true, 0, true, actions))
        assertEquals(1, hotbarDeltaSum)
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_L1, true, 0, true, actions))
        assertEquals(0, hotbarDeltaSum)
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_X, true, 0, true, actions))
        assertEquals(1, craftOpened)
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_Y, true, 0, true, actions))
        assertEquals(1, invOpened)
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_START, true, 0, true, actions))
        assertEquals(1, pauses)

        // When in menus (isGameplayActive = false), B acts as Back/Close while D-pad is left to Compose focus navigation
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_B, true, 0, false, actions))
        assertEquals(2, pauses)
        assertTrue(!handler.handleKeyCode(android.view.KeyEvent.KEYCODE_DPAD_RIGHT, true, 0, false, actions))

        // Digital triggers fallback
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_L2, true, 0, true, actions))
        assertTrue(breaking)
        assertTrue(handler.handleKeyCode(android.view.KeyEvent.KEYCODE_BUTTON_R2, true, 0, true, actions))
        assertEquals(1, primaryTaps)
    }

    @Test
    fun `wifi lan guard enforces same private ipv4 subnet and rejects cellular or public ips`() {
        assertTrue(WifiLanGuard.isSameWifiSubnet("192.168.1.14", 24, "192.168.1.88"))
        assertFalse(WifiLanGuard.isSameWifiSubnet("192.168.1.14", 24, "192.168.2.88"))
        assertFalse(WifiLanGuard.isSameWifiSubnet("192.168.1.14", 24, "8.8.8.8"))
        assertFalse(WifiLanGuard.isSameWifiSubnet("8.8.8.4", 24, "8.8.8.8"))
        assertFalse(WifiLanGuard.isSameWifiSubnet(null, 24, "192.168.1.88"))
        assertFalse(WifiLanGuard.isSameWifiSubnet("192.168.1.14", 24, ""))

        assertTrue(WifiLanGuard.isSameWifiSubnet("10.0.12.5", 16, "10.0.99.2"))
        assertTrue(WifiLanGuard.isSameWifiSubnet("172.16.4.10", 24, "172.16.4.250"))
        assertFalse(WifiLanGuard.isSameWifiSubnet("172.32.4.10", 24, "172.32.4.11"))
        assertEquals("192.168.1.255", WifiLanGuard.computeBroadcastIpv4("192.168.1.42", 24))
    }

    @Test
    fun `lan protocol roundtrips beacons poses block edits and chat safely`() {
        val beacon = LanProtocol.encodeBeacon(
            hostId = "h1234",
            tcpPort = 31747,
            hostName = "Alex|Host",
            worldName = "Timber Peaks",
            seed = 987654L,
            gameMode = GameMode.SURVIVAL,
            difficulty = Difficulty.HARD,
            dimensionOrdinal = WorldDimension.ASHEN_DEPTHS.ordinal,
            playerCount = 2
        )
        val parsedHost = LanProtocol.parseBeacon(beacon, senderIp = "192.168.1.50")
        assertNotNull(parsedHost)
        assertEquals("192.168.1.50", parsedHost!!.hostIp)
        assertEquals("Timber Peaks", parsedHost.worldName)
        assertEquals(GameMode.SURVIVAL, parsedHost.gameMode)
        assertEquals(Difficulty.HARD, parsedHost.difficulty)
        assertEquals(2, parsedHost.playerCount)

        val pose = RemotePlayerState(
            playerId = "p99",
            name = "Mina",
            skinId = PlayerSkin.VOID_WANDERER.id,
            dimension = WorldDimension.OVERLAND,
            x = 12.25f,
            y = 64.5f,
            z = -8.75f,
            yawRad = 1.25f,
            walkPhase = 3.4f,
            heldItemId = ItemType.VOID_BLADE.id,
            isBreaking = true,
            isSneaking = false,
            isSprinting = true,
            lastUpdatedMs = 100L
        )
        val parsedPose = LanProtocol.parsePose(LanProtocol.encodePose(pose))
        assertNotNull(parsedPose)
        assertEquals(PlayerSkin.VOID_WANDERER.id, parsedPose!!.skinId)
        assertEquals(ItemType.VOID_BLADE.id, parsedPose.heldItemId)
        assertTrue(parsedPose.isBreaking)
        assertTrue(parsedPose.isSprinting)
        assertEquals(12.25f, parsedPose.x, 0.01f)

        val blockEdit = LanProtocol.parseBlock(LanProtocol.encodeBlock(14, 62, -9, BlockType.LANTERN.id))
        assertNotNull(blockEdit)
        assertEquals(14, blockEdit!!.wx)
        assertEquals(BlockType.LANTERN.id, blockEdit.blockId)

        val chat = LanProtocol.parseChat(LanProtocol.encodeChat("Mina", "Meet at spawn | bridge!"))
        assertNotNull(chat)
        assertEquals("Mina", chat!!.sender)
        assertEquals("Meet at spawn   bridge!", chat.text)
    }

    @Test
    fun `all 12 gun types and ammo have non-colliding survival crafting recipes`() {
        val guns = com.example.engine.block.GunCatalog.allGuns
        assertEquals(12, guns.size)

        // Every gun and every ammo item must have at least one Survival crafting recipe
        for (gun in guns) {
            val stats = com.example.engine.block.GunCatalog.statsFor(gun)
            assertNotNull("Missing GunStats for $gun", stats)
            val recipe = RecipeDatabase.craftingRecipes.firstOrNull { it.outputItemId == gun.id }
            assertNotNull("Missing crafting recipe for $gun", recipe)
        }
        for (ammo in com.example.engine.block.GunCatalog.ammoItems) {
            val recipe = RecipeDatabase.craftingRecipes.firstOrNull { it.outputItemId == ammo.id }
            assertNotNull("Missing crafting recipe for $ammo", recipe)
        }

        // Verify every single recipe in RecipeDatabase round-trips uniquely through the 3x3 crafting matcher
        for (recipe in RecipeDatabase.craftingRecipes) {
            val grid = recipe.layoutForGrid(3).map { id ->
                if (id == 0) null else com.example.engine.player.ItemStack(id, 1)
            }
            val matched = RecipeDatabase.findMatchingRecipe(grid, 3)
            assertNotNull("Recipe ${recipe.id} failed to match on 3x3 grid", matched)
            assertEquals("Recipe collision on ${recipe.id}", recipe.id, matched!!.id)
        }

        // Craft Gunpowder -> Brass Cartridges -> Flintlock Pistol -> Assault Rifle & Shotgun from Survival materials
        val inv = PlayerInventory()
        inv.addItem(ItemType.COAL.id, 10)
        inv.addItem(BlockType.SAND.id.toInt(), 4)
        inv.addItem(ItemType.COPPER_INGOT.id, 8)
        inv.addItem(ItemType.IRONSTONE_INGOT.id, 12)
        inv.addItem(ItemType.GOLD_INGOT.id, 4)
        inv.addItem(BlockType.PLANKS.id.toInt(), 8)
        inv.addItem(ItemType.STICK.id, 8)

        val powderRecipe = RecipeDatabase.craftingRecipes.first { it.id == "gunpowder" }
        assertTrue(RecipeDatabase.craft(powderRecipe, inv))
        assertEquals(4, inv.countItem(ItemType.GUNPOWDER.id))

        val ammoRecipe = RecipeDatabase.craftingRecipes.first { it.id == "bullet_ammo" }
        assertTrue(RecipeDatabase.craft(ammoRecipe, inv))
        assertEquals(12, inv.countItem(ItemType.BULLET_AMMO.id))

        val assaultRecipe = RecipeDatabase.craftingRecipes.first { it.id == "assault_rifle" }
        assertTrue(RecipeDatabase.craft(assaultRecipe, inv))
        assertEquals(1, inv.countItem(ItemType.ASSAULT_RIFLE.id))
    }

    @Test
    fun `firearm cone spread, creature hitscan, aoe splash, and gun audio waveforms work accurately`() {
        // 1) Cone spread returns unit vector within bounds
        val rng = kotlin.random.Random(1234L)
        repeat(20) {
            val (dx, dy, dz) = com.example.engine.block.GunCatalog.applyConeSpread(0f, 0f, -1f, 8.5f, rng)
            val len = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            assertEquals(1f, len, 0.002f)
            assertTrue(dz < -0.95f)
        }

        // 2) CreatureManager raycastCreatureHit and explosive AoE radius query
        val manager = CreatureManager(99L)
        val boss = manager.summonBoss(CreatureSpecies.ELDERROOT, 0f, 64f, -18f)
        val minion = manager.summonBoss(CreatureSpecies.CINDER_TITAN, 2.2f, 64f, -18f)
        val hit = manager.raycastCreatureHit(0f, 65.5f, 0f, 0f, 0f, -1f, 40f)
        assertNotNull(hit)
        assertEquals(boss.id, hit!!.first.id)
        assertTrue(hit.second in 16f..20f)

        val splashHits = manager.findCreaturesInRadius(0f, 65.5f, -18f, 4.2f)
        assertTrue(splashHits.any { it.id == boss.id })
        assertTrue(splashHits.any { it.id == minion.id })

        // 3) Synthesized firearm and explosion waveforms contain strong signal energy
        val gunSfx = listOf(
            SoundEffect.GUN_PISTOL,
            SoundEffect.GUN_RIFLE,
            SoundEffect.GUN_SHOTGUN,
            SoundEffect.GUN_ENERGY,
            SoundEffect.GUN_FLAMER,
            SoundEffect.EXPLOSION
        )
        for (sfx in gunSfx) {
            val pcm = SoundSynth.synthesizeSfx(sfx)
            assertTrue("Expected non-trivial sample length for $sfx", pcm.size > 2000)
            assertTrue("Expected audible peak for $sfx", pcm.maxOf { kotlin.math.abs(it.toInt()) } > 4000)
        }
    }

    @Test
    fun `more animals expansion spawns signature biome wildlife, handles neutral provocation, skittish flee, and drops`() {
        val manager = CreatureManager(777L)

        // Verify biome spawning diversity across Overland biomes
        val plainsPicks = (0 until 40).map { manager.pickOverlandSpecies(SurfaceBiome.PLAINS, isNight = false, difficulty = Difficulty.STANDARD) }.toSet()
        assertTrue(CreatureSpecies.WOOL_SHEEP in plainsPicks)
        assertTrue(CreatureSpecies.MEADOW_RABBIT in plainsPicks)

        val desertPicks = (0 until 40).map { manager.pickOverlandSpecies(SurfaceBiome.DESERT, isNight = false, difficulty = Difficulty.STANDARD) }.toSet()
        assertTrue(CreatureSpecies.DESERT_CAMEL in desertPicks)

        val snowPicks = (0 until 40).map { manager.pickOverlandSpecies(SurfaceBiome.SNOW_MOUNTAINS, isNight = false, difficulty = Difficulty.STANDARD) }.toSet()
        assertTrue(CreatureSpecies.FROST_FOX in snowPicks)
        assertTrue(CreatureSpecies.GLACIER_PENGUIN in snowPicks)

        val junglePicks = (0 until 40).map { manager.pickOverlandSpecies(SurfaceBiome.DENSE_JUNGLE, isNight = false, difficulty = Difficulty.STANDARD) }.toSet()
        assertTrue(CreatureSpecies.JUNGLE_PARROT in junglePicks)
        assertTrue(CreatureSpecies.JUNGLE_PANTHER in junglePicks)

        val mountainPicks = (0 until 40).map { manager.pickOverlandSpecies(SurfaceBiome.ROCKY_MOUNTAINS, isNight = false, difficulty = Difficulty.STANDARD) }.toSet()
        assertTrue(CreatureSpecies.MOUNTAIN_GOAT in mountainPicks)

        val swampPicks = (0 until 40).map { manager.pickOverlandSpecies(SurfaceBiome.SWAMP, isNight = false, difficulty = Difficulty.STANDARD) }.toSet()
        assertTrue(CreatureSpecies.SWAMP_FROG in swampPicks)

        // Neutral animal (Timber Wolf) is peaceful until attacked, then provokes and fights back
        val wolf = manager.spawnCreature(CreatureSpecies.TIMBER_WOLF, 0f, 64f, -4f)
        var attackedByWolf = 0
        manager.update(
            dt = 0.05f,
            playerX = 0f,
            playerY = 64f,
            playerZ = -2.8f,
            isNight = false,
            difficulty = Difficulty.STANDARD,
            isSurvival = true,
            maxCreatures = 20,
            biomeAt = { _, _ -> SurfaceBiome.FOREST },
            nearestVillage = { _, _ -> null },
            getBlock = { _, by, _ -> if (by < 64) BlockType.GRASS else BlockType.AIR },
            onPlayerAttacked = { _, _, _, name -> if (name == "Timber Wolf") attackedByWolf++ }
        )
        assertFalse(wolf.isProvoked)
        assertEquals(0, attackedByWolf)

        // Attacking triggers provocation & Chase
        manager.damageCreature(wolf, 2, 0f, -2.8f)
        assertTrue(wolf.isProvoked)
        assertEquals(CreatureAiState.CHASE, wolf.aiState)
        manager.update(
            dt = 0.05f,
            playerX = 0f,
            playerY = 64f,
            playerZ = -3.2f,
            isNight = false,
            difficulty = Difficulty.STANDARD,
            isSurvival = true,
            maxCreatures = 20,
            biomeAt = { _, _ -> SurfaceBiome.FOREST },
            nearestVillage = { _, _ -> null },
            getBlock = { _, by, _ -> if (by < 64) BlockType.GRASS else BlockType.AIR },
            onPlayerAttacked = { _, _, _, name -> if (name == "Timber Wolf") attackedByWolf++ }
        )
        assertEquals(1, attackedByWolf)

        // Skittish rabbit flees when player steps right beside it
        val bunny = manager.spawnCreature(CreatureSpecies.MEADOW_RABBIT, 4f, 64f, 0f)
        manager.update(
            dt = 0.05f,
            playerX = 2.5f,
            playerY = 64f,
            playerZ = 0f,
            isNight = false,
            difficulty = Difficulty.STANDARD,
            isSurvival = true,
            maxCreatures = 20,
            biomeAt = { _, _ -> SurfaceBiome.PLAINS },
            nearestVillage = { _, _ -> null },
            getBlock = { _, by, _ -> if (by < 64) BlockType.GRASS else BlockType.AIR },
            onPlayerAttacked = { _, _, _, _ -> }
        )
        assertEquals(CreatureAiState.FLEE, bunny.aiState)

        // Verify new wildlife loot drops and animal audio synthesis
        val sheep = manager.spawnCreature(CreatureSpecies.WOOL_SHEEP, 10f, 64f, 10f)
        val sheepDrops = manager.damageCreature(sheep, 20, 9f, 10f)
        assertTrue(sheepDrops.any { it.itemId == ItemType.WOOL_TUFT.id })

        val bee = manager.spawnCreature(CreatureSpecies.HONEY_BEE, 12f, 66f, 12f)
        val beeDrops = manager.damageCreature(bee, 10, 11f, 12f)
        assertTrue(beeDrops.any { it.itemId == ItemType.HONEYCOMB.id })

        val frog = manager.spawnCreature(CreatureSpecies.SWAMP_FROG, 14f, 64f, 14f)
        val frogDrops = manager.damageCreature(frog, 10, 13f, 14f)
        assertTrue(frogDrops.any { it.itemId == ItemType.SLIME_GEL.id })

        val chirpPcm = SoundSynth.synthesizeSfx(SoundEffect.ANIMAL_CHIRP)
        val growlPcm = SoundSynth.synthesizeSfx(SoundEffect.ANIMAL_GROWL)
        assertTrue(chirpPcm.size > 2000 && chirpPcm.maxOf { kotlin.math.abs(it.toInt()) } > 3000)
        assertTrue(growlPcm.size > 2000 && growlPcm.maxOf { kotlin.math.abs(it.toInt()) } > 3000)
    }
}
