package com.eid.wedjat.library

/**
 * Color accent and background surface presets for Wedjat (#18).
 * Pure ARGB Long values so the model is 100% JVM-testable without Compose Color dependencies.
 */
enum class BackgroundPreset(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val lightGround: Long,
    val darkGround: Long,
    val lightFill: Long,
    val darkFill: Long,
) {
    DEFAULT("default", "افتراضي", "Default", 0xFFFFFFFFL, 0xFF0A0A0CL, 0xFFF2F2F7L, 0xFF1E1E24L),
    WARM_SAND("sand", "رمال دافئة", "Warm Sand", 0xFFF9F4E8L, 0xFF181410L, 0xFFEFE6D2L, 0xFF28211AL),
    MIDNIGHT("midnight", "منتصف الليل", "Midnight", 0xFFF2F5FCL, 0xFF0B1120L, 0xFFE3EAF8L, 0xFF172238L),
    FOREST("forest", "غابة هادئة", "Forest", 0xFFF3F8F4L, 0xFF0D1712L, 0xFFE3EFE6L, 0xFF182920L),
    OBSIDIAN("obsidian", "أوبسيديان", "Obsidian", 0xFFF6F6F9L, 0xFF000000L, 0xFFEAEAEFL, 0xFF161618L);

    companion object {
        fun fromId(id: String?): BackgroundPreset =
            entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

enum class AccentPreset(
    val id: String,
    val labelAr: String,
    val labelEn: String,
    val lightHex: Long,
    val darkHex: Long,
) {
    LAPIZ("lapiz", "لازورد", "Lapis", 0xFF1855B8L, 0xFF5A98F2L),
    TURQUOISE("turquoise", "فيروز", "Turquoise", 0xFF0F766EL, 0xFF2DD4BFL),
    AMBER("amber", "كهرمان", "Amber", 0xFFB45309L, 0xFFF59E0BL),
    ROSE("rose", "وردي", "Rose", 0xFFBE123CL, 0xFFFB7185L),
    VIOLET("violet", "بنفسجي", "Violet", 0xFF6D28D9L, 0xFFA78BFAL);

    companion object {
        fun fromId(id: String?): AccentPreset =
            entries.firstOrNull { it.id == id } ?: LAPIZ
    }
}
