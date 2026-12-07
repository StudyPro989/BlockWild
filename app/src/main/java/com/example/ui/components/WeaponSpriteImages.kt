package com.example.ui.components

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.graphics.Bitmap
import com.example.engine.block.ItemKind
import com.example.engine.block.ItemType

data class WeaponSpriteSpec(
    val rows: List<String>,
    val palette: Map<Char, Int>
) {
    fun toArgbPixels(): IntArray {
        val pixels = IntArray(16 * 16)
        for (y in 0 until 16) {
            val row = rows[y]
            for (x in 0 until 16) {
                val ch = row[x]
                pixels[y * 16 + x] = palette[ch] ?: 0x00000000
            }
        }
        return pixels
    }
}

object WeaponSpriteImages {

    private const val O = 0xFF141815.toInt() // Crisp pixel outline
    private const val W1 = 0xFF5D3E21.toInt() // Wood shaft dark
    private const val W2 = 0xFF8A5E35.toInt() // Wood shaft mid
    private const val W3 = 0xFFB07F4CL.toInt() // Wood shaft highlight

    // 16x16 Spear: diagonal pole with flared iron collar & broad flint head
    private val FLINT_SPEAR_ROWS = listOf(
        "...........OOOOO",
        "..........OHMMMO",
        ".........OHMMMSO",
        ".........OMMMSDO",
        "........OIMMSDO.",
        ".......OICCSDO..",
        "......OIICCOO...",
        ".....OWWIICO....",
        "....OWWWIO......",
        "...OWWWO........",
        "..OLLO..........",
        ".OLLO...........",
        ".OWO............",
        "OBO.............",
        "OO..............",
        "................"
    )

    // 16x16 Glaive: mahogany polearm with crimson tassel & sweeping curved golden crescent blade
    private val GILDED_GLAIVE_ROWS = listOf(
        "............OOOO",
        "..........OOHMMO",
        ".........OHMMMSO",
        "........OHMMSDO.",
        "........OMMSDO..",
        ".......OIMSDO...",
        "......OICCCO....",
        ".....ORWICCO....",
        "....ORRWWO......",
        "...OROWWO.......",
        "...OOWLO........",
        "..OWWLO.........",
        ".OWWO...........",
        "OGGO............",
        "OGO.............",
        ".O.............."
    )

    // 16x16 Void Edge: horned obsidian guard & jagged violet energy blade
    private val VOID_EDGE_ROWS = listOf(
        "............OOOO",
        "...........OHMMO",
        "..........OHMEEO",
        ".........OHMEEMO",
        "........OHMEEMO.",
        ".......OIMEEMO..",
        "......OIMEEMO...",
        "...OOOIMEEMO....",
        "..OHGOIMEOO.....",
        "...OOGGGO.......",
        "....OGWGO.......",
        "...OGWOGO.......",
        "..OWWOGGO.......",
        ".OWWO..O........",
        "OPPO............",
        ".OO............."
    )

    // 16x16 Tide Trident: 3 aqua prongs, Tide Pearl core, golden fork & seafoam shaft
    private val TIDE_TRIDENT_ROWS = listOf(
        "........OO....OO",
        ".......OHO...OHO",
        ".......OMO..OHMO",
        ".......OMO.OHMOO",
        "........OMOOMO..",
        "........OMPPGOOO",
        "........OOGPPMMO",
        ".......OWWOGMMMO",
        "......OWWO.OOMHO",
        ".....OWWO....OOO",
        "....OWWO........",
        "...OWWO.........",
        "..OWWO..........",
        ".OWWO...........",
        "OGGO............",
        ".OO............."
    )

    // 16x16 Voidwing Blade: winged boss greatsword with crown pommel & radiant core
    private val VOIDWING_BLADE_ROWS = listOf(
        "...........OOOOO",
        "..........OHMMMO",
        ".........OHMEEMO",
        "........OHMEEMMO",
        ".......OHMEEMMO.",
        "......OHMEEMMO..",
        ".OO..OIMEEMMO...",
        "OHGOOIMEEMOO....",
        ".OGGIMEEMOO.....",
        "..OGGGGOOO......",
        "...OGWGGHO......",
        "..OWWOGGGO......",
        ".OWWO..OGGO.....",
        "OPPO....OO......",
        "OEEO............",
        ".OO............."
    )

    // 16x16 Titan Pickmaul: massive cinder anvil face, glowing molten core, back pick spike
    private val TITAN_HAMMER_ROWS = listOf(
        "....OOOO........",
        "...OHMMMO.......",
        "..OHMMMMMO......",
        "..OMMMMMEOO.....",
        "...OMMMEEEOO....",
        "....OOEEEEEBO...",
        ".....OWWCEEBBO..",
        "....OWWWOOEEBBO.",
        "...OWWWO..OOBBO.",
        "..ORWWO......OO.",
        ".ORWWO..........",
        ".OWWO...........",
        "OBBO............",
        "OBO.............",
        ".O..............",
        "................"
    )

