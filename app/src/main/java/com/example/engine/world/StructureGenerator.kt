package com.example.engine.world

import com.example.engine.block.BlockType
import com.example.engine.block.ItemType
import com.example.engine.crafting.BlockPosKey
import com.example.engine.player.ItemStack
import kotlin.math.abs
import kotlin.random.Random

enum class StructureType(val displayName: String) {
    FRONTIER_VILLAGE("Frontier Village"),
    ANCIENT_TEMPLE("Ancient Temple"),
    DESERT_RUINS("Sunstone Ruins"),
    FOREST_CABIN("Timber Cabin"),
    MOUNTAIN_WATCHTOWER("Highland Watchtower"),
    OCEAN_RUINS("Sunken Shrine"),
    PORTAL_SHRINE("Gateway Shrine")
}

data class StructureAnchor(
    val type: StructureType,
    val centerX: Int,
    val baseY: Int,
    val centerZ: Int,
    val seedHash: Long
)

data class ChestLootPlacement(
    val pos: BlockPosKey,
    val items: List<ItemStack>
)

/**
 * Generates deterministic, terrain-aware villages, cabins, temples, ruins, and sunken shrines
 * aligned across chunk boundaries without floating or mountain clipping.
 */
object StructureGenerator {
    const val REGION_SIZE = 64

    fun applyStructuresForChunk(
        chunk: ChunkData,
        generator: WorldGenerator
    ): Pair<List<ChestLootPlacement>, List<StructureAnchor>> {
        val baseX = chunk.coord.cx * ChunkData.CHUNK_SIZE
        val baseZ = chunk.coord.cz * ChunkData.CHUNK_SIZE
        val minRegionX = Math.floorDiv(baseX - 18, REGION_SIZE)
        val maxRegionX = Math.floorDiv(baseX + ChunkData.CHUNK_SIZE + 18, REGION_SIZE)
        val minRegionZ = Math.floorDiv(baseZ - 18, REGION_SIZE)
        val maxRegionZ = Math.floorDiv(baseZ + ChunkData.CHUNK_SIZE + 18, REGION_SIZE)

        val chests = mutableListOf<ChestLootPlacement>()
        val anchors = mutableListOf<StructureAnchor>()

        for (rz in minRegionZ..maxRegionZ) {
            for (rx in minRegionX..maxRegionX) {
                val anchor = resolveStructureInRegion(rx, rz, generator) ?: continue
                anchors.add(anchor)
                stampStructureIntoChunk(chunk, baseX, baseZ, anchor, chests)
            }
        }
        return chests to anchors
    }

    fun findNearestVillage(wx: Int, wz: Int, generator: WorldGenerator): StructureAnchor? {
        val rx = Math.floorDiv(wx, REGION_SIZE)
        val rz = Math.floorDiv(wz, REGION_SIZE)
        var best: StructureAnchor? = null
        var bestDist = Int.MAX_VALUE
        for (dz in -1..1) {
            for (dx in -1..1) {
                val anchor = resolveStructureInRegion(rx + dx, rz + dz, generator) ?: continue
                if (anchor.type == StructureType.FRONTIER_VILLAGE) {
                    val d = (anchor.centerX - wx) * (anchor.centerX - wx) + (anchor.centerZ - wz) * (anchor.centerZ - wz)
                    if (d < bestDist) {
                        bestDist = d
                        best = anchor
                    }
                }
            }
        }
        return best
    }

