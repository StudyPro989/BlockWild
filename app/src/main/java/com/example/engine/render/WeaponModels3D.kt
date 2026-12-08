package com.example.engine.render

import com.example.engine.block.ItemKind
import com.example.engine.block.ItemType

/**
 * A single oriented box primitive in weapon-local coordinates.
 * Origin `(0, 0, 0)` is the player's grip center; `+Y` points toward the weapon tip,
 * `+X/-X` spans blade/head width, and `+Z/-Z` spans thickness.
 */
data class VoxelBoxPart(
    val ox: Float,
    val oy: Float,
    val oz: Float,
    val sx: Float,
    val sy: Float,
    val sz: Float,
    val argb: Long,
    val rx: Float = 0f,
    val ry: Float = 0f,
    val rz: Float = 0f,
    val shade: Float = 1f,
    val emissive: Boolean = false
)

object WeaponModels3D {

    private val modelCache: Map<ItemType, List<VoxelBoxPart>> = ItemType.entries
        .filter { it.kind == ItemKind.WEAPON || it.kind == ItemKind.TOOL }
        .associateWith { buildModel(it) }

    fun partsFor(item: ItemType): List<VoxelBoxPart> = modelCache[item] ?: emptyList()

    private fun buildModel(item: ItemType): List<VoxelBoxPart> = when (item) {
        ItemType.STONE_BLADE -> flintSpear()
        ItemType.GILDED_BLADE -> gildedGlaive()
        ItemType.VOID_BLADE -> voidEdge()
        ItemType.TIDE_TRIDENT -> tideTrident()
        ItemType.VOIDWING_EDGE -> voidwingBlade()
        ItemType.TITAN_HAMMER -> titanPickmaul()
        ItemType.ELDER_GREATAXE -> elderwoodGreataxe()
        ItemType.WOOD_AXE -> axeModel(
            headColor = 0xFF9C7649L,
            edgeColor = 0xFFBC925EL,
            backColor = 0xFF755532L,
            shaftColor = 0xFF6B4B2BL
        )
        ItemType.STONE_AXE -> axeModel(
            headColor = 0xFF6F7571L,
            edgeColor = 0xFFA2A8A4L,
            backColor = 0xFF525754L,
            shaftColor = 0xFF6B4B2BL
        )
        ItemType.WOOD_PICKAXE -> pickaxeModel(
            headColor = 0xFF9C7649L,
            tipColor = 0xFFB88F5DL,
            collarColor = 0xFF5B3F24L,
            shaftColor = 0xFF7A5634L
        )
        ItemType.STONE_PICKAXE -> pickaxeModel(
            headColor = 0xFF787E7AL,
            tipColor = 0xFFA6ACA8L,
            collarColor = 0xFF4F5450L,
            shaftColor = 0xFF745231L
        )
        ItemType.COPPER_PICKAXE -> pickaxeModel(
            headColor = 0xFFC77346L,
            tipColor = 0xFFEB9C6EL,
            collarColor = 0xFF8C4928L,
            shaftColor = 0xFF6E4C2CL
        )
        ItemType.IRONSTONE_PICKAXE -> pickaxeModel(
            headColor = 0xFFC2B7ACL,
            tipColor = 0xFFEAE2D8L,
            collarColor = 0xFF7E746AL,
            shaftColor = 0xFF634427L
        )
        ItemType.CINDER_PICKAXE -> pickaxeModel(
            headColor = 0xFF3E3538L,
            tipColor = 0xFFF2762EL,
            collarColor = 0xFFE85A1EL,
            shaftColor = 0xFF3A2B28L,
            emissiveTips = true
        )
        ItemType.FLINTLOCK_PISTOL -> flintlockPistolModel()
        ItemType.REVOLVER -> revolverModel()
        ItemType.SHOTGUN -> shotgunModel()
        ItemType.SMG -> smgModel()
        ItemType.ASSAULT_RIFLE -> assaultRifleModel()
        ItemType.SNIPER_RIFLE -> sniperRifleModel()
        ItemType.LMG -> lmgModel()
        ItemType.GRENADE_LAUNCHER -> grenadeLauncherModel()
        ItemType.ROCKET_LAUNCHER -> rocketLauncherModel()
        ItemType.FLAMETHROWER -> flamethrowerModel()
        ItemType.PLASMA_RIFLE -> plasmaRifleModel()
        ItemType.LASER_RAYGUN -> laserRaygunModel()
        else -> emptyList()
    }