    // 16x16 Elderwood Axe: double-bit curved emerald crescent greataxe with living heart gem
    private val ELDER_GREATAXE_ROWS = listOf(
        ".....OOOOO......",
        "...OOHMMMMO.....",
        "..OHMMMMMMSO....",
        "..OMMMSOOSSO....",
        "...OOOWGGO......",
        ".....OGEEGO.....",
        "....OWWGGGOOO...",
        "...OWWWOOMMMMO..",
        "..OWWWO.OMMMMHO.",
        ".OWWWO..OMMMHHO.",
        ".OWWO....OOMHHO.",
        "OBBO......OOOO..",
        "OBO.............",
        ".O..............",
        "................",
        "................"
    )

    // 16x16 Standard Axe / Hatchet
    private val AXE_ROWS = listOf(
        ".......OOOOO....",
        "......OHMMMMO...",
        ".....OHMMMMMMO..",
        ".....OMMMMMSO...",
        ".....OMMMSOO....",
        "......OWWSO.....",
        ".....OWWWOO.....",
        "....OWWWO.......",
        "...OWWWO........",
        "..OWWWO.........",
        ".OWWWO..........",
        ".OWWO...........",
        "OBBO............",
        ".OO.............",
        "................",
        "................"
    )

    // 16x16 Classic Pickaxe
    private val PICKAXE_ROWS = listOf(
        ".....OOOOOOO....",
        "....OHMMMMMMOO..",
        "....OMMMMMMMMSO.",
        ".....OOOOCCCMMO.",
        "........OWWCMMO.",
        ".......OWWWOCMO.",
        "......OWWWO.OMO.",
        ".....OWWWO..OMO.",
        "....OWWWO....OO.",
        "...OWWWO........",
        "..OWWWO.........",
        ".OWWWO..........",
        ".OWWO...........",
        "OBBO............",
        ".OO.............",
        "................"
    )

    private val specCache: Map<ItemType, WeaponSpriteSpec> = ItemType.entries
        .filter { it.kind == ItemKind.WEAPON || it.kind == ItemKind.TOOL }
        .associateWith { buildSpec(it) }

    private val bitmapCache = mutableMapOf<ItemType, ImageBitmap>()

    fun specFor(item: ItemType): WeaponSpriteSpec? = specCache[item]

    fun bitmapFor(item: ItemType): ImageBitmap? {
        bitmapCache[item]?.let { return it }
        val spec = specCache[item] ?: return null
        val pixels = spec.toArgbPixels()
        val bmp = Bitmap.createBitmap(pixels, 16, 16, Bitmap.Config.ARGB_8888)
        val img = bmp.asImageBitmap()
        bitmapCache[item] = img
        return img
    }

