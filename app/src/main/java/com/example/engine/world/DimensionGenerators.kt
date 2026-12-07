package com.example.engine.world

import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.crafting.BlockPosKey
import com.example.engine.player.ItemStack
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Procedural terrain, ore, flora, landmark, and return-portal generators
 * for the three outer dimensions (Phase 4).
 */
class DimensionGenerators(
    baseSeed: Long,
    val dimension: WorldDimension
) {
    private val dimSeed = baseSeed xor dimension.seedSalt
    private val terrainNoise = SeededNoise(dimSeed)
    private val detailNoise = SeededNoise(dimSeed xor 0x51A79B3CL)
    private val caveNoise = SeededNoise(dimSeed xor 0x19C48E21L)

    fun generateChunk(chunk: ChunkData): Pair<List<ChestLootPlacement>, List<StructureAnchor>> {
        val chests = when (dimension) {
            WorldDimension.OVERLAND -> emptyList()
            WorldDimension.ASHEN_DEPTHS -> generateAshenChunk(chunk)
            WorldDimension.VOID_EXPANSE -> generateVoidChunk(chunk)
            WorldDimension.DROWNED_KINGDOM -> generateDrownedChunk(chunk)
        }
        if (chunk.coord.cx == 0 && chunk.coord.cz == 0) {
            stampSpawnSanctuary(chunk)
        }
        chunk.isGenerated = true
        chunk.isMeshDirty = true
        return chests to emptyList()
    }

    fun biomeLabelAt(wx: Int, wz: Int): String = when (dimension) {
        WorldDimension.OVERLAND -> "The Overland"
        WorldDimension.ASHEN_DEPTHS -> {
            val h = sampleAshenHeight(wx, wz)
            when {
                h <= MAGMA_LEVEL -> "Magma Basin"
                h >= 62 -> "Basalt Crags"
                else -> "Smoldering Wastes"
            }
        }
        WorldDimension.VOID_EXPANSE -> {
            val density = sampleVoidIslandDensity(wx, wz)
            if (density > 0.08 || isNearSpawnPad(wx, wz, 7)) "Astral Isle" else "Starry Abyss"
        }
        WorldDimension.DROWNED_KINGDOM -> {
            val h = sampleDrownedHeight(wx, wz)
            when {
                h <= 42 -> "Abyssal Trench"
                h >= 56 -> "Coral Shoals"
                else -> "Kelp Canopy"
            }
        }
    }

    fun findSafeSpawnY(wx: Int, wz: Int): Int {
        if (isNearSpawnPad(wx, wz, 5)) {
            return when (dimension) {
                WorldDimension.ASHEN_DEPTHS -> 43
                WorldDimension.VOID_EXPANSE -> 61
                WorldDimension.DROWNED_KINGDOM -> 70
                WorldDimension.OVERLAND -> 64
            }
        }
        return when (dimension) {
            WorldDimension.OVERLAND -> 64
            WorldDimension.ASHEN_DEPTHS -> max(sampleAshenHeight(wx, wz), MAGMA_LEVEL + 2) + 2
            WorldDimension.VOID_EXPANSE -> 61
            WorldDimension.DROWNED_KINGDOM -> DROWNED_SEA_LEVEL + 2
        }
    }

    // -------------------------------------------------------------------------
    // ASHEN DEPTHS
    // -------------------------------------------------------------------------
    private fun sampleAshenHeight(wx: Int, wz: Int): Int {
        val base = terrainNoise.fbm2D(wx * 0.007, wz * 0.007, octaves = 4)
        val ridge = 1.0 - abs(detailNoise.fbm2D(wx * 0.015, wz * 0.015, octaves = 3))
        val h = 39.0 + base * 16.0 + ridge * ridge * 28.0
        return h.roundToInt().coerceIn(14, ChunkData.CHUNK_HEIGHT - 18)
    }

    private fun generateAshenChunk(chunk: ChunkData): List<ChestLootPlacement> {
        val baseX = chunk.coord.cx * ChunkData.CHUNK_SIZE
        val baseZ = chunk.coord.cz * ChunkData.CHUNK_SIZE
        val chests = mutableListOf<ChestLootPlacement>()

        for (lz in 0 until ChunkData.CHUNK_SIZE) {
            val wz = baseZ + lz
            for (lx in 0 until ChunkData.CHUNK_SIZE) {
                val wx = baseX + lx
                val h = sampleAshenHeight(wx, wz)
                val slope = abs(sampleAshenHeight(wx + 1, wz) - h) + abs(sampleAshenHeight(wx, wz + 1) - h)

                for (y in 0 until ChunkData.CHUNK_HEIGHT) {
                    val blockId = when {
                        y == 0 -> BlockType.BEDROCK.id
                        y <= h -> {
                            val cave = y in 6 until (h - 3) &&
                                abs(caveNoise.fbm3D(wx * 0.038, y * 0.048, wz * 0.038, 2)) < 0.075
                            if (cave) {
                                BlockType.AIR.id
                            } else if (y == h && slope <= 2 && h > MAGMA_LEVEL) {
                                BlockType.ASH_SOIL.id
                            } else if (y < h - 2) {
                                ashenOreOrBasalt(wx, y, wz)
                            } else {
                                BlockType.BASALT.id
                            }
                        }
                        y <= MAGMA_LEVEL -> BlockType.MAGMA.id
                        else -> BlockType.AIR.id
                    }
                    chunk.setBlockRaw(lx, y, lz, blockId)
                }

                // Ember Shrooms on dry Smoldering Ash
                if (h > MAGMA_LEVEL && chunk.getBlock(lx, h, lz) == BlockType.ASH_SOIL.id &&
                    chunk.getBlock(lx, h + 1, lz) == BlockType.AIR.id
                ) {
                    val roll = hash2(wx, wz, dimSeed xor 0xE3B1L) and 0x7FL
                    if (roll < 3L) {
                        chunk.setBlockRaw(lx, h + 1, lz, BlockType.EMBER_SHROOM.id)
                    }
                }
            }
        }

        // Deterministic Basalt Fortress per 64x64 region
        stampRegionalStructures(chunk, baseX, baseZ, chests) { cx, cz, regionHash ->
            if ((regionHash and 0xFFL) > 165L || isNearSpawnPad(cx, cz, 16)) return@stampRegionalStructures
            val by = sampleAshenHeight(cx, cz)
            if (by <= MAGMA_LEVEL + 1 || by >= ChunkData.CHUNK_HEIGHT - 20) return@stampRegionalStructures
            stampBasaltFortress(chunk, baseX, baseZ, cx, by + 1, cz, regionHash, chests)
        }

        return chests
    }

    private fun ashenOreOrBasalt(wx: Int, y: Int, wz: Int): Byte {
        val roll = (hash3(wx, y, wz, dimSeed) ushr 8) and 0xFFL
        return when {
            y < 46 && roll < 8L -> BlockType.CINDER_ORE.id
            y < 36 && roll in 8L..12L -> BlockType.GOLD_ORE.id
            roll in 13L..18L -> BlockType.COAL_ORE.id
            else -> BlockType.BASALT.id
        }
    }

    private fun stampBasaltFortress(
        chunk: ChunkData,
        baseX: Int,
        baseZ: Int,
        cx: Int,
        by: Int,
        cz: Int,
        seedHash: Long,
        chests: MutableList<ChestLootPlacement>
    ) {
        fun setWorld(wx: Int, wy: Int, wz: Int, b: BlockType) {
            val lx = wx - baseX
            val lz = wz - baseZ
            if (lx in 0 until ChunkData.CHUNK_SIZE && lz in 0 until ChunkData.CHUNK_SIZE && wy in 2 until ChunkData.CHUNK_HEIGHT - 1) {
                chunk.setBlockRaw(lx, wy, lz, b.id)
            }
        }

        for (dx in -4..4) {
            for (dz in -4..4) {
                for (py in 1..6) {
                    val lx = (cx + dx) - baseX
                    val lz = (cz + dz) - baseZ
                    if (lx in 0 until ChunkData.CHUNK_SIZE && lz in 0 until ChunkData.CHUNK_SIZE && by - py > 1) {
                        val existing = BlockType.fromId(chunk.getBlock(lx, by - py, lz))
                        if (!existing.isSolid) chunk.setBlockRaw(lx, by - py, lz, BlockType.BASALT.id) else break
                    }
                }
                setWorld(cx + dx, by - 1, cz + dz, BlockType.SLATE_TILES)
                for (dy in 0..5) {
                    val isEdge = abs(dx) == 4 || abs(dz) == 4
                    val isDoor = dy <= 2 && dz == 4 && abs(dx) <= 1
                    val isBattlement = dy == 5 && ((dx + dz) % 2 == 0)
                    when {
                        dy == 5 && isEdge -> setWorld(cx + dx, by + dy, cz + dz, if (isBattlement) BlockType.BASALT else BlockType.AIR)
                        dy == 4 -> setWorld(cx + dx, by + dy, cz + dz, if (isEdge) BlockType.SLATE_TILES else BlockType.AIR)
                        isDoor -> setWorld(cx + dx, by + dy, cz + dz, BlockType.AIR)
                        isEdge -> setWorld(cx + dx, by + dy, cz + dz, BlockType.BASALT)
                        else -> setWorld(cx + dx, by + dy, cz + dz, BlockType.AIR)
                    }
                }
            }
        }
        setWorld(cx - 2, by, cz - 2, BlockType.LANTERN)
        setWorld(cx + 2, by, cz - 2, BlockType.LANTERN)
        setWorld(cx, by, cz - 2, BlockType.FURNACE)
        setWorld(cx, by, cz + 2, BlockType.CINDER_ALTAR)
        setWorld(cx, by, cz, BlockType.STORAGE_CHEST)
        val lx = cx - baseX
        val lz = cz - baseZ
        if (lx in 0 until ChunkData.CHUNK_SIZE && lz in 0 until ChunkData.CHUNK_SIZE) {
            val rng = Random(seedHash)
            chests.add(
                ChestLootPlacement(
                    pos = BlockPosKey(cx, by, cz),
                    items = listOf(
                        ItemStack(ItemType.CINDER_INGOT.id, rng.nextInt(2, 5)),
                        ItemStack(BlockType.CINDER_ORE.id.toInt(), rng.nextInt(3, 7)),
                        ItemStack(ItemType.COAL.id, rng.nextInt(5, 12)),
                        ItemStack(ItemType.COOKED_MEAT.id, rng.nextInt(2, 4))
                    )
                )
            )
        }
    }

    // -------------------------------------------------------------------------
    // VOID EXPANSE
    // -------------------------------------------------------------------------
    private fun sampleVoidIslandDensity(wx: Int, wz: Int): Double {
        val macro = terrainNoise.fbm2D(wx * 0.018, wz * 0.018, octaves = 3)
        val warp = detailNoise.noise2D(wx * 0.038, wz * 0.038) * 0.25
        return macro + warp
    }

    private fun generateVoidChunk(chunk: ChunkData): List<ChestLootPlacement> {
        val baseX = chunk.coord.cx * ChunkData.CHUNK_SIZE
        val baseZ = chunk.coord.cz * ChunkData.CHUNK_SIZE
        val chests = mutableListOf<ChestLootPlacement>()

        for (lz in 0 until ChunkData.CHUNK_SIZE) {
            val wz = baseZ + lz
            for (lx in 0 until ChunkData.CHUNK_SIZE) {
                val wx = baseX + lx
                val density = sampleVoidIslandDensity(wx, wz)

                for (y in 0 until ChunkData.CHUNK_HEIGHT) {
                    chunk.setBlockRaw(lx, y, lz, BlockType.AIR.id)
                }

                if (density > 0.08) {
                    val strength = ((density - 0.08) * 2.4).coerceIn(0.0, 1.0)
                    val topY = (58.0 + strength * 12.0 + detailNoise.noise2D(wx * 0.04, wz * 0.04) * 3.0)
                        .roundToInt()
                        .coerceIn(54, 78)
                    val thickness = (3.0 + strength * 11.0).roundToInt().coerceAtLeast(3)
                    val bottomY = (topY - thickness).coerceAtLeast(34)

                    for (y in bottomY..topY) {
                        val b = when {
                            y == topY -> BlockType.ASTRAL_TURF.id
                            y < topY - 1 && ((hash3(wx, y, wz, dimSeed) ushr 8) and 0xFFL) < 10L -> BlockType.VOID_CRYSTAL_ORE.id
                            else -> BlockType.VOID_STONE.id
                        }
                        chunk.setBlockRaw(lx, y, lz, b)
                    }

                    // Occasional crystal spire on island tops
                    val spireRoll = hash2(wx, wz, dimSeed xor 0xA571AL) and 0xFFL
                    if (spireRoll < 3L && topY + 2 < ChunkData.CHUNK_HEIGHT) {
                        chunk.setBlockRaw(lx, topY + 1, lz, BlockType.VOID_CRYSTAL_ORE.id)
                        if (spireRoll == 0L) {
                            chunk.setBlockRaw(lx, topY + 2, lz, BlockType.CRYSTAL_CLUSTER.id)
                        }
                    }
                }
            }
        }

        stampRegionalStructures(chunk, baseX, baseZ, chests) { cx, cz, regionHash ->
            if ((regionHash and 0xFFL) > 170L || isNearSpawnPad(cx, cz, 14)) return@stampRegionalStructures
            if (sampleVoidIslandDensity(cx, cz) <= 0.14) return@stampRegionalStructures
            val topY = (58.0 + ((sampleVoidIslandDensity(cx, cz) - 0.08) * 2.4).coerceIn(0.0, 1.0) * 12.0).roundToInt()
            stampVoidTower(chunk, baseX, baseZ, cx, topY + 1, cz, regionHash, chests)
        }

        return chests
    }

    private fun stampVoidTower(
        chunk: ChunkData,
        baseX: Int,
        baseZ: Int,
        cx: Int,
        by: Int,
        cz: Int,
        seedHash: Long,
        chests: MutableList<ChestLootPlacement>
    ) {
        fun setWorld(wx: Int, wy: Int, wz: Int, b: BlockType) {
            val lx = wx - baseX
            val lz = wz - baseZ
            if (lx in 0 until ChunkData.CHUNK_SIZE && lz in 0 until ChunkData.CHUNK_SIZE && wy in 2 until ChunkData.CHUNK_HEIGHT - 1) {
                chunk.setBlockRaw(lx, wy, lz, b.id)
            }
        }

        for (dx in -3..3) {
            for (dz in -3..3) {
                setWorld(cx + dx, by - 1, cz + dz, BlockType.VOID_STONE)
                setWorld(cx + dx, by - 2, cz + dz, BlockType.VOID_STONE)
                for (dy in 0..6) {
                    val isEdge = abs(dx) == 3 || abs(dz) == 3
                    val isCorner = abs(dx) == 3 && abs(dz) == 3
                    val isDoor = dy <= 2 && dz == 3 && dx == 0
                    when {
                        isDoor -> setWorld(cx + dx, by + dy, cz + dz, BlockType.AIR)
                        dy == 6 && isEdge -> setWorld(cx + dx, by + dy, cz + dz, if (isCorner) BlockType.VOID_CRYSTAL_ORE else BlockType.ANCIENT_STONE)
                        isCorner -> setWorld(cx + dx, by + dy, cz + dz, BlockType.ANCIENT_STONE)
                        isEdge && dy < 5 -> setWorld(cx + dx, by + dy, cz + dz, BlockType.VOID_STONE)
                        else -> setWorld(cx + dx, by + dy, cz + dz, BlockType.AIR)
                    }
                }
            }
        }
        setWorld(cx, by + 4, cz, BlockType.CRYSTAL_CLUSTER)
        setWorld(cx, by, cz - 2, BlockType.VOID_ALTAR)
        setWorld(cx, by, cz, BlockType.STORAGE_CHEST)
        val lx = cx - baseX
        val lz = cz - baseZ
        if (lx in 0 until ChunkData.CHUNK_SIZE && lz in 0 until ChunkData.CHUNK_SIZE) {
            val rng = Random(seedHash)
            chests.add(
                ChestLootPlacement(
                    pos = BlockPosKey(cx, by, cz),
                    items = listOf(
                        ItemStack(ItemType.VOID_SHARD.id, rng.nextInt(2, 5)),
                        ItemStack(ItemType.AMBER_SHARD.id, rng.nextInt(1, 4)),
                        ItemStack(ItemType.MUSHROOM_STEW.id, rng.nextInt(1, 3))
                    )
                )
            )
        }
    }

    // -------------------------------------------------------------------------
    // DROWNED KINGDOM
    // -------------------------------------------------------------------------
    private fun sampleDrownedHeight(wx: Int, wz: Int): Int {
        val macro = terrainNoise.fbm2D(wx * 0.008, wz * 0.008, octaves = 4)
        val reef = detailNoise.noise2D(wx * 0.032, wz * 0.032) * 5.0
        return (47.0 + macro * 13.0 + reef).roundToInt().coerceIn(30, DROWNED_SEA_LEVEL - 4)
    }

    private fun generateDrownedChunk(chunk: ChunkData): List<ChestLootPlacement> {
        val baseX = chunk.coord.cx * ChunkData.CHUNK_SIZE
        val baseZ = chunk.coord.cz * ChunkData.CHUNK_SIZE
        val chests = mutableListOf<ChestLootPlacement>()

        for (lz in 0 until ChunkData.CHUNK_SIZE) {
            val wz = baseZ + lz
            for (lx in 0 until ChunkData.CHUNK_SIZE) {
                val wx = baseX + lx
                val h = sampleDrownedHeight(wx, wz)

                for (y in 0 until ChunkData.CHUNK_HEIGHT) {
                    val blockId = when {
                        y == 0 -> BlockType.BEDROCK.id
                        y < h - 2 -> {
                            val oreRoll = (hash3(wx, y, wz, dimSeed) ushr 8) and 0xFFL
                            if (oreRoll < 6L) BlockType.GOLD_ORE.id else BlockType.ABYSSAL_STONE.id
                        }
                        y <= h -> {
                            if (y == h && h >= 52 && (hash2(wx, wz, dimSeed xor 0x19L) and 3L) == 0L) {
                                BlockType.SAND.id
                            } else {
                                BlockType.ABYSSAL_STONE.id
                            }
                        }
                        y <= DROWNED_SEA_LEVEL -> BlockType.WATER.id
                        else -> BlockType.AIR.id
                    }
                    chunk.setBlockRaw(lx, y, lz, blockId)
                }

                // Coral Reefs, Kelp Columns, and Sunken Lanterns
                val decorRoll = hash2(wx, wz, dimSeed xor 0x33D7L) and 0xFFL
                if (decorRoll in 0L..5L && h + 5 < DROWNED_SEA_LEVEL) {
                    val kelpH = 3 + (decorRoll % 4).toInt()
                    for (dy in 1..kelpH) {
                        chunk.setBlockRaw(lx, h + dy, lz, BlockType.KELP_FROND.id)
                    }
                } else if (decorRoll in 6L..11L && h + 2 < DROWNED_SEA_LEVEL) {
                    chunk.setBlockRaw(lx, h + 1, lz, BlockType.CORAL_BLOCK.id)
                    if (decorRoll == 6L) {
                        chunk.setBlockRaw(lx, h + 2, lz, BlockType.SUNKEN_LANTERN.id)
                    }
                }
            }
        }

        stampRegionalStructures(chunk, baseX, baseZ, chests) { cx, cz, regionHash ->
            if ((regionHash and 0xFFL) > 165L || isNearSpawnPad(cx, cz, 14)) return@stampRegionalStructures
            val by = sampleDrownedHeight(cx, cz)
            stampSunkenCitadelRuins(chunk, baseX, baseZ, cx, by + 1, cz, regionHash, chests)
        }

        return chests
    }

    private fun stampSunkenCitadelRuins(
        chunk: ChunkData,
        baseX: Int,
        baseZ: Int,
        cx: Int,
        by: Int,
        cz: Int,
        seedHash: Long,
        chests: MutableList<ChestLootPlacement>
    ) {
        fun setWorld(wx: Int, wy: Int, wz: Int, b: BlockType) {
            val lx = wx - baseX
            val lz = wz - baseZ
            if (lx in 0 until ChunkData.CHUNK_SIZE && lz in 0 until ChunkData.CHUNK_SIZE && wy in 2 until ChunkData.CHUNK_HEIGHT - 1) {
                chunk.setBlockRaw(lx, wy, lz, b.id)
            }
        }

        for (dx in -4..4) {
            for (dz in -4..4) {
                setWorld(cx + dx, by - 1, cz + dz, BlockType.TIDE_BRICK)
                setWorld(cx + dx, by - 2, cz + dz, BlockType.ABYSSAL_STONE)
            }
        }
        val pillars = listOf(-3 to -3, 3 to -3, -3 to 3, 3 to 3)
        for ((px, pz) in pillars) {
            for (dy in 0..4) setWorld(cx + px, by + dy, cz + pz, BlockType.TIDE_BRICK)
            setWorld(cx + px, by + 5, cz + pz, BlockType.SUNKEN_LANTERN)
        }
        setWorld(cx, by, cz - 1, BlockType.CORAL_BLOCK)
        setWorld(cx, by, cz - 2, BlockType.TIDE_ALTAR)
        setWorld(cx, by, cz, BlockType.STORAGE_CHEST)
        val lx = cx - baseX
        val lz = cz - baseZ
        if (lx in 0 until ChunkData.CHUNK_SIZE && lz in 0 until ChunkData.CHUNK_SIZE) {
            val rng = Random(seedHash)
            chests.add(
                ChestLootPlacement(
                    pos = BlockPosKey(cx, by, cz),
                    items = listOf(
                        ItemStack(ItemType.TIDE_PEARL.id, rng.nextInt(2, 6)),
                        ItemStack(ItemType.CORAL_PEARL.id, rng.nextInt(3, 6)),
                        ItemStack(ItemType.GLOW_KELP_ROLL.id, rng.nextInt(2, 4))
                    )
                )
            )
        }
    }

    // -------------------------------------------------------------------------
    // SHARED SPAWN SANCTUARY + RETURN PORTAL (at chunk 0,0 around (8, *, 8))
    // -------------------------------------------------------------------------
    private fun stampSpawnSanctuary(chunk: ChunkData) {
        val padY = when (dimension) {
            WorldDimension.ASHEN_DEPTHS -> 42
            WorldDimension.VOID_EXPANSE -> 60
            WorldDimension.DROWNED_KINGDOM -> DROWNED_SEA_LEVEL + 1 // 69, just above water
            WorldDimension.OVERLAND -> return
        }
        val deckBlock = when (dimension) {
            WorldDimension.ASHEN_DEPTHS -> BlockType.SLATE_TILES
            WorldDimension.VOID_EXPANSE -> BlockType.ASTRAL_TURF
            WorldDimension.DROWNED_KINGDOM -> BlockType.TIDE_BRICK
            WorldDimension.OVERLAND -> BlockType.STONE_BRICKS
        }
        val baseBlock = when (dimension) {
            WorldDimension.ASHEN_DEPTHS -> BlockType.BASALT
            WorldDimension.VOID_EXPANSE -> BlockType.VOID_STONE
            WorldDimension.DROWNED_KINGDOM -> BlockType.ABYSSAL_STONE
            WorldDimension.OVERLAND -> BlockType.STONE
        }
        val lightBlock = when (dimension) {
            WorldDimension.DROWNED_KINGDOM -> BlockType.SUNKEN_LANTERN
            WorldDimension.VOID_EXPANSE -> BlockType.CRYSTAL_CLUSTER
            else -> BlockType.LANTERN
        }

        for (lz in 4..12) {
            for (lx in 4..12) {
                if (abs(lx - 8) == 4 && abs(lz - 8) == 4) continue
                chunk.setBlockRaw(lx, padY, lz, deckBlock.id)
                for (py in 1..4) {
                    if (padY - py > 1) {
                        val existing = BlockType.fromId(chunk.getBlock(lx, padY - py, lz))
                        if (!existing.isSolid) chunk.setBlockRaw(lx, padY - py, lz, baseBlock.id)
                    }
                }
                for (cy in (padY + 1)..(padY + 5)) {
                    chunk.setBlockRaw(lx, cy, lz, BlockType.AIR.id)
                }
            }
        }
        chunk.setBlockRaw(6, padY + 1, 6, lightBlock.id)
        chunk.setBlockRaw(6, padY + 1, 10, lightBlock.id)
        chunk.setBlockRaw(10, padY + 1, 6, lightBlock.id)
        chunk.setBlockRaw(10, padY + 1, 10, lightBlock.id)
        // Overland Return Gateway directly facing spawn point (8, 8)
        chunk.setBlockRaw(10, padY + 1, 8, BlockType.RETURN_PORTAL.id)
        chunk.setBlockRaw(10, padY + 2, 8, BlockType.AIR.id)
    }

    private inline fun stampRegionalStructures(
        chunk: ChunkData,
        baseX: Int,
        baseZ: Int,
        chests: MutableList<ChestLootPlacement>,
        onRegion: (cx: Int, cz: Int, regionHash: Long) -> Unit
    ) {
        val regionSize = 64
        val minRx = Math.floorDiv(baseX - 10, regionSize)
        val maxRx = Math.floorDiv(baseX + ChunkData.CHUNK_SIZE + 10, regionSize)
        val minRz = Math.floorDiv(baseZ - 10, regionSize)
        val maxRz = Math.floorDiv(baseZ + ChunkData.CHUNK_SIZE + 10, regionSize)
        for (rz in minRz..maxRz) {
            for (rx in minRx..maxRx) {
                val h = hash2(rx, rz, dimSeed xor 0x6F3A21L)
                val cx = rx * regionSize + 20 + (((h ushr 8) and 0x1FL).toInt() % 24)
                val cz = rz * regionSize + 20 + (((h ushr 14) and 0x1FL).toInt() % 24)
                onRegion(cx, cz, h)
            }
        }
    }

    private fun isNearSpawnPad(wx: Int, wz: Int, radius: Int): Boolean =
        abs(wx - 8) <= radius && abs(wz - 8) <= radius

    private fun hash2(x: Int, z: Int, s: Long): Long {
        var h = s xor (x.toLong() * 341873128712L + z.toLong() * 132897987541L)
        h = (h xor (h ushr 30)) * -4658895280553007687L
        h = (h xor (h ushr 27)) * -7723592293110705685L
        return h xor (h ushr 31)
    }

    private fun hash3(x: Int, y: Int, z: Int, s: Long): Long {
        var h = s xor (x.toLong() * 73856093L) xor (y.toLong() * 19349663L) xor (z.toLong() * 83492791L)
        h = (h xor (h ushr 30)) * -4658895280553007687L
        return h xor (h ushr 27)
    }

    companion object {
        const val MAGMA_LEVEL = 34
        const val DROWNED_SEA_LEVEL = 68
    }
}