    private fun flintSpear(): List<VoxelBoxPart> = listOf(
        // Bronze butt cap & leather grip
        VoxelBoxPart(0f, -0.22f, 0f, 0.058f, 0.05f, 0.058f, 0xFF5A4E44L),
        VoxelBoxPart(0f, -0.02f, 0f, 0.044f, 0.36f, 0.044f, 0xFF8C6239L),
        VoxelBoxPart(0f, 0.0f, 0f, 0.054f, 0.11f, 0.054f, 0xFF4D331DL),
        // Iron collar lashing
        VoxelBoxPart(0f, 0.19f, 0f, 0.068f, 0.055f, 0.068f, 0xFF6A706CL),
        // Knapped flint spearhead base, mid-blade, beveled edge, and keen tip
        VoxelBoxPart(0f, 0.27f, 0f, 0.115f, 0.11f, 0.048f, 0xFF787E78L),
        VoxelBoxPart(0f, 0.37f, 0f, 0.088f, 0.12f, 0.040f, 0xFF939993L),
        VoxelBoxPart(0f, 0.46f, 0f, 0.050f, 0.09f, 0.030f, 0xFFB8BEB8L),
        VoxelBoxPart(0f, 0.52f, 0f, 0.026f, 0.05f, 0.022f, 0xFFDCE2DCL)
    )

    private fun gildedGlaive(): List<VoxelBoxPart> = listOf(
        // Gold pommel & mahogany shaft
        VoxelBoxPart(0f, -0.20f, 0f, 0.072f, 0.055f, 0.072f, 0xFFD4A338L),
        VoxelBoxPart(0f, -0.01f, 0f, 0.046f, 0.34f, 0.046f, 0xFF5C2E1EL),
        // Ornate collar & crimson silk tassel
        VoxelBoxPart(0f, 0.17f, 0f, 0.095f, 0.050f, 0.075f, 0xFFE8BF54L),
        VoxelBoxPart(0.055f, 0.11f, 0f, 0.032f, 0.11f, 0.032f, 0xFFC43238L, rz = 16f),
        // Sweeping curved glaive blade (spine + golden cutting edge + hooked tip)
        VoxelBoxPart(-0.015f, 0.27f, 0f, 0.075f, 0.15f, 0.038f, 0xFFC7952CL, rz = -4f),
        VoxelBoxPart(-0.035f, 0.39f, 0f, 0.092f, 0.14f, 0.034f, 0xFFE8C04CL, rz = -10f),
        VoxelBoxPart(-0.070f, 0.49f, 0f, 0.068f, 0.10f, 0.028f, 0xFFFFDE72L, rz = -22f),
        // Bronze back-ridge
        VoxelBoxPart(0.022f, 0.32f, 0f, 0.028f, 0.22f, 0.042f, 0xFF9C6D1EL, rz = -6f)
    )