    fun resolveStructureInRegion(rx: Int, rz: Int, generator: WorldGenerator): StructureAnchor? {
        val h = hash2(rx, rz, generator.seed xor 0x5EED1029L)
        // ~68% of 64x64 regions contain a landmark/village so players discover them readily
        if ((h and 0xFFL) > 175L) return null

        val ax = rx * REGION_SIZE + 18 + (((h ushr 8) and 0x1FL).toInt() % 28)
        val az = rz * REGION_SIZE + 18 + (((h ushr 14) and 0x1FL).toInt() % 28)

        // Keep initial spawn (8, 8) safe from buried structures, though a nearby village at r=(0,0) is fine if outside 10 blocks
        if (abs(ax - 8) < 12 && abs(az - 8) < 12) return null

        val centerH = generator.sampleHeight(ax, az)
        val biome = generator.sampleBiome(ax, az, centerH)

        // Pick candidate structure suited to biome
        val type = when (biome) {
            SurfaceBiome.OCEAN -> StructureType.OCEAN_RUINS
            SurfaceBiome.DESERT -> StructureType.DESERT_RUINS
            SurfaceBiome.DENSE_JUNGLE -> StructureType.ANCIENT_TEMPLE
            SurfaceBiome.ROCKY_MOUNTAINS, SurfaceBiome.SNOW_MOUNTAINS -> StructureType.MOUNTAIN_WATCHTOWER
            SurfaceBiome.FOREST -> if (((h ushr 22) and 3L) == 0L) StructureType.ANCIENT_TEMPLE else if (((h ushr 22) and 1L) == 0L) StructureType.FRONTIER_VILLAGE else StructureType.FOREST_CABIN
            SurfaceBiome.PINE_HIGHLANDS -> if (centerH >= 58) StructureType.MOUNTAIN_WATCHTOWER else StructureType.FOREST_CABIN
            SurfaceBiome.PLAINS, SurfaceBiome.SWAMP, SurfaceBiome.MUSHROOM_FOREST -> {
                if (((h ushr 20) and 7L) == 0L) StructureType.PORTAL_SHRINE
                else if (((h ushr 20) and 3L) != 0L) StructureType.FRONTIER_VILLAGE
                else StructureType.FOREST_CABIN
            }
        }

        val span = when (type) {
            StructureType.FRONTIER_VILLAGE -> 11
            StructureType.ANCIENT_TEMPLE -> 6
            StructureType.DESERT_RUINS -> 5
            StructureType.FOREST_CABIN -> 4
            StructureType.MOUNTAIN_WATCHTOWER -> 4
            StructureType.OCEAN_RUINS -> 4
            StructureType.PORTAL_SHRINE -> 4
        }

        val h1 = generator.sampleHeight(ax - span, az - span)
        val h2 = generator.sampleHeight(ax + span, az - span)
        val h3 = generator.sampleHeight(ax - span, az + span)
        val h4 = generator.sampleHeight(ax + span, az + span)
        val minH = minOf(centerH, h1, h2, h3, h4)
        val maxH = maxOf(centerH, h1, h2, h3, h4)

        val maxSlope = if (type == StructureType.FRONTIER_VILLAGE) 5 else 4
        if (maxH - minH > maxSlope) return null

        if (type == StructureType.OCEAN_RUINS) {
            if (maxH > ChunkData.SEA_LEVEL - 6) return null
            return StructureAnchor(type, ax, centerH + 1, az, h)
        }

        if (minH < ChunkData.SEA_LEVEL + 1 || maxH > ChunkData.CHUNK_HEIGHT - 22) return null
        return StructureAnchor(type, ax, centerH + 1, az, h)
    }

