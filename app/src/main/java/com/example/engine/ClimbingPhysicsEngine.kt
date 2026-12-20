package com.example.engine

import com.example.engine3d.RockSurfaceField
import com.example.model.CalloutStyle
import com.example.model.CharacterSkills
import com.example.model.ClimbPhase
import com.example.model.ClimbingEvent
import com.example.model.ClimbingRoute
import com.example.model.EnvironmentTheme
import com.example.model.FloatingCallout
import com.example.model.HoldType
import com.example.model.LimbState
import com.example.model.LimbType
import com.example.model.Particle
import com.example.model.ParticleKind
import com.example.model.PhysicsSnapshot
import com.example.model.QuickdrawBolt
import com.example.model.RockHold
import com.example.model.RopeClipState
import com.example.model.Vec2
import com.example.model.WallAngle
import com.example.model.solveTwoBoneIKWithPole
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Thread-safe hold-free 3D climbing physics engine:
 * - Anatomically accurate human joint limits & limb spans
 * - Real core tension ("Körperspannung") pulling hips tight to the rock face
 * - Dynamic climbing moves (fast flick / dyno impulse + leg drive)
 * - Manual interactive rope-to-quickdraw clipping ("Seil greifen -> Bogen/Haken zur Exe")
 * - Shake-out recovery ("Ausschütteln") with chalk dust bursts and temporary grip boost
 */