    private fun voidEdge(): List<VoxelBoxPart> = listOf(
        // Obsidian pommel & leather grip
        VoxelBoxPart(0f, -0.17f, 0f, 0.080f, 0.055f, 0.068f, 0xFF281B38L),
        VoxelBoxPart(0f, -0.05f, 0f, 0.048f, 0.19f, 0.048f, 0xFF3E294FL),
        // Horned obsidian crossguard (center + angled wing horns)
        VoxelBoxPart(0f, 0.06f, 0f, 0.22f, 0.048f, 0.072f, 0xFF2E1E40L),
        VoxelBoxPart(-0.11f, 0.095f, 0f, 0.048f, 0.065f, 0.055f, 0xFF8C3CD4L, rz = 22f, emissive = true),
        VoxelBoxPart(0.11f, 0.095f, 0f, 0.048f, 0.065f, 0.055f, 0xFF8C3CD4L, rz = -22f, emissive = true),
        // Jagged obsidian & glowing rune blade
        VoxelBoxPart(0f, 0.22f, 0f, 0.095f, 0.24f, 0.038f, 0xFF422763L),
        VoxelBoxPart(0f, 0.25f, 0f, 0.034f, 0.28f, 0.048f, 0xFFD96EFFL, emissive = true),
        VoxelBoxPart(0f, 0.39f, 0f, 0.074f, 0.14f, 0.032f, 0xFFA64CE8L),
        VoxelBoxPart(0f, 0.49f, 0f, 0.038f, 0.09f, 0.026f, 0xFFE9A8FFL, emissive = true)
    )

    private fun tideTrident(): List<VoxelBoxPart> = listOf(
        // Coral-gold butt spike & seafoam shaft
        VoxelBoxPart(0f, -0.22f, 0f, 0.052f, 0.06f, 0.052f, 0xFFD9AE48L),
        VoxelBoxPart(0f, -0.01f, 0f, 0.045f, 0.38f, 0.045f, 0xFF256E78L),
        // Golden fork crown + glowing Tide Pearl
        VoxelBoxPart(0f, 0.20f, 0f, 0.25f, 0.052f, 0.062f, 0xFFE3B94CL),
        VoxelBoxPart(0f, 0.20f, 0f, 0.078f, 0.078f, 0.078f, 0xFF7CF5EEL, emissive = true),
        // Tall central spear tine
        VoxelBoxPart(0f, 0.37f, 0f, 0.044f, 0.28f, 0.038f, 0xFF45E8DCL),
        VoxelBoxPart(0f, 0.53f, 0f, 0.024f, 0.07f, 0.026f, 0xFFB8FFF9L, emissive = true),
        // Left & right angled barbed prongs
        VoxelBoxPart(-0.105f, 0.31f, 0f, 0.036f, 0.19f, 0.034f, 0xFF35C7BDL, rz = 6f),
        VoxelBoxPart(-0.125f, 0.42f, 0f, 0.024f, 0.07f, 0.026f, 0xFF9AFDF6L, rz = 12f, emissive = true),
        VoxelBoxPart(0.105f, 0.31f, 0f, 0.036f, 0.19f, 0.034f, 0xFF35C7BDL, rz = -6f),
        VoxelBoxPart(0.125f, 0.42f, 0f, 0.024f, 0.07f, 0.026f, 0xFF9AFDF6L, rz = -12f, emissive = true)
    )

    private fun voidwingBlade(): List<VoxelBoxPart> = listOf(
        // Glowing Void Crown pommel & astral grip
        VoxelBoxPart(0f, -0.18f, 0f, 0.088f, 0.068f, 0.072f, 0xFFE68AFFL, emissive = true),
        VoxelBoxPart(0f, -0.05f, 0f, 0.052f, 0.21f, 0.052f, 0xFF28193BL),
        // Sweeping dragon-wing crossguard (center crest + inner/outer wings)
        VoxelBoxPart(0f, 0.07f, 0f, 0.14f, 0.064f, 0.082f, 0xFF3E225CL),
        VoxelBoxPart(-0.11f, 0.10f, 0f, 0.12f, 0.048f, 0.056f, 0xFF6B329EL, rz = 18f),
        VoxelBoxPart(-0.18f, 0.14f, 0f, 0.07f, 0.052f, 0.042f, 0xFFD972FFL, rz = 30f, emissive = true),
        VoxelBoxPart(0.11f, 0.10f, 0f, 0.12f, 0.048f, 0.056f, 0xFF6B329EL, rz = -18f),
        VoxelBoxPart(0.18f, 0.14f, 0f, 0.07f, 0.052f, 0.042f, 0xFFD972FFL, rz = -30f, emissive = true),
        // Broad obsidian greatsword blade + radiant magenta core + stepped fuller wings + tip
        VoxelBoxPart(0f, 0.25f, 0f, 0.115f, 0.28f, 0.040f, 0xFF2E1A47L),
        VoxelBoxPart(0f, 0.27f, 0f, 0.042f, 0.34f, 0.052f, 0xFFEE7BFFL, emissive = true),
        VoxelBoxPart(-0.072f, 0.22f, 0f, 0.036f, 0.12f, 0.030f, 0xFFB554EBL, rz = 8f),
        VoxelBoxPart(0.072f, 0.22f, 0f, 0.036f, 0.12f, 0.030f, 0xFFB554EBL, rz = -8f),
        VoxelBoxPart(0f, 0.45f, 0f, 0.078f, 0.14f, 0.032f, 0xFF8C42C9L),
        VoxelBoxPart(0f, 0.55f, 0f, 0.040f, 0.09f, 0.024f, 0xFFF7BEFFL, emissive = true)
    )