    private fun stampStructureIntoChunk(
        chunk: ChunkData,
        baseX: Int,
        baseZ: Int,
        anchor: StructureAnchor,
        chests: MutableList<ChestLootPlacement>
    ) {
        fun setWorld(wx: Int, wy: Int, wz: Int, block: BlockType) {
            val lx = wx - baseX
            val lz = wz - baseZ
            if (lx !in 0 until ChunkData.CHUNK_SIZE || lz !in 0 until ChunkData.CHUNK_SIZE || wy !in 2 until ChunkData.CHUNK_HEIGHT - 1) {
                return
            }
            chunk.setBlockRaw(lx, wy, lz, block.id)
        }

        fun fillFoundation(wx: Int, baseY: Int, wz: Int, block: BlockType, depth: Int = 5) {
            val lx = wx - baseX
            val lz = wz - baseZ
            if (lx !in 0 until ChunkData.CHUNK_SIZE || lz !in 0 until ChunkData.CHUNK_SIZE) return
            for (dy in 1..depth) {
                val y = baseY - dy
                if (y <= 1) break
                val existing = BlockType.fromId(chunk.getBlock(lx, y, lz))
                if (!existing.isSolid || existing == BlockType.WATER) {
                    chunk.setBlockRaw(lx, y, lz, block.id)
                } else {
                    break
                }
            }
        }

        fun addChest(wx: Int, wy: Int, wz: Int, lootTableSeed: Long) {
            setWorld(wx, wy, wz, BlockType.STORAGE_CHEST)
            val lx = wx - baseX
            val lz = wz - baseZ
            if (lx in 0 until ChunkData.CHUNK_SIZE && lz in 0 until ChunkData.CHUNK_SIZE) {
                chests.add(
                    ChestLootPlacement(
                        pos = BlockPosKey(wx, wy, wz),
                        items = buildLootFor(anchor.type, lootTableSeed)
                    )
                )
            }
        }

        val cx = anchor.centerX
        val by = anchor.baseY
        val cz = anchor.centerZ

        when (anchor.type) {
            StructureType.FOREST_CABIN -> {
                stampHouse(
                    cx = cx,
                    by = by,
                    cz = cz,
                    wallMat = BlockType.PLANKS,
                    cornerMat = BlockType.OAK_LOG,
                    roofMat = BlockType.THATCH_ROOF,
                    floorMat = BlockType.COBBLESTONE,
                    includeFurnace = true,
                    chestSeed = anchor.seedHash,
                    setWorld = ::setWorld,
                    fillFoundation = ::fillFoundation,
                    addChest = ::addChest
                )
            }

            StructureType.FRONTIER_VILLAGE -> {
                // Cobblestone crossroad avenues
                for (d in -12..12) {
                    for (w in -1..1) {
                        setWorld(cx + d, by - 1, cz + w, BlockType.COBBLESTONE_PATH)
                        setWorld(cx + w, by - 1, cz + d, BlockType.COBBLESTONE_PATH)
                        for (cy in 0..4) {
                            setWorld(cx + d, by + cy, cz + w, BlockType.AIR)
                            setWorld(cx + w, by + cy, cz + d, BlockType.AIR)
                        }
                        fillFoundation(cx + d, by - 1, cz + w, BlockType.COBBLESTONE, 4)
                        fillFoundation(cx + w, by - 1, cz + d, BlockType.COBBLESTONE, 4)
                    }
                }
                // Central plaza lantern well
                for (dx in -1..1) {
                    for (dz in -1..1) {
                        setWorld(cx + dx, by, cz + dz, BlockType.STONE_BRICKS)
                    }
                }
                setWorld(cx, by, cz, BlockType.WATER)
                setWorld(cx - 1, by + 1, cz - 1, BlockType.OAK_LOG)
                setWorld(cx + 1, by + 1, cz + 1, BlockType.OAK_LOG)
                setWorld(cx - 1, by + 2, cz - 1, BlockType.LANTERN)
                setWorld(cx + 1, by + 2, cz + 1, BlockType.LANTERN)

                // Cottage 1 (North-West)
                stampHouse(
                    cx = cx - 7,
                    by = by,
                    cz = cz - 7,
                    wallMat = BlockType.PLANKS,
                    cornerMat = BlockType.OAK_LOG,
                    roofMat = BlockType.THATCH_ROOF,
                    floorMat = BlockType.COBBLESTONE,
                    includeFurnace = true,
                    chestSeed = anchor.seedHash xor 11L,
                    setWorld = ::setWorld,
                    fillFoundation = ::fillFoundation,
                    addChest = ::addChest
                )
                // Cottage 2 (North-East)
                stampHouse(
                    cx = cx + 7,
                    by = by,
                    cz = cz - 7,
                    wallMat = BlockType.TERRACOTTA,
                    cornerMat = BlockType.PINE_LOG,
                    roofMat = BlockType.THATCH_ROOF,
                    floorMat = BlockType.STONE_BRICKS,
                    includeFurnace = false,
                    chestSeed = anchor.seedHash xor 29L,
                    setWorld = ::setWorld,
                    fillFoundation = ::fillFoundation,
                    addChest = ::addChest
                )
                // Market Stall (South-West)
                for (dx in -2..2) {
                    for (dz in -2..2) {
                        setWorld(cx - 7 + dx, by - 1, cz + 6 + dz, BlockType.PLANKS)
                        fillFoundation(cx - 7 + dx, by - 1, cz + 6 + dz, BlockType.COBBLESTONE, 4)
                        for (cy in 0..3) setWorld(cx - 7 + dx, by + cy, cz + 6 + dz, BlockType.AIR)
                        setWorld(cx - 7 + dx, by + 3, cz + 6 + dz, if ((dx + dz) % 2 == 0) BlockType.TERRACOTTA else BlockType.THATCH_ROOF)
                    }
                }
                setWorld(cx - 9, by, cz + 4, BlockType.OAK_LOG)
                setWorld(cx - 9, by + 1, cz + 4, BlockType.OAK_LOG)
                setWorld(cx - 9, by + 2, cz + 4, BlockType.OAK_LOG)
                setWorld(cx - 5, by, cz + 4, BlockType.OAK_LOG)
                setWorld(cx - 5, by + 1, cz + 4, BlockType.OAK_LOG)
                setWorld(cx - 5, by + 2, cz + 4, BlockType.OAK_LOG)
                setWorld(cx - 7, by, cz + 6, BlockType.CRAFTING_WORKBENCH)
                setWorld(cx - 6, by, cz + 6, BlockType.LANTERN)

                // Wheat Farm Plot (South-East)
                for (dx in -3..3) {
                    for (dz in -2..2) {
                        val fx = cx + 7 + dx
                        val fz = cz + 6 + dz
                        fillFoundation(fx, by - 1, fz, BlockType.DIRT, 4)
                        setWorld(fx, by, fz, BlockType.AIR)
                        setWorld(fx, by + 1, fz, BlockType.AIR)
                        val isRim = abs(dx) == 3 || abs(dz) == 2
                        when {
                            isRim -> setWorld(fx, by - 1, fz, BlockType.OAK_LOG)
                            dx == 0 -> setWorld(fx, by - 1, fz, BlockType.WATER)
                            else -> {
                                setWorld(fx, by - 1, fz, BlockType.DIRT)
                                setWorld(fx, by, fz, BlockType.WHEAT_CROP)
                            }
                        }
                    }
                }
            }

            StructureType.ANCIENT_TEMPLE -> {
                for (step in 0..3) {
                    val r = 5 - step
                    val y = by + step
                    for (dx in -r..r) {
                        for (dz in -r..r) {
                            if (step == 0) fillFoundation(cx + dx, by - 1, cz + dz, BlockType.ANCIENT_STONE, 5)
                            val isEdge = abs(dx) == r || abs(dz) == r
                            val isDoor = step <= 1 && dz == r && dx == 0
                            when {
                                isDoor -> setWorld(cx + dx, y, cz + dz, BlockType.AIR)
                                isEdge || step == 0 -> setWorld(cx + dx, y, cz + dz, BlockType.ANCIENT_STONE)
                                else -> setWorld(cx + dx, y, cz + dz, BlockType.AIR)
                            }
                        }
                    }
                }
                setWorld(cx, by + 4, cz, BlockType.AMBER_CRYSTAL)
                setWorld(cx - 2, by + 1, cz - 2, BlockType.LANTERN)
                setWorld(cx + 2, by + 1, cz - 2, BlockType.LANTERN)
                setWorld(cx, by + 1, cz - 2, BlockType.ELDER_ALTAR)
                addChest(cx, by + 1, cz, anchor.seedHash)
            }

            StructureType.DESERT_RUINS -> {
                for (dx in -4..4) {
                    for (dz in -4..4) {
                        fillFoundation(cx + dx, by - 1, cz + dz, BlockType.SANDSTONE, 5)
                        setWorld(cx + dx, by - 1, cz + dz, if ((dx + dz) % 2 == 0) BlockType.SANDSTONE else BlockType.TERRACOTTA)
                        for (cy in 0..4) setWorld(cx + dx, by + cy, cz + dz, BlockType.AIR)
                    }
                }
                val pillars = listOf(-3 to -3, 3 to -3, -3 to 3, 3 to 3, -3 to 0, 3 to 0)
                for ((px, pz) in pillars) {
                    val h = if ((px + pz) % 2 == 0) 3 else 2
                    for (dy in 0..h) setWorld(cx + px, by + dy, cz + pz, BlockType.SANDSTONE)
                }
                for (dx in -3..3) {
                    setWorld(cx + dx, by + 4, cz - 3, BlockType.TERRACOTTA)
                }
                setWorld(cx, by, cz - 2, BlockType.LANTERN)
                addChest(cx, by, cz, anchor.seedHash)
            }

            StructureType.MOUNTAIN_WATCHTOWER -> {
                for (dx in -2..2) {
                    for (dz in -2..2) {
                        fillFoundation(cx + dx, by - 1, cz + dz, BlockType.COBBLESTONE, 6)
                        setWorld(cx + dx, by - 1, cz + dz, BlockType.COBBLESTONE)
                    }
                }
                for (yOff in 0..6) {
                    val y = by + yOff
                    for (dx in -2..2) {
                        for (dz in -2..2) {
                            val isEdge = abs(dx) == 2 || abs(dz) == 2
                            val isDoor = yOff <= 1 && dz == 2 && dx == 0
                            when {
                                isDoor -> setWorld(cx + dx, y, cz + dz, BlockType.AIR)
                                isEdge -> setWorld(cx + dx, y, cz + dz, if (yOff >= 5) BlockType.SLATE_TILES else BlockType.COBBLESTONE)
                                yOff == 5 -> setWorld(cx + dx, y, cz + dz, BlockType.PLANKS)
                                else -> setWorld(cx + dx, y, cz + dz, BlockType.AIR)
                            }
                        }
                    }
                }
                setWorld(cx, by + 6, cz, BlockType.LANTERN)
                addChest(cx - 1, by, cz - 1, anchor.seedHash)
            }

            StructureType.OCEAN_RUINS -> {
                for (dx in -3..3) {
                    for (dz in -3..3) {
                        fillFoundation(cx + dx, by - 1, cz + dz, BlockType.ANCIENT_STONE, 5)
                        setWorld(cx + dx, by - 1, cz + dz, BlockType.ANCIENT_STONE)
                    }
                }
                val corners = listOf(-2 to -2, 2 to -2, -2 to 2, 2 to 2)
                for ((px, pz) in corners) {
                    for (dy in 0..3) setWorld(cx + px, by + dy, cz + pz, BlockType.ANCIENT_STONE)
                    setWorld(cx + px, by + 4, cz + pz, BlockType.CORAL_BLOCK)
                }
                setWorld(cx, by, cz - 1, BlockType.CRYSTAL_CLUSTER)
                addChest(cx, by, cz + 1, anchor.seedHash)
            }

            StructureType.PORTAL_SHRINE -> {
                val portalBlock = when ((anchor.seedHash ushr 24) % 3L) {
                    0L -> BlockType.ASHEN_PORTAL
                    1L -> BlockType.DROWNED_PORTAL
                    else -> BlockType.VOID_PORTAL
                }
                for (dx in -3..3) {
                    for (dz in -3..3) {
                        fillFoundation(cx + dx, by - 1, cz + dz, BlockType.ANCIENT_STONE, 5)
                        setWorld(cx + dx, by - 1, cz + dz, BlockType.ANCIENT_STONE)
                        for (dy in 0..4) setWorld(cx + dx, by + dy, cz + dz, BlockType.AIR)
                    }
                }
                for (px in listOf(-2, 2)) {
                    for (pz in listOf(-2, 2)) {
                        for (dy in 0..2) setWorld(cx + px, by + dy, cz + pz, BlockType.STONE_BRICKS)
                        setWorld(cx + px, by + 3, cz + pz, BlockType.LANTERN)
                    }
                }
                setWorld(cx, by, cz, portalBlock)
                addChest(cx, by, cz + 2, anchor.seedHash)
            }
        }
    }