    private fun buildSpec(item: ItemType): WeaponSpriteSpec = when (item) {
        ItemType.STONE_BLADE -> WeaponSpriteSpec(
            rows = FLINT_SPEAR_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to W2,
                'B' to 0xFF5A4E44.toInt(),
                'L' to 0xFF4B3019.toInt(),
                'I' to 0xFF6A706C.toInt(),
                'C' to 0xFF838983.toInt(),
                'D' to 0xFF69706A.toInt(),
                'M' to 0xFF9EA49E.toInt(),
                'S' to 0xFF7D837D.toInt(),
                'H' to 0xFFDCE2DC.toInt()
            )
        )
        ItemType.GILDED_BLADE -> WeaponSpriteSpec(
            rows = GILDED_GLAIVE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF6B3624.toInt(),
                'L' to 0xFF4B2819.toInt(),
                'G' to 0xFFD4A338.toInt(),
                'R' to 0xFFC9353B.toInt(),
                'I' to 0xFFE3B644.toInt(),
                'C' to 0xFFB88824.toInt(),
                'D' to 0xFF966919.toInt(),
                'S' to 0xFFD9A938.toInt(),
                'M' to 0xFFF2C956.toInt(),
                'H' to 0xFFFFEB94.toInt()
            )
        )
        ItemType.VOID_BLADE -> WeaponSpriteSpec(
            rows = VOID_EDGE_ROWS,
            palette = mapOf(
                'O' to 0xFF140D1F.toInt(),
                'W' to 0xFF472C5C.toInt(),
                'P' to 0xFF8C3CD4.toInt(),
                'G' to 0xFF332147.toInt(),
                'I' to 0xFF5B3480.toInt(),
                'M' to 0xFF9C46DB.toInt(),
                'E' to 0xFFE38AFF.toInt(),
                'H' to 0xFFF4C4FF.toInt()
            )
        )
        ItemType.TIDE_TRIDENT -> WeaponSpriteSpec(
            rows = TIDE_TRIDENT_ROWS,
            palette = mapOf(
                'O' to 0xFF0E2124.toInt(),
                'W' to 0xFF26717A.toInt(),
                'G' to 0xFFE0B446.toInt(),
                'P' to 0xFF9FFDF7.toInt(),
                'M' to 0xFF45E8DC.toInt(),
                'H' to 0xFFC7FFFB.toInt()
            )
        )
        ItemType.VOIDWING_EDGE -> WeaponSpriteSpec(
            rows = VOIDWING_BLADE_ROWS,
            palette = mapOf(
                'O' to 0xFF150C24.toInt(),
                'W' to 0xFF331E4A.toInt(),
                'P' to 0xFFB94FE8.toInt(),
                'G' to 0xFF4D2875.toInt(),
                'I' to 0xFF6B36A1.toInt(),
                'M' to 0xFF9E44DB.toInt(),
                'E' to 0xFFF080FF.toInt(),
                'H' to 0xFFFBD4FF.toInt()
            )
        )
        ItemType.TITAN_HAMMER -> WeaponSpriteSpec(
            rows = TITAN_HAMMER_ROWS,
            palette = mapOf(
                'O' to 0xFF1A1414.toInt(),
                'W' to 0xFF3A3335.toInt(),
                'R' to 0xFF992C1E.toInt(),
                'B' to 0xFF524A4C.toInt(),
                'C' to 0xFF6D6466.toInt(),
                'M' to 0xFF8A8082.toInt(),
                'H' to 0xFFB5ABA8.toInt(),
                'E' to 0xFFFF7A26.toInt()
            )
        )
        ItemType.ELDER_GREATAXE -> WeaponSpriteSpec(
            rows = ELDER_GREATAXE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to W1,
                'B' to 0xFF3F2918.toInt(),
                'G' to 0xFF3B662B.toInt(),
                'E' to 0xFF96E35B.toInt(),
                'S' to 0xFF4F8739.toInt(),
                'M' to 0xFF6AB545.toInt(),
                'H' to 0xFFB0F279.toInt()
            )
        )
        ItemType.WOOD_AXE -> WeaponSpriteSpec(
            rows = AXE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to W2,
                'B' to W1,
                'S' to 0xFF7D5A36.toInt(),
                'M' to 0xFFA67D4F.toInt(),
                'H' to 0xFFC79B68.toInt()
            )
        )
        ItemType.STONE_AXE -> WeaponSpriteSpec(
            rows = AXE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to W2,
                'B' to W1,
                'S' to 0xFF555A57.toInt(),
                'M' to 0xFF7C827E.toInt(),
                'H' to 0xFFAAB0AC.toInt()
            )
        )
        ItemType.WOOD_PICKAXE -> WeaponSpriteSpec(
            rows = PICKAXE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to W2,
                'B' to W1,
                'C' to 0xFF7D5A36.toInt(),
                'S' to 0xFF755230.toInt(),
                'M' to 0xFFA37B4E.toInt(),
                'H' to 0xFFC79C69.toInt()
            )
        )
        ItemType.STONE_PICKAXE -> WeaponSpriteSpec(
            rows = PICKAXE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to W2,
                'B' to W1,
                'C' to 0xFF5A5E5B.toInt(),
                'S' to 0xFF585C59.toInt(),
                'M' to 0xFF838884.toInt(),
                'H' to 0xFFB0B6B1.toInt()
            )
        )
        ItemType.COPPER_PICKAXE -> WeaponSpriteSpec(
            rows = PICKAXE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to W2,
                'B' to W1,
                'C' to 0xFF964F2C.toInt(),
                'S' to 0xFF9E542E.toInt(),
                'M' to 0xFFD47B4A.toInt(),
                'H' to 0xFFF2AA77.toInt()
            )
        )
        ItemType.IRONSTONE_PICKAXE -> WeaponSpriteSpec(
            rows = PICKAXE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to W1,
                'B' to 0xFF422C18.toInt(),
                'C' to 0xFF857B72.toInt(),
                'S' to 0xFF91877D.toInt(),
                'M' to 0xFFC7BCB0.toInt(),
                'H' to 0xFFF0E8DE.toInt()
            )
        )
        ItemType.CINDER_PICKAXE -> WeaponSpriteSpec(
            rows = PICKAXE_ROWS,
            palette = mapOf(
                'O' to 0xFF1A1214.toInt(),
                'W' to 0xFF3E2D2A.toInt(),
                'B' to 0xFF2B1D1B.toInt(),
                'C' to 0xFFE85A1E.toInt(),
                'S' to 0xFFC94718.toInt(),
                'M' to 0xFFF57C2E.toInt(),
                'H' to 0xFFFFB85C.toInt()
            )
        )
        else -> WeaponSpriteSpec(emptyList(), emptyMap())
    }
}
