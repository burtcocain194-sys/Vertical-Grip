package com.example.data

import com.example.model.ClimbingRoute
import com.example.model.HoldType
import com.example.model.QuickdrawBolt
import com.example.model.RockHold
import com.example.model.WallAngle
import com.example.model.WallZone

object RouteCatalog {

    val allRoutes: List<ClimbingRoute> by lazy {
        listOf(
            sonnenplatte(),
            kalkkante(),
            eidechsenriss(),
            adlerdach(),
            bergkoenig()
        )
    }

    fun getRoute(id: String): ClimbingRoute =
        CareerRoutes.get(id) ?: allRoutes.firstOrNull { it.id == id } ?: allRoutes.first()

    /**
     * Route 1: Sonnenplatte (4b) — Friendly slab & vertical rock with big jugs, ledges, and forgiving footholds.
     */
    private fun sonnenplatte(): ClimbingRoute {
        val holds = mutableListOf<RockHold>()
        var idx = 0
        fun h(x: Float, y: Float, type: HoldType, w: Float = 0.56f, hgt: Float = 0.28f, rot: Float = 0f, start: Boolean = false) {
            idx++
            holds += RockHold("sp_$idx", x, y, w, hgt, type, rot, if (type == HoldType.FOOTHOLD) 0.35f else 0.72f, start)
        }

        // Start stance (comfortable wide slab)
        h(3.08f, 0.58f, HoldType.LEDGE, 0.62f, 0.26f, -3f, start = true)   // sp_1 LF
        h(3.92f, 0.64f, HoldType.LEDGE, 0.62f, 0.26f, 4f, start = true)    // sp_2 RF
        h(2.94f, 1.98f, HoldType.JUG, 0.58f, 0.30f, -6f, start = true)     // sp_3 LH
        h(4.06f, 2.08f, HoldType.JUG, 0.58f, 0.30f, 5f, start = true)      // sp_4 RH

        // Sequence 1: gentle zigzag on jugs & broad ledges
        h(3.45f, 1.32f, HoldType.FOOTHOLD, 0.44f, 0.22f, 2f)
        h(2.70f, 1.44f, HoldType.FOOTHOLD, 0.46f, 0.22f, -4f)
        h(4.20f, 1.56f, HoldType.FOOTHOLD, 0.44f, 0.22f, 5f)
        h(3.22f, 2.66f, HoldType.JUG, 0.60f, 0.30f, 3f)
        h(4.15f, 2.95f, HoldType.LEDGE, 0.68f, 0.26f, -2f)
        h(2.85f, 3.18f, HoldType.PINCH, 0.46f, 0.36f, -12f)
        h(3.10f, 2.15f, HoldType.FOOTHOLD, 0.42f, 0.20f, 0f)
        h(3.90f, 2.38f, HoldType.FOOTHOLD, 0.44f, 0.20f, -3f)
        h(3.60f, 3.56f, HoldType.JUG, 0.62f, 0.30f, -5f)
        h(4.35f, 3.72f, HoldType.FOOTHOLD, 0.44f, 0.22f, 4f)
        h(2.90f, 3.92f, HoldType.LEDGE, 0.64f, 0.26f, 2f)
        h(3.45f, 2.92f, HoldType.FOOTHOLD, 0.42f, 0.20f, 0f)

        // Sequence 2: rest ledge & slight right traverse
        h(3.85f, 4.38f, HoldType.JUG, 0.60f, 0.30f, 4f)
        h(4.42f, 4.78f, HoldType.LEDGE, 0.68f, 0.28f, -4f)
        h(3.12f, 4.86f, HoldType.JUG, 0.56f, 0.28f, 3f)
        h(3.68f, 3.98f, HoldType.FOOTHOLD, 0.44f, 0.20f, -2f)
        h(4.28f, 4.22f, HoldType.FOOTHOLD, 0.44f, 0.22f, 3f)
        h(2.98f, 4.44f, HoldType.FOOTHOLD, 0.42f, 0.20f, -5f)
        h(3.92f, 5.42f, HoldType.PINCH, 0.48f, 0.36f, 8f)
        h(4.55f, 5.76f, HoldType.JUG, 0.58f, 0.30f, -3f)
        h(3.38f, 5.95f, HoldType.LEDGE, 0.66f, 0.26f, 2f)
        h(3.62f, 5.10f, HoldType.FOOTHOLD, 0.44f, 0.22f, 0f)
        h(4.32f, 5.26f, HoldType.FOOTHOLD, 0.44f, 0.20f, 2f)

        // Sequence 3: crisp vertical finish to summit anchor
        h(4.12f, 6.48f, HoldType.JUG, 0.60f, 0.30f, -4f)
        h(3.05f, 6.62f, HoldType.JUG, 0.58f, 0.28f, 5f)
        h(3.52f, 5.74f, HoldType.FOOTHOLD, 0.42f, 0.20f, 0f)
        h(4.10f, 6.08f, HoldType.FOOTHOLD, 0.42f, 0.20f, -3f)
        h(3.62f, 7.12f, HoldType.CRIMP, 0.46f, 0.20f, 2f)
        h(2.88f, 7.45f, HoldType.LEDGE, 0.66f, 0.28f, -2f)
        h(4.02f, 7.68f, HoldType.JUG, 0.60f, 0.30f, 4f)
        h(3.26f, 6.84f, HoldType.FOOTHOLD, 0.42f, 0.20f, 0f)
        h(3.98f, 7.05f, HoldType.FOOTHOLD, 0.42f, 0.20f, 3f)
        h(3.45f, 8.22f, HoldType.JUG, 0.66f, 0.32f, 0f)
        h(2.96f, 8.06f, HoldType.FOOTHOLD, 0.42f, 0.20f, -2f)
        h(4.04f, 8.12f, HoldType.FOOTHOLD, 0.42f, 0.20f, 2f)
        h(3.15f, 8.78f, HoldType.JUG, 0.64f, 0.32f, -3f)
        h(3.85f, 8.85f, HoldType.JUG, 0.64f, 0.32f, 3f)

        val bolts = listOf(
            QuickdrawBolt("sp_b1", 3.55f, 3.05f),
            QuickdrawBolt("sp_b2", 3.85f, 5.55f),
            QuickdrawBolt("sp_b3", 3.52f, 7.75f),
            QuickdrawBolt("sp_top", 3.50f, 9.25f, isAnchor = true)
        )

        return ClimbingRoute(
            id = "sonnenplatte",
            name = "Sonnenplatte",
            grade = "4b",
            difficultyLevel = 1,
            cragArea = "Südsektor · Platten",
            description = "Freundliche Platte mit breiten Henkeln, klaren Bändern und entspannten Rastpunkten.",
            heightMeters = 10.6f,
            overhangPercent = 5,
            zones = listOf(
                WallZone(0f, 4.8f, WallAngle.SLAB, 0f),
                WallZone(4.8f, 8.0f, WallAngle.VERTICAL, 0.1f),
                WallZone(8.0f, 10.6f, WallAngle.SLAB, 0f)
            ),
            holds = holds,
            bolts = bolts,
            startLeftHand = "sp_3",
            startRightHand = "sp_4",
            startLeftFoot = "sp_1",
            startRightFoot = "sp_2"
        )
    }

