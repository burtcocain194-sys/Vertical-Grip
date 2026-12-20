package com.example.engine3d

import com.example.R

/**
 * Maps every outdoor rock route & career level directly onto the user's real Cretan/Mediterranean
 * rock photographs (Bilder 2–6):
 * - Bild 2 (`rock_photo_sandstone`): golden-tan honeycomb porous sandstone
 * - Bild 3 (`rock_photo_layered`): warm ochre layered coastal sandstone with pale salt streaks
 * - Bild 4 (`rock_photo_coastal_wet`): dark olive-brown wet coastal karst rock with barnacles
 * - Bild 5 (`rock_photo_kreta_cream`): bleached cream/ivory sharp Cretan limestone + rust weathering
 * - Bild 6 (`rock_photo_karst_arch`): sculpted pale-white/gray Cretan karst arch & deep shadow pockets
 */
data class RockPhotoStyle(
    val primaryResId: Int,
    val secondaryResId: Int,
    val tileScale: Float,
    val bumpStrength: Float,
    val wetBaseHeight: Float,
    val wetness: Float,
    val tintR: Float = 1.0f,
    val tintG: Float = 1.0f,
    val tintB: Float = 1.0f
)

object RockPhotoStyles {
    fun forRouteId(routeId: String): RockPhotoStyle = when (routeId) {
        // Route 1: Sonnenplatte (4b) -> Bild 2: Warm golden honeycomb sandstone
        "sonnenplatte" -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_sandstone,
            secondaryResId = R.drawable.rock_photo_layered,
            tileScale = 0.28f,
            bumpStrength = 3.8f,
            wetBaseHeight = 0f,
            wetness = 0.04f,
            tintR = 1.04f, tintG = 1.01f, tintB = 0.96f
        )

        // Route 2: Kalkkante (5b) -> Bild 6: Pale sculpted Cretan karst limestone
        "kalkkante" -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_karst_arch,
            secondaryResId = R.drawable.rock_photo_kreta_cream,
            tileScale = 0.26f,
            bumpStrength = 4.2f,
            wetBaseHeight = 0f,
            wetness = 0.06f,
            tintR = 1.02f, tintG = 1.01f, tintB = 1.00f
        )

        // Route 3: Eidechsenriss (6a) -> Bild 3: Layered ochre sandstone with salt streaks
        "eidechsenriss" -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_layered,
            secondaryResId = R.drawable.rock_photo_sandstone,
            tileScale = 0.27f,
            bumpStrength = 3.6f,
            wetBaseHeight = 0f,
            wetness = 0.05f,
            tintR = 1.03f, tintG = 0.99f, tintB = 0.94f
        )

        // Route 4: Adlerdach (6c) -> Bild 4: Dark wet coastal karst/volcanic overhang
        "adlerdach" -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_coastal_wet,
            secondaryResId = R.drawable.rock_photo_karst_arch,
            tileScale = 0.30f,
            bumpStrength = 4.4f,
            wetBaseHeight = 1.8f,
            wetness = 0.34f,
            tintR = 1.05f, tintG = 1.04f, tintB = 1.00f
        )

        // Route 5: Bergkönig (7a) -> Bild 5: Bright bleached ivory Cretan sharp limestone
        "bergkoenig" -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_kreta_cream,
            secondaryResId = R.drawable.rock_photo_coastal_wet,
            tileScale = 0.25f,
            bumpStrength = 4.2f,
            wetBaseHeight = 0.9f,
            wetness = 0.14f,
            tintR = 1.02f, tintG = 1.00f, tintB = 0.98f
        )

        // Career Level 2: Bucht von Zakynthos (DWS) -> Bild 5 dry cream cliff above Bild 4 wet splash zone!
        "karriere_l2_bucht" -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_kreta_cream,
            secondaryResId = R.drawable.rock_photo_coastal_wet,
            tileScale = 0.27f,
            bumpStrength = 4.0f,
            wetBaseHeight = 1.15f,
            wetness = 0.10f,
            tintR = 1.03f, tintG = 1.01f, tintB = 0.97f
        )

        // Career Level 5: Gipfelgrat Outdoor -> Bild 6 sculpted Cretan karst limestone
        "karriere_l5_fels_pro" -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_karst_arch,
            secondaryResId = R.drawable.rock_photo_sandstone,
            tileScale = 0.26f,
            bumpStrength = 4.3f,
            wetBaseHeight = 0f,
            wetness = 0.08f,
            tintR = 1.03f, tintG = 1.02f, tintB = 1.00f
        )

        // Outdoor Boulder -> Bild 3 layered ochre sandstone
        "boulder_outdoor" -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_layered,
            secondaryResId = R.drawable.rock_photo_sandstone,
            tileScale = 0.34f,
            bumpStrength = 3.8f,
            wetBaseHeight = 0f,
            wetness = 0.06f,
            tintR = 1.02f, tintG = 0.99f, tintB = 0.95f
        )

        // Default fallback -> Bild 2 warm golden sandstone
        else -> RockPhotoStyle(
            primaryResId = R.drawable.rock_photo_sandstone,
            secondaryResId = R.drawable.rock_photo_kreta_cream,
            tileScale = 0.28f,
            bumpStrength = 3.8f,
            wetBaseHeight = 0f,
            wetness = 0.05f
        )
    }

    val allResIds: List<Int> = listOf(
        R.drawable.rock_photo_sandstone,
        R.drawable.rock_photo_layered,
        R.drawable.rock_photo_coastal_wet,
        R.drawable.rock_photo_kreta_cream,
        R.drawable.rock_photo_karst_arch
    )
}