class ClimbingPhysicsEngine(
    initialRoute: ClimbingRoute,
    private val random: Random = Random(42)
) {
    private val lock = Any()

    private var route: ClimbingRoute = initialRoute
    @Volatile
    var rockSurface: RockSurfaceField = RockSurfaceField(initialRoute)
        private set

    private var phase: ClimbPhase = ClimbPhase.CLIMBING
    private var pelvis: Vec2 = Vec2(3.5f, 1.35f)
    private var pelvisVel: Vec2 = Vec2()
    private var torsoAngle: Float = 0f
    private var torsoAngularVel: Float = 0f
    private var coreTension: Float = 1.0f

    private val limbs: MutableMap<LimbType, LimbState> = mutableMapOf()
    private val clippedBolts: MutableSet<String> = mutableSetOf()
    private var ropeLength: Float = 2.0f
    private var ropeTension: Float = 0f
    private var fallCatchTimer: Float = 0f

    private var elapsedMs: Long = 0L
    private var falls: Int = 0
    private var maxHeightReached: Float = 0f
    private var cameraY: Float = 2.4f
    private var screenShake: Float = 0f

    private val particles: MutableList<Particle> = mutableListOf()
    private val callouts: MutableList<FloatingCallout> = mutableListOf()
    private var nextCalloutId: Long = 1L

    private val pendingEvents: MutableList<ClimbingEvent> = mutableListOf()
    private var dragLimb: LimbType? = null
    private val activeJoystickVectors: MutableMap<LimbType, Vec2> = mutableMapOf()
    private var lastJoystickVec: Vec2 = Vec2()
    private var lastImpulseMs: Long = 0L

    // Interactive Checkpoint Rope-Clipping State
    private var holdingRopeLimb: LimbType? = null
    private var ropeTargetBolt: QuickdrawBolt? = null
    private var ropeGrabOrigin: Vec2 = Vec2()
    private var maxArcOffset: Float = 0f
    private var hadGateApproach: Boolean = false
    private var wrongSideWarningTimer: Float = 0f
    private var wrongSideBounceCooldown: Float = 0f
    private val prevHandPos: MutableMap<LimbType, Vec2> = mutableMapOf()

    // Career / environment & skill modifiers
    private var environmentTheme: EnvironmentTheme = EnvironmentTheme.OUTDOOR_CRAG
    private var hasRope: Boolean = true
    private var hasClippingUI: Boolean = true
    private var showClipTutorialOverlay: Boolean = false
    private var skills: CharacterSkills = CharacterSkills(50f, 50f, 50f, 50f, 50f, 50f, 50f)
    private var heightScale: Float = 1.0f
    private var fellInWater: Boolean = false
    private var jumpAnimProgress: Float = 0f
    private var isTopRope: Boolean = false
    private var topHoldTimer: Float = 0f
    private var activeIndoorRouteId: String? = null

    companion object {
        // Rigid human climbing proportions (~1.78m athlete) — MAX_*_REACH is strictly <= bone sum!
        const val TORSO_LENGTH = 0.50f
        const val SHOULDER_HALF_WIDTH = 0.20f
        const val HIP_HALF_WIDTH = 0.125f
        const val ARM_UPPER_LEN = 0.39f
        const val ARM_LOWER_LEN = 0.36f
        const val LEG_UPPER_LEN = 0.48f
        const val LEG_LOWER_LEN = 0.46f
        const val MAX_HAND_REACH = 0.74f // <= 0.39 + 0.36 = 0.75m rigid arm length
        const val MAX_FOOT_REACH = 0.92f // <= 0.48 + 0.46 = 0.94m rigid leg length
        const val GRAVITY = 9.2f
        const val SHAKE_BOOST_DURATION = 4.2f
        const val CLIP_INTERACT_RADIUS = 1.68f
    }

    init {
        reset(initialRoute)
    }

    fun reset(
        newRoute: ClimbingRoute = route,
        existingSurface: RockSurfaceField? = null,
        environment: EnvironmentTheme = environmentTheme,
        hasRope: Boolean = this.hasRope,
        hasClippingUI: Boolean = this.hasClippingUI,
        showClipTutorialOverlay: Boolean = this.showClipTutorialOverlay,
        skills: CharacterSkills = this.skills,
        heightScale: Float = this.heightScale,
        isTopRope: Boolean = this.isTopRope,
        activeIndoorRouteId: String? = this.activeIndoorRouteId
    ) = synchronized(lock) {
        val routeChanged = newRoute.id != route.id
        route = newRoute
        environmentTheme = environment
        this.hasRope = hasRope
        this.hasClippingUI = hasClippingUI
        this.showClipTutorialOverlay = showClipTutorialOverlay
        this.skills = skills
        this.heightScale = heightScale.coerceIn(0.58f, 1.14f)
        this.isTopRope = isTopRope
        this.topHoldTimer = 0f
        this.activeIndoorRouteId = activeIndoorRouteId
        rockSurface = when {
            existingSurface != null -> existingSurface
            routeChanged -> RockSurfaceField(newRoute)
            else -> rockSurface
        }
        phase = ClimbPhase.CLIMBING
        clippedBolts.clear()
        particles.clear()
        callouts.clear()
        pendingEvents.clear()
        activeJoystickVectors.clear()
        dragLimb = null
        holdingRopeLimb = null
        ropeTargetBolt = null
        maxArcOffset = 0f
        hadGateApproach = false
        wrongSideWarningTimer = 0f
        wrongSideBounceCooldown = 0f
        prevHandPos.clear()
        elapsedMs = 0L
        falls = 0
        screenShake = 0f
        ropeTension = 0f
        coreTension = 1.0f
        fallCatchTimer = 0f
        fellInWater = false
        jumpAnimProgress = 0f
        topHoldTimer = 0f
        torsoAngle = 0f
        torsoAngularVel = 0f
        pelvisVel = Vec2()

        val startHolds = route.holds.filter { it.isStart }.ifEmpty { route.holds.sortedBy { it.y }.take(4) }
        val sortedByY = startHolds.sortedBy { it.y }
        val lowerPair = sortedByY.take(2).sortedBy { it.x }
        val upperPair = sortedByY.drop(2).take(2).sortedBy { it.x }

        val lfPos = findHold(route.startLeftFoot)?.position ?: lowerPair.firstOrNull()?.position ?: Vec2(3.16f, 0.60f)
        val rfPos = findHold(route.startRightFoot)?.position ?: lowerPair.lastOrNull()?.position ?: Vec2(3.84f, 0.64f)
        val lhPos = findHold(route.startLeftHand)?.position ?: upperPair.firstOrNull()?.position ?: Vec2(3.04f, 1.90f)
        val rhPos = findHold(route.startRightHand)?.position ?: upperPair.lastOrNull()?.position ?: Vec2(3.96f, 1.94f)

        val avgFootY = (lfPos.y + rfPos.y) * 0.5f
        val avgHandY = (lhPos.y + rhPos.y) * 0.5f
        val avgX = (lhPos.x + rhPos.x + lfPos.x + rfPos.x) * 0.25f
        pelvis = Vec2(avgX.coerceIn(0.65f, route.widthMeters - 0.65f), (avgFootY + 0.72f).coerceAtMost(avgHandY - 0.52f))
        maxHeightReached = pelvis.y + TORSO_LENGTH
        cameraY = pelvis.y + 0.65f
        ropeLength = pelvis.y + 0.6f

        limbs.clear()
        limbs[LimbType.LEFT_HAND] = initialLimb(LimbType.LEFT_HAND, clampToAnatomy(LimbType.LEFT_HAND, lhPos))
        limbs[LimbType.RIGHT_HAND] = initialLimb(LimbType.RIGHT_HAND, clampToAnatomy(LimbType.RIGHT_HAND, rhPos))
        limbs[LimbType.LEFT_FOOT] = initialLimb(LimbType.LEFT_FOOT, clampToAnatomy(LimbType.LEFT_FOOT, lfPos))
        limbs[LimbType.RIGHT_FOOT] = initialLimb(LimbType.RIGHT_FOOT, clampToAnatomy(LimbType.RIGHT_FOOT, rfPos))

        recomputeKinematics()
    }

    fun resumeFromLastBolt() = synchronized(lock) {
        val lastBolt = highestClippedBolt()
        val anchorY = lastBolt?.y ?: 1.8f
        val anchorX = lastBolt?.x ?: (route.widthMeters * 0.5f)
        phase = ClimbPhase.CLIMBING
        pelvisVel = Vec2()
        torsoAngle = 0f
        torsoAngularVel = 0f
        ropeTension = 0f
        coreTension = 1.0f
        fallCatchTimer = 0f
        dragLimb = null
        holdingRopeLimb = null
        ropeTargetBolt = null
        activeJoystickVectors.clear()

        val lhPos = rockSurface.settleOnNearestFeature(Vec2(anchorX - 0.42f, (anchorY + 0.46f).coerceAtMost(route.heightMeters - 0.5f)), 0.35f)
        val rhPos = rockSurface.settleOnNearestFeature(Vec2(anchorX + 0.42f, (anchorY + 0.50f).coerceAtMost(route.heightMeters - 0.5f)), 0.35f)
        val lfPos = rockSurface.settleOnNearestFeature(Vec2(anchorX - 0.32f, (anchorY - 0.78f).coerceAtLeast(0.45f)), 0.35f)
        val rfPos = rockSurface.settleOnNearestFeature(Vec2(anchorX + 0.32f, (anchorY - 0.74f).coerceAtLeast(0.45f)), 0.35f)

        pelvis = Vec2(anchorX, (((lfPos.y + rfPos.y) * 0.5f) + ((lhPos.y + rhPos.y) * 0.5f)) * 0.5f)

        limbs[LimbType.LEFT_HAND] = initialLimb(LimbType.LEFT_HAND, clampToAnatomy(LimbType.LEFT_HAND, lhPos)).copy(stamina = 88f)
        limbs[LimbType.RIGHT_HAND] = initialLimb(LimbType.RIGHT_HAND, clampToAnatomy(LimbType.RIGHT_HAND, rhPos)).copy(stamina = 88f)
        limbs[LimbType.LEFT_FOOT] = initialLimb(LimbType.LEFT_FOOT, clampToAnatomy(LimbType.LEFT_FOOT, lfPos)).copy(stamina = 94f)
        limbs[LimbType.RIGHT_FOOT] = initialLimb(LimbType.RIGHT_FOOT, clampToAnatomy(LimbType.RIGHT_FOOT, rfPos)).copy(stamina = 94f)

        recomputeKinematics()
        addCallout("Weiter ab Exe", pelvis + Vec2(0f, 0.9f), CalloutStyle.POSITIVE)
    }

    /**
     * Enforces realistic human joint limits so limbs never cross through the torso, hyperextend,
     * or bend into unnatural pretzel poses!
     */
    private fun clampToAnatomy(type: LimbType, target: Vec2): Vec2 {
        val anchor = anchorFor(type)
        val dx = target.x - anchor.x
        val dy = target.y - anchor.y

        val flexNorm = (skills.gelenkigkeit / 100f).coerceIn(0f, 1f)
        val hs = heightScale.coerceIn(0.58f, 1.14f)
        val rigidArmLen = (ARM_UPPER_LEN + ARM_LOWER_LEN) * 0.985f * hs
        val rigidLegLen = (LEG_UPPER_LEN + LEG_LOWER_LEN) * 0.985f * hs

        val clampedDx: Float
        val clampedDy: Float
        val maxReach: Float
        if (type.isHand) {
            clampedDx = (if (type.isLeft) dx.coerceIn(-rigidArmLen, 0.36f * hs) else dx.coerceIn(-0.36f * hs, rigidArmLen))
            clampedDy = dy.coerceIn(-0.62f * hs, (0.72f + flexNorm * 0.06f) * hs)
            maxReach = rigidArmLen
        } else {
            // Mobility (Gelenkigkeit) directly controls leg split width & high-step height!
            val spreadScale = 0.44f + flexNorm * 0.46f // Low flexibility prevents splits!
            val maxHighStep = (-0.06f + flexNorm * 0.42f) * hs // Low flexibility restricts high steps!
            clampedDx = (if (type.isLeft) dx.coerceIn(-rigidLegLen * spreadScale, 0.18f * hs) else dx.coerceIn(-0.18f * hs, rigidLegLen * spreadScale))
            clampedDy = dy.coerceIn(-rigidLegLen, maxHighStep)
            maxReach = rigidLegLen
        }

        val vec = Vec2(clampedDx, clampedDy).clampedLength(maxReach)
        return Vec2(
            (anchor.x + vec.x).coerceIn(0.45f, route.widthMeters - 0.45f),
            (anchor.y + vec.y).coerceIn(0.25f, route.heightMeters - 0.22f)
        )
    }

    private fun initialLimb(type: LimbType, pos: Vec2): LimbState {
        val sample = rockSurface.sampleSurface(pos.x, pos.y)
        return LimbState(
            type = type,
            position = pos,
            restOffset = Vec2(if (type.isLeft) -0.38f else 0.38f, if (type.isHand) 0.56f else -0.68f),
            attachedHoldId = "surface",
            isSmearing = false,
            stamina = 100f,
            gripQuality = sample.grip
        )
    }

    private fun findHold(id: String?): RockHold? =
        if (id == null) null else route.holds.firstOrNull { it.id == id }

    private fun shoulderPos(isLeft: Boolean): Vec2 {
        val side = if (isLeft) -1f else 1f
        val hs = heightScale.coerceIn(0.58f, 1.14f)
        val chest = chestPos()
        val rightDir = Vec2(cos(torsoAngle), sin(torsoAngle))
        return chest + rightDir * (SHOULDER_HALF_WIDTH * hs * side)
    }

    private fun hipPos(isLeft: Boolean): Vec2 {
        val side = if (isLeft) -1f else 1f
        val hs = heightScale.coerceIn(0.58f, 1.14f)
        val rightDir = Vec2(cos(torsoAngle), sin(torsoAngle))
        return pelvis + rightDir * (HIP_HALF_WIDTH * hs * side)
    }

    private fun chestPos(): Vec2 {
        val hs = heightScale.coerceIn(0.58f, 1.14f)
        val up = Vec2(-sin(torsoAngle), cos(torsoAngle))
        return pelvis + up * (TORSO_LENGTH * hs)
    }

    private fun headPos(): Vec2 {
        val hs = heightScale.coerceIn(0.58f, 1.14f)
        val up = Vec2(-sin(torsoAngle), cos(torsoAngle))
        return pelvis + up * ((TORSO_LENGTH + 0.25f) * hs)
    }

    private fun highestClippedBolt() = route.bolts
        .filter { !it.isAnchor && it.id in clippedBolts }
        .maxByOrNull { it.y }

    private fun findNearbyUnclippedBolt(): QuickdrawBolt? {
        val chest = chestPos()
        return route.bolts
            .filter { it.id !in clippedBolts }
            .filter { it.position.distanceTo(chest) <= CLIP_INTERACT_RADIUS }
            .minByOrNull { it.position.distanceTo(chest) }
    }

    private fun anchorFor(type: LimbType): Vec2 =
        if (type.isHand) shoulderPos(type.isLeft) else hipPos(type.isLeft)

    private fun quickdrawGateOnRight(bolt: QuickdrawBolt): Boolean =
        (bolt.id.hashCode() and 1) == 0

    /**
     * Newton's 3rd law load vector exerted BY the limb ONTO the rock surface:
     * - Hanging straight down -> pure (0, -1, -0.18), rewarding horizontal ledges (normal = +Y).
     * - Leaning far left/right relative to the hold -> force turns lateral, unlocking vertical sidepulls!
     */
    private fun computeLimbForceOnRockDir(pos: Vec2, isHand: Boolean): com.example.engine3d.Vec3 {
        val centerOfMass = pelvis * 0.65f + chestPos() * 0.35f
        val lat = (centerOfMass.x - pos.x) * 1.18f
        val vert = if (isHand) -1.0f else -1.15f
        return com.example.engine3d.Vec3(lat, vert, -0.16f).normalized()
    }

    private fun distancePointToSegment(p: Vec2, a: Vec2, b: Vec2): Float {
        val ab = b - a
        val len2 = ab.x * ab.x + ab.y * ab.y
        if (len2 < 1e-6f) return p.distanceTo(a)
        val t = (((p.x - a.x) * ab.x + (p.y - a.y) * ab.y) / len2).coerceIn(0f, 1f)
        val proj = Vec2(a.x + ab.x * t, a.y + ab.y * t)
        return p.distanceTo(proj)
    }

    private fun segmentsIntersect(p1: Vec2, p2: Vec2, q1: Vec2, q2: Vec2): Boolean {
        fun orient(a: Vec2, b: Vec2, c: Vec2): Float =
            (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
        val o1 = orient(p1, p2, q1)
        val o2 = orient(p1, p2, q2)
        val o3 = orient(q1, q2, p1)
        val o4 = orient(q1, q2, p2)
        return (o1 * o2 <= 0f) && (o3 * o4 <= 0f)
    }

    private fun computeSupportingStamina(excludingLimb: LimbType?): Float {
        val others = limbs.values.filter { it.type != excludingLimb }
        return if (others.isEmpty()) 100f else others.map { it.stamina }.average().toFloat()
    }

    private fun computeClipTremorFactor(excludingLimb: LimbType?): Float {
        val avg = computeSupportingStamina(excludingLimb)
        return ((100f - avg) / 75f).coerceIn(0f, 1f)
    }

    /**
     * Explicit grab-rope action (triggered when swiping/touching the central "Seil" UI pad or bringing a hand to the harness).
     */
    fun triggerGrabRope(preferredLimb: LimbType? = null) = synchronized(lock) {
        if (phase != ClimbPhase.CLIMBING || !hasClippingUI || !hasRope) return@synchronized
        val targetBolt = findNearbyUnclippedBolt() ?: return@synchronized
        val limb = when {
            preferredLimb != null && preferredLimb.isHand -> preferredLimb
            dragLimb != null && dragLimb!!.isHand -> dragLimb!!
            else -> if (targetBolt.x <= pelvis.x) LimbType.LEFT_HAND else LimbType.RIGHT_HAND
        }
        if (holdingRopeLimb == limb) return@synchronized
        val current = limbs[limb] ?: return@synchronized
        holdingRopeLimb = limb
        ropeTargetBolt = targetBolt
        ropeGrabOrigin = pelvis + Vec2(0f, 0.12f)
        maxArcOffset = 0f
        hadGateApproach = false
        wrongSideWarningTimer = 0f
        wrongSideBounceCooldown = 0f
        val gateSide = if (quickdrawGateOnRight(targetBolt)) "RECHTS" else "LINKS"
        limbs[limb] = current.copy(attachedHoldId = null, isSmearing = false, isDragging = true)
        addCallout("FPV · Schnapper $gateSide!", targetBolt.position + Vec2(0f, 0.14f), CalloutStyle.GOLD)
        pendingEvents += ClimbingEvent.HoldReleased(limb)
    }

    fun onJoystickDragStart(type: LimbType) = synchronized(lock) {
        if (phase != ClimbPhase.CLIMBING) return@synchronized
        val current = limbs[type] ?: return@synchronized
        val wasAttached = current.isAttached
        dragLimb = type
        activeJoystickVectors[type] = Vec2()
        lastJoystickVec = Vec2()
        if (type.isHand) prevHandPos[type] = current.position
        limbs[type] = current.copy(
            isDragging = true,
            isShaking = false,
            shakeTimer = 0f,
            attachedHoldId = null,
            isSmearing = false,
            candidateHoldId = null
        )
        if (wasAttached) {
            spawnChalkBurst(current.position, 4, 0.65f)
            pendingEvents += ClimbingEvent.HoldReleased(type)
        }
    }

    fun onJoystickDrag(type: LimbType, normalizedVector: Vec2) = synchronized(lock) {
        if (phase != ClimbPhase.CLIMBING) return@synchronized
        val current = limbs[type] ?: return@synchronized
        val clamped = normalizedVector.clampedLength(1f)
        val deltaVec = clamped - lastJoystickVec
        lastJoystickVec = clamped
        activeJoystickVectors[type] = clamped

        // Dynamic climbing move powered by KRAFT relative to GEWICHT (softened for finer control)
        val flickSpeed = deltaVec.length()
        if (flickSpeed > 0.42f && elapsedMs - lastImpulseMs > 420L) {
            val attachedFeetCount = limbs.values.count { !it.type.isHand && it.isAttached }
            val strengthRatio = ((0.68f + (skills.kraft / 100f) * 0.88f) / skills.weightLoadFactor).coerceIn(0.55f, 1.55f)
            val drivePower = (if (type.isHand && attachedFeetCount > 0) 1.75f else 0.95f) * strengthRatio
            val impulse = Vec2(deltaVec.x * drivePower * 0.72f, deltaVec.y * drivePower)
            pelvisVel += impulse.clampedLength(2.4f)
            lastImpulseMs = elapsedMs
        }

        val anchor = anchorFor(type)
        val reach = if (type.isHand) MAX_HAND_REACH else MAX_FOOT_REACH
        val naturalBias = Vec2(
            if (type.isLeft) -0.14f else 0.14f,
            if (type.isHand) 0.18f else -0.24f
        )
        val desired = anchor + naturalBias + Vec2(clamped.x * reach, clamped.y * reach)
        val isClippingWithThisHand = holdingRopeLimb == type && type.isHand && hasClippingUI && hasRope
        val tremorTarget = if (isClippingWithThisHand) {
            val tremor = computeClipTremorFactor(type)
            if (tremor > 0.08f) {
                val tSec = elapsedMs * 0.001f
                val jitterX = (sin(tSec * 29.0f) * 0.65f + cos(tSec * 47.0f) * 0.35f) * tremor * 0.11f
                val jitterY = (cos(tSec * 33.0f) * 0.60f + sin(tSec * 53.0f) * 0.40f) * tremor * 0.09f
                desired + Vec2(jitterX, jitterY)
            } else desired
        } else desired
        val anatomicalPos = clampToAnatomy(type, tremorTarget)
        val dirForce = computeLimbForceOnRockDir(anatomicalPos, type.isHand)
        val dirGrip = rockSurface.sampleDirectionalGrip(anatomicalPos.x, anatomicalPos.y, dirForce, type.isHand)

        limbs[type] = current.copy(
            position = anatomicalPos,
            isDragging = true,
            gripQuality = dirGrip.grip
        )

        // Check automatic rope-cross grab & high-precision gate clipping (no UI button needed!)
        if (type.isHand && hasClippingUI && hasRope) {
            updateRopeClipGesture(type, anatomicalPos)
        }
        if (type.isHand) {
            prevHandPos[type] = anatomicalPos
        }
    }

    /**
     * Tracks:
     * 1) Crossing the rope segment BELOW the climber's tie-in knot automatically grabs the climbing rope!
     * 2) Precision clipping in FPV: hand must approach from the open gate side (Schnapperöffnung) and
     *    slide precisely into the narrow carabiner gate opening (<= 0.24m). Entering from the solid
     *    spine side bounces off with a warning callout.
     */
    private fun updateRopeClipGesture(handType: LimbType, handPos: Vec2) {
        val nearby = findNearbyUnclippedBolt()
        if (nearby == null) {
            if (holdingRopeLimb == handType) {
                holdingRopeLimb = null
                ropeTargetBolt = null
                hadGateApproach = false
            }
            return
        }

        // Step 1: Automatic grab whenever the dragged hand crosses/touches the rope segment BELOW the climber!
        if (holdingRopeLimb == null) {
            val tieIn = pelvis + Vec2(0f, 0.04f)
            val prevBolt = highestClippedBolt()
            val ropeBelowEnd = if (prevBolt != null) {
                Vec2(prevBolt.x, prevBolt.y - 0.24f)
            } else {
                Vec2(pelvis.x, 0.0f)
            }
            val prevPos = prevHandPos[handType] ?: handPos
            val isBelowWaist = handPos.y <= pelvis.y + 0.14f || prevPos.y <= pelvis.y + 0.14f
            val crossedRope = isBelowWaist && (
                segmentsIntersect(prevPos, handPos, tieIn, ropeBelowEnd) ||
                    distancePointToSegment(handPos, tieIn, ropeBelowEnd) <= 0.18f
                )
            if (crossedRope) {
                holdingRopeLimb = handType
                ropeTargetBolt = nearby
                ropeGrabOrigin = handPos
                maxArcOffset = 0f
                hadGateApproach = false
                wrongSideWarningTimer = 0f
                wrongSideBounceCooldown = 0f
                val gateSide = if (quickdrawGateOnRight(nearby)) "RECHTS" else "LINKS"
                addCallout("Seil gegriffen · Schnapper $gateSide", nearby.position + Vec2(0f, 0.18f), CalloutStyle.GOLD)
                pendingEvents += ClimbingEvent.HoldReleased(handType)
                return
            }
        }

        // Step 2: While holding rope in FPV, require precise smooth entry strictly through the Schnapperöffnung!
        if (holdingRopeLimb == handType) {
            val targetPos = if (nearby.isAnchor) Vec2(nearby.x, nearby.y - 0.18f) else Vec2(nearby.x, nearby.y - 0.24f)
            val line = targetPos - ropeGrabOrigin
            val lineLen = line.length().coerceAtLeast(0.05f)
            val perp = Vec2(-line.y / lineLen, line.x / lineLen)
            val rel = handPos - ropeGrabOrigin
            val arcOff = abs(rel.x * perp.x + rel.y * perp.y)
            if (arcOff > maxArcOffset) maxArcOffset = arcOff

            val gateOnRight = quickdrawGateOnRight(nearby)
            val gateSign = if (gateOnRight) 1f else -1f
            val sideOffset = (handPos.x - targetPos.x) * gateSign
            val vertOffset = abs(handPos.y - targetPos.y)
            val distToBolt = handPos.distanceTo(targetPos)

            // Mark valid gate-opening approach only when hand deliberately lines up on the OPEN gate side
            if (sideOffset in 0.04f..0.46f && vertOffset <= 0.26f) {
                hadGateApproach = true
            }

            // High-precision clip: rope snaps shut ONLY when threaded accurately through the Schnapper!
            if (distToBolt <= 0.24f) {
                if (nearby.isAnchor || (hadGateApproach && sideOffset >= -0.04f)) {
                    clipBolt(nearby.id, nearby.isAnchor)
                    holdingRopeLimb = null
                    ropeTargetBolt = null
                    maxArcOffset = 0f
                    hadGateApproach = false
                    wrongSideWarningTimer = 0f
                } else if (wrongSideBounceCooldown <= 0f) {
                    wrongSideWarningTimer = 1.05f
                    wrongSideBounceCooldown = 0.55f
                    val gateName = if (gateOnRight) "rechts" else "links"
                    addCallout("Genau durch Schnapper $gateName!", targetPos + Vec2(0f, 0.24f), CalloutStyle.WARNING)
                    // Gently deflect hand back to the outside of the solid spine
                    val pushed = targetPos + Vec2(-gateSign * 0.34f, 0f)
                    val cur = limbs[handType]
                    if (cur != null) {
                        limbs[handType] = cur.copy(position = clampToAnatomy(handType, pushed))
                    }
                }
            }
        }
    }

    private fun evaluateEffectiveGrip(rawGrip: Float): Float {
        // Grip strength (Griffkraft) directly boosts how well the climber uses small/slopy holds!
        val gSkill = (skills.griffkraft / 100f).coerceIn(0f, 1f)
        return (rawGrip + gSkill * 0.34f * (1f - rawGrip)).coerceIn(0.12f, 1.0f)
    }

    fun onJoystickRelease(type: LimbType) = synchronized(lock) {
        if (dragLimb == type) dragLimb = null
        activeJoystickVectors.remove(type)
        val current = limbs[type] ?: return@synchronized
        if (holdingRopeLimb == type) {
            holdingRopeLimb = null
            ropeTargetBolt = null
            maxArcOffset = 0f
            hadGateApproach = false
        }
        if (phase != ClimbPhase.CLIMBING) {
            limbs[type] = current.copy(isDragging = false)
            return@synchronized
        }

        val isIndoorColored = activeIndoorRouteId != null &&
            (environmentTheme == EnvironmentTheme.INDOOR_GYM || environmentTheme == EnvironmentTheme.INDOOR_LEAD_ARENA)

        if (isIndoorColored) {
            val activeRouteId = activeIndoorRouteId!!
            val targetRoute = com.example.data.IndoorRoutes.byId(activeRouteId)
            val nearestValid = targetRoute.holds.minByOrNull { it.position.distanceTo(current.position) }
            val distValid = nearestValid?.position?.distanceTo(current.position) ?: 99f

            // Check if hand grabbed a hold belonging to a WRONG route color!
            if (type.isHand) {
                val wrongHold = com.example.data.IndoorRoutes.allRoutes
                    .filter { it.id != activeRouteId }
                    .flatMap { it.holds }
                    .filter { it.y <= route.heightMeters }
                    .minByOrNull { it.position.distanceTo(current.position) }
                val distWrong = wrongHold?.position?.distanceTo(current.position) ?: 99f
                if (wrongHold != null && distWrong < 0.24f && distWrong + 0.04f < distValid) {
                    addCallout("Falsche Farbe! Zurück zur Exe", current.position + Vec2(0f, 0.35f), CalloutStyle.WARNING)
                    pendingEvents += ClimbingEvent.LimbSlipped(type)
                    if (hasRope && highestClippedBolt() != null) {
                        resumeFromLastBolt()
                    } else {
                        limbs[type] = current.copy(attachedHoldId = null, isSmearing = false, isDragging = false)
                        pelvisVel += Vec2(0f, -1.6f)
                    }
                    return@synchronized
                }
            }

            // Tight precision hold hit radius indoors (0.28m)
            if (nearestValid != null && distValid <= 0.28f) {
                val rawGrip = nearestValid.type.gripFor(type.isHand)
                val boostMult = if (current.shakeBoostTimer > 0f) 1.24f else 1f
                val effGrip = (evaluateEffectiveGrip(rawGrip) * boostMult).coerceIn(0.14f, 1.15f)
                limbs[type] = current.copy(
                    position = clampToAnatomy(type, nearestValid.position),
                    attachedHoldId = nearestValid.id,
                    isSmearing = false,
                    isDragging = false,
                    gripQuality = effGrip
                )
                spawnChalkBurst(nearestValid.position, 5, 0.8f)
                pendingEvents += ClimbingEvent.HoldGrabbed(type, nearestValid.type)
                return@synchronized
            } else if (!type.isHand) {
                // Feet can smear cautiously against textured indoor wall panels using climbing rubber
                val effGrip = evaluateEffectiveGrip(0.38f)
                limbs[type] = current.copy(
                    position = clampToAnatomy(type, current.position),
                    attachedHoldId = null,
                    isSmearing = true,
                    isDragging = false,
                    gripQuality = effGrip
                )
                spawnChalkBurst(current.position, 2, 0.45f)
                pendingEvents += ClimbingEvent.HoldGrabbed(type, null)
                return@synchronized
            } else {
                // Indoor hand edge rule: hands may grab ONLY route holds OR wall/volume edges with angle < 120°!
                val edgeHit = com.example.data.IndoorRoutes.findGrabbableEdgeAt(
                    current.position.x,
                    current.position.y,
                    isLeadArena = environmentTheme == EnvironmentTheme.INDOOR_LEAD_ARENA
                )
                if (edgeHit != null && edgeHit.angleDeg < 120) {
                    val boostMult = if (current.shakeBoostTimer > 0f) 1.24f else 1f
                    val effGrip = (evaluateEffectiveGrip(edgeHit.grip) * boostMult).coerceIn(0.14f, 1.15f)
                    limbs[type] = current.copy(
                        position = clampToAnatomy(type, edgeHit.edgePos),
                        attachedHoldId = "edge_${edgeHit.angleDeg}",
                        isSmearing = false,
                        isDragging = false,
                        gripQuality = effGrip
                    )
                    spawnChalkBurst(edgeHit.edgePos, 4, 0.65f)
                    addCallout("Kante ${edgeHit.angleDeg}°", edgeHit.edgePos + Vec2(0f, 0.24f), CalloutStyle.POSITIVE)
                    pendingEvents += ClimbingEvent.HoldGrabbed(type, HoldType.CRIMP)
                    return@synchronized
                }
                // Bare wall panels (>= 120°) cannot be grabbed by hands!
                limbs[type] = current.copy(attachedHoldId = null, isSmearing = false, isDragging = false)
                addCallout("Kein Halt! Griff oder Kante < 120°", current.position + Vec2(0f, 0.28f), CalloutStyle.WARNING)
                pendingEvents += ClimbingEvent.LimbSlipped(type)
                return@synchronized
            }
        }

        // Outdoor precision directional grip evaluation (polygon normal vs actual force vector + feature size!)
        val settledRaw = rockSurface.settleOnNearestFeature(current.position, radius = 0.08f)
        val settledPos = clampToAnatomy(type, settledRaw)
        val forceDir = computeLimbForceOnRockDir(settledPos, type.isHand)
        val dirGrip = rockSurface.sampleDirectionalGrip(settledPos.x, settledPos.y, forceDir, type.isHand)
        val sample = rockSurface.sampleSurface(settledPos.x, settledPos.y)
        val boostMult = if (current.shakeBoostTimer > 0f) 1.24f else 1f
        val effectiveGrip = (evaluateEffectiveGrip(dirGrip.grip) * boostMult).coerceIn(0f, 1.15f)

        // Spots with too little directional grip or too small surface area CANNOT be grabbed!
        if (!dirGrip.canGrab) {
            limbs[type] = current.copy(
                position = settledPos,
                attachedHoldId = null,
                isSmearing = false,
                isDragging = false,
                gripQuality = effectiveGrip
            )
            spawnChalkBurst(settledPos, 2, 0.4f)
            addCallout(dirGrip.featureName, settledPos + Vec2(0f, 0.26f), CalloutStyle.WARNING)
            pendingEvents += ClimbingEvent.LimbSlipped(type)
            return@synchronized
        }

        val isStrongFeature = dirGrip.grip >= 0.56f
        limbs[type] = current.copy(
            position = settledPos,
            attachedHoldId = if (isStrongFeature) "edge" else "smear",
            isSmearing = !isStrongFeature,
            isDragging = false,
            gripQuality = effectiveGrip
        )

        spawnChalkBurst(settledPos, if (isStrongFeature) 6 else 3, if (isStrongFeature) 0.85f else 0.55f)

        val mappedType = when {
            dirGrip.angleToPlaneDeg >= 55 && dirGrip.sizeFactor >= 0.68f -> HoldType.LEDGE
            dirGrip.grip >= 0.72f -> HoldType.JUG
            sample.slopeDegrees >= 108 -> HoldType.OVERHANG_HOLD
            dirGrip.grip >= 0.54f -> HoldType.CRIMP
            else -> HoldType.SLOPER
        }
        pendingEvents += ClimbingEvent.HoldGrabbed(type, if (isStrongFeature) mappedType else null)
    }

    fun triggerShakeOut(type: LimbType, fromWiggle: Boolean = false) = synchronized(lock) {
        if (phase != ClimbPhase.CLIMBING) return@synchronized
        val current = limbs[type] ?: return@synchronized
        val duration = if (fromWiggle) 0.92f else 0.78f
        val instantBoost = if (fromWiggle) 14f else 18f
        val newStamina = (current.stamina + instantBoost).coerceAtMost(100f)
        val wasShaking = current.isShaking

        limbs[type] = current.copy(
            isShaking = true,
            shakeTimer = duration,
            shakeBoostTimer = SHAKE_BOOST_DURATION,
            stamina = newStamina,
            slipWarningTimer = 0f
        )

        spawnChalkBurst(current.position, 6, 1.0f)
        if (!wasShaking) {
            addCallout(if (type.isHand) "Ausgeschüttelt" else "Entlastet", current.position + Vec2(0f, 0.34f), CalloutStyle.GOLD)
            pendingEvents += ClimbingEvent.ShakeStarted(type)
        }
    }

    fun step(rawDt: Float): List<ClimbingEvent> = synchronized(lock) {
        val dt = rawDt.coerceIn(0.001f, 0.045f)
        pendingEvents.clear()

        if (phase == ClimbPhase.CLIMBING) {
            elapsedMs += (dt * 1000f).toLong()
            stepClimbingPhysics(dt)
        } else if (phase == ClimbPhase.FALLING) {
            elapsedMs += (dt * 1000f).toLong()
            stepFallPhysics(dt)
        } else if (phase == ClimbPhase.CAUGHT_ON_ROPE) {
            stepCaughtSwing(dt)
        } else if (phase == ClimbPhase.SUMMIT && environmentTheme == EnvironmentTheme.MEDITERRANEAN_COVE) {
            val prevJump = jumpAnimProgress
            jumpAnimProgress = (jumpAnimProgress + dt * 0.42f).coerceAtMost(1f)
            if (prevJump < 0.85f && jumpAnimProgress >= 0.85f) {
                spawnChalkBurst(Vec2(pelvis.x, 0.35f), 14, 1.5f)
                addCallout("Platsch!", Vec2(pelvis.x, 1.15f), CalloutStyle.POSITIVE)
            }
        }

        stepParticlesAndCallouts(dt)
        recomputeKinematics()

        val targetCamY = when (phase) {
            ClimbPhase.FALLING, ClimbPhase.CAUGHT_ON_ROPE -> pelvis.y + 0.6f
            ClimbPhase.SUMMIT -> route.anchorBolt.y - 0.8f
            ClimbPhase.CLIMBING -> (chestPos().y + 0.32f).coerceIn(2.0f, (route.heightMeters - 0.8f).coerceAtLeast(2.2f))
        }
        cameraY += (targetCamY - cameraY) * (dt * 5.6f).coerceAtMost(1f)
        screenShake = (screenShake - dt * 2.8f).coerceAtLeast(0f)
        wrongSideWarningTimer = (wrongSideWarningTimer - dt).coerceAtLeast(0f)
        wrongSideBounceCooldown = (wrongSideBounceCooldown - dt).coerceAtLeast(0f)

        return pendingEvents.toList()
    }

    private fun stepClimbingPhysics(dt: Float) {
        val chestSample = rockSurface.sampleSurface(pelvis.x, chestPos().y)
        val zone = route.zoneAt(chestPos().y)
        val angle = zone.angle

        val attachedLimbs = limbs.values.filter { it.isAttached && !it.isDragging }
        val attachedHands = attachedLimbs.filter { it.type.isHand }
        val attachedFeet = attachedLimbs.filter { !it.type.isHand }

        // Dynamic core tension: higher with both feet loaded & good stamina; drops on tired overhangs
        val avgStamina = limbs.values.map { it.stamina }.average().toFloat() / 100f
        val footFactor = when (attachedFeet.size) {
            2 -> 1.0f
            1 -> 0.72f
            else -> 0.34f
        }
        val targetTension = (footFactor * (0.48f + avgStamina * 0.52f) / angle.gravityOutwardFactor.coerceAtLeast(0.85f))
            .coerceIn(0.24f, 1.0f)
        coreTension += (targetTension - coreTension) * (dt * 4.2f).coerceAtMost(1f)

        val shouldFall = attachedLimbs.size < 2 ||
            (attachedHands.isEmpty() && angle.ordinal >= WallAngle.VERTICAL.ordinal && dragLimb == null)

        if (shouldFall) {
            startFall()
            return
        }

        var desiredPelvis = computeEquilibriumPelvis(attachedHands, attachedFeet, angle)
        dragLimb?.let { dl ->
            val jv = activeJoystickVectors[dl] ?: Vec2()
            desiredPelvis += Vec2(jv.x * 0.24f, jv.y * 0.24f)
        }

        val strengthToWeight = ((0.72f + (skills.kraft / 100f) * 0.90f) / skills.weightLoadFactor).coerceIn(0.58f, 1.48f)
        val stiffness = (if (attachedLimbs.size >= 3) 22f else 15f) * (0.68f + coreTension * 0.42f) * strengthToWeight
        val damping = if (attachedLimbs.size >= 3) 6.6f else 4.8f
        val accel = (desiredPelvis - pelvis) * stiffness - pelvisVel * damping
        pelvisVel += accel * dt
        pelvis += pelvisVel * dt

        pelvis = Vec2(
            pelvis.x.coerceIn(0.8f, route.widthMeters - 0.8f),
            pelvis.y.coerceIn(0.85f, route.heightMeters - 0.7f)
        )

        // Hard rigid-bone distance constraints so pelvis NEVER drifts beyond rigid arm/leg length!
        enforceRigidBoneConstraints()

        val currentHeight = chestPos().y
        if (currentHeight > maxHeightReached) maxHeightReached = currentHeight

        val targetTilt = computeTorsoTilt(attachedHands, attachedFeet)
        val balanceFactor = (1.35f - (skills.balance / 100f) * 0.70f).coerceIn(0.65f, 1.35f)
        // Low balance introduces subtle wobble while < 4 limbs are attached to the wall!
        val wobble = if (attachedLimbs.size < 4) sin(elapsedMs * 0.0085f) * 0.085f * balanceFactor else 0f
        val tiltAccel = (targetTilt + wobble - torsoAngle) * (16f * (0.65f + coreTension * 0.5f)) - torsoAngularVel * 5.2f
        torsoAngularVel += tiltAccel * dt
        torsoAngle += torsoAngularVel * dt

        enforceRigidBoneConstraints()

        updateLoadAndFatigue(dt, angle, chestSample.slopeDegrees, attachedHands, attachedFeet)

        // Top-Rope requires holding the top hold for 1.0 full second;
        // Level 2 Cove requires reaching the RIGHT-HAND top rock plateau before cheering & jumping;
        // other non-clipping modes complete on arrival.
        if (!hasClippingUI) {
            val topTargetX = route.anchorBolt.x
            val topTargetY = route.anchorBolt.y
            val handAtTop = limbs.values.any { it.type.isHand && it.isAttached && it.position.y >= topTargetY - 0.65f }
            if (isTopRope) {
                if (handAtTop) {
                    topHoldTimer = (topHoldTimer + dt).coerceAtMost(1.0f)
                    if (topHoldTimer >= 1.0f) {
                        clipBolt(route.anchorBolt.id, isAnchor = true)
                    }
                } else {
                    topHoldTimer = (topHoldTimer - dt * 1.4f).coerceAtLeast(0f)
                }
            } else if (environmentTheme == EnvironmentTheme.MEDITERRANEAN_COVE) {
                val handOnPlateau = limbs.values.any {
                    it.type.isHand && it.isAttached &&
                        it.position.x >= topTargetX - 1.25f &&
                        it.position.y >= topTargetY - 0.55f
                }
                val climbedOntoPlateau =
                    (pelvis.x >= topTargetX - 1.35f && pelvis.y >= topTargetY - 0.85f) ||
                        (handOnPlateau && pelvis.x >= topTargetX - 1.45f)
                if (climbedOntoPlateau) {
                    clipBolt(route.anchorBolt.id, isAnchor = true)
                }
            } else if (currentHeight >= topTargetY - 0.45f || (handAtTop && pelvis.y >= topTargetY - 1.1f)) {
                clipBolt(route.anchorBolt.id, isAnchor = true)
            }
        }
    }

    /**
     * Position-Based Dynamics rigid bone solver:
     * Pulls pelvis strictly inside the reachable sphere of every attached hand and foot so
     * NO bone can ever stretch like rubber during climbing, dyno flicks, or high-steps.
     */
    private fun enforceRigidBoneConstraints() {
        val hs = heightScale.coerceIn(0.58f, 1.14f)
        val maxArm = (ARM_UPPER_LEN + ARM_LOWER_LEN) * 0.985f * hs
        val maxLeg = (LEG_UPPER_LEN + LEG_LOWER_LEN) * 0.985f * hs

        repeat(5) {
            for (type in LimbType.entries) {
                val ls = limbs[type] ?: continue
                if (!ls.isAttached || ls.isDragging) continue
                val anchor = anchorFor(type)
                val maxLen = if (type.isHand) maxArm else maxLeg
                val diff = ls.position - anchor
                val dist = diff.length()
                if (dist > maxLen && dist > 1e-4f) {
                    val pull = diff * ((dist - maxLen) / dist)
                    pelvis += pull * (if (type.isHand) 0.58f else 0.42f)
                }
            }
            pelvis = Vec2(
                pelvis.x.coerceIn(0.6f, route.widthMeters - 0.6f),
                pelvis.y.coerceIn(0.75f, route.heightMeters - 0.65f)
            )
        }

        // Final hard guarantee: if opposing holds still exceed rigid anatomical span,
        // clamp the limb endpoint strictly onto the rigid bone sphere (zero rubber stretch!).
        for (type in LimbType.entries) {
            val ls = limbs[type] ?: continue
            val anchor = anchorFor(type)
            val maxLen = if (type.isHand) maxArm else maxLeg
            val diff = ls.position - anchor
            val dist = diff.length()
            if (dist > maxLen && dist > 1e-4f) {
                val rigidPos = anchor + diff * (maxLen / dist)
                limbs[type] = ls.copy(position = rigidPos)
            }
        }
    }

    private fun computeEquilibriumPelvis(
        attachedHands: List<LimbState>,
        attachedFeet: List<LimbState>,
        angle: WallAngle
    ): Vec2 {
        val avgHandX = if (attachedHands.isNotEmpty()) attachedHands.map { it.position.x }.average().toFloat() else null
        val avgHandY = if (attachedHands.isNotEmpty()) attachedHands.map { it.position.y }.average().toFloat() else null
        val avgFootX = if (attachedFeet.isNotEmpty()) attachedFeet.map { it.position.x }.average().toFloat() else null
        val avgFootY = if (attachedFeet.isNotEmpty()) attachedFeet.map { it.position.y }.average().toFloat() else null

        val targetX = when {
            avgHandX != null && avgFootX != null -> avgHandX * 0.55f + avgFootX * 0.45f
            avgHandX != null -> avgHandX
            avgFootX != null -> avgFootX
            else -> pelvis.x
        }

        val sag = (when (angle) {
            WallAngle.SLAB -> 0.03f
            WallAngle.VERTICAL -> 0.09f
            WallAngle.STEEP -> 0.14f
            WallAngle.OVERHANG -> 0.20f
            WallAngle.ROOF -> 0.26f
        }) * (1.28f - coreTension * 0.48f)

        val targetY = when {
            avgHandY != null && avgFootY != null -> {
                val mid = (avgFootY + 0.72f) * 0.58f + (avgHandY - 0.72f) * 0.42f
                val minY = avgFootY + 0.34f
                val maxY = avgHandY - 0.40f
                if (minY <= maxY) {
                    (mid - sag).coerceIn(minY, maxY)
                } else {
                    ((minY + maxY) * 0.5f - sag * 0.5f).coerceAtLeast(0.85f)
                }
            }
            avgHandY != null -> avgHandY - 0.86f - sag
            avgFootY != null -> avgFootY + 0.68f
            else -> pelvis.y
        }

        return Vec2(targetX, targetY)
    }

    private fun computeTorsoTilt(
        attachedHands: List<LimbState>,
        attachedFeet: List<LimbState>
    ): Float {
        var tilt = 0f
        if (attachedHands.size == 1) {
            val h = attachedHands.first()
            tilt += ((h.position.x - pelvis.x) * 0.34f).coerceIn(-0.28f, 0.28f)
        }
        dragLimb?.let { dl ->
            val jv = activeJoystickVectors[dl] ?: Vec2()
            tilt += jv.x * 0.16f
        }
        if (attachedFeet.size == 1) {
            val f = attachedFeet.first()
            tilt += ((pelvis.x - f.position.x) * 0.16f).coerceIn(-0.20f, 0.20f)
        }
        return tilt.coerceIn(-0.34f, 0.34f)
    }

    private fun updateLoadAndFatigue(
        dt: Float,
        angle: WallAngle,
        localSlopeDeg: Int,
        attachedHands: List<LimbState>,
        attachedFeet: List<LimbState>
    ) {
        val totalHandShare = when {
            attachedHands.isEmpty() -> 0f
            attachedFeet.isEmpty() -> 1f
            else -> angle.handLoadBias.coerceIn(0.28f, 0.90f)
        }
        val totalFootShare = if (attachedFeet.isEmpty()) 0f else (1f - totalHandShare)

        val handLoadEach = if (attachedHands.isNotEmpty()) totalHandShare / attachedHands.size else 0f
        val footLoadEach = if (attachedFeet.isNotEmpty()) totalFootShare / attachedFeet.size else 0f
        val slopePenalty = ((localSlopeDeg - 82f) / 38f).coerceIn(0.75f, 2.0f)

        for (type in LimbType.entries) {
            val state = limbs[type] ?: continue
            var newStamina = state.stamina
            var newShakeTimer = (state.shakeTimer - dt).coerceAtLeast(0f)
            var newBoostTimer = (state.shakeBoostTimer - dt).coerceAtLeast(0f)
            var newSlipWarn = (state.slipWarningTimer - dt).coerceAtLeast(0f)
            var newIsShaking = state.isShaking && newShakeTimer > 0f
            var newShakePhase = if (newIsShaking) state.shakePhase + dt * 36f else 0f
            var newAttachedId = state.attachedHoldId
            var newSmearing = state.isSmearing
            var load = 0f
            var gripQuality = state.gripQuality

            if (newIsShaking) {
                newStamina = (newStamina + (if (type.isHand) 32f else 28f) * dt).coerceAtMost(100f)
                if (random.nextFloat() < 0.22f) spawnChalkBurst(state.position, 1, 0.45f)
            } else if (state.isDragging || !state.isAttached) {
                newStamina = (newStamina + (if (state.isDragging) 9.5f else 12f) * dt).coerceAtMost(100f)
            } else {
                val liveDirForce = computeLimbForceOnRockDir(state.position, type.isHand)
                val liveDirGrip = rockSurface.sampleDirectionalGrip(state.position.x, state.position.y, liveDirForce, type.isHand)
                gripQuality = liveDirGrip.grip
                val boostFactor = if (newBoostTimer > 0f) 0.56f else 1.0f
                load = if (type.isHand) handLoadEach else footLoadEach
                val highFootBonus = if (!type.isHand && state.position.y > pelvis.y - 0.55f) 0.78f else 1.0f

                val isRestingLedge = gripQuality >= 0.76f &&
                    angle.ordinal <= WallAngle.VERTICAL.ordinal &&
                    load < 0.38f

                if (isRestingLedge) {
                    newStamina = (newStamina + 4.8f * dt).coerceAtMost(100f)
                } else {
                    val enduranceFactor = (1.28f - (skills.ausdauer / 100f) * 0.56f).coerceIn(0.62f, 1.28f)
                    val balancePenalty = if (attachedHands.size + attachedFeet.size < 4) {
                        (1.26f - (skills.balance / 100f) * 0.26f).coerceIn(1.0f, 1.26f)
                    } else 1.0f
                    val courageMult = if (angle.ordinal >= WallAngle.OVERHANG.ordinal) {
                        (1.14f - (skills.mut / 100f) * 0.28f).coerceIn(0.80f, 1.14f)
                    } else 1.0f
                    val evalGrip = evaluateEffectiveGrip(gripQuality)
                    val baseDrain = ((1.15f - evalGrip) * 16.5f).coerceIn(2.0f, 18.0f)
                    val effectiveLoad = (load * 2.15f * skills.weightLoadFactor).coerceIn(0.28f, 3.0f)
                    val drain = baseDrain * effectiveLoad * angle.fatigueMultiplier *
                        slopePenalty * 0.40f * boostFactor * highFootBonus *
                        enduranceFactor * balancePenalty * courageMult
                    newStamina = (newStamina - drain * dt).coerceAtLeast(0f)
                }

                // Exhaustion triggers automatic shake-out (detaching that limb's load so remaining limbs must compensate!)
                if (newStamina <= 0.1f) {
                    newAttachedId = null
                    newSmearing = false
                    newIsShaking = true
                    newShakeTimer = 1.05f
                    newShakePhase = 0f
                    newSlipWarn = 1.0f
                    newStamina = 10f
                    screenShake = 0.5f
                    spawnChalkBurst(state.position, 6, 1.1f)
                    addCallout(
                        if (type.isHand) "Erschöpft — Auto-Schütteln!" else "Bein zittert — Entlastet!",
                        state.position + Vec2(0f, 0.34f),
                        CalloutStyle.WARNING
                    )
                    pendingEvents += ClimbingEvent.LimbSlipped(type)
                    pelvisVel += Vec2((random.nextFloat() - 0.5f) * 0.9f, -1.5f)
                }
            }

            var newPos = state.position
            if (!state.isDragging && newAttachedId == null && !newSmearing) {
                val dangleTarget = clampToAnatomy(
                    type,
                    anchorFor(type) + Vec2(if (type.isLeft) -0.22f else 0.22f, if (type.isHand) -0.42f else -0.78f)
                )
                newPos = state.position.lerp(dangleTarget, (dt * 6.5f).coerceAtMost(1f))
            }

            limbs[type] = state.copy(
                position = newPos,
                attachedHoldId = newAttachedId,
                isSmearing = newSmearing,
                stamina = newStamina,
                isShaking = newIsShaking,
                shakeTimer = newShakeTimer,
                shakePhase = newShakePhase,
                shakeBoostTimer = newBoostTimer,
                slipWarningTimer = newSlipWarn,
                loadShare = load,
                gripQuality = gripQuality
            )
        }
    }

    private fun startFall() {
        phase = ClimbPhase.FALLING
        falls++
        fallCatchTimer = 0f
        dragLimb = null
        holdingRopeLimb = null
        ropeTargetBolt = null
        activeJoystickVectors.clear()
        val bolt = highestClippedBolt()
        val anchorY = bolt?.y ?: 0.5f
        val slack = ((pelvis.y - anchorY) * 1.18f).coerceIn(0.65f, 3.2f)
        ropeLength = slack + 0.5f
        screenShake = 0.85f
        addCallout("Sturz", pelvis + Vec2(0f, 0.7f), CalloutStyle.WARNING)
        pendingEvents += ClimbingEvent.FallStarted

        for (type in LimbType.entries) {
            val s = limbs[type] ?: continue
            limbs[type] = s.copy(attachedHoldId = null, isSmearing = false, isDragging = false, isShaking = false)
        }
    }

    private fun stepFallPhysics(dt: Float) {
        val anchorPos = highestClippedBolt()?.position ?: Vec2(route.widthMeters * 0.5f, 0.2f)
        pelvisVel += Vec2(0f, -GRAVITY) * dt
        pelvis += pelvisVel * dt

        val groundY = 0.85f
        val distToAnchor = pelvis.distanceTo(anchorPos)
        if (hasRope && pelvis.y < anchorPos.y && distToAnchor >= ropeLength) {
            val dir = (pelvis - anchorPos).normalized()
            val stretch = distToAnchor - ropeLength
            val springForce = stretch * 36f
            ropeTension = (stretch * 1.8f).coerceIn(0f, 1f)
            pelvisVel -= dir * (springForce * dt)
            pelvisVel *= 0.93f
            torsoAngularVel += (-pelvisVel.x * 0.9f - torsoAngle * 6f) * dt
            torsoAngle += torsoAngularVel * dt
            if (fallCatchTimer == 0f) {
                screenShake = 0.9f
                pendingEvents += ClimbingEvent.RopeCaught
            }
            fallCatchTimer += dt
            if (fallCatchTimer > 0.72f) phase = ClimbPhase.CAUGHT_ON_ROPE
        } else if (pelvis.y <= groundY) {
            pelvis = Vec2(pelvis.x, groundY)
            pelvisVel = Vec2(pelvisVel.x * 0.5f, 0f)
            ropeTension = 0f
            if (environmentTheme == EnvironmentTheme.MEDITERRANEAN_COVE) {
                fellInWater = true
                spawnChalkBurst(Vec2(pelvis.x, 0.35f), 12, 1.4f)
                addCallout("Platsch! Ins Meer!", Vec2(pelvis.x, 1.25f), CalloutStyle.POSITIVE)
            }
            phase = ClimbPhase.CAUGHT_ON_ROPE
            pendingEvents += ClimbingEvent.RopeCaught
        }

        for (type in LimbType.entries) {
            val s = limbs[type] ?: continue
            val trailTarget = clampToAnatomy(
                type,
                anchorFor(type) + Vec2(if (type.isLeft) -0.38f else 0.38f, if (type.isHand) 0.48f else -0.58f)
            )
            limbs[type] = s.copy(position = s.position.lerp(trailTarget, (dt * 7f).coerceAtMost(1f)))
        }
    }

    private fun stepCaughtSwing(dt: Float) {
        val anchorPos = highestClippedBolt()?.position ?: Vec2(pelvis.x, 0.2f)
        if (highestClippedBolt() != null) {
            val restPos = Vec2(anchorPos.x, (anchorPos.y - ropeLength * 0.72f).coerceAtLeast(0.85f))
            val accel = (restPos - pelvis) * 8f - pelvisVel * 4.5f
            pelvisVel += accel * dt
            pelvis += pelvisVel * dt
            ropeTension = 0.45f
        }
        torsoAngle += (-torsoAngle) * (dt * 4f)
        for (type in LimbType.entries) {
            val s = limbs[type] ?: continue
            val hangTarget = clampToAnatomy(
                type,
                anchorFor(type) + Vec2(if (type.isLeft) -0.28f else 0.28f, if (type.isHand) -0.32f else -0.78f)
            )
            limbs[type] = s.copy(position = s.position.lerp(hangTarget, (dt * 5f).coerceAtMost(1f)))
        }
    }

    private fun clipBolt(boltId: String, isAnchor: Boolean) {
        if (!clippedBolts.add(boltId)) return
        val bolt = route.bolts.firstOrNull { it.id == boltId } ?: return
        SoundEffects.playCarabinerClick()
        spawnSparkBurst(bolt.position, if (isAnchor) 12 else 8)
        pendingEvents += ClimbingEvent.BoltClipped(boltId, isAnchor)
        if (isAnchor) {
            phase = ClimbPhase.SUMMIT
            addCallout("TOP!", bolt.position + Vec2(0f, 0.45f), CalloutStyle.GOLD)
            pendingEvents += ClimbingEvent.SummitReached
        } else {
            addCallout("Klick! Exe geklippt", bolt.position + Vec2(0f, 0.35f), CalloutStyle.POSITIVE)
        }
    }

    private fun recomputeKinematics() {
        val hs = heightScale.coerceIn(0.58f, 1.14f)
        for (type in LimbType.entries) {
            val s = limbs[type] ?: continue
            val anchor = anchorFor(type)
            val lenA = (if (type.isHand) ARM_UPPER_LEN else LEG_UPPER_LEN) * hs
            val lenB = (if (type.isHand) ARM_LOWER_LEN else LEG_LOWER_LEN) * hs
            val maxLen = (lenA + lenB) * 0.99f

            val baseClampedPos = anchor + (s.position - anchor).clampedLength(maxLen)
            val shakeOffset = if (s.isShaking) {
                Vec2(sin(s.shakePhase) * 0.06f, cos(s.shakePhase * 1.3f) * 0.03f)
            } else Vec2()
            val visualTarget = anchor + (baseClampedPos + shakeOffset - anchor).clampedLength(maxLen)
            val joint = if (type.isHand) {
                val pole = Vec2(if (type.isLeft) -1.0f else 1.0f, -0.28f)
                solveTwoBoneIKWithPole(anchor, visualTarget, lenA, lenB, pole)
            } else {
                val pole = Vec2(if (type.isLeft) -0.94f else 0.94f, 0.42f)
                solveTwoBoneIKWithPole(anchor, visualTarget, lenA, lenB, pole)
            }
            limbs[type] = s.copy(position = baseClampedPos, anchorPoint = anchor, jointPoint = joint)
        }
    }

    private fun spawnChalkBurst(origin: Vec2, count: Int, scale: Float) {
        repeat(count) {
            val angle = random.nextFloat() * 2f * PI.toFloat()
            val speed = (0.35f + random.nextFloat() * 1.0f) * scale
            particles += Particle(
                position = origin,
                velocity = Vec2(cos(angle) * speed, sin(angle) * speed * 0.7f - 0.2f),
                life = 0.45f + random.nextFloat() * 0.30f,
                maxLife = 0.75f,
                radius = (0.042f + random.nextFloat() * 0.055f) * scale,
                kind = ParticleKind.CHALK
            )
        }
    }

    private fun spawnSparkBurst(origin: Vec2, count: Int) {
        repeat(count) {
            val angle = random.nextFloat() * 2f * PI.toFloat()
            val speed = 0.8f + random.nextFloat() * 1.9f
            particles += Particle(
                position = origin,
                velocity = Vec2(cos(angle) * speed, sin(angle) * speed),
                life = 0.40f + random.nextFloat() * 0.28f,
                maxLife = 0.68f,
                radius = 0.036f + random.nextFloat() * 0.035f,
                kind = ParticleKind.SPARK
            )
        }
    }

    private fun addCallout(text: String, pos: Vec2, style: CalloutStyle) {
        callouts += FloatingCallout(nextCalloutId++, text, pos, life = 1.25f, maxLife = 1.25f, style = style)
        if (callouts.size > 4) callouts.removeAt(0)
    }

    private fun stepParticlesAndCallouts(dt: Float) {
        var pi = 0
        while (pi < particles.size) {
            val p = particles[pi]
            val nextLife = p.life - dt
            if (nextLife <= 0f) {
                particles.removeAt(pi)
            } else {
                val grav = when (p.kind) {
                    ParticleKind.CHALK -> -0.55f
                    ParticleKind.PEBBLE -> -6.8f
                    ParticleKind.SPARK -> -1.4f
                }
                val newVel = Vec2(p.velocity.x * 0.96f, p.velocity.y + grav * dt)
                particles[pi] = p.copy(position = p.position + newVel * dt, velocity = newVel, life = nextLife)
                pi++
            }
        }
        if (particles.size > 28) {
            particles.subList(0, particles.size - 28).clear()
        }

        var ci = 0
        while (ci < callouts.size) {
            val c = callouts[ci]
            val nextLife = c.life - dt
            if (nextLife <= 0f) {
                callouts.removeAt(ci)
            } else {
                callouts[ci] = c.copy(position = c.position + Vec2(0f, 0.35f * dt), life = nextLife)
                ci++
            }
        }
    }

    fun snapshot(): PhysicsSnapshot = synchronized(lock) {
        val sample = rockSurface.sampleSurface(pelvis.x, chestPos().y)
        val isIndoorColored = activeIndoorRouteId != null &&
            (environmentTheme == EnvironmentTheme.INDOOR_GYM || environmentTheme == EnvironmentTheme.INDOOR_LEAD_ARENA)
        val dragEdgeHit = dragLimb?.let { dl ->
            if (isIndoorColored && dl.isHand) {
                limbs[dl]?.position?.let {
                    com.example.data.IndoorRoutes.findGrabbableEdgeAt(
                        it.x, it.y, environmentTheme == EnvironmentTheme.INDOOR_LEAD_ARENA
                    )
                }
            } else null
        }
        val dragDirGrip = dragLimb?.let { dl ->
            limbs[dl]?.position?.let {
                rockSurface.sampleDirectionalGrip(it.x, it.y, computeLimbForceOnRockDir(it, dl.isHand), dl.isHand)
            }
        }
        val nearby = if (phase == ClimbPhase.CLIMBING) findNearbyUnclippedBolt() else null
        val gateOnRight = nearby?.let { quickdrawGateOnRight(it) } ?: true
        val activeClipTremor = if (holdingRopeLimb != null) computeClipTremorFactor(holdingRopeLimb) else 0f
        val supportPct = computeSupportingStamina(holdingRopeLimb).roundToInt().coerceIn(0, 100)
        val clipState = RopeClipState(
            nearbyBoltId = nearby?.id,
            nearbyBoltPos = nearby?.position,
            isAnchor = nearby?.isAnchor == true,
            holdingRopeLimb = holdingRopeLimb,
            arcProgress = if (holdingRopeLimb != null && nearby != null) {
                val h = limbs[holdingRopeLimb!!]?.position ?: pelvis
                val d = h.distanceTo(nearby.position)
                (1f - (d / 1.8f)).coerceIn(0f, 1f)
            } else 0f,
            hasCurvedArc = maxArcOffset >= 0.08f,
            quickdrawGateOnRight = gateOnRight,
            clipTremorFactor = activeClipTremor,
            supportingStaminaPct = supportPct,
            wrongSideWarningTimer = wrongSideWarningTimer
        )

        val readoutName = when {
            dragEdgeHit != null -> dragEdgeHit.label
            isIndoorColored && dragLimb?.isHand == true -> {
                val r = com.example.data.IndoorRoutes.byId(activeIndoorRouteId!!)
                val hp = limbs[dragLimb!!]?.position
                val nearHold = hp?.let { p -> r.holds.minByOrNull { it.position.distanceTo(p) }?.takeIf { it.position.distanceTo(p) <= 0.28f } }
                nearHold?.type?.displayName ?: "Glatte Wand (≥120°)"
            }
            else -> dragDirGrip?.featureName
        }
        val readoutGripPct = when {
            dragEdgeHit != null -> (evaluateEffectiveGrip(dragEdgeHit.grip) * 100f).roundToInt()
            isIndoorColored && dragLimb?.isHand == true -> {
                val r = com.example.data.IndoorRoutes.byId(activeIndoorRouteId!!)
                val hp = limbs[dragLimb!!]?.position
                val nearHold = hp?.let { p -> r.holds.minByOrNull { it.position.distanceTo(p) }?.takeIf { it.position.distanceTo(p) <= 0.28f } }
                nearHold?.let { (evaluateEffectiveGrip(it.type.gripFor(true)) * 100f).roundToInt() } ?: 0
            }
            else -> dragDirGrip?.let { (it.grip * 100f).roundToInt() }
        }

        return@synchronized PhysicsSnapshot(
            route = route,
            phase = phase,
            pelvis = pelvis,
            pelvisVelocity = pelvisVel,
            chest = chestPos(),
            head = headPos(),
            torsoAngleRad = torsoAngle,
            limbs = limbs.toMap(),
            clippedBoltIds = clippedBolts.toSet(),
            ropeLength = ropeLength,
            ropeTension = ropeTension,
            coreTension = coreTension,
            elapsedMs = elapsedMs,
            falls = falls,
            maxHeightReached = maxHeightReached,
            currentZone = route.zoneAt(chestPos().y).angle,
            cameraY = cameraY,
            particles = particles.toList(),
            callouts = callouts.toList(),
            screenShake = screenShake,
            activeDragLimb = dragLimb,
            surfaceSlopeDegrees = sample.slopeDegrees,
            activeDragFeatureName = readoutName,
            activeDragGripPct = readoutGripPct,
            ropeClip = clipState,
            environmentTheme = environmentTheme,
            hasRope = hasRope,
            hasClippingUI = hasClippingUI,
            showClipTutorialOverlay = showClipTutorialOverlay && clippedBolts.count { !it.endsWith("_top") } < 2,
            fellInWater = fellInWater,
            jumpAnimationProgress = jumpAnimProgress,
            isTopRope = isTopRope,
            topHoldProgress = (topHoldTimer / 1.0f).coerceIn(0f, 1f),
            activeIndoorRouteId = activeIndoorRouteId
        )
    }
}
