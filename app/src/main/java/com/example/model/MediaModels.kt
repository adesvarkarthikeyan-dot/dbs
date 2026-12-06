package com.example.model

enum class MediaType(val id: String) {
    PHOTO("photo"),
    VIDEO("video");

    companion object {
        fun fromId(id: String): MediaType = entries.firstOrNull { it.id == id } ?: PHOTO
    }
}

enum class VideoColorGrade(
    val id: String,
    val displayName: String,
    val redScale: Float,
    val greenScale: Float,
    val blueScale: Float,
    val contrast: Float,
) {
    NONE("none", "Original", 1f, 1f, 1f, 0f),
    ANIME_VIBRANT("anime_vibrant", "Anime Vibrant", 1.12f, 1.06f, 1.10f, 0.18f),
    BATTLE_DRAMATIC("battle_dramatic", "Battle Dramatic", 1.18f, 0.96f, 0.88f, 0.28f),
    DIVINE_COOL("divine_cool", "Divine Blue", 0.90f, 1.06f, 1.24f, 0.22f),
    SUNSET_NAMEK("sunset_namek", "Namek Dusk", 1.20f, 1.05f, 0.82f, 0.16f),
    HIGH_CONTRAST("high_contrast", "Ultra Contrast", 1.08f, 1.08f, 1.08f, 0.36f);

    companion object {
        fun fromId(id: String?): VideoColorGrade = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class VideoTransition(
    val id: String,
    val displayName: String,
) {
    NONE("none", "None"),
    FLASH_BURST("flash_burst", "Aura Flash Burst"),
    ENERGY_WIPE("energy_wipe", "Ki Energy Wipe"),
    SPEED_ZOOM("speed_zoom", "Warp Speed Zoom");

    companion object {
        fun fromId(id: String?): VideoTransition = entries.firstOrNull { it.id == id } ?: NONE
    }
}

data class EffectPreset(
    val id: Long = 0L,
    val name: String,
    val transformationId: String,
    val auraColorHex: Int,
    val useCustomColor: Boolean,
    val energyIntensity: Float,
    val lightningIntensity: Float,
    val glowStrength: Float,
    val particleDensity: Float,
    val backgroundEffectId: String,
    val animationSpeed: Float,
)
