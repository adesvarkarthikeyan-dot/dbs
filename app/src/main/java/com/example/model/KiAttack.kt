package com.example.model

import androidx.compose.ui.graphics.Color

enum class KiAttackType(
    val id: String,
    val displayName: String,
    val shortName: String,
    val description: String,
    val primaryColor: Int,
    val secondaryColor: Int,
    val durationMs: Long,
) {
    KAMEHAMEHA(
        id = "kamehameha",
        displayName = "Kamehameha",
        shortName = "Kamehameha",
        description = "Charging twin-palm cerulean sphere erupting into a massive beam wave.",
        primaryColor = 0xFF00E5FF.toInt(),
        secondaryColor = 0xFF2979FF.toInt(),
        durationMs = 2600L,
    ),
    FINAL_FLASH(
        id = "final_flash",
        displayName = "Final Flash",
        shortName = "Final Flash",
        description = "Blinding golden flare compressing into a screen-shaking plasma cannon.",
        primaryColor = 0xFFFFEA00.toInt(),
        secondaryColor = 0xFFFF9100.toInt(),
        durationMs = 2600L,
    ),
    GALICK_GUN(
        id = "galick_gun",
        displayName = "Galick Gun",
        shortName = "Galick Gun",
        description = "Royal violet-magenta energy surge unleashing a piercing diagonal beam.",
        primaryColor = 0xFFD500F9.toInt(),
        secondaryColor = 0xFF7C4DFF.toInt(),
        durationMs = 2400L,
    ),
    SPECIAL_BEAM_CANNON(
        id = "special_beam",
        displayName = "Special Beam Cannon",
        shortName = "Makankosappo",
        description = "Piercing amber laser core wrapped in a corkscrewing golden energy spiral.",
        primaryColor = 0xFFFFD600.toInt(),
        secondaryColor = 0xFFFF5252.toInt(),
        durationMs = 2400L,
    ),
    SPIRIT_BOMB(
        id = "spirit_bomb",
        displayName = "Spirit Bomb",
        shortName = "Genki Dama",
        description = "Colossal overhead celestial orb drawing luminous motes from the sky.",
        primaryColor = 0xFF40C4FF.toInt(),
        secondaryColor = 0xFFE1F5FE.toInt(),
        durationMs = 3200L,
    ),
    BIG_BANG_ATTACK(
        id = "big_bang",
        displayName = "Big Bang Attack",
        shortName = "Big Bang",
        description = "Hyper-dense azure plasma sphere detonating in expanding shockwave rings.",
        primaryColor = 0xFF18FFFF.toInt(),
        secondaryColor = 0xFF2962FF.toInt(),
        durationMs = 2200L,
    ),
    DESTRUCTO_DISC(
        id = "destructo_disc",
        displayName = "Destructo Disc",
        shortName = "Kienzan",
        description = "Razor-thin spinning golden ki sawblade with high-speed plasma trails.",
        primaryColor = 0xFFFFD740.toInt(),
        secondaryColor = 0xFFFF6D00.toInt(),
        durationMs = 2100L,
    ),
    ENERGY_BLAST(
        id = "energy_blast",
        displayName = "Energy Blast",
        shortName = "Ki Barrage",
        description = "Rapid-fire volley of glowing golden-orange ki orbs & starburst impacts.",
        primaryColor = 0xFFFFAB00.toInt(),
        secondaryColor = 0xFFFF3D00.toInt(),
        durationMs = 2000L,
    );

    fun composePrimaryColor(): Color = Color(primaryColor)
    fun composeSecondaryColor(): Color = Color(secondaryColor)

    companion object {
        fun fromId(id: String?): KiAttackType? = entries.firstOrNull { it.id == id }
    }
}

data class ActiveKiAttack(
    val instanceId: Long,
    val type: KiAttackType,
    val startTimeMs: Long,
    val originX: Float = 0.5f,
    val originY: Float = 0.62f,
    val targetX: Float = 0.5f,
    val targetY: Float = 0.35f,
    val followHands: Boolean = false,
)