    /**
     * Route 2: Kalkkante (5b) — Classic vertical limestone with pinches, crimps, and tactical rest jugs.
     */
    private fun kalkkante(): ClimbingRoute {
        val holds = mutableListOf<RockHold>()
        var idx = 0
        fun h(x: Float, y: Float, type: HoldType, w: Float = 0.50f, hgt: Float = 0.25f, rot: Float = 0f, start: Boolean = false) {
            idx++
            holds += RockHold("kk_$idx", x, y, w, hgt, type, rot, 0.7f, start)
        }

        h(3.08f, 0.56f, HoldType.LEDGE, 0.58f, 0.24f, -2f, start = true)  // kk_1 LF
        h(3.92f, 0.62f, HoldType.FOOTHOLD, 0.44f, 0.22f, 3f, start = true) // kk_2 RF
        h(2.92f, 1.98f, HoldType.JUG, 0.54f, 0.28f, -4f, start = true)     // kk_3 LH
        h(4.08f, 2.12f, HoldType.PINCH, 0.46f, 0.34f, 12f, start = true)   // kk_4 RH

        h(3.52f, 1.28f, HoldType.FOOTHOLD, 0.40f, 0.20f, 0f)
        h(2.68f, 1.48f, HoldType.FOOTHOLD, 0.40f, 0.20f, -6f)
        h(4.24f, 1.54f, HoldType.FOOTHOLD, 0.40f, 0.20f, 4f)
        h(3.38f, 2.66f, HoldType.CRIMP, 0.44f, 0.19f, 2f)
        h(4.28f, 2.86f, HoldType.JUG, 0.56f, 0.28f, -5f)
        h(2.84f, 3.22f, HoldType.PINCH, 0.44f, 0.35f, -15f)
        h(3.14f, 2.24f, HoldType.FOOTHOLD, 0.38f, 0.19f, 0f)
        h(3.96f, 2.48f, HoldType.FOOTHOLD, 0.38f, 0.19f, 3f)
        h(3.70f, 3.48f, HoldType.CRIMP, 0.42f, 0.18f, -4f)
        h(2.58f, 3.82f, HoldType.JUG, 0.56f, 0.28f, 6f)
        h(3.26f, 3.04f, HoldType.FOOTHOLD, 0.38f, 0.19f, 0f)
        h(4.12f, 3.30f, HoldType.FOOTHOLD, 0.38f, 0.19f, 4f)

        // Technical mid section with crimps and steep pitch
        h(3.52f, 4.18f, HoldType.PINCH, 0.46f, 0.34f, 10f)
        h(4.32f, 4.46f, HoldType.SLOPER, 0.56f, 0.28f, -8f)
        h(2.88f, 4.68f, HoldType.LEDGE, 0.62f, 0.26f, 2f)
        h(2.96f, 3.86f, HoldType.FOOTHOLD, 0.38f, 0.19f, -4f)
        h(3.86f, 4.02f, HoldType.FOOTHOLD, 0.38f, 0.19f, 2f)
        h(3.58f, 5.14f, HoldType.JUG, 0.58f, 0.29f, -3f)
        h(4.42f, 5.42f, HoldType.CRIMP, 0.44f, 0.18f, 5f)
        h(3.02f, 5.72f, HoldType.PINCH, 0.46f, 0.34f, -11f)
        h(3.32f, 4.86f, HoldType.FOOTHOLD, 0.38f, 0.19f, 0f)
        h(4.12f, 5.12f, HoldType.FOOTHOLD, 0.38f, 0.19f, 3f)

        // Upper ridge
        h(3.82f, 6.18f, HoldType.CRIMP, 0.42f, 0.18f, -2f)
        h(4.48f, 6.55f, HoldType.JUG, 0.56f, 0.28f, -4f)
        h(3.16f, 6.72f, HoldType.LEDGE, 0.62f, 0.25f, 2f)
        h(3.48f, 5.88f, HoldType.FOOTHOLD, 0.38f, 0.19f, 0f)
        h(4.24f, 6.12f, HoldType.FOOTHOLD, 0.38f, 0.19f, -2f)
        h(3.75f, 7.26f, HoldType.SLOPER, 0.56f, 0.28f, 6f)
        h(2.85f, 7.56f, HoldType.JUG, 0.56f, 0.29f, -3f)
        h(3.06f, 6.82f, HoldType.FOOTHOLD, 0.38f, 0.19f, -4f)
        h(3.98f, 6.96f, HoldType.FOOTHOLD, 0.38f, 0.19f, 2f)
        h(3.42f, 8.08f, HoldType.PINCH, 0.44f, 0.34f, 9f)
        h(4.22f, 8.38f, HoldType.CRIMP, 0.44f, 0.18f, -5f)
        h(3.12f, 8.75f, HoldType.JUG, 0.58f, 0.30f, 3f)
        h(3.68f, 7.92f, HoldType.FOOTHOLD, 0.38f, 0.19f, 0f)
        h(4.15f, 8.15f, HoldType.FOOTHOLD, 0.38f, 0.19f, 3f)
        h(3.52f, 9.35f, HoldType.JUG, 0.62f, 0.30f, 0f)
        h(2.96f, 9.08f, HoldType.FOOTHOLD, 0.40f, 0.20f, -2f)
        h(4.02f, 9.18f, HoldType.FOOTHOLD, 0.40f, 0.20f, 2f)
        h(3.14f, 9.95f, HoldType.JUG, 0.62f, 0.30f, -2f)
        h(3.92f, 9.98f, HoldType.JUG, 0.62f, 0.30f, 2f)

        val bolts = listOf(
            QuickdrawBolt("kk_b1", 3.55f, 3.25f),
            QuickdrawBolt("kk_b2", 3.45f, 5.75f),
            QuickdrawBolt("kk_b3", 3.62f, 8.20f),
            QuickdrawBolt("kk_top", 3.52f, 10.35f, isAnchor = true)
        )

        return ClimbingRoute(
            id = "kalkkante",
            name = "Kalkkante",
            grade = "5b",
            difficultyLevel = 2,
            cragArea = "Westwand · Kalk",
            description = "Abwechslungsreiche Kante mit Zangen, scharfen Leisten und kleinen Kristalltritten.",
            heightMeters = 11.7f,
            overhangPercent = 18,
            zones = listOf(
                WallZone(0f, 4.0f, WallAngle.VERTICAL, 0.05f),
                WallZone(4.0f, 7.6f, WallAngle.STEEP, 0.35f),
                WallZone(7.6f, 11.7f, WallAngle.VERTICAL, 0.1f)
            ),
            holds = holds,
            bolts = bolts,
            startLeftHand = "kk_3",
            startRightHand = "kk_4",
            startLeftFoot = "kk_1",
            startRightFoot = "kk_2"
        )
    }