    private fun titanPickmaul(): List<VoxelBoxPart> = listOf(
        // Heavy iron pommel, dark basalt shaft, crimson grip wrap
        VoxelBoxPart(0f, -0.20f, 0f, 0.076f, 0.055f, 0.076f, 0xFF474142L),
        VoxelBoxPart(0f, 0.02f, 0f, 0.054f, 0.40f, 0.054f, 0xFF332D30L),
        VoxelBoxPart(0f, -0.02f, 0f, 0.064f, 0.13f, 0.064f, 0xFF8F2B1EL),
        // Central molten core block
        VoxelBoxPart(0f, 0.25f, 0f, 0.14f, 0.14f, 0.14f, 0xFF4B4446L),
        VoxelBoxPart(0f, 0.25f, 0f, 0.09f, 0.09f, 0.155f, 0xFFFF7A26L, emissive = true),
        // Massive anvil hammer face on -X side
        VoxelBoxPart(-0.12f, 0.25f, 0f, 0.11f, 0.17f, 0.15f, 0xFF5E5557L),
        VoxelBoxPart(-0.18f, 0.25f, 0f, 0.035f, 0.19f, 0.16f, 0xFF998C88L),
        // Curved volcanic pick spike on +X side
        VoxelBoxPart(0.11f, 0.25f, 0f, 0.11f, 0.085f, 0.070f, 0xFF52494BL, rz = -8f),
        VoxelBoxPart(0.19f, 0.22f, 0f, 0.09f, 0.046f, 0.044f, 0xFFF2762EL, rz = -20f, emissive = true)
    )

    private fun elderwoodGreataxe(): List<VoxelBoxPart> = listOf(
        // Gnarled oak haft + root pommel + emerald heart gem socket
        VoxelBoxPart(0f, -0.20f, 0f, 0.070f, 0.055f, 0.070f, 0xFF3F2B19L),
        VoxelBoxPart(0f, 0.03f, 0f, 0.052f, 0.42f, 0.052f, 0xFF5B3E24L),
        VoxelBoxPart(0f, 0.25f, 0f, 0.105f, 0.115f, 0.085f, 0xFF42301EL),
        VoxelBoxPart(0f, 0.25f, 0f, 0.068f, 0.068f, 0.098f, 0xFF7EC845L, emissive = true),
        // Twin crescent blades (-X primary edge + +X counterbalance crescent)
        VoxelBoxPart(-0.09f, 0.26f, 0f, 0.11f, 0.19f, 0.042f, 0xFF3B662BL),
        VoxelBoxPart(-0.15f, 0.26f, 0f, 0.042f, 0.25f, 0.032f, 0xFF96E35BL, emissive = true),
        VoxelBoxPart(0.085f, 0.26f, 0f, 0.09f, 0.16f, 0.042f, 0xFF3B662BL),
        VoxelBoxPart(0.135f, 0.26f, 0f, 0.035f, 0.21f, 0.032f, 0xFF7EC845L),
        // Leaf-tip top spike
        VoxelBoxPart(0f, 0.34f, 0f, 0.045f, 0.085f, 0.040f, 0xFF528C38L)
    )

