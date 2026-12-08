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

    // 16x16 Flintlock Pistol
    private val FLINTLOCK_ROWS = listOf(
        "................",
        "................",
        ".............OOO",
        "...OOOOOOOOOOHMO",
        "..OHMMMMMMMMMMMO",
        "..OSSSSCCSSSSOOO",
        "..OWWWWCCWWWWO..",
        "..OWWOOOOO......",
        ".OWWO.O.O.......",
        ".OWWO..O........",
        "OWWO............",
        "OBBO............",
        ".OO.............",
        "................",
        "................",
        "................"
    )

    // 16x16 Heavy Revolver
    private val REVOLVER_ROWS = listOf(
        "................",
        "................",
        ".............OO.",
        "....OOOOOOOOOHMO",
        "...OHMMMMMMMMMMO",
        "..OISSSCCCCSSSOO",
        "..OISSSCCCCSO...",
        "..OWWOOOOO......",
        ".OWWO.O.O.......",
        ".OWWO..O........",
        "OWWO............",
        "OBBO............",
        ".OO.............",
        "................",
        "................",
        "................"
    )

    // 16x16 Double-Barrel Shotgun
    private val SHOTGUN_ROWS = listOf(
        "................",
        "................",
        "................",
        ".....OOOOOOOOOOO",
        "....OHMMMMMMMMMO",
        "...OISSSSSSSSOOO",
        "..OIWCCCCCCCCO..",
        ".OWWWOOOOO......",
        "OWWWO..O........",
        "OWWOO...........",
        "OBBO............",
        ".OO.............",
        "................",
        "................",
        "................",
        "................"
    )

    // 16x16 Rapid SMG
    private val SMG_ROWS = listOf(
        "................",
        "................",
        ".....OOOO.......",
        "....OHEEO.......",
        "..OOOOOOOOOOOOOO",
        ".OISSSSSSSSSSSMO",
        ".OICCCCCCCCCCCOO",
        "..OWWOOOOWWWOO..",
        "..OWO...OWWO....",
        ".OWO....OWWO....",
        ".OO.....OWO.....",
        "........OWO.....",
        "........OOO.....",
        "................",
        "................",
        "................"
    )

    // 16x16 Tactical Assault Rifle
    private val ASSAULT_RIFLE_ROWS = listOf(
        "................",
        "......OOO.......",
        ".....OICCO......",
        "..OOOOOOOOOOOOOO",
        ".OISSSSSSSSSSSMO",
        "OOWWCCCCCCCCSSOO",
        "OWWWOOWWWOOOO...",
        "OWWO..OWWGGO....",
        "OBO...OWWWGO....",
        "OO.....OOOWO....",
        "..........OO....",
        "................",
        "................",
        "................",
        "................",
        "................"
    )

    // 16x16 Scoped Sniper Rifle
    private val SNIPER_RIFLE_ROWS = listOf(
        "................",
        "....OOOOOO......",
        "...OHEEEEMO.....",
        "....OIIIIO......",
        "..OOOOOOOOOOOOOO",
        ".OISSSSSSSSSSSMO",
        "OOWWWCCCCCCSSOOO",
        "OWWWOOWWO.OOO...",
        "OWWO..OWO.O.O...",
        "OBO...OOO.......",
        ".O..............",
        "................",
        "................",
        "................",
        "................",
        "................"
    )

    // 16x16 Heavy LMG with Ammo Box
    private val LMG_ROWS = listOf(
        "................",
        "....OOOOOO......",
        "...OISSSSIO.....",
        "..OOOOOOOOOOOOOO",
        ".OISSSSSSSSSSSMO",
        "OOWWWCCCCCCSSSOO",
        "OWWWOOCCCCCOOO..",
        "OWWO.OCGGGCO....",
        "OBO..OCCCCCO....",
        "OO....OOOOO.....",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................"
    )

    // 16x16 Rotary Grenade Launcher
    private val GRENADE_LAUNCHER_ROWS = listOf(
        "................",
        "................",
        "......OOOOOO....",
        ".....OHCCCCOO...",
        "..OOOOOOOOOOOOO.",
        ".OISSSCCCCSSMMO.",
        "OOWWWCCCCCCCSSO.",
        "OWWWOOWWWOOOOO..",
        "OWWO..OWO.OWO...",
        "OBO...OOO.OOO...",
        ".O..............",
        "................",
        "................",
        "................",
        "................",
        "................"
    )

    // 16x16 Titan Rocket Launcher
    private val ROCKET_LAUNCHER_ROWS = listOf(
        "................",
        "................",
        "............OOOO",
        ".OOOOOOOOOOOOEEO",
        "OICCCCCCCCCCCEEO",
        "OISSSSSSSSSSSOEO",
        "OICCCCCCCCCCCOOO",
        ".OOOOOOOOOOOO...",
        "...OWO...OWO....",
        "...OWO...OWO....",
        "...OOO...OOO....",
        "................",
        "................",
        "................",
        "................",
        "................"
    )

    // 16x16 Cinder Flamethrower
    private val FLAMETHROWER_ROWS = listOf(
        "................",
        "..............OO",
        ".............OEO",
        "..OOOOOOOOOOOOEO",
        ".OISSSSSSSSSSSOO",
        ".OIRRRRRRSSSSOO.",
        ".OORRRRRROOOO...",
        "..OWWRRRRO......",
        "..OWOOOOO.......",
        "..OWO...........",
        "..OOO...........",
        "................",
        "................",
        "................",
        "................",
        "................"
    )

    // 16x16 Prism Plasma Rifle
    private val PLASMA_RIFLE_ROWS = listOf(
        "................",
        ".....OOOOO......",
        "....OISSSIO.....",
        "..OOOOOOOOOOOOOO",
        ".OISSSSEEEESSSMO",
        "OOWWWSEEEEEESSOO",
        "OWWWOOWWWOOOOO..",
        "OWWO..OWWGGO....",
        "OBO...OOO.OO....",
        ".O..............",
        "................",
        "................",
        "................",
        "................",
        "................",
        "................"
    )

    // 16x16 Void Laser Raygun
    private val LASER_RAYGUN_ROWS = listOf(
        "................",
        "....OOOOO.......",
        "...OHEEEEO..OO..",
        "..OOOOOOOOOOOOO.",
        ".OISSSSSSEESSEEO",
        ".OICCCCCCEESSEEO",
        "..OWWOOOOWOOOOO.",
        "..OWO..O.O..OO..",
        ".OWWO...........",
        ".OWO............",
        "OPPO............",
        ".OO.............",
        "................",
        "................",
        "................",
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
        ItemType.FLINTLOCK_PISTOL -> WeaponSpriteSpec(
            rows = FLINTLOCK_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF7D522D.toInt(),
                'B' to 0xFFC79C3E.toInt(),
                'C' to 0xFFD9B24C.toInt(),
                'S' to 0xFF565B60.toInt(),
                'M' to 0xFF8C9298.toInt(),
                'H' to 0xFFC4CCD2.toInt()
            )
        )
        ItemType.REVOLVER -> WeaponSpriteSpec(
            rows = REVOLVER_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF6B4223.toInt(),
                'B' to 0xFF3E4246.toInt(),
                'I' to 0xFF8C9298.toInt(),
                'C' to 0xFF6D747A.toInt(),
                'S' to 0xFFA2A8AE.toInt(),
                'M' to 0xFFC7CED4.toInt(),
                'H' to 0xFFE8EEF2.toInt()
            )
        )
        ItemType.SHOTGUN -> WeaponSpriteSpec(
            rows = SHOTGUN_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF7D4B28.toInt(),
                'B' to 0xFF4F2E18.toInt(),
                'C' to 0xFF9E6438.toInt(),
                'I' to 0xFF3A3E42.toInt(),
                'S' to 0xFF72787E.toInt(),
                'M' to 0xFF9BA2A8.toInt(),
                'H' to 0xFFD0D8DE.toInt()
            )
        )
        ItemType.SMG -> WeaponSpriteSpec(
            rows = SMG_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF282C30.toInt(),
                'I' to 0xFF474C52.toInt(),
                'C' to 0xFF363A3E.toInt(),
                'S' to 0xFF626970.toInt(),
                'M' to 0xFF8C949C.toInt(),
                'H' to 0xFF45E8DC.toInt(),
                'E' to 0xFF9FFDF7.toInt()
            )
        )
        ItemType.ASSAULT_RIFLE -> WeaponSpriteSpec(
            rows = ASSAULT_RIFLE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF383E42.toInt(),
                'B' to 0xFF24282B.toInt(),
                'I' to 0xFF4F565C.toInt(),
                'C' to 0xFF697278.toInt(),
                'G' to 0xFFC49438.toInt(),
                'S' to 0xFF7C848C.toInt(),
                'M' to 0xFFACB4BC.toInt()
            )
        )
        ItemType.SNIPER_RIFLE -> WeaponSpriteSpec(
            rows = SNIPER_RIFLE_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF475744.toInt(),
                'B' to 0xFF2B3529.toInt(),
                'I' to 0xFF33383C.toInt(),
                'C' to 0xFF556652.toInt(),
                'S' to 0xFF7A8288.toInt(),
                'M' to 0xFFA2AAB0.toInt(),
                'H' to 0xFF56E8E2.toInt(),
                'E' to 0xFF96F9F5.toInt()
            )
        )
        ItemType.LMG -> WeaponSpriteSpec(
            rows = LMG_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF3E453C.toInt(),
                'B' to 0xFF282C2A.toInt(),
                'I' to 0xFF4D544A.toInt(),
                'C' to 0xFF425438.toInt(),
                'G' to 0xFFE3B644.toInt(),
                'S' to 0xFF737B7E.toInt(),
                'M' to 0xFFA0A8AC.toInt()
            )
        )
        ItemType.GRENADE_LAUNCHER -> WeaponSpriteSpec(
            rows = GRENADE_LAUNCHER_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF6B4828.toInt(),
                'B' to 0xFF442E19.toInt(),
                'I' to 0xFF4B5248.toInt(),
                'C' to 0xFF5D6658.toInt(),
                'S' to 0xFF7E868A.toInt(),
                'M' to 0xFFAAB2B6.toInt(),
                'H' to 0xFFE87828.toInt()
            )
        )
        ItemType.ROCKET_LAUNCHER -> WeaponSpriteSpec(
            rows = ROCKET_LAUNCHER_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF332E2A.toInt(),
                'I' to 0xFF2E3336.toInt(),
                'C' to 0xFF485E40.toInt(),
                'S' to 0xFF637A58.toInt(),
                'E' to 0xFFF2762E.toInt()
            )
        )
        ItemType.FLAMETHROWER -> WeaponSpriteSpec(
            rows = FLAMETHROWER_ROWS,
            palette = mapOf(
                'O' to O,
                'W' to 0xFF2C2624.toInt(),
                'I' to 0xFF4A4240.toInt(),
                'R' to 0xFFD94A28.toInt(),
                'S' to 0xFF7D7876.toInt(),
                'E' to 0xFFFF9A2E.toInt()
            )
        )
        ItemType.PLASMA_RIFLE -> WeaponSpriteSpec(
            rows = PLASMA_RIFLE_ROWS,
            palette = mapOf(
                'O' to 0xFF101820.toInt(),
                'W' to 0xFF2B3540.toInt(),
                'B' to 0xFF1F2730.toInt(),
                'I' to 0xFF475766.toInt(),
                'S' to 0xFF687A8A.toInt(),
                'G' to 0xFFF5A931.toInt(),
                'M' to 0xFF9FB4C7.toInt(),
                'E' to 0xFF3BEBF2.toInt()
            )
        )
        ItemType.LASER_RAYGUN -> WeaponSpriteSpec(
            rows = LASER_RAYGUN_ROWS,
            palette = mapOf(
                'O' to 0xFF150C24.toInt(),
                'W' to 0xFF332247.toInt(),
                'P' to 0xFFB94FE8.toInt(),
                'I' to 0xFF493266.toInt(),
                'C' to 0xFF6A4894.toInt(),
                'S' to 0xFF9C72D4.toInt(),
                'E' to 0xFF56E8E2.toInt(),
                'H' to 0xFFE378FF.toInt()
            )
        )
        else -> WeaponSpriteSpec(emptyList(), emptyMap())
    }
}