    private fun stampHouse(
        cx: Int,
        by: Int,
        cz: Int,
        wallMat: BlockType,
        cornerMat: BlockType,
        roofMat: BlockType,
        floorMat: BlockType,
        includeFurnace: Boolean,
        chestSeed: Long,
        setWorld: (Int, Int, Int, BlockType) -> Unit,
        fillFoundation: (Int, Int, Int, BlockType, Int) -> Unit,
        addChest: (Int, Int, Int, Long) -> Unit
    ) {
        for (dx in -3..3) {
            for (dz in -3..3) {
                fillFoundation(cx + dx, by - 1, cz + dz, floorMat, 5)
                setWorld(cx + dx, by - 1, cz + dz, floorMat)
                for (dy in 0..5) {
                    setWorld(cx + dx, by + dy, cz + dz, BlockType.AIR)
                }
            }
        }
        // Walls
        for (dy in 0..2) {
            for (dx in -3..3) {
                for (dz in -3..3) {
                    val isCorner = abs(dx) == 3 && abs(dz) == 3
                    val isWall = abs(dx) == 3 || abs(dz) == 3
                    if (!isWall) continue
                    val isDoor = dz == 3 && dx == 0 && dy <= 1
                    val isWindow = dy == 1 && ((abs(dx) == 3 && dz == 0) || (dz == -3 && dx == 0))
                    when {
                        isDoor -> setWorld(cx + dx, by + dy, cz + dz, BlockType.AIR)
                        isWindow -> setWorld(cx + dx, by + dy, cz + dz, BlockType.GLASS)
                        isCorner -> setWorld(cx + dx, by + dy, cz + dz, cornerMat)
                        else -> setWorld(cx + dx, by + dy, cz + dz, wallMat)
                    }
                }
            }
        }
        // Pitched Roof
        for (step in 0..2) {
            val rx = 3 - step
            for (dx in -rx..rx) {
                for (dz in -3..3) {
                    setWorld(cx + dx, by + 3 + step, cz + dz, roofMat)
                }
            }
        }
        // Interior stations & light
        setWorld(cx, by + 2, cz, BlockType.LANTERN)
        setWorld(cx - 2, by, cz - 2, BlockType.CRAFTING_WORKBENCH)
        if (includeFurnace) {
            setWorld(cx - 1, by, cz - 2, BlockType.FURNACE)
        }
        addChest(cx + 2, by, cz - 2, chestSeed)
    }