    private fun axeModel(
        headColor: Long,
        edgeColor: Long,
        backColor: Long,
        shaftColor: Long
    ): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.18f, 0f, 0.062f, 0.045f, 0.062f, 0xFF4A331CL),
        VoxelBoxPart(0f, 0.02f, 0f, 0.048f, 0.38f, 0.048f, shaftColor),
        VoxelBoxPart(0.015f, 0.22f, 0f, 0.095f, 0.085f, 0.072f, backColor),
        VoxelBoxPart(-0.065f, 0.22f, 0f, 0.095f, 0.145f, 0.044f, headColor),
        VoxelBoxPart(-0.12f, 0.22f, 0f, 0.034f, 0.175f, 0.032f, edgeColor),
        VoxelBoxPart(-0.075f, 0.30f, 0f, 0.075f, 0.045f, 0.038f, headColor)
    )

    private fun pickaxeModel(
        headColor: Long,
        tipColor: Long,
        collarColor: Long,
        shaftColor: Long,
        emissiveTips: Boolean = false
    ): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.18f, 0f, 0.060f, 0.045f, 0.060f, 0xFF47301AL),
        VoxelBoxPart(0f, 0.02f, 0f, 0.046f, 0.38f, 0.046f, shaftColor),
        // Socket collar & crown
        VoxelBoxPart(0f, 0.22f, 0f, 0.086f, 0.078f, 0.076f, collarColor),
        VoxelBoxPart(0f, 0.24f, 0f, 0.14f, 0.060f, 0.058f, headColor),
        // Left arched pick arm + tip
        VoxelBoxPart(-0.11f, 0.21f, 0f, 0.11f, 0.052f, 0.048f, headColor, rz = 16f),
        VoxelBoxPart(-0.19f, 0.16f, 0f, 0.075f, 0.038f, 0.036f, tipColor, rz = 30f, emissive = emissiveTips),
        // Right arched pick arm + tip
        VoxelBoxPart(0.11f, 0.21f, 0f, 0.11f, 0.052f, 0.048f, headColor, rz = -16f),
        VoxelBoxPart(0.19f, 0.16f, 0f, 0.075f, 0.038f, 0.036f, tipColor, rz = -30f, emissive = emissiveTips)
    )

    // Firearm local axes: +Y = barrel forward toward muzzle, +Z = top (sights/scope), -Z = bottom (grip/mag)
    private fun flintlockPistolModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.04f, -0.09f, 0.046f, 0.072f, 0.17f, 0xFF7D522DL, rx = 18f), // Curved wood grip
        VoxelBoxPart(0f, -0.06f, -0.17f, 0.054f, 0.052f, 0.042f, 0xFFC79C3EL),           // Brass pommel
        VoxelBoxPart(0f, 0.09f, 0.02f, 0.052f, 0.24f, 0.056f, 0xFF8C5F36L),              // Wooden stock body
        VoxelBoxPart(0f, 0.18f, 0.055f, 0.042f, 0.30f, 0.042f, 0xFF6B7075L),             // Steel barrel
        VoxelBoxPart(0.032f, 0.06f, 0.062f, 0.020f, 0.055f, 0.046f, 0xFFD9B24CL),        // Brass flintlock hammer
        VoxelBoxPart(0f, 0.31f, 0.062f, 0.052f, 0.040f, 0.052f, 0xFFC79C3EL)             // Flared muzzle collar
    )

    private fun revolverModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.03f, -0.09f, 0.046f, 0.070f, 0.16f, 0xFF6B4223L, rx = 16f), // Hardwood grip
        VoxelBoxPart(0f, 0.03f, -0.03f, 0.024f, 0.058f, 0.042f, 0xFF3E4246L),            // Trigger guard
        VoxelBoxPart(0f, 0.09f, 0.025f, 0.052f, 0.19f, 0.058f, 0xFFA2A8AEL),             // Steel frame
        VoxelBoxPart(0f, 0.095f, 0.040f, 0.088f, 0.095f, 0.088f, 0xFF6D747AL),           // 6-shot revolving cylinder
        VoxelBoxPart(0f, 0.25f, 0.055f, 0.042f, 0.24f, 0.048f, 0xFFB8BFC4L),             // Heavy ribbed barrel
        VoxelBoxPart(0f, 0.35f, 0.088f, 0.018f, 0.032f, 0.022f, 0xFFD9B24CL)             // Gold front sight blade
    )

    private fun shotgunModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.15f, -0.03f, 0.052f, 0.22f, 0.095f, 0xFF7D4B28L, rx = 8f),  // Wooden buttstock
        VoxelBoxPart(0f, 0.02f, -0.01f, 0.058f, 0.18f, 0.078f, 0xFF3A3E42L),             // Steel receiver
        VoxelBoxPart(-0.022f, 0.26f, 0.045f, 0.034f, 0.38f, 0.034f, 0xFF8C949AL),        // Left barrel
        VoxelBoxPart(0.022f, 0.26f, 0.045f, 0.034f, 0.38f, 0.034f, 0xFF8C949AL),         // Right barrel
        VoxelBoxPart(0f, 0.22f, 0.006f, 0.064f, 0.16f, 0.046f, 0xFF9E6438L),             // Ribbed wood pump foregrip
        VoxelBoxPart(0f, 0.43f, 0.072f, 0.018f, 0.026f, 0.018f, 0xFFE3B644L)             // Brass bead sight
    )

    private fun smgModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.11f, 0.02f, 0.036f, 0.14f, 0.032f, 0xFF474C52L),             // Compact folding wire stock
        VoxelBoxPart(0f, -0.01f, -0.08f, 0.046f, 0.068f, 0.14f, 0xFF282C30L, rx = 12f),  // Pistol grip
        VoxelBoxPart(0f, 0.11f, 0.025f, 0.062f, 0.24f, 0.074f, 0xFF4F565CL),             // Compact stamped upper
        VoxelBoxPart(0f, 0.15f, -0.10f, 0.040f, 0.052f, 0.18f, 0xFF2E3236L, rx = -8f),   // Extended stick magazine
        VoxelBoxPart(0f, 0.28f, 0.032f, 0.036f, 0.16f, 0.036f, 0xFF848B92L),             // Perforated shroud & muzzle
        VoxelBoxPart(0f, 0.12f, 0.076f, 0.036f, 0.07f, 0.034f, 0xFF45E8DCL, emissive = true) // Reflex holo reticle
    )

    private fun assaultRifleModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.15f, -0.01f, 0.052f, 0.21f, 0.090f, 0xFF42484CL),            // Tactical carbine stock
        VoxelBoxPart(0f, 0.00f, -0.075f, 0.046f, 0.065f, 0.13f, 0xFF2C3034L, rx = 14f),  // Ergonomic grip
        VoxelBoxPart(0f, 0.13f, 0.025f, 0.064f, 0.30f, 0.078f, 0xFF565E64L),             // Picatinny upper receiver
        VoxelBoxPart(0f, 0.16f, -0.085f, 0.044f, 0.072f, 0.15f, 0xFF9C7A34L, rx = -14f), // Curved brass-accented mag
        VoxelBoxPart(0f, 0.34f, 0.034f, 0.036f, 0.22f, 0.036f, 0xFF8C9298L),             // Carbine barrel + flash hider
        VoxelBoxPart(0f, 0.13f, 0.080f, 0.042f, 0.11f, 0.038f, 0xFFC77346L)              // Top rail sight mount
    )

    private fun sniperRifleModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.17f, -0.015f, 0.054f, 0.24f, 0.095f, 0xFF475744L),           // Olive marksman buttstock
        VoxelBoxPart(0f, 0.02f, -0.07f, 0.044f, 0.062f, 0.12f, 0xFF2B302AL, rx = 12f),   // Bolt-action grip
        VoxelBoxPart(0f, 0.16f, 0.020f, 0.060f, 0.32f, 0.072f, 0xFF556652L),             // Chassis receiver
        VoxelBoxPart(0f, 0.44f, 0.032f, 0.034f, 0.34f, 0.034f, 0xFF8A9196L),             // Long precision barrel
        VoxelBoxPart(0f, 0.16f, 0.088f, 0.044f, 0.22f, 0.044f, 0xFF23272AL),             // Long magnified scope tube
        VoxelBoxPart(0f, 0.27f, 0.088f, 0.050f, 0.020f, 0.050f, 0xFF56E8E2L, emissive = true), // Glowing scope objective lens
        VoxelBoxPart(0f, 0.36f, -0.045f, 0.095f, 0.030f, 0.075f, 0xFF363A3EL)            // Folded front bipod legs
    )

    private fun lmgModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.14f, -0.01f, 0.058f, 0.20f, 0.10f, 0xFF3E453CL),             // Heavy reinforced stock
        VoxelBoxPart(0f, 0.01f, -0.07f, 0.048f, 0.065f, 0.12f, 0xFF282C2AL),             // Saw grip
        VoxelBoxPart(0f, 0.16f, 0.025f, 0.082f, 0.32f, 0.088f, 0xFF586155L),             // Wide feed-tray receiver
        VoxelBoxPart(0f, 0.16f, -0.080f, 0.13f, 0.13f, 0.11f, 0xFF425438L),              // Olive box ammo drum
        VoxelBoxPart(0.065f, 0.15f, 0.015f, 0.030f, 0.08f, 0.055f, 0xFFE3B644L),         // Brass ammo belt link
        VoxelBoxPart(0f, 0.40f, 0.034f, 0.048f, 0.28f, 0.048f, 0xFF7D8488L),             // Fluted cooling barrel
        VoxelBoxPart(0f, 0.16f, 0.092f, 0.042f, 0.14f, 0.032f, 0xFF343836L)              // Top carry handle
    )

    private fun grenadeLauncherModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.14f, -0.015f, 0.052f, 0.19f, 0.088f, 0xFF6B4828L),           // Reinforced wood buttstock
        VoxelBoxPart(0f, 0.01f, -0.075f, 0.046f, 0.065f, 0.13f, 0xFF303436L, rx = 12f),  // Grip
        VoxelBoxPart(0f, 0.12f, 0.035f, 0.125f, 0.16f, 0.125f, 0xFF586254L),             // Rotary 6-shell drum cylinder
        VoxelBoxPart(0f, 0.28f, 0.045f, 0.074f, 0.22f, 0.074f, 0xFF7D8488L),             // Wide 40mm bore barrel
        VoxelBoxPart(0f, 0.24f, -0.035f, 0.048f, 0.068f, 0.078f, 0xFF282B2EL),           // Forward vertical grip
        VoxelBoxPart(0f, 0.36f, 0.092f, 0.038f, 0.035f, 0.038f, 0xFFE87828L, emissive = true) // Orange rangefinder sight
    )

    private fun rocketLauncherModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, 0.06f, -0.075f, 0.048f, 0.065f, 0.12f, 0xFF332E2AL),            // Trigger grip
        VoxelBoxPart(0f, 0.22f, -0.070f, 0.046f, 0.060f, 0.10f, 0xFF332E2AL),            // Foregrip
        VoxelBoxPart(0f, 0.12f, 0.040f, 0.115f, 0.54f, 0.115f, 0xFF485E40L),             // Main olive launch tube
        VoxelBoxPart(0f, -0.17f, 0.040f, 0.135f, 0.070f, 0.135f, 0xFF2E3336L),           // Rear blast cone
        VoxelBoxPart(0f, 0.41f, 0.040f, 0.120f, 0.11f, 0.120f, 0xFFBF4428L),             // Warhead collar
        VoxelBoxPart(0f, 0.49f, 0.040f, 0.076f, 0.085f, 0.076f, 0xFFF2762EL, emissive = true) // Exposed rocket nose cone
    )

    private fun flamethrowerModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.02f, -0.075f, 0.048f, 0.070f, 0.12f, 0xFF2C2624L),           // Insulated grip
        VoxelBoxPart(0f, 0.12f, 0.025f, 0.078f, 0.26f, 0.082f, 0xFF4A4240L),             // Steel manifold body
        VoxelBoxPart(-0.065f, 0.10f, -0.02f, 0.066f, 0.18f, 0.066f, 0xFFD94A28L),        // Left pressurized fuel canister
        VoxelBoxPart(0.065f, 0.10f, -0.02f, 0.066f, 0.18f, 0.066f, 0xFFD94A28L),         // Right pressurized fuel canister
        VoxelBoxPart(0f, 0.34f, 0.032f, 0.046f, 0.24f, 0.046f, 0xFF7D7876L),             // Long flame nozzle pipe
        VoxelBoxPart(0f, 0.47f, 0.055f, 0.036f, 0.055f, 0.036f, 0xFFFF922EL, emissive = true) // Glowing pilot igniter flame
    )

    private fun plasmaRifleModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.14f, -0.01f, 0.052f, 0.20f, 0.088f, 0xFF2B3540L),            // Alloy thumbhole stock
        VoxelBoxPart(0f, 0.01f, -0.075f, 0.046f, 0.065f, 0.12f, 0xFF1F2730L, rx = 12f),  // Grip
        VoxelBoxPart(0f, 0.16f, 0.028f, 0.072f, 0.32f, 0.084f, 0xFF475766L),             // Vent-slotted plasma chassis
        VoxelBoxPart(0f, 0.17f, 0.032f, 0.082f, 0.22f, 0.042f, 0xFF3BEBF2L, emissive = true), // Cyan energy core coils
        VoxelBoxPart(0f, 0.36f, 0.052f, 0.034f, 0.18f, 0.028f, 0xFF687A8AL),             // Upper accelerator rail
        VoxelBoxPart(0f, 0.36f, 0.008f, 0.034f, 0.18f, 0.028f, 0xFF687A8AL),             // Lower accelerator rail
        VoxelBoxPart(0f, 0.44f, 0.030f, 0.048f, 0.042f, 0.048f, 0xFFF5A931L, emissive = true) // Amber stabilizer emitter
    )

    private fun laserRaygunModel(): List<VoxelBoxPart> = listOf(
        VoxelBoxPart(0f, -0.03f, -0.085f, 0.048f, 0.070f, 0.15f, 0xFF332247L, rx = 16f), // Void-alloy grip
        VoxelBoxPart(0f, 0.11f, 0.025f, 0.074f, 0.26f, 0.086f, 0xFF493266L),             // Violet raygun body
        VoxelBoxPart(0f, 0.12f, 0.080f, 0.054f, 0.11f, 0.054f, 0xFFE378FFL, emissive = true), // Exposed void crystal core
        VoxelBoxPart(0f, 0.28f, 0.035f, 0.036f, 0.22f, 0.036f, 0xFF9C72D4L),             // Beam emitter barrel
        VoxelBoxPart(0f, 0.27f, 0.035f, 0.078f, 0.026f, 0.078f, 0xFF56E8E2L, emissive = true), // Focus ring 1
        VoxelBoxPart(0f, 0.34f, 0.035f, 0.068f, 0.026f, 0.068f, 0xFF56E8E2L, emissive = true), // Focus ring 2
        VoxelBoxPart(0f, 0.41f, 0.035f, 0.042f, 0.048f, 0.042f, 0xFFFFB8FFL, emissive = true)  // Dish emitter tip
    )
}
