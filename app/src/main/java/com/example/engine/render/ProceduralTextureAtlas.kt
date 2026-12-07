package com.example.engine.render

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.abs

/**
 * Generates an original 128x128 RGBA texture atlas (8x8 grid of 16x16 earthy voxel tiles)
 * entirely procedurally in pure Kotlin.
 */
object ProceduralTextureAtlas {
    const val TILE_SIZE = 16
    const val GRID_COUNT = 16
    const val ATLAS_SIZE = TILE_SIZE * GRID_COUNT

    fun createAtlasBitmap(): Bitmap {
        val pixels = IntArray(ATLAS_SIZE * ATLAS_SIZE)

        // Tile 0: Grass Top (earthy sage moss)
        fillNoiseTile(pixels, 0, 0x4E733E, 0x62874C, 0x3F6132)
        // Tile 1: Grass Side (loam soil with mossy turf lip)
        fillGrassSideTile(pixels, 1, 0x567A44, 0x6B4C35, 0x563B27)
        // Tile 2: Loam Soil / Dirt
        fillNoiseTile(pixels, 2, 0x6B4C35, 0x7A5940, 0x543A26)
        // Tile 3: Fieldstone
        fillStrataTile(pixels, 3, 0x717672, 0x828783, 0x5B605C)
        // Tile 4: Cobblestone
        fillCobbleTile(pixels, 4, 0x636763, 0x7A7F7A, 0x474B48)
        // Tile 5: River Sand
        fillNoiseTile(pixels, 5, 0xC4B284, 0xD1C094, 0xAF9B6D)
        // Tile 6: Shale Gravel
        fillNoiseTile(pixels, 6, 0x807B75, 0x97928C, 0x65605B)
        // Tile 7: River Clay
        fillStrataTile(pixels, 7, 0x899099, 0x99A0A9, 0x757B84)
        // Tile 8: Alpine Snow Top
        fillNoiseTile(pixels, 8, 0xDDE4E8, 0xEFF4F7, 0xC6D0D6)
        // Tile 9: Snow Side
        fillGrassSideTile(pixels, 9, 0xE2E8EB, 0x6B4C35, 0x563B27)
        // Tile 10: Glacial Ice (semi-translucent)
        fillIceTile(pixels, 10)
        // Tile 11: Spring Water (semi-translucent)
        fillWaterTile(pixels, 11)
        // Tile 12: Oak Log Top (rings)
        fillLogRingTile(pixels, 12, 0x8C6B46, 0x6D4F30, 0x4E3721)
        // Tile 13: Oak Bark Side
        fillBarkTile(pixels, 13, 0x5B422C, 0x473220, 0x6E533A)
        // Tile 14: Pine Log Top (rings)
        fillLogRingTile(pixels, 14, 0x7A5A39, 0x5A3F25, 0x3D2A19)
        // Tile 15: Pine Bark Side
        fillBarkTile(pixels, 15, 0x443021, 0x332216, 0x563E2C)
        // Tile 16: Hewn Planks
        fillPlanksTile(pixels, 16, 0x9A7447, 0xAE8656, 0x765531)
        // Tile 17: Oak Canopy Leaves
        fillFoliageTile(pixels, 17, 0x416B34, 0x548244, 0x2F4F25)
        // Tile 18: Spruce Needles
        fillFoliageTile(pixels, 18, 0x2C4F37, 0x3B6648, 0x1E3A27)
        // Tile 19: Copper Vein Ore
        fillOreTile(pixels, 19, 0x717672, 0xC47043, 0x8B4A28)
        // Tile 20: Ironstone Ore
        fillOreTile(pixels, 20, 0x717672, 0xB59B86, 0x7F6B5B)
        // Tile 21: Gilded Quartz Ore
        fillOreTile(pixels, 21, 0x717672, 0xD9AB3F, 0x9C7521)
        // Tile 22: Amber Crystal (warm glowing veins)
        fillOreTile(pixels, 22, 0x463F3B, 0xF5A623, 0xFFCF5C)
        // Tile 23: Carved Masonry (Stone Bricks)
        fillBricksTile(pixels, 23, 0x7A7E78, 0x8E938C, 0x525651)
        // Tile 24: Dark Slate
        fillBricksTile(pixels, 24, 0x414749, 0x4F5658, 0x2D3234)
        // Tile 25: Clear Glass
        fillGlassTile(pixels, 25)
        // Tile 26: Lantern Top/Bottom
        fillBorderFrameTile(pixels, 26, 0x3A342E, 0x5A5046, 0xD99B38)
        // Tile 27: Lantern Side
        fillLanternSideTile(pixels, 27)
        // Tile 28: Deep Bedrock
        fillNoiseTile(pixels, 28, 0x222524, 0x333736, 0x141615)
        // Tile 29: Coal Seam Ore
        fillOreTile(pixels, 29, 0x717672, 0x26282A, 0x17191A)
        // Tile 30: Workbench Top
        fillWorkbenchTopTile(pixels, 30)
        // Tile 31: Workbench Side
        fillWorkbenchSideTile(pixels, 31)
        // Tile 32: Furnace Front
        fillFurnaceFrontTile(pixels, 32)
        // Tile 33: Furnace Top/Side
        fillBricksTile(pixels, 33, 0x5B5F5D, 0x707572, 0x3D403E)
        // Tile 34: Chest Front
        fillChestFrontTile(pixels, 34)
        // Tile 35: Chest Top/Side
        fillBorderFrameTile(pixels, 35, 0x4E3620, 0x845D37, 0x6E4C2B)
        // Tile 36: Campfire
        fillCampfireTile(pixels, 36)
        // Tile 37: Wild Berry Bush
        fillBerryBushTile(pixels, 37)
        // Tile 38: Banyan Jungle Log Top
        fillLogRingTile(pixels, 38, 0x7A5E3B, 0x5A4428, 0x3D2D19)
        // Tile 39: Banyan Jungle Bark Side
        fillBarkTile(pixels, 39, 0x524027, 0x3C2E1B, 0x665234)
        // Tile 40: Jungle Canopy Leaves
        fillFoliageTile(pixels, 40, 0x2F6B30, 0x428741, 0x1F4D22)
        // Tile 41: Fen Swamp Moss
        fillNoiseTile(pixels, 41, 0x445D36, 0x547044, 0x314527)
        // Tile 42: Peat Mud
        fillNoiseTile(pixels, 42, 0x46392E, 0x56473A, 0x342A21)
        // Tile 43: Sunstone (Sandstone)
        fillStrataTile(pixels, 43, 0xC5A872, 0xD4BA86, 0xAD905B)
        // Tile 44: Crimson Shroom Cap
        fillSpottedCapTile(pixels, 44, 0x9C3D39, 0x7D2D2A, 0xE6D8C3)
        // Tile 45: Fungal Stalk
        fillBarkTile(pixels, 45, 0xD2C7B4, 0xB8AD99, 0xE6DEC9)
        // Tile 46: Glowing Lumen Shroom
        fillSpottedCapTile(pixels, 46, 0x3E9E91, 0x2C786E, 0x9EF5E8)
        // Tile 47: Reef Coral
        fillNoiseTile(pixels, 47, 0xD1685A, 0xE88A7C, 0xA8483E)
        // Tile 48: Ruined Monolith (Mossy Ancient Stone)
        fillBricksTile(pixels, 48, 0x5E6860, 0x4D6E48, 0x3D443E)
        // Tile 49: Village Cobble Path
        fillCobbleTile(pixels, 49, 0x8C816B, 0xA69B84, 0x665D4B)
        // Tile 50: Golden Grain Crop
        fillCropTile(pixels, 50)
        // Tile 51: Woven Thatch Roof
        fillStrataTile(pixels, 51, 0xB39452, 0xC9A965, 0x8F733B)
        // Tile 52: Kiln Terracotta
        fillStrataTile(pixels, 52, 0xA65B43, 0xBC6E54, 0x874530)
        // Tile 53: Prism Quartz Crystal
        fillOreTile(pixels, 53, 0x364246, 0x4CC9D0, 0x9FF5FA)
        // Tile 54: Volcanic Basalt
        fillStrataTile(pixels, 54, 0x2B282B, 0x3C373C, 0x1D1A1D)
        // Tile 55: Ash Soil
        fillNoiseTile(pixels, 55, 0x463D3B, 0x594E4B, 0x332B29)
        // Tile 56: Molten Magma
        fillMagmaTile(pixels, 56)
        // Tile 57: Cinder Ore
        fillOreTile(pixels, 57, 0x2B282B, 0xF06A28, 0xFFB84D)
        // Tile 58: Ember Shroom
        fillSpottedCapTile(pixels, 58, 0xA83224, 0x6E1E16, 0xFFB347)
        // Tile 59: Void Stone
        fillStrataTile(pixels, 59, 0x262134, 0x362F4A, 0x191524)
        // Tile 60: Astral Turf Top
        fillNoiseTile(pixels, 60, 0x63448A, 0x825EB0, 0x483068)
        // Tile 61: Astral Turf Side
        fillGrassSideTile(pixels, 61, 0x6F4D99, 0x262134, 0x191524)
        // Tile 62: Void Crystal Ore
        fillOreTile(pixels, 62, 0x262134, 0xC85CFF, 0xF0A8FF)
        // Tile 63: Abyssal Stone
        fillStrataTile(pixels, 63, 0x233845, 0x2F4B5C, 0x172730)
        // Tile 64: Tide Brick
        fillBricksTile(pixels, 64, 0x2E6D73, 0x439199, 0x1D484D)
        // Tile 65: Kelp Frond
        fillFoliageTile(pixels, 65, 0x26694D, 0x368A66, 0x184734)
        // Tile 66: Sunken Sea Lantern
        fillGlowLanternTile(pixels, 66, 0x1E454A, 0x7CF2E8, 0x3AC4C9)
        // Tile 67: Ashen Gateway Portal
        fillPortalTile(pixels, 67, 0x381D18, 0xE85A24, 0xFFD266)
        // Tile 68: Void Gateway Portal
        fillPortalTile(pixels, 68, 0x241638, 0x9947E8, 0xE6A8FF)
        // Tile 69: Drowned Gateway Portal
        fillPortalTile(pixels, 69, 0x15303A, 0x2EB8CC, 0x9BF5FF)
        // Tile 70: Overland Return Portal
        fillPortalTile(pixels, 70, 0x1B3322, 0x53A662, 0xF0CA5A)
        // Tile 71: Elder Boss Altar
        fillAltarTile(pixels, 71, 0x354032, 0x6FA843, 0xF0C95A)
        // Tile 72: Cinder Boss Altar
        fillAltarTile(pixels, 72, 0x261E1E, 0xF2762E, 0xFFD45A)
        // Tile 73: Tide Boss Altar
        fillAltarTile(pixels, 73, 0x1B363B, 0x3CD9D0, 0xB8FFF8)
        // Tile 74: Void Boss Altar
        fillAltarTile(pixels, 74, 0x21192E, 0xB854FF, 0xF2B8FF)

        return Bitmap.createBitmap(pixels, ATLAS_SIZE, ATLAS_SIZE, Bitmap.Config.ARGB_8888)
    }