    private fun buildLootFor(type: StructureType, seedHash: Long): List<ItemStack> {
        val rng = Random(seedHash)
        return when (type) {
            StructureType.FRONTIER_VILLAGE -> listOf(
                ItemStack(ItemType.TRAIL_BREAD.id, rng.nextInt(2, 5)),
                ItemStack(ItemType.APPLE.id, rng.nextInt(1, 4)),
                ItemStack(ItemType.COAL.id, rng.nextInt(3, 8)),
                ItemStack(ItemType.COPPER_INGOT.id, rng.nextInt(1, 4))
            )
            StructureType.FOREST_CABIN -> listOf(
                ItemStack(ItemType.WOOD_AXE.id, 1, ItemType.WOOD_AXE.maxDurability),
                ItemStack(ItemType.COOKED_MEAT.id, rng.nextInt(1, 4)),
                ItemStack(ItemType.STICK.id, rng.nextInt(4, 10)),
                ItemStack(BlockType.LANTERN.id.toInt(), 2)
            )
            StructureType.ANCIENT_TEMPLE -> listOf(
                ItemStack(ItemType.AMBER_SHARD.id, rng.nextInt(2, 5)),
                ItemStack(ItemType.GOLD_INGOT.id, rng.nextInt(1, 4)),
                ItemStack(ItemType.STONE_PICKAXE.id, 1, ItemType.STONE_PICKAXE.maxDurability),
                ItemStack(ItemType.SUNFRUIT.id, rng.nextInt(2, 4))
            )
            StructureType.DESERT_RUINS -> listOf(
                ItemStack(ItemType.GOLD_INGOT.id, rng.nextInt(2, 5)),
                ItemStack(ItemType.COPPER_INGOT.id, rng.nextInt(2, 6)),
                ItemStack(ItemType.TRAIL_BREAD.id, rng.nextInt(2, 4))
            )
            StructureType.MOUNTAIN_WATCHTOWER -> listOf(
                ItemStack(ItemType.IRONSTONE_INGOT.id, rng.nextInt(2, 5)),
                ItemStack(ItemType.STONE_BLADE.id, 1, ItemType.STONE_BLADE.maxDurability),
                ItemStack(ItemType.COAL.id, rng.nextInt(4, 10))
            )
            StructureType.OCEAN_RUINS -> listOf(
                ItemStack(ItemType.CORAL_PEARL.id, rng.nextInt(3, 7)),
                ItemStack(ItemType.CRYSTAL_SHARD.id, rng.nextInt(2, 4)),
                ItemStack(ItemType.GOLD_INGOT.id, rng.nextInt(1, 3))
            )
            StructureType.PORTAL_SHRINE -> listOf(
                ItemStack(ItemType.AMBER_SHARD.id, rng.nextInt(2, 4)),
                ItemStack(ItemType.CRYSTAL_SHARD.id, rng.nextInt(1, 3)),
                ItemStack(BlockType.LANTERN.id.toInt(), 2),
                ItemStack(ItemType.COOKED_MEAT.id, rng.nextInt(2, 4))
            )
        }
    }

    private fun hash2(x: Int, z: Int, s: Long): Long {
        var h = s xor (x.toLong() * 341873128712L + z.toLong() * 132897987541L)
        h = (h xor (h ushr 30)) * -4658895280553007687L
        h = (h xor (h ushr 27)) * -7723592293110705685L
        return h xor (h ushr 31)
    }
}
