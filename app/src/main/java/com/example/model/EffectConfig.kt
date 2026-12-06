package com.example.model

enum class BackgroundEffectType(
    val id: String,
    val displayName: String,
) {
    NONE("none", "Clean Camera"),
    SPEED_LINES("speed_lines", "Anime Speed Lines"),
    ENERGY_VORTEX("energy_vortex", "Ki Vortex"),
    DARK_VOID("dark_void", "Dramatic Darkening"),
    COSMIC_RIFT("cosmic_rift", "Cosmic Shatter");

    companion object {
        fun fromId(id: String?): BackgroundEffectType =
            entries.firstOrNull { it.id == id } ?: SPEED_LINES
    }
}

data class EffectConfig(
    val transformation: TransformationForm = TransformationForm.SSJ1,
    val useCustomAuraColor: Boolean = false,
    val customAuraColor: Int = 0xFFFFD600.toInt(),
    val energyIntensity: Float = 1.0f,
    val lightningIntensity: Float = 0.7f,
    val glowStrength: Float = 0.9f,
    val particleDensity: Float = 0.9f,
    val backgroundEffect: BackgroundEffectType = BackgroundEffectType.SPEED_LINES,
    val animationSpeed: Float = 1.0f,
    val offsetX: Float = 0.0f,
    val offsetY: Float = 0.0f,
    val scale: Float = 1.0f,
    val enableFaceTracking: Boolean = true,
    val enableGlowingEyes: Boolean = true,
    val enableSaiyanHair: Boolean = true,
    val enableEnergyEyebrows: Boolean = true,
    val enableFacialGlow: Boolean = true,
    val enableElectricEyes: Boolean = true,
) {
    fun effectivePrimaryColor(): Int =
        if (useCustomAuraColor) customAuraColor else transformation.primaryColor

    fun effectiveSecondaryColor(): Int =
        if (useCustomAuraColor) customAuraColor else transformation.secondaryColor

    companion object {
        fun fromTransformation(form: TransformationForm): EffectConfig {
            return EffectConfig(
                transformation = form,
                useCustomAuraColor = false,
                customAuraColor = form.primaryColor,
                energyIntensity = if (form == TransformationForm.NORMAL) 0f else 1.0f,
                lightningIntensity = form.defaultLightning,
                glowStrength = if (form == TransformationForm.NORMAL) 0f else 0.95f,
                particleDensity = form.defaultParticles,
                backgroundEffect = if (form == TransformationForm.NORMAL) {
                    BackgroundEffectType.NONE
                } else {
                    BackgroundEffectType.SPEED_LINES
                },
                animationSpeed = if (form == TransformationForm.SSJ3 || form == TransformationForm.BEAST) 1.25f else 1.0f,
                enableElectricEyes = form.defaultLightning >= 0.6f,
            )
        }
    }
}

enum class TransformationStage(
    val stepIndex: Int,
    val title: String,
    val durationMs: Long,
) {
    IDLE(0, "Ready", 0L),
    STAGE_1_NORMAL(1, "1/6 Power Gathering...", 750L),
    STAGE_2_FLASH(2, "2/6 Awakening Flash!", 450L),
    STAGE_3_SURGE(3, "3/6 Ki Rising...", 1050L),
    STAGE_4_AURA_EXPAND(4, "4/6 Aura Erupting!", 1150L),
    STAGE_5_LIGHTNING(5, "5/6 Bio-Lightning!", 1050L),
    STAGE_6_ASCENDED(6, "6/6 Ascended!", 1400L),
}

data class TransformationSequenceState(
    val isRunning: Boolean = false,
    val targetForm: TransformationForm = TransformationForm.SSJ2,
    val stage: TransformationStage = TransformationStage.IDLE,
    val stageProgress: Float = 0f,
    val autoRecord: Boolean = true,
)
