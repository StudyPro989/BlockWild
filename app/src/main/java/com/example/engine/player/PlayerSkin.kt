package com.example.engine.player

enum class HeadgearStyle {
    HAIR_CAP,
    VISOR_HELM,
    HOOD,
    BANDANA,
    FUR_HOOD,
    WORK_CAP
}

enum class BackAccessory {
    TRAVEL_PACK,
    CAPE,
    QUIVER
}

enum class PlayerSkin(
    val id: String,
    val displayName: String,
    val tagline: String,
    val skinColor: Long,
    val hairOrHelmColor: Long,
    val eyeColor: Long,
    val tunicColor: Long,
    val tunicAccentColor: Long,
    val sleeveColor: Long,
    val trouserColor: Long,
    val bootColor: Long,
    val backAccessoryColor: Long,
    val headgearStyle: HeadgearStyle,
    val backAccessory: BackAccessory
) {
    RANGER(
        id = "ranger",
        displayName = "Frontier Ranger",
        tagline = "Mosscloak scout with saddle-leather trail pack",
        skinColor = 0xFFD5A982L,
        hairOrHelmColor = 0xFF4B3726L,
        eyeColor = 0xFF1E2D22L,
        tunicColor = 0xFF4A7E54L,
        tunicAccentColor = 0xFFD99B38L,
        sleeveColor = 0xFF3D6A46L,
        trouserColor = 0xFF4C3C2EL,
        bootColor = 0xFF2B2118L,
        backAccessoryColor = 0xFF8C6239L,
        headgearStyle = HeadgearStyle.HAIR_CAP,
        backAccessory = BackAccessory.TRAVEL_PACK
    ),
    FORGEKNIGHT(
        id = "forgeknight",
        displayName = "Ashen Forgeknight",
        tagline = "Tempered ironstone plate with cinder-lit visor",
        skinColor = 0xFFC79B78L,
        hairOrHelmColor = 0xFF6B7175L,
        eyeColor = 0xFFF06A28L,
        tunicColor = 0xFF555B61L,
        tunicAccentColor = 0xFFE36E2DL,
        sleeveColor = 0xFF42474CL,
        trouserColor = 0xFF33363AL,
        bootColor = 0xFF202224L,
        backAccessoryColor = 0xFF9C3D28L,
        headgearStyle = HeadgearStyle.VISOR_HELM,
        backAccessory = BackAccessory.CAPE
    ),
    VOID_WANDERER(
        id = "void_wanderer",
        displayName = "Void Wanderer",
        tagline = "Starlit obsidian cowl with glowing astral gaze",
        skinColor = 0xFFAFA2BEL,
        hairOrHelmColor = 0xFF261E38L,
        eyeColor = 0xFFC85CFFL,
        tunicColor = 0xFF34274DL,
        tunicAccentColor = 0xFFB85CE6L,
        sleeveColor = 0xFF281E3CL,
        trouserColor = 0xFF1C1629L,
        bootColor = 0xFF130F1CL,
        backAccessoryColor = 0xFF563480L,
        headgearStyle = HeadgearStyle.HOOD,
        backAccessory = BackAccessory.CAPE
    ),
    TIDE_NAVIGATOR(
        id = "tide_navigator",
        displayName = "Tide Navigator",
        tagline = "Reef-teal seafarer coat with pearl-brass trim",
        skinColor = 0xFFC89872L,
        hairOrHelmColor = 0xFF265C63L,
        eyeColor = 0xFF5FE6DCL,
        tunicColor = 0xFF2B7A82L,
        tunicAccentColor = 0xFFE88F82L,
        sleeveColor = 0xFF23636BL,
        trouserColor = 0xFF243B47L,
        bootColor = 0xFF192830L,
        backAccessoryColor = 0xFFD9B26FL,
        headgearStyle = HeadgearStyle.BANDANA,
        backAccessory = BackAccessory.TRAVEL_PACK
    ),
    TIMBER_MASON(
        id = "timber_mason",
        displayName = "Timber Mason",
        tagline = "Redwood flannel, brass buckle & archer quiver",
        skinColor = 0xFFDFB591L,
        hairOrHelmColor = 0xFF7D4927L,
        eyeColor = 0xFF3A2D21L,
        tunicColor = 0xFFA84A39L,
        tunicAccentColor = 0xFFD4A359L,
        sleeveColor = 0xFF8F3D2EL,
        trouserColor = 0xFF394E66L,
        bootColor = 0xFF332419L,
        backAccessoryColor = 0xFF6E4B2BL,
        headgearStyle = HeadgearStyle.WORK_CAP,
        backAccessory = BackAccessory.QUIVER
    ),
    FROST_SCOUT(
        id = "frost_scout",
        displayName = "Frost Scout",
        tagline = "Alpine fur-lined parka & glacier sapphire cloak",
        skinColor = 0xFFE6C2A8L,
        hairOrHelmColor = 0xFFDCE6EBL,
        eyeColor = 0xFF3D9ACCL,
        tunicColor = 0xFF427A9EL,
        tunicAccentColor = 0xFFE6EEF2L,
        sleeveColor = 0xFF356482L,
        trouserColor = 0xFF2D4352L,
        bootColor = 0xFF242B30L,
        backAccessoryColor = 0xFF2B516BL,
        headgearStyle = HeadgearStyle.FUR_HOOD,
        backAccessory = BackAccessory.CAPE
    );

    fun rgb(argb: Long): Triple<Float, Float, Float> {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        return Triple(r, g, b)
    }

    companion object {
        fun fromId(id: String?): PlayerSkin =
            entries.firstOrNull { it.id == id } ?: RANGER
    }
}