    private fun setPx(pixels: IntArray, tileIdx: Int, x: Int, y: Int, argb: Int) {
        val tx = (tileIdx % GRID_COUNT) * TILE_SIZE
        val ty = (tileIdx / GRID_COUNT) * TILE_SIZE
        pixels[(ty + y) * ATLAS_SIZE + (tx + x)] = argb
    }

    private fun hash(tile: Int, x: Int, y: Int): Int {
        var h = tile * 374761393 + x * 668265263 + y * 2147483647
        h = (h xor (h ushr 13)) * 1274126177
        return (h xor (h ushr 16)) and 0xFF
    }

    private fun rgb(hex: Int, alpha: Int = 255): Int {
        return Color.argb(alpha, (hex ushr 16) and 0xFF, (hex ushr 8) and 0xFF, hex and 0xFF)
    }

    private fun fillNoiseTile(pixels: IntArray, tile: Int, base: Int, light: Int, dark: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val r = hash(tile, x, y)
                val c = when {
                    r < 55 -> dark
                    r > 205 -> light
                    else -> base
                }
                setPx(pixels, tile, x, y, rgb(c))
            }
        }
    }

    private fun fillGrassSideTile(pixels: IntArray, tile: Int, topHex: Int, dirtHex: Int, darkDirtHex: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val edge = 3 + (hash(tile, x, 0) % 3)
                val r = hash(tile, x, y)
                val c = if (y < edge) {
                    if (r < 60) darken(topHex, 0.85f) else topHex
                } else {
                    if (r < 70) darkDirtHex else dirtHex
                }
                setPx(pixels, tile, x, y, rgb(c))
            }
        }
    }

    private fun fillStrataTile(pixels: IntArray, tile: Int, base: Int, light: Int, dark: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val band = (y + (hash(tile, x / 2, y) % 2)) % 5
                val r = hash(tile, x, y)
                val c = when {
                    band == 0 && r < 140 -> dark
                    band == 2 && r > 130 -> light
                    r < 45 -> dark
                    else -> base
                }
                setPx(pixels, tile, x, y, rgb(c))
            }
        }
    }

    private fun fillCobbleTile(pixels: IntArray, tile: Int, base: Int, light: Int, mortar: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val gx = x % 5
                val gy = (y + if ((x / 5) % 2 == 0) 0 else 2) % 5
                val r = hash(tile, x, y)
                val c = when {
                    gx == 0 || gy == 0 -> mortar
                    gx == 1 || gy == 1 -> light
                    r < 60 -> mortar
                    else -> base
                }
                setPx(pixels, tile, x, y, rgb(c))
            }
        }
    }

    private fun fillIceTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val diag = (x + y) % 7 == 0 && (x in 2..12)
                val hex = if (diag) 0xCFE6F2 else if (hash(tile, x, y) > 180) 0xB3D4E6 else 0x91BDD4
                setPx(pixels, tile, x, y, rgb(hex, alpha = 205))
            }
        }
    }

    private fun fillWaterTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val ripple = ((x + y * 2) % 6 == 0) && hash(tile, x, y) > 110
                val hex = if (ripple) 0x4A8EB0 else if (hash(tile, x, y) < 80) 0x265874 else 0x316D8E
                setPx(pixels, tile, x, y, rgb(hex, alpha = 188))
            }
        }
    }

    private fun fillLogRingTile(pixels: IntArray, tile: Int, outer: Int, inner: Int, darkRing: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val dx = abs(x - 7.5f)
                val dy = abs(y - 7.5f)
                val dist = maxOf(dx, dy).toInt()
                val hex = when {
                    dist >= 6 -> outer
                    dist == 4 || dist == 2 -> darkRing
                    else -> inner
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillBarkTile(pixels: IntArray, tile: Int, base: Int, groove: Int, highlight: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val streak = (x % 3 == 0) || (hash(tile, x, y / 2) < 55)
                val hex = when {
                    streak -> groove
                    hash(tile, x, y) > 205 -> highlight
                    else -> base
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillPlanksTile(pixels: IntArray, tile: Int, base: Int, light: Int, seam: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val row = y / 4
                val isHSeam = y % 4 == 0
                val isVSeam = (x + row * 6) % 16 == 0
                val r = hash(tile, x, y)
                val hex = when {
                    isHSeam || isVSeam -> seam
                    r > 185 -> light
                    r < 50 -> seam
                    else -> base
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillFoliageTile(pixels: IntArray, tile: Int, base: Int, light: Int, shadow: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val r = hash(tile, x, y)
                val cluster = ((x / 2 + y / 2) % 2 == 0)
                val hex = when {
                    r < 68 -> shadow
                    cluster && r > 155 -> light
                    else -> base
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillOreTile(pixels: IntArray, tile: Int, stone: Int, ore: Int, oreHighlight: Int) {
        fillStrataTile(pixels, tile, stone, lighten(stone, 1.12f), darken(stone, 0.82f))
        val spots = arrayOf(
            3 to 3, 4 to 3, 4 to 4,
            10 to 4, 11 to 4, 11 to 5,
            5 to 10, 6 to 10, 6 to 11,
            11 to 11, 12 to 11, 12 to 12, 9 to 8
        )
        for ((sx, sy) in spots) {
            setPx(pixels, tile, sx, sy, rgb(if ((sx + sy) % 2 == 0) ore else oreHighlight))
        }
    }

    private fun fillBricksTile(pixels: IntArray, tile: Int, base: Int, highlight: Int, mortar: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val row = y / 4
                val offset = (row % 2) * 4
                val isMortar = (y % 4 == 0) || ((x + offset) % 8 == 0)
                val hex = when {
                    isMortar -> mortar
                    y % 4 == 1 -> highlight
                    hash(tile, x, y) < 55 -> darken(base, 0.9f)
                    else -> base
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillGlassTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val border = x == 0 || y == 0 || x == 15 || y == 15
                val glint = (x + y == 5 || x + y == 6) && x in 2..4
                when {
                    border -> setPx(pixels, tile, x, y, rgb(0xA4C4CF, alpha = 225))
                    glint -> setPx(pixels, tile, x, y, rgb(0xEEF8FB, alpha = 175))
                    else -> setPx(pixels, tile, x, y, rgb(0xC6E2EC, alpha = 58))
                }
            }
        }
    }

    private fun fillBorderFrameTile(pixels: IntArray, tile: Int, outer: Int, inner: Int, core: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val edge = x == 0 || y == 0 || x == 15 || y == 15
                val center = x in 5..10 && y in 5..10
                val hex = when {
                    edge -> outer
                    center -> core
                    else -> inner
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillLanternSideTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val frame = x <= 1 || x >= 14 || y <= 1 || y >= 14 || (x in 7..8 && y in 2..13)
                val core = x in 4..11 && y in 4..11 && !frame
                val hex = when {
                    frame -> 0x38322C
                    core -> if ((x + y) % 2 == 0) 0xFFD97D else 0xF2AE3E
                    else -> 0xC97D28
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillWorkbenchTopTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val border = x <= 1 || y <= 1 || x >= 14 || y >= 14
                val grid = (x % 4 == 0 || y % 4 == 0)
                val hex = when {
                    border -> 0x5A3F25
                    grid -> 0x6B4B2E
                    else -> 0xA88051
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillWorkbenchSideTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val trim = y <= 2 || x == 0 || x == 15
                val toolRack = y in 5..9 && (x in 4..5 || x in 10..11)
                val hex = when {
                    trim -> 0x5A3F25
                    toolRack -> 0x7A7E79
                    else -> 0x8F6B40
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillFurnaceFrontTile(pixels: IntArray, tile: Int) {
        fillBricksTile(pixels, tile, 0x5B5F5D, 0x707572, 0x3D403E)
        for (y in 5..12) {
            for (x in 4..11) {
                val grate = y == 8
                val ember = y in 9..11 && x in 5..10
                val hex = when {
                    grate -> 0x292A2B
                    ember -> if ((x + y) % 2 == 0) 0xF28C28 else 0xC94B24
                    else -> 0x1E1F20
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillChestFrontTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val band = x <= 1 || x >= 14 || y <= 1 || y >= 14 || y == 6
                val latch = x in 7..8 && y in 5..8
                val hex = when {
                    latch -> 0xE3B644
                    band -> 0x45311E
                    else -> 0x8C633A
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillCampfireTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val logs = y >= 10 && (x in 2..13)
                val flame = (x in 5..10 && y in 3..9) && hash(tile, x, y) > 70
                val hex = when {
                    logs -> if (y % 2 == 0) 0x523924 else 0x382515
                    flame -> if (y < 6) 0xFFD966 else 0xE86F24
                    else -> 0x2F2A26
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillBerryBushTile(pixels: IntArray, tile: Int) {
        fillFoliageTile(pixels, tile, 0x3F6933, 0x528044, 0x2A4722)
        val berries = arrayOf(3 to 4, 4 to 4, 11 to 3, 12 to 4, 6 to 9, 7 to 9, 10 to 11, 11 to 12, 3 to 12)
        for ((bx, by) in berries) {
            setPx(pixels, tile, bx, by, rgb(if ((bx + by) % 2 == 0) 0xC7385C else 0x9E2246))
        }
    }

    private fun fillSpottedCapTile(pixels: IntArray, tile: Int, base: Int, dark: Int, spot: Int) {
        fillNoiseTile(pixels, tile, base, base, dark)
        val spots = arrayOf(3 to 3, 4 to 3, 3 to 4, 10 to 4, 11 to 4, 5 to 10, 6 to 10, 11 to 11, 12 to 11)
        for ((sx, sy) in spots) {
            setPx(pixels, tile, sx, sy, rgb(spot))
        }
    }

    private fun fillCropTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val stalk = (x % 3 == 1)
                val hex = when {
                    y >= 12 -> 0x5E432C
                    stalk && y <= 4 -> 0xE5C45C
                    stalk -> 0x92A843
                    else -> 0x557536
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillMagmaTile(pixels: IntArray, tile: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val r = hash(tile, x, y)
                val vein = ((x * 3 + y * 2) % 7 == 0) && r > 90
                val hex = when {
                    vein || r > 215 -> 0xFFD25A
                    r < 58 -> 0x9E2614
                    else -> 0xE85A1E
                }
                setPx(pixels, tile, x, y, rgb(hex, alpha = 238))
            }
        }
    }

    private fun fillGlowLanternTile(pixels: IntArray, tile: Int, frameHex: Int, brightHex: Int, midHex: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val frame = x <= 1 || x >= 14 || y <= 1 || y >= 14
                val core = x in 4..11 && y in 4..11
                val hex = when {
                    frame -> frameHex
                    core -> if ((x + y) % 2 == 0) brightHex else midHex
                    else -> midHex
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillPortalTile(pixels: IntArray, tile: Int, frameHex: Int, midHex: Int, coreHex: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val frame = x <= 1 || x >= 14 || y <= 1 || y >= 14
                val dx = abs(x - 7.5f)
                val dy = abs(y - 7.5f)
                val dist = dx + dy
                val hex = when {
                    frame -> frameHex
                    dist < 4.5f -> coreHex
                    ((x + y) % 3 == 0) || dist < 8.5f -> midHex
                    else -> darken(midHex, 0.72f)
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun fillAltarTile(pixels: IntArray, tile: Int, frameHex: Int, runeHex: Int, coreHex: Int) {
        for (y in 0 until TILE_SIZE) {
            for (x in 0 until TILE_SIZE) {
                val border = x <= 1 || x >= 14 || y <= 1 || y >= 14
                val innerRing = (x == 3 || x == 12) && y in 3..12 || (y == 3 || y == 12) && x in 3..12
                val core = x in 6..9 && y in 6..9
                val cross = (x == 7 || x == 8) && y in 4..11 || (y == 7 || y == 8) && x in 4..11
                val hex = when {
                    border -> darken(frameHex, 0.78f)
                    core -> coreHex
                    innerRing || cross -> runeHex
                    else -> frameHex
                }
                setPx(pixels, tile, x, y, rgb(hex))
            }
        }
    }

    private fun darken(hex: Int, factor: Float): Int {
        val r = (((hex ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((hex ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((hex and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (r shl 16) or (g shl 8) or b
    }

    private fun lighten(hex: Int, factor: Float): Int = darken(hex, factor)
}