    /**
     * Route 3: Eidechsenriss (6a) — Technical crack & slopers entering a real overhang band.
     */
    private fun eidechsenriss(): ClimbingRoute {
        val holds = mutableListOf<RockHold>()
        var idx = 0
        fun h(x: Float, y: Float, type: HoldType, w: Float = 0.48f, hgt: Float = 0.24f, rot: Float = 0f, start: Boolean = false) {
            idx++
            holds += RockHold("er_$idx", x, y, w, hgt, type, rot, 0.72f, start)
        }

        h(3.06f, 0.56f, HoldType.LEDGE, 0.56f, 0.24f, 0f, start = true)   // er_1 LF
        h(3.94f, 0.62f, HoldType.FOOTHOLD, 0.42f, 0.20f, 2f, start = true) // er_2 RF
        h(2.92f, 1.98f, HoldType.JUG, 0.54f, 0.28f, -5f, start = true)     // er_3 LH
        h(4.06f, 2.08f, HoldType.PINCH, 0.44f, 0.34f, 10f, start = true)   // er_4 RH

        h(3.48f, 1.32f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(2.74f, 1.54f, HoldType.FOOTHOLD, 0.38f, 0.18f, -3f)
        h(4.24f, 1.58f, HoldType.FOOTHOLD, 0.38f, 0.18f, 4f)
        h(3.28f, 2.68f, HoldType.PINCH, 0.44f, 0.34f, -12f)
        h(4.12f, 2.95f, HoldType.CRIMP, 0.42f, 0.18f, 4f)
        h(2.78f, 3.30f, HoldType.SLOPER, 0.56f, 0.28f, -8f)
        h(3.16f, 2.28f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(4.02f, 2.52f, HoldType.FOOTHOLD, 0.36f, 0.18f, 4f)
        h(3.64f, 3.68f, HoldType.JUG, 0.56f, 0.28f, -3f)
        h(4.42f, 3.98f, HoldType.CRIMP, 0.40f, 0.17f, 6f)
        h(2.96f, 4.18f, HoldType.FOOTHOLD, 0.36f, 0.18f, -3f)
        h(3.76f, 3.36f, HoldType.FOOTHOLD, 0.36f, 0.18f, 2f)

        // Overhang bulge — use quick shake-outs on rest jugs!
        h(3.04f, 4.38f, HoldType.OVERHANG_HOLD, 0.48f, 0.24f, -10f)
        h(3.96f, 4.76f, HoldType.OVERHANG_HOLD, 0.46f, 0.24f, 8f)
        h(3.38f, 5.24f, HoldType.SLOPER, 0.56f, 0.28f, -5f)
        h(4.32f, 5.62f, HoldType.JUG, 0.58f, 0.29f, -4f)
        h(3.18f, 4.65f, HoldType.FOOTHOLD, 0.38f, 0.19f, 0f)
        h(4.12f, 4.92f, HoldType.FOOTHOLD, 0.38f, 0.19f, 3f)
        h(3.52f, 5.95f, HoldType.OVERHANG_HOLD, 0.46f, 0.23f, 5f)
        h(2.68f, 6.26f, HoldType.CRIMP, 0.42f, 0.17f, -4f)
        h(3.26f, 5.56f, HoldType.FOOTHOLD, 0.36f, 0.18f, -2f)
        h(4.18f, 5.82f, HoldType.FOOTHOLD, 0.36f, 0.18f, 4f)
        h(3.68f, 6.66f, HoldType.LEDGE, 0.64f, 0.26f, 0f)

        // Exit wall with technical crack pinches
        h(4.35f, 7.12f, HoldType.PINCH, 0.44f, 0.35f, 12f)
        h(2.96f, 7.36f, HoldType.JUG, 0.56f, 0.28f, -4f)
        h(3.18f, 6.46f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(4.02f, 6.72f, HoldType.FOOTHOLD, 0.36f, 0.18f, 3f)
        h(3.64f, 7.82f, HoldType.SLOPER, 0.54f, 0.28f, 6f)
        h(4.28f, 8.24f, HoldType.CRIMP, 0.40f, 0.17f, -5f)
        h(3.12f, 8.52f, HoldType.JUG, 0.56f, 0.28f, 3f)
        h(3.48f, 7.56f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(4.10f, 7.88f, HoldType.FOOTHOLD, 0.36f, 0.18f, 2f)
        h(3.84f, 9.02f, HoldType.PINCH, 0.44f, 0.34f, 10f)
        h(3.04f, 9.38f, HoldType.CRIMP, 0.42f, 0.18f, -3f)
        h(3.52f, 9.95f, HoldType.JUG, 0.62f, 0.30f, 0f)
        h(3.12f, 8.95f, HoldType.FOOTHOLD, 0.36f, 0.18f, -2f)
        h(4.02f, 9.25f, HoldType.FOOTHOLD, 0.36f, 0.18f, 3f)
        h(3.15f, 10.52f, HoldType.JUG, 0.60f, 0.30f, -2f)
        h(3.92f, 10.56f, HoldType.JUG, 0.60f, 0.30f, 2f)

        val bolts = listOf(
            QuickdrawBolt("er_b1", 3.55f, 3.35f),
            QuickdrawBolt("er_b2", 3.65f, 6.25f),
            QuickdrawBolt("er_b3", 3.45f, 8.70f),
            QuickdrawBolt("er_top", 3.52f, 10.95f, isAnchor = true)
        )

        return ClimbingRoute(
            id = "eidechsenriss",
            name = "Eidechsenriss",
            grade = "6a",
            difficultyLevel = 3,
            cragArea = "Mittelpfeiler · Riss",
            description = "Technische Risskletterei mit runden Auflegern und einem knackigen Überhang in der Mitte.",
            heightMeters = 12.2f,
            overhangPercent = 36,
            zones = listOf(
                WallZone(0f, 4.1f, WallAngle.VERTICAL, 0.1f),
                WallZone(4.1f, 6.6f, WallAngle.OVERHANG, 0.65f),
                WallZone(6.6f, 9.2f, WallAngle.STEEP, 0.35f),
                WallZone(9.2f, 12.2f, WallAngle.VERTICAL, 0.1f)
            ),
            holds = holds,
            bolts = bolts,
            startLeftHand = "er_3",
            startRightHand = "er_4",
            startLeftFoot = "er_1",
            startRightFoot = "er_2"
        )
    }

    /**
     * Route 4: Adlerdach (6c) — Steep overhang & roof traverse requiring disciplined shake-outs.
     */
    private fun adlerdach(): ClimbingRoute {
        val holds = mutableListOf<RockHold>()
        var idx = 0
        fun h(x: Float, y: Float, type: HoldType, w: Float = 0.46f, hgt: Float = 0.23f, rot: Float = 0f, start: Boolean = false) {
            idx++
            holds += RockHold("ad_$idx", x, y, w, hgt, type, rot, 0.78f, start)
        }

        h(3.06f, 0.56f, HoldType.LEDGE, 0.54f, 0.23f, 0f, start = true)   // ad_1 LF
        h(3.94f, 0.62f, HoldType.FOOTHOLD, 0.40f, 0.19f, 3f, start = true) // ad_2 RF
        h(2.90f, 1.98f, HoldType.JUG, 0.54f, 0.27f, -4f, start = true)     // ad_3 LH
        h(4.06f, 2.08f, HoldType.CRIMP, 0.42f, 0.18f, 6f, start = true)    // ad_4 RH

        h(3.48f, 1.32f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(2.74f, 1.56f, HoldType.FOOTHOLD, 0.36f, 0.18f, -5f)
        h(4.24f, 1.62f, HoldType.FOOTHOLD, 0.36f, 0.18f, 4f)
        h(3.26f, 2.66f, HoldType.OVERHANG_HOLD, 0.46f, 0.23f, -8f)
        h(4.18f, 3.04f, HoldType.OVERHANG_HOLD, 0.46f, 0.23f, 8f)
        h(2.86f, 3.42f, HoldType.JUG, 0.56f, 0.28f, -4f)
        h(3.20f, 2.40f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(4.06f, 2.62f, HoldType.FOOTHOLD, 0.36f, 0.18f, 4f)
        h(3.72f, 3.84f, HoldType.CRIMP, 0.40f, 0.17f, 4f)
        h(4.42f, 4.22f, HoldType.SLOPER, 0.54f, 0.28f, -7f)
        h(3.04f, 4.46f, HoldType.OVERHANG_HOLD, 0.46f, 0.24f, -12f)
        h(3.38f, 3.68f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(4.24f, 3.88f, HoldType.FOOTHOLD, 0.36f, 0.18f, 3f)

        // Heavy roof section with occasional rest jug
        h(3.84f, 4.96f, HoldType.JUG, 0.58f, 0.28f, 0f)
        h(4.46f, 5.42f, HoldType.OVERHANG_HOLD, 0.46f, 0.23f, 9f)
        h(3.24f, 5.76f, HoldType.CRIMP, 0.40f, 0.17f, -4f)
        h(2.62f, 6.18f, HoldType.SLOPER, 0.54f, 0.28f, 7f)
        h(3.32f, 4.86f, HoldType.FOOTHOLD, 0.36f, 0.18f, -3f)
        h(4.18f, 5.14f, HoldType.FOOTHOLD, 0.36f, 0.18f, 3f)
        h(3.58f, 6.52f, HoldType.OVERHANG_HOLD, 0.48f, 0.24f, -6f)
        h(4.28f, 6.94f, HoldType.JUG, 0.56f, 0.28f, -4f)
        h(2.96f, 6.12f, HoldType.FOOTHOLD, 0.36f, 0.18f, -3f)
        h(3.88f, 6.32f, HoldType.FOOTHOLD, 0.36f, 0.18f, 2f)

        // Lip pull-over to upper headwall
        h(3.48f, 7.36f, HoldType.PINCH, 0.44f, 0.34f, 10f)
        h(2.84f, 7.72f, HoldType.OVERHANG_HOLD, 0.46f, 0.23f, -8f)
        h(3.96f, 8.08f, HoldType.SLOPER, 0.54f, 0.27f, -6f)
        h(3.24f, 7.06f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(4.10f, 7.34f, HoldType.FOOTHOLD, 0.36f, 0.18f, 3f)
        h(3.36f, 8.58f, HoldType.LEDGE, 0.62f, 0.25f, 0f)
        h(4.18f, 8.98f, HoldType.CRIMP, 0.40f, 0.17f, 4f)
        h(2.98f, 9.32f, HoldType.PINCH, 0.44f, 0.34f, -10f)
        h(3.16f, 8.28f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(4.02f, 8.58f, HoldType.FOOTHOLD, 0.36f, 0.18f, 3f)
        h(3.68f, 9.85f, HoldType.JUG, 0.58f, 0.28f, 3f)
        h(4.32f, 10.22f, HoldType.CRIMP, 0.40f, 0.17f, -4f)
        h(3.12f, 10.56f, HoldType.JUG, 0.58f, 0.28f, -2f)
        h(3.34f, 9.58f, HoldType.FOOTHOLD, 0.36f, 0.18f, 0f)
        h(4.12f, 9.84f, HoldType.FOOTHOLD, 0.36f, 0.18f, 3f)
        h(3.52f, 11.12f, HoldType.JUG, 0.60f, 0.30f, 0f)
        h(3.14f, 11.68f, HoldType.JUG, 0.60f, 0.30f, -2f)
        h(3.92f, 11.72f, HoldType.JUG, 0.60f, 0.30f, 2f)

        val bolts = listOf(
            QuickdrawBolt("ad_b1", 3.55f, 3.25f),
            QuickdrawBolt("ad_b2", 3.68f, 5.95f),
            QuickdrawBolt("ad_b3", 3.45f, 8.40f),
            QuickdrawBolt("ad_b4", 3.58f, 10.35f),
            QuickdrawBolt("ad_top", 3.52f, 12.10f, isAnchor = true)
        )

        return ClimbingRoute(
            id = "adlerdach",
            name = "Adlerdach",
            grade = "6c",
            difficultyLevel = 4,
            cragArea = "Ostgrotte · Dach",
            description = "Kräftiger Überhang mit Dachkante. Wer nicht regelmäßig ausschüttelt, verliert schnell den Grip.",
            heightMeters = 13.4f,
            overhangPercent = 58,
            zones = listOf(
                WallZone(0f, 2.5f, WallAngle.STEEP, 0.30f),
                WallZone(2.5f, 5.2f, WallAngle.OVERHANG, 0.72f),
                WallZone(5.2f, 8.0f, WallAngle.ROOF, 0.95f),
                WallZone(8.0f, 11.0f, WallAngle.STEEP, 0.35f),
                WallZone(11.0f, 13.4f, WallAngle.VERTICAL, 0.10f)
            ),
            holds = holds,
            bolts = bolts,
            startLeftHand = "ad_3",
            startRightHand = "ad_4",
            startLeftFoot = "ad_1",
            startRightFoot = "ad_2"
        )
    }

    /**
     * Route 5: Bergkönig (7a) — Long alpine endurance line with tiny crimps, slopers, overhangs, and tactical shakes.
     */
    private fun bergkoenig(): ClimbingRoute {
        val holds = mutableListOf<RockHold>()
        var idx = 0
        fun h(x: Float, y: Float, type: HoldType, w: Float = 0.44f, hgt: Float = 0.22f, rot: Float = 0f, start: Boolean = false) {
            idx++
            holds += RockHold("bk_$idx", x, y, w, hgt, type, rot, 0.80f, start)
        }

        h(3.06f, 0.56f, HoldType.FOOTHOLD, 0.40f, 0.20f, 0f, start = true) // bk_1 LF
        h(3.94f, 0.62f, HoldType.FOOTHOLD, 0.40f, 0.20f, 2f, start = true) // bk_2 RF
        h(2.90f, 1.98f, HoldType.JUG, 0.52f, 0.26f, -4f, start = true)     // bk_3 LH
        h(4.06f, 2.08f, HoldType.CRIMP, 0.40f, 0.17f, 6f, start = true)    // bk_4 RH

        val keyHolds = listOf(
            // (x, y, type)
            Triple(3.48f, 1.32f, HoldType.FOOTHOLD),
            Triple(2.74f, 1.54f, HoldType.FOOTHOLD),
            Triple(4.24f, 1.60f, HoldType.FOOTHOLD),
            Triple(3.26f, 2.68f, HoldType.CRIMP),
            Triple(4.18f, 3.06f, HoldType.OVERHANG_HOLD),
            Triple(2.82f, 3.46f, HoldType.SLOPER),
            Triple(3.16f, 2.42f, HoldType.FOOTHOLD),
            Triple(4.06f, 2.68f, HoldType.FOOTHOLD),
            Triple(3.64f, 3.88f, HoldType.PINCH),
            Triple(4.36f, 4.24f, HoldType.CRIMP),
            Triple(3.02f, 4.66f, HoldType.JUG), // Shake #1
            Triple(3.38f, 3.68f, HoldType.FOOTHOLD),
            Triple(4.22f, 3.92f, HoldType.FOOTHOLD),

            Triple(3.78f, 5.14f, HoldType.OVERHANG_HOLD),
            Triple(4.46f, 5.56f, HoldType.SLOPER),
            Triple(3.22f, 5.92f, HoldType.OVERHANG_HOLD),
            Triple(2.64f, 6.32f, HoldType.CRIMP),
            Triple(3.30f, 4.94f, HoldType.FOOTHOLD),
            Triple(4.18f, 5.28f, HoldType.FOOTHOLD),
            Triple(3.52f, 6.68f, HoldType.JUG), // Shake #2
            Triple(4.28f, 7.08f, HoldType.OVERHANG_HOLD),
            Triple(2.96f, 6.26f, HoldType.FOOTHOLD),
            Triple(3.88f, 6.48f, HoldType.FOOTHOLD),

            Triple(3.48f, 7.52f, HoldType.SLOPER),
            Triple(2.78f, 7.88f, HoldType.OVERHANG_HOLD),
            Triple(3.96f, 8.28f, HoldType.CRIMP),
            Triple(3.18f, 7.20f, HoldType.FOOTHOLD),
            Triple(4.10f, 7.52f, HoldType.FOOTHOLD),
            Triple(3.38f, 8.76f, HoldType.LEDGE), // Shake #3
            Triple(4.24f, 9.18f, HoldType.OVERHANG_HOLD),
            Triple(2.92f, 9.56f, HoldType.SLOPER),
            Triple(3.14f, 8.50f, HoldType.FOOTHOLD),
            Triple(4.02f, 8.78f, HoldType.FOOTHOLD),

            Triple(3.68f, 9.98f, HoldType.PINCH),
            Triple(4.36f, 10.42f, HoldType.CRIMP),
            Triple(3.04f, 10.82f, HoldType.OVERHANG_HOLD),
            Triple(3.32f, 9.74f, HoldType.FOOTHOLD),
            Triple(4.16f, 10.02f, HoldType.FOOTHOLD),
            Triple(3.62f, 11.24f, HoldType.JUG), // Shake #4
            Triple(4.22f, 11.68f, HoldType.SLOPER),
            Triple(2.98f, 12.06f, HoldType.CRIMP),
            Triple(3.18f, 10.98f, HoldType.FOOTHOLD),
            Triple(4.04f, 11.26f, HoldType.FOOTHOLD),
            Triple(3.56f, 12.56f, HoldType.PINCH),
            Triple(4.18f, 12.96f, HoldType.CRIMP),
            Triple(3.12f, 13.34f, HoldType.JUG),
            Triple(3.92f, 13.38f, HoldType.JUG),
            Triple(3.36f, 12.28f, HoldType.FOOTHOLD),
            Triple(4.02f, 12.62f, HoldType.FOOTHOLD),
            Triple(3.52f, 13.85f, HoldType.JUG)
        )

        keyHolds.forEachIndexed { i, (x, y, type) ->
            val rot = if (i % 2 == 0) -7f else 7f
            val w = when (type) {
                HoldType.JUG -> 0.56f
                HoldType.LEDGE -> 0.60f
                HoldType.SLOPER -> 0.54f
                HoldType.FOOTHOLD -> 0.36f
                HoldType.CRIMP -> 0.40f
                else -> 0.45f
            }
            val hg = when (type) {
                HoldType.JUG, HoldType.SLOPER -> 0.27f
                HoldType.PINCH -> 0.34f
                HoldType.CRIMP, HoldType.FOOTHOLD -> 0.18f
                else -> 0.23f
            }
            h(x, y, type, w, hg, rot)
        }

        val bolts = listOf(
            QuickdrawBolt("bk_b1", 3.55f, 3.25f),
            QuickdrawBolt("bk_b2", 3.62f, 6.20f),
            QuickdrawBolt("bk_b3", 3.55f, 8.95f),
            QuickdrawBolt("bk_b4", 3.58f, 11.45f),
            QuickdrawBolt("bk_top", 3.52f, 14.25f, isAnchor = true)
        )

        return ClimbingRoute(
            id = "bergkoenig",
            name = "Bergkönig",
            grade = "7a",
            difficultyLevel = 5,
            cragArea = "Hauptmassiv · Gipfelwand",
            description = "Lange Ausdauer-Linie durch Überhang und Dach. Nur perfektes Ausschütteln und präzise Fußtechnik führen zum Top.",
            heightMeters = 15.6f,
            overhangPercent = 64,
            zones = listOf(
                WallZone(0f, 3.2f, WallAngle.STEEP, 0.32f),
                WallZone(3.2f, 6.8f, WallAngle.OVERHANG, 0.78f),
                WallZone(6.8f, 10.6f, WallAngle.ROOF, 0.96f),
                WallZone(10.6f, 13.0f, WallAngle.OVERHANG, 0.70f),
                WallZone(13.0f, 15.6f, WallAngle.STEEP, 0.25f)
            ),
            holds = holds,
            bolts = bolts,
            startLeftHand = "bk_3",
            startRightHand = "bk_4",
            startLeftFoot = "bk_1",
            startRightFoot = "bk_2"
        )
    }
}
