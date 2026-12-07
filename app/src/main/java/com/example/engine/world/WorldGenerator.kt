package com.example.engine.world

import com.example.engine.block.BlockType
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class SurfaceBiome(val displayName: String) {
    OCEAN("Deep Ocean"),
    PLAINS("Open Plains"),
    FOREST("Green Forest"),
    PINE_HIGHLANDS("Pine Highlands"),
    DESERT("Sunstone Desert"),
    DENSE_JUNGLE("Dense Jungle"),
    SWAMP("Fen Swamp"),
    MUSHROOM_FOREST("Mushroom Forest"),
    ROCKY_MOUNTAINS("Rocky Mountains"),
    SNOW_MOUNTAINS("Snow Mountains")
}

class WorldGenerator(
    val seed: Long,
    val dimension: WorldDimension = WorldDimension.OVERLAND
) {
    private val terrainNoise = SeededNoise(seed)
    private val detailNoise = SeededNoise(seed xor 0x3A17B5C9L)
    private val caveNoise = SeededNoise(seed xor -0x61239845L)
    private val biomeNoise = SeededNoise(seed xor 0x1F8E3D2AL)
    private val dimensionGen = if (dimension == WorldDimension.OVERLAND) null else DimensionGenerators(seed, dimension)

    fun generateChunk(chunk: ChunkData): Pair<List<ChestLootPlacement>, List<StructureAnchor>> {
        dimensionGen?.let { return it.generateChunk(chunk) }
        val baseX = chunk.coord.cx * ChunkData.CHUNK_SIZE
        val baseZ = chunk.coord.cz * ChunkData.CHUNK_SIZE

        for (lz in 0 until ChunkData.CHUNK_SIZE) {
            val wz = baseZ + lz
            for (lx in 0 until ChunkData.CHUNK_SIZE) {
                val wx = baseX + lx
                val height = sampleHeight(wx, wz)
                val biome = sampleBiome(wx, wz, height)

                for (y in 0 until ChunkData.CHUNK_HEIGHT) {
                    val blockId = when {
                        y == 0 -> BlockType.BEDROCK.id
                        y <= height -> {
                            val depth = height - y
                            val isCave = y in 4 until (height - 3) && isCaveAt(wx, y, wz)
                            if (isCave) {
                                crystalCaveDecorOrAir(wx, y, wz, height)
                            } else if (depth == 0) {
                                topBlockFor(biome, height, wx, wz)
                            } else if (depth <= 3) {
                                subsurfaceBlockFor(biome, height)
                            } else {
                                stoneOrOreAt(wx, y, wz)
                            }
                        }
                        y <= ChunkData.SEA_LEVEL -> BlockType.WATER.id
                        else -> BlockType.AIR.id
                    }
                    chunk.setBlockRaw(lx, y, lz, blockId)
                }
            }
        }

        placeFloraAndReefsForChunk(chunk, baseX, baseZ)
        val structureResult = StructureGenerator.applyStructuresForChunk(chunk, this)
        chunk.isGenerated = true
        chunk.isMeshDirty = true
        return structureResult
    }

    fun biomeLabelAt(wx: Int, wz: Int): String {
        dimensionGen?.let { return it.biomeLabelAt(wx, wz) }
        val h = sampleHeight(wx, wz)
        return sampleBiome(wx, wz, h).displayName
    }

    fun findSafeSpawnY(wx: Int, wz: Int): Int {
        dimensionGen?.let { return it.findSafeSpawnY(wx, wz) }
        val h = sampleHeight(wx, wz)
        return max(h, ChunkData.SEA_LEVEL) + 2
    }

    fun sampleHeight(wx: Int, wz: Int): Int {
        val continental = terrainNoise.fbm2D(wx * 0.0038, wz * 0.0038, octaves = 4)
        val ridgeRaw = 1.0 - abs(detailNoise.fbm2D(wx * 0.0085, wz * 0.0085, octaves = 3))
        val ridge = ridgeRaw * ridgeRaw
        val micro = detailNoise.noise2D(wx * 0.035, wz * 0.035) * 3.2

        // Smoothly dip deep ocean basins when continental noise is strongly negative
        val oceanDip = if (continental < -0.18) (continental + 0.18) * 38.0 else 0.0
        val mountainMask = ((continental + 0.12) * 1.45).coerceIn(0.0, 1.0)
        val baseHeight = 47.0 + continental * 18.0 + oceanDip + ridge * 30.0 * mountainMask + micro
        return baseHeight.roundToInt().coerceIn(8, ChunkData.CHUNK_HEIGHT - 16)
    }

    fun sampleBiome(wx: Int, wz: Int, height: Int): SurfaceBiome {
        if (height <= ChunkData.SEA_LEVEL - 4) return SurfaceBiome.OCEAN
        if (height >= 75) return SurfaceBiome.SNOW_MOUNTAINS
        if (height >= 66) return SurfaceBiome.ROCKY_MOUNTAINS

        val temp = biomeNoise.fbm2D(wx * 0.0028 + 12.0, wz * 0.0028 - 8.0, octaves = 3)
        val moisture = biomeNoise.fbm2D(wx * 0.0031 - 40.0, wz * 0.0031 + 25.0, octaves = 3)
        val rareMask = biomeNoise.noise2D(wx * 0.0042 + 88.0, wz * 0.0042 - 73.0)

        return when {
            height <= ChunkData.SEA_LEVEL + 2 && moisture > 0.18 -> SurfaceBiome.SWAMP
            rareMask > 0.42 && moisture > 0.05 && height in (ChunkData.SEA_LEVEL + 2)..62 -> SurfaceBiome.MUSHROOM_FOREST
            temp > 0.22 && moisture > 0.12 -> SurfaceBiome.DENSE_JUNGLE
            (height <= ChunkData.SEA_LEVEL + 2 && temp > 0.06) || (temp > 0.24 && moisture < -0.05) -> SurfaceBiome.DESERT
            height >= 58 && moisture > -0.1 -> SurfaceBiome.PINE_HIGHLANDS
            moisture > 0.04 -> SurfaceBiome.FOREST
            else -> SurfaceBiome.PLAINS
        }
    }

    private fun topBlockFor(biome: SurfaceBiome, height: Int, wx: Int, wz: Int): Byte {
        if (height < ChunkData.SEA_LEVEL - 1) {
            val r = (hash2(wx, wz, seed xor 19L) and 7L).toInt()
            return if (r == 0) BlockType.CLAY.id else if (r <= 2) BlockType.GRAVEL.id else BlockType.SAND.id
        }
        return when (biome) {
            SurfaceBiome.OCEAN -> BlockType.SAND.id
            SurfaceBiome.SNOW_MOUNTAINS -> BlockType.SNOW.id
            SurfaceBiome.ROCKY_MOUNTAINS -> if (height >= 72) BlockType.SNOW.id else BlockType.STONE.id
            SurfaceBiome.DESERT -> BlockType.SAND.id
            SurfaceBiome.SWAMP -> if ((hash2(wx, wz, seed xor 51L) and 3L) == 0L) BlockType.MUD.id else BlockType.SWAMP_MOSS.id
            SurfaceBiome.MUSHROOM_FOREST -> BlockType.SWAMP_MOSS.id
            SurfaceBiome.DENSE_JUNGLE,
            SurfaceBiome.PLAINS,
            SurfaceBiome.FOREST,
            SurfaceBiome.PINE_HIGHLANDS -> {
                if (height <= ChunkData.SEA_LEVEL + 1) BlockType.SAND.id else BlockType.GRASS.id
            }
        }
    }

    private fun subsurfaceBlockFor(biome: SurfaceBiome, height: Int): Byte {
        if (height < ChunkData.SEA_LEVEL - 1) return BlockType.GRAVEL.id
        return when (biome) {
            SurfaceBiome.ROCKY_MOUNTAINS, SurfaceBiome.SNOW_MOUNTAINS -> BlockType.STONE.id
            SurfaceBiome.DESERT -> BlockType.SANDSTONE.id
            SurfaceBiome.SWAMP -> BlockType.MUD.id
            else -> BlockType.DIRT.id
        }
    }

    private fun isCaveAt(wx: Int, y: Int, wz: Int): Boolean {
        val c1 = caveNoise.fbm3D(wx * 0.032, y * 0.045, wz * 0.032, octaves = 2)
        val c2 = caveNoise.noise3D(wx * 0.06 + 100.0, y * 0.06, wz * 0.06 - 50.0)
        return abs(c1) < 0.075 && c2 > -0.15
    }

    private fun crystalCaveDecorOrAir(wx: Int, y: Int, wz: Int, surfaceH: Int): Byte {
        // Place occasional glowing Prism Quartz & Lumen Caps in deep Crystal Caves
        if (y in 8..28 && surfaceH - y >= 12) {
            val belowIsCave = y - 1 >= 4 && isCaveAt(wx, y - 1, wz)
            if (!belowIsCave) {
                val h = hash3(wx, y, wz, seed xor 0xC4157AL) and 0xFFL
                if (h < 3L) return BlockType.CRYSTAL_CLUSTER.id
                if (h in 3L..5L) return BlockType.GLOW_SHROOM.id
            }
        }
        return BlockType.AIR.id
    }

    private fun stoneOrOreAt(wx: Int, y: Int, wz: Int): Byte {
        val h = hash3(wx, y, wz, seed)
        val roll = (h ushr 8) and 0xFF
        return when {
            y < 20 && roll < 3 -> BlockType.AMBER_CRYSTAL.id
            y < 26 && roll in 3..6 -> BlockType.GOLD_ORE.id
            y < 32 && roll == 7L -> BlockType.CRYSTAL_CLUSTER.id
            y < 48 && roll in 8..14 -> BlockType.IRONSTONE_ORE.id
            y < 64 && roll in 15..23 -> BlockType.COPPER_ORE.id
            y < 72 && roll in 24..36 -> BlockType.COAL_ORE.id
            y > 35 && roll in 37..42 -> BlockType.GRAVEL.id
            else -> BlockType.STONE.id
        }
    }

    private fun placeFloraAndReefsForChunk(chunk: ChunkData, baseX: Int, baseZ: Int) {
        val minTreeX = baseX - 3
        val maxTreeX = baseX + ChunkData.CHUNK_SIZE + 2
        val minTreeZ = baseZ - 3
        val maxTreeZ = baseZ + ChunkData.CHUNK_SIZE + 2

        for (wz in minTreeZ..maxTreeZ) {
            for (wx in minTreeX..maxTreeX) {
                if (!shouldSpawnTreeAt(wx, wz)) continue
                val groundY = sampleHeight(wx, wz)
                if (groundY <= ChunkData.SEA_LEVEL + 1 || groundY >= ChunkData.CHUNK_HEIGHT - 16) continue
                val biome = sampleBiome(wx, wz, groundY)
                if (biome == SurfaceBiome.DESERT || biome == SurfaceBiome.SNOW_MOUNTAINS || biome == SurfaceBiome.ROCKY_MOUNTAINS || biome == SurfaceBiome.OCEAN) {
                    continue
                }
                if (isCaveAt(wx, groundY - 1, wz)) continue

                when (biome) {
                    SurfaceBiome.MUSHROOM_FOREST -> stampGiantMushroom(chunk, baseX, baseZ, wx, groundY + 1, wz)
                    SurfaceBiome.DENSE_JUNGLE -> stampJungleTree(chunk, baseX, baseZ, wx, groundY + 1, wz)
                    SurfaceBiome.PINE_HIGHLANDS -> stampPineTree(chunk, baseX, baseZ, wx, groundY + 1, wz)
                    SurfaceBiome.SWAMP -> stampOakTree(chunk, baseX, baseZ, wx, groundY + 1, wz)
                    else -> {
                        val isPine = (hash2(wx, wz, seed xor 77L) and 3L) == 0L
                        if (isPine) stampPineTree(chunk, baseX, baseZ, wx, groundY + 1, wz)
                        else stampOakTree(chunk, baseX, baseZ, wx, groundY + 1, wz)
                    }
                }
            }
        }

        // Surface flora (berry bushes, glow shrooms) & Ocean Coral Reefs
        for (lz in 0 until ChunkData.CHUNK_SIZE) {
            val wz = baseZ + lz
            for (lx in 0 until ChunkData.CHUNK_SIZE) {
                val wx = baseX + lx
                val gy = sampleHeight(wx, wz)
                val biome = sampleBiome(wx, wz, gy)
                val h = hash2(wx, wz, seed xor 0x62A7C13L)

                if (biome == SurfaceBiome.OCEAN && gy <= ChunkData.SEA_LEVEL - 4) {
                    if ((h and 0x3FL) < 3L && chunk.getBlock(lx, gy + 1, lz) == BlockType.WATER.id) {
                        chunk.setBlockRaw(lx, gy + 1, lz, BlockType.CORAL_BLOCK.id)
                        if ((h and 0x100L) != 0L && gy + 2 < ChunkData.SEA_LEVEL) {
                            chunk.setBlockRaw(lx, gy + 2, lz, BlockType.CORAL_BLOCK.id)
                        }
                    }
                    continue
                }

                if (gy <= ChunkData.SEA_LEVEL + 2 || gy >= 68) continue
                if (biome == SurfaceBiome.MUSHROOM_FOREST && (h and 0x3FL) == 9L) {
                    if (chunk.getBlock(lx, gy + 1, lz) == BlockType.AIR.id) {
                        chunk.setBlockRaw(lx, gy + 1, lz, BlockType.GLOW_SHROOM.id)
                    }
                } else if ((biome == SurfaceBiome.FOREST || biome == SurfaceBiome.PLAINS || biome == SurfaceBiome.DENSE_JUNGLE) && (h and 0x7FL) == 7L) {
                    if (chunk.getBlock(lx, gy, lz) == BlockType.GRASS.id && chunk.getBlock(lx, gy + 1, lz) == BlockType.AIR.id) {
                        chunk.setBlockRaw(lx, gy + 1, lz, BlockType.BERRY_BUSH.id)
                    }
                }
            }
        }
    }

    private fun shouldSpawnTreeAt(wx: Int, wz: Int): Boolean {
        val cellSize = 6
        val gx = Math.floorDiv(wx, cellSize)
        val gz = Math.floorDiv(wz, cellSize)
        val cellHash = hash2(gx, gz, seed xor 0x4B91E2A1L)
        val offX = ((cellHash ushr 4) and 3).toInt() + 1
        val offZ = ((cellHash ushr 8) and 3).toInt() + 1
        if (Math.floorMod(wx, cellSize) != offX || Math.floorMod(wz, cellSize) != offZ) return false
        val height = sampleHeight(wx, wz)
        val biome = sampleBiome(wx, wz, height)
        val densityThreshold = when (biome) {
            SurfaceBiome.DENSE_JUNGLE -> 215
            SurfaceBiome.FOREST -> 175
            SurfaceBiome.PINE_HIGHLANDS -> 160
            SurfaceBiome.MUSHROOM_FOREST -> 150
            SurfaceBiome.SWAMP -> 115
            SurfaceBiome.PLAINS -> 45
            else -> 0
        }
        val roll = ((cellHash ushr 16) and 0xFF).toInt()
        return roll < densityThreshold
    }

    private fun stampOakTree(chunk: ChunkData, baseX: Int, baseZ: Int, tx: Int, ty: Int, tz: Int) {
        val trunkH = 4 + ((hash2(tx, tz, seed) and 1L).toInt())
        for (dy in 0 until trunkH) {
            setIfInChunk(chunk, baseX, baseZ, tx, ty + dy, tz, BlockType.OAK_LOG.id, overwriteSolid = true)
        }
        val canopyBase = ty + trunkH - 2
        for (dy in 0..3) {
            val radius = if (dy <= 1) 2 else 1
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (dy == 3 && abs(dx) + abs(dz) > 1) continue
                    if (dy <= 1 && abs(dx) == 2 && abs(dz) == 2) continue
                    setIfInChunk(chunk, baseX, baseZ, tx + dx, canopyBase + dy, tz + dz, BlockType.OAK_LEAVES.id, overwriteSolid = false)
                }
            }
        }
    }

    private fun stampPineTree(chunk: ChunkData, baseX: Int, baseZ: Int, tx: Int, ty: Int, tz: Int) {
        val trunkH = 6 + ((hash2(tx, tz, seed xor 99L) and 1L).toInt())
        for (dy in 0 until trunkH) {
            setIfInChunk(chunk, baseX, baseZ, tx, ty + dy, tz, BlockType.PINE_LOG.id, overwriteSolid = true)
        }
        val topY = ty + trunkH
        setIfInChunk(chunk, baseX, baseZ, tx, topY, tz, BlockType.PINE_NEEDLES.id, overwriteSolid = false)
        for (layer in 1..4) {
            val y = topY - layer
            val radius = if (layer % 2 == 1) 1 else 2
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (abs(dx) == 2 && abs(dz) == 2) continue
                    setIfInChunk(chunk, baseX, baseZ, tx + dx, y, tz + dz, BlockType.PINE_NEEDLES.id, overwriteSolid = false)
                }
            }
        }
    }

    private fun stampJungleTree(chunk: ChunkData, baseX: Int, baseZ: Int, tx: Int, ty: Int, tz: Int) {
        val trunkH = 7 + ((hash2(tx, tz, seed xor 0x41L) and 3L).toInt())
        for (dy in 0 until trunkH) {
            setIfInChunk(chunk, baseX, baseZ, tx, ty + dy, tz, BlockType.JUNGLE_LOG.id, overwriteSolid = true)
        }
        val canopyBase = ty + trunkH - 2
        for (dy in 0..3) {
            val radius = if (dy <= 1) 3 else 2
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (abs(dx) + abs(dz) > radius + 1) continue
                    setIfInChunk(chunk, baseX, baseZ, tx + dx, canopyBase + dy, tz + dz, BlockType.JUNGLE_LEAVES.id, overwriteSolid = false)
                }
            }
        }
    }

    private fun stampGiantMushroom(chunk: ChunkData, baseX: Int, baseZ: Int, tx: Int, ty: Int, tz: Int) {
        val h = 4 + ((hash2(tx, tz, seed xor 0x71L) and 1L).toInt())
        val isGlow = (hash2(tx, tz, seed xor 0x99L) and 3L) == 0L
        val capBlock = if (isGlow) BlockType.GLOW_SHROOM.id else BlockType.SHROOM_CAP.id
        for (dy in 0 until h) {
            setIfInChunk(chunk, baseX, baseZ, tx, ty + dy, tz, BlockType.SHROOM_STEM.id, overwriteSolid = true)
        }
        val capY = ty + h
        for (dx in -2..2) {
            for (dz in -2..2) {
                if (abs(dx) == 2 && abs(dz) == 2) continue
                setIfInChunk(chunk, baseX, baseZ, tx + dx, capY, tz + dz, capBlock, overwriteSolid = false)
                if (abs(dx) <= 1 && abs(dz) <= 1) {
                    setIfInChunk(chunk, baseX, baseZ, tx + dx, capY + 1, tz + dz, capBlock, overwriteSolid = false)
                }
            }
        }
    }

    private fun setIfInChunk(
        chunk: ChunkData,
        baseX: Int,
        baseZ: Int,
        wx: Int,
        wy: Int,
        wz: Int,
        blockId: Byte,
        overwriteSolid: Boolean
    ) {
        val lx = wx - baseX
        val lz = wz - baseZ
        if (lx !in 0 until ChunkData.CHUNK_SIZE || lz !in 0 until ChunkData.CHUNK_SIZE || wy !in 1 until ChunkData.CHUNK_HEIGHT) {
            return
        }
        if (!overwriteSolid && chunk.getBlock(lx, wy, lz) != BlockType.AIR.id) return
        chunk.setBlockRaw(lx, wy, lz, blockId)
    }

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
}
