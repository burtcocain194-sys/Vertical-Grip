package com.example.engine3d

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.R
import com.example.data.IndoorRoutes
import com.example.model.CharacterVisualProfile
import com.example.model.EnvironmentTheme
import com.example.model.HoldType
import com.example.model.LimbType
import com.example.model.ParticleKind
import com.example.model.PhysicsSnapshot
import com.example.model.Vec2
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import java.util.concurrent.atomic.AtomicReference
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

enum class CameraViewMode(val label: String) {
    FRONT("Frontal"),
    PROFILE("Profil 3D"),
    LOW_ANGLE("Blick hoch")
}

data class RenderOverlayState(
    val snapshot: PhysicsSnapshot,
    val showHeatmap: Boolean = false,
    val brushActive: Boolean = false,
    val brushWorldPos: Vec3? = null,
    val brushRadius: Float = 0.55f,
    val brushMode: BrushMode = BrushMode.GRIP_PLUS,
    val cameraMode: CameraViewMode = CameraViewMode.FRONT,
    val pitchStop: CameraPitchStop = CameraPitchStop.FRONT,
    val yawStop: CameraYawStop = CameraYawStop.CENTER,
    val orbitYawDeg: Float = 0f,
    val orbitPitchDeg: Float = 0f,
    val cameraHeightOffset: Float = 0f,
    val characterVisual: CharacterVisualProfile? = null,
    val hallBrowseMode: Boolean = false,
    val hallPanX: Float = 3.5f,
    val hallSelectedRouteId: String? = null
)

internal class GlMesh(data: MeshData) {
    val vao: Int
    val vbo: Int
    val ibo: Int
    val indexCount: Int = data.indexCount

    init {
        val vaos = IntArray(1)
        val bufs = IntArray(2)
        GLES30.glGenVertexArrays(1, vaos, 0)
        GLES30.glGenBuffers(2, bufs, 0)
        vao = vaos[0]; vbo = bufs[0]; ibo = bufs[1]

        val vb: FloatBuffer = ByteBuffer.allocateDirect(data.vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(data.vertices); position(0)
            }
        val ib: ShortBuffer = ByteBuffer.allocateDirect(data.indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply {
                put(data.indices); position(0)
            }

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, data.vertices.size * 4, vb, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, data.indices.size * 2, ib, GLES30.GL_STATIC_DRAW)

        val stride = MeshBuilders.STRIDE_BYTES
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    }
}

private class RockUniforms(prog: Int) {
    val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
    val uModel = GLES30.glGetUniformLocation(prog, "uModel")
    val uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
    val uSunDir = GLES30.glGetUniformLocation(prog, "uSunDir")
    val uClimberTorso = GLES30.glGetUniformLocation(prog, "uClimberTorso")
    val uClimberLH = GLES30.glGetUniformLocation(prog, "uClimberLH")
    val uClimberRH = GLES30.glGetUniformLocation(prog, "uClimberRH")
    val uHeatmapAlpha = GLES30.glGetUniformLocation(prog, "uHeatmapAlpha")
    val uBrushActive = GLES30.glGetUniformLocation(prog, "uBrushActive")
    val uBrushPos = GLES30.glGetUniformLocation(prog, "uBrushPos")
    val uBrushRadius = GLES30.glGetUniformLocation(prog, "uBrushRadius")
    val uBrushColor = GLES30.glGetUniformLocation(prog, "uBrushColor")
    val uAimActive = GLES30.glGetUniformLocation(prog, "uAimActive")
    val uAimPos = GLES30.glGetUniformLocation(prog, "uAimPos")
    val uAimGrip = GLES30.glGetUniformLocation(prog, "uAimGrip")
    val uRockTex = GLES30.glGetUniformLocation(prog, "uRockTex")
    val uRockMixTex = GLES30.glGetUniformLocation(prog, "uRockMixTex")
    val uGripTex = GLES30.glGetUniformLocation(prog, "uGripTex")
    val uTexTileScale = GLES30.glGetUniformLocation(prog, "uTexTileScale")
    val uWetBaseHeight = GLES30.glGetUniformLocation(prog, "uWetBaseHeight")
    val uWetness = GLES30.glGetUniformLocation(prog, "uWetness")
    val uBumpStrength = GLES30.glGetUniformLocation(prog, "uBumpStrength")
    val uRockTint = GLES30.glGetUniformLocation(prog, "uRockTint")
}

internal class SolidUniforms(prog: Int) {
    val uMVP = GLES30.glGetUniformLocation(prog, "uMVP")
    val uModel = GLES30.glGetUniformLocation(prog, "uModel")
    val uColor = GLES30.glGetUniformLocation(prog, "uColor")
    val uCamPos = GLES30.glGetUniformLocation(prog, "uCamPos")
    val uSunDir = GLES30.glGetUniformLocation(prog, "uSunDir")
    val uRoughness = GLES30.glGetUniformLocation(prog, "uRoughness")
    val uAlpha = GLES30.glGetUniformLocation(prog, "uAlpha")
    val uTex = GLES30.glGetUniformLocation(prog, "uTex")
    val uUseTex = GLES30.glGetUniformLocation(prog, "uUseTex")
    val uTexScale = GLES30.glGetUniformLocation(prog, "uTexScale")
    val uTexStrength = GLES30.glGetUniformLocation(prog, "uTexStrength")

    fun bindNoTex() {
        GLES30.glUniform1f(uUseTex, 0f)
    }

    fun bindWorldTex(texId: Int, scale: Float, strength: Float) {
        if (texId == 0) { bindNoTex(); return }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glUniform1i(uTex, 0)
        GLES30.glUniform1f(uUseTex, 1f)
        GLES30.glUniform1f(uTexScale, scale)
        GLES30.glUniform1f(uTexStrength, strength)
    }

    fun bindUvTex(texId: Int, scale: Float, strength: Float) {
        if (texId == 0) { bindNoTex(); return }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glUniform1i(uTex, 0)
        GLES30.glUniform1f(uUseTex, 2f)
        GLES30.glUniform1f(uTexScale, scale)
        GLES30.glUniform1f(uTexStrength, strength)
    }
}

class ClimbingGLRenderer(
    private val context: Context,
    initialField: RockSurfaceField
) : GLSurfaceView.Renderer {

    @Volatile
    private var surfaceField: RockSurfaceField = initialField
    private val pendingField = AtomicReference<RockSurfaceField?>(null)
    private val overlayRef = AtomicReference<RenderOverlayState?>(null)

    private var physicsCallback: ((Float) -> PhysicsSnapshot)? = null
    private var lastFrameNanos = 0L

    private var rockProgram = 0
    private var solidProgram = 0
    private var skyProgram = 0
    private var skyVao = 0

    private var rockU: RockUniforms? = null
    private var solidU: SolidUniforms? = null

    private val rockPhotoTexIds = mutableMapOf<Int, Int>()
    private var gripTexId = 0
    private var gripBuffer: ByteBuffer? = null
    private val textures = ProceduralTextureSet()
    private val charMeshes = CharacterMeshSet()

    // Scene meshes (lean segment counts for smooth 60 FPS!)
    private var cliffMesh: GlMesh? = null
    private var sphereMesh: GlMesh? = null
    private var puffMesh: GlMesh? = null
    private var cylinderMesh: GlMesh? = null
    private var boxMesh: GlMesh? = null
    private var coneMesh: GlMesh? = null
    private var mountainMesh: GlMesh? = null
    private var triWallMeshes: List<TriPanel> = emptyList()
    private var triWallDimsKey: String = ""
    // Sculpted realistic indoor climbing hold meshes
    private var jugMesh: GlMesh? = null
    private var ledgeMesh: GlMesh? = null
    private var pinchMesh: GlMesh? = null
    private var crimpMesh: GlMesh? = null
    private var sloperMesh: GlMesh? = null
    private var footholdMesh: GlMesh? = null
    private var sidepullMesh: GlMesh? = null

    private var viewportW = 1
    private var viewportH = 1

    // Pre-allocated matrices & scratch arrays (zero GC pressure inside onDrawFrame!)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val tmpNearIn = FloatArray(4)
    private val tmpFarIn = FloatArray(4)
    private val tmpNearOut = FloatArray(4)
    private val tmpFarOut = FloatArray(4)

    private var lastCamPos = Vec3(3.5f, 3f, 8f)
    private var heatmapBlend = 0f

    private val sunDir = Vec3(0.55f, 0.72f, 0.65f).normalized()
    private val matrixLock = Any()

    private var curCamPos = Vec3(3.5f, 2.5f, 7.6f)
    private var curTarget = Vec3(3.5f, 2.5f, 0.0f)

    fun setPhysicsStepper(stepper: (Float) -> PhysicsSnapshot) {
        physicsCallback = stepper
    }

    fun setSurfaceField(field: RockSurfaceField) {
        pendingField.set(field)
    }

    fun updateState(state: RenderOverlayState) {
        overlayRef.set(state)
    }

    fun raycastRock(viewX: Float, viewY: Float): Vec3? {
        val w = viewportW.toFloat().coerceAtLeast(1f)
        val h = viewportH.toFloat().coerceAtLeast(1f)
        val ndcX = (2f * viewX) / w - 1f
        val ndcY = 1f - (2f * viewY) / h

        tmpNearIn[0] = ndcX; tmpNearIn[1] = ndcY; tmpNearIn[2] = -1f; tmpNearIn[3] = 1f
        tmpFarIn[0] = ndcX; tmpFarIn[1] = ndcY; tmpFarIn[2] = 1f; tmpFarIn[3] = 1f
        synchronized(matrixLock) {
            Matrix.multiplyMV(tmpNearOut, 0, invVpMatrix, 0, tmpNearIn, 0)
            Matrix.multiplyMV(tmpFarOut, 0, invVpMatrix, 0, tmpFarIn, 0)
        }
        if (kotlin.math.abs(tmpNearOut[3]) < 1e-6f || kotlin.math.abs(tmpFarOut[3]) < 1e-6f) return null
        val origin = Vec3(tmpNearOut[0] / tmpNearOut[3], tmpNearOut[1] / tmpNearOut[3], tmpNearOut[2] / tmpNearOut[3])
        val far = Vec3(tmpFarOut[0] / tmpFarOut[3], tmpFarOut[1] / tmpFarOut[3], tmpFarOut[2] / tmpFarOut[3])
        return surfaceField.raycast(origin, (far - origin).normalized())
    }

    /** Intersects a screen tap ray with the flat indoor climbing wall plane z = 0.04f. */
    fun raycastWallPlane(viewX: Float, viewY: Float, planeZ: Float = 0.04f): Vec3? {
        val w = viewportW.toFloat().coerceAtLeast(1f)
        val h = viewportH.toFloat().coerceAtLeast(1f)
        val ndcX = (2f * viewX) / w - 1f
        val ndcY = 1f - (2f * viewY) / h

        tmpNearIn[0] = ndcX; tmpNearIn[1] = ndcY; tmpNearIn[2] = -1f; tmpNearIn[3] = 1f
        tmpFarIn[0] = ndcX; tmpFarIn[1] = ndcY; tmpFarIn[2] = 1f; tmpFarIn[3] = 1f
        synchronized(matrixLock) {
            Matrix.multiplyMV(tmpNearOut, 0, invVpMatrix, 0, tmpNearIn, 0)
            Matrix.multiplyMV(tmpFarOut, 0, invVpMatrix, 0, tmpFarIn, 0)
        }
        if (kotlin.math.abs(tmpNearOut[3]) < 1e-6f || kotlin.math.abs(tmpFarOut[3]) < 1e-6f) return null
        val origin = Vec3(tmpNearOut[0] / tmpNearOut[3], tmpNearOut[1] / tmpNearOut[3], tmpNearOut[2] / tmpNearOut[3])
        val far = Vec3(tmpFarOut[0] / tmpFarOut[3], tmpFarOut[1] / tmpFarOut[3], tmpFarOut[2] / tmpFarOut[3])
        val dir = (far - origin).normalized()
        if (kotlin.math.abs(dir.z) < 1e-4f) return null
        val t = (planeZ - origin.z) / dir.z
        if (t <= 0f) return null
        return origin + dir * t
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glClearColor(0.18f, 0.25f, 0.32f, 1f)

        rockProgram = ClimbingShaders.linkProgram(ClimbingShaders.ROCK_VERTEX, ClimbingShaders.ROCK_FRAGMENT)
        solidProgram = ClimbingShaders.linkProgram(ClimbingShaders.SOLID_VERTEX, ClimbingShaders.SOLID_FRAGMENT)
        skyProgram = ClimbingShaders.linkProgram(ClimbingShaders.SKY_VERTEX, ClimbingShaders.SKY_FRAGMENT)

        rockU = RockUniforms(rockProgram)
        solidU = SolidUniforms(solidProgram)

        val skyVaos = IntArray(1)
        GLES30.glGenVertexArrays(1, skyVaos, 0)
        skyVao = skyVaos[0]

        // Lean scenery meshes + cohesive sculpted character mesh bundle
        sphereMesh = GlMesh(MeshBuilders.buildSphere(8, 10))
        puffMesh = GlMesh(MeshBuilders.buildSphere(5, 6))
        cylinderMesh = GlMesh(MeshBuilders.buildCylinder(10))
        boxMesh = GlMesh(MeshBuilders.buildBox())
        coneMesh = GlMesh(MeshBuilders.buildCone(10))
        mountainMesh = GlMesh(MeshBuilders.buildMountainBackdrop())
        charMeshes.init()
        jugMesh = GlMesh(HoldMeshBuilders.buildJugMesh())
        ledgeMesh = GlMesh(HoldMeshBuilders.buildLedgeMesh())
        pinchMesh = GlMesh(HoldMeshBuilders.buildPinchMesh())
        crimpMesh = GlMesh(HoldMeshBuilders.buildCrimpMesh())
        sloperMesh = GlMesh(HoldMeshBuilders.buildSloperMesh())
        footholdMesh = GlMesh(HoldMeshBuilders.buildFootholdMesh())
        sidepullMesh = GlMesh(HoldMeshBuilders.buildOverhangSidepullMesh())

        rockPhotoTexIds.clear()
        textures.init()
        initGripTexture(surfaceField)
        cliffMesh = GlMesh(MeshBuilders.buildCliffMesh(surfaceField))
        lastFrameNanos = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 48f, aspect, 0.25f, 80f)
    }

    override fun onDrawFrame(gl: GL10?) {
        // Step physics directly inside GL thread vsync for silky zero-jitter 60 FPS motion!
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) 0.016f else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.045f)
        lastFrameNanos = now

        pendingField.getAndSet(null)?.let { newField ->
            surfaceField = newField
            cliffMesh?.release()
            cliffMesh = GlMesh(MeshBuilders.buildCliffMesh(newField))
            initGripTexture(newField)
        }

        val field = surfaceField
        if (field.textureDirty) {
            uploadGripTexture(field)
            field.markTextureUploaded()
        }

        val state = overlayRef.get() ?: return
        val snap = physicsCallback?.invoke(dt) ?: state.snapshot

        val targetHeat = if (state.showHeatmap || state.brushActive) 1f else 0f
        heatmapBlend += (targetHeat - heatmapBlend) * 0.14f

        val focusX = if (state.hallBrowseMode) {
            state.hallPanX.coerceIn(0.8f, field.worldWidth - 0.8f)
        } else {
            snap.pelvis.x.coerceIn(1.2f, field.worldWidth - 1.2f)
        }
        val focusY = if (state.hallBrowseMode) {
            (2.85f + state.cameraHeightOffset).coerceIn(1.4f, field.worldHeight - 1.2f)
        } else {
            (snap.chest.y + 0.16f + state.cameraHeightOffset).coerceIn(1.6f, (field.worldHeight - 0.5f).coerceAtLeast(1.8f))
        }
        val focusZ = wallSurfaceZ(field, snap.environmentTheme, focusX, focusY)

        // Smooth continuous orbital angles controlled by touch-dragging on the center canvas
        val baseYawRad = Math.toRadians(state.orbitYawDeg.toDouble()).toFloat()
        val basePitchRad = Math.toRadians(state.orbitPitchDeg.toDouble()).toFloat()

        val aspect = viewportW.toFloat() / viewportH.toFloat()
        val camDist = when {
            state.hallBrowseMode -> if (aspect < 0.7f) 7.6f else 6.0f
            snap.environmentTheme == EnvironmentTheme.PLAYGROUND_PYRAMID -> if (aspect < 0.7f) 6.6f else 5.6f
            snap.environmentTheme == EnvironmentTheme.MEDITERRANEAN_COVE -> if (aspect < 0.7f) 6.2f else 5.0f
            snap.environmentTheme == EnvironmentTheme.INDOOR_GYM || snap.environmentTheme == EnvironmentTheme.INDOOR_LEAD_ARENA -> if (aspect < 0.7f) 6.2f else 5.1f
            else -> if (aspect < 0.7f) 6.3f else 5.2f
        }

        val isFpvClip = snap.ropeClip.isHoldingRope && snap.ropeClip.nearbyBoltPos != null && !state.hallBrowseMode
        val shakeX = if (snap.screenShake > 0f && !state.hallBrowseMode) sin(snap.elapsedMs * 0.08f) * snap.screenShake * 0.12f else 0f
        val shakeY = if (snap.screenShake > 0f && !state.hallBrowseMode) cos(snap.elapsedMs * 0.11f) * snap.screenShake * 0.09f else 0f

        val targetPos: Vec3
        val desiredCam: Vec3
        val camLerp: Float
        if (isFpvClip) {
            val bp = snap.ropeClip.nearbyBoltPos!!
            val bz = wallSurfaceZ(field, snap.environmentTheme, bp.x, bp.y)
            val tremor = snap.ropeClip.clipTremorFactor
            val tSec = snap.elapsedMs * 0.001f
            val fpvShakeX = sin(tSec * 27f) * tremor * 0.022f + shakeX * 0.3f
            val fpvShakeY = cos(tSec * 31f) * tremor * 0.018f + shakeY * 0.3f
            val sideOffset = if (snap.ropeClip.quickdrawGateOnRight) 0.10f else -0.10f
            targetPos = Vec3(bp.x, bp.y - 0.22f, bz + 0.14f)
            desiredCam = Vec3(
                bp.x + sideOffset + fpvShakeX,
                bp.y - 0.26f + fpvShakeY,
                bz + 1.02f
            )
            camLerp = (dt * 14.0f).coerceIn(0.18f, 0.52f)
        } else {
            targetPos = Vec3(focusX, focusY, focusZ + 0.18f)
            desiredCam = Vec3(
                x = targetPos.x + sin(baseYawRad) * cos(basePitchRad) * camDist + shakeX,
                y = (targetPos.y + sin(basePitchRad) * camDist + 0.25f + shakeY).coerceAtLeast(0.75f),
                z = targetPos.z + cos(baseYawRad) * cos(basePitchRad) * camDist
            )
            camLerp = (dt * 12.0f).coerceIn(0.14f, 0.55f)
        }

        curCamPos += (desiredCam - curCamPos) * camLerp
        curTarget += (targetPos - curTarget) * (dt * (if (isFpvClip) 14.0f else 10.0f)).coerceIn(0.12f, 0.52f)
        lastCamPos = curCamPos

        Matrix.setLookAtM(
            viewMatrix, 0,
            curCamPos.x, curCamPos.y, curCamPos.z,
            curTarget.x, curTarget.y, curTarget.z,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        synchronized(matrixLock) {
            Matrix.invertM(invVpMatrix, 0, vpMatrix, 0)
        }

        EnvironmentRenderer.clearColorFor(snap.environmentTheme)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Atmospheric sky gradient (for outdoor themes only)
        if (!EnvironmentRenderer.isIndoor(snap.environmentTheme)) {
            GLES30.glDisable(GLES30.GL_DEPTH_TEST)
            GLES30.glUseProgram(skyProgram)
            GLES30.glBindVertexArray(skyVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
            GLES30.glBindVertexArray(0)
            GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        }

        // 2. Active Career / Free-Climb 3D Environment
        val su = solidU ?: return
        GLES30.glUseProgram(solidProgram)
        setSolidGlobals(su, 1f)

        EnvironmentRenderer.renderBackdrop(
            theme = snap.environmentTheme,
            elapsedMs = snap.elapsedMs,
            worldWidth = field.worldWidth,
            worldHeight = field.worldHeight,
            drawBox = { pos, sx, sy, sz, r, g, b, rough ->
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
                Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
                drawSolidMesh(su, boxMesh!!, r, g, b, rough)
            },
            drawSphere = { pos, rad, r, g, b, rough ->
                drawSphere(su, pos, rad, r, g, b, rough)
            },
            drawCyl = { a, b, rad, r, g, bCol, rough ->
                drawCylSegment(su, a, b, rad, r, g, bCol, rough)
            },
            drawMountains = {
                val style = RockPhotoStyles.forRouteId(field.route.id)
                val mTex = getOrLoadRockPhotoTexture(style.primaryResId).takeIf { it != 0 } ?: textures.rockDetail
                su.bindWorldTex(mTex, 0.08f, 0.45f)
                Matrix.setIdentityM(modelMatrix, 0)
                drawSolidMesh(su, mountainMesh!!, 0.36f, 0.42f, 0.49f, 0.96f)
                su.bindNoTex()
            },
            drawRockCliff = {
                renderRockCliff(field, state, snap)
                GLES30.glUseProgram(solidProgram)
                setSolidGlobals(su, 1f)
            },
            drawPine = { pos, scale ->
                drawPineTree(su, pos, scale)
            },
            drawCloud = { pos, scale ->
                drawCloud(su, pos, scale)
            },
            drawTriangulatedWall = { w, h, isLeadArena ->
                drawTriangulatedIndoorWall(su, w, h, isLeadArena)
            },
            textures = textures,
            bindWorldTex = { id, scale, strength -> su.bindWorldTex(id, scale, strength) },
            bindNoTex = { su.bindNoTex() }
        )

        // 3. Indoor Multi-Route Holds, Hardware, Rope, Clipping Arc, Anatomical Character
        GLES30.glUseProgram(solidProgram)
        setSolidGlobals(su, 1f)
        su.bindNoTex()

        if (EnvironmentRenderer.isIndoor(snap.environmentTheme)) {
            val highlightId = if (state.hallBrowseMode) state.hallSelectedRouteId else snap.activeIndoorRouteId
            renderIndoorColoredHolds(su, field, snap, highlightId)
        }
        if (snap.hasRope && !state.hallBrowseMode) {
            renderQuickdrawsAndAnchor(su, field, snap)
            renderDynamicRope(su, field, snap)
            if (snap.hasClippingUI && !snap.isTopRope) {
                renderRopeClipArcGuide(su, field, snap)
            }
        }
        if (!state.hallBrowseMode) {
            renderClimberHuman3D(su, field, snap, state.characterVisual, isFpvClip = isFpvClip)
        }

        // 4. Soft chalk / water splash particles
        if (snap.particles.isNotEmpty()) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            renderParticles(su, field, snap)
            GLES30.glDisable(GLES30.GL_BLEND)
        }
    }

    private fun renderRockCliff(field: RockSurfaceField, state: RenderOverlayState, snap: PhysicsSnapshot) {
        val ru = rockU ?: return
        GLES30.glUseProgram(rockProgram)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(ru.uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(ru.uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(ru.uCamPos, lastCamPos.x, lastCamPos.y, lastCamPos.z)
        GLES30.glUniform3f(ru.uSunDir, sunDir.x, sunDir.y, sunDir.z)

        val lh = snap.limbs[LimbType.LEFT_HAND]?.position ?: snap.chest
        val rh = snap.limbs[LimbType.RIGHT_HAND]?.position ?: snap.chest
        GLES30.glUniform3f(ru.uClimberTorso, snap.chest.x, snap.chest.y, 0f)
        GLES30.glUniform3f(ru.uClimberLH, lh.x, lh.y, 0f)
        GLES30.glUniform3f(ru.uClimberRH, rh.x, rh.y, 0f)
        GLES30.glUniform1f(ru.uHeatmapAlpha, heatmapBlend)

        val bp = state.brushWorldPos
        GLES30.glUniform1f(ru.uBrushActive, if (state.brushActive && bp != null) 1f else 0f)
        if (bp != null) {
            GLES30.glUniform3f(ru.uBrushPos, bp.x, bp.y, bp.z)
        }
        GLES30.glUniform1f(ru.uBrushRadius, state.brushRadius)
        when (state.brushMode) {
            BrushMode.GRIP_PLUS -> GLES30.glUniform3f(ru.uBrushColor, 0.25f, 0.85f, 0.56f)
            BrushMode.GRIP_MINUS -> GLES30.glUniform3f(ru.uBrushColor, 0.88f, 0.36f, 0.30f)
            BrushMode.CHALK_ONLY -> GLES30.glUniform3f(ru.uBrushColor, 0.95f, 0.94f, 0.90f)
        }

        val dragLimb = snap.activeDragLimb?.let { snap.limbs[it] }
        if (dragLimb != null && !state.brushActive) {
            val s = field.sampleSurface(dragLimb.position.x, dragLimb.position.y)
            GLES30.glUniform1f(ru.uAimActive, 1f)
            GLES30.glUniform3f(ru.uAimPos, dragLimb.position.x, dragLimb.position.y, s.z)
            GLES30.glUniform1f(ru.uAimGrip, s.grip)
        } else {
            GLES30.glUniform1f(ru.uAimActive, 0f)
        }

        val style = RockPhotoStyles.forRouteId(field.route.id)
        val primaryTex = getOrLoadRockPhotoTexture(style.primaryResId)
        val secondaryTex = if (style.wetBaseHeight > 0.01f) getOrLoadRockPhotoTexture(style.secondaryResId) else primaryTex

        GLES30.glUniform1f(ru.uTexTileScale, style.tileScale)
        GLES30.glUniform1f(ru.uWetBaseHeight, style.wetBaseHeight)
        GLES30.glUniform1f(ru.uWetness, style.wetness)
        GLES30.glUniform1f(ru.uBumpStrength, style.bumpStrength)
        GLES30.glUniform3f(ru.uRockTint, style.tintR, style.tintG, style.tintB)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, primaryTex)
        GLES30.glUniform1i(ru.uRockTex, 0)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gripTexId)
        GLES30.glUniform1i(ru.uGripTex, 1)

        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, secondaryTex)
        GLES30.glUniform1i(ru.uRockMixTex, 2)

        cliffMesh?.draw()
    }

    private fun renderQuickdrawsAndAnchor(su: SolidUniforms, field: RockSurfaceField, snap: PhysicsSnapshot) {
        val targetBoltId = snap.ropeClip.nearbyBoltId
        val isFpvClip = snap.ropeClip.isHoldingRope
        for (bolt in snap.route.bolts) {
            val z = wallSurfaceZ(field, snap.environmentTheme, bolt.x, bolt.y)
            val isClipped = bolt.id in snap.clippedBoltIds
            val isTarget = bolt.id == targetBoltId && !isClipped
            val gateOnRight = if (isTarget) snap.ropeClip.quickdrawGateOnRight else ((bolt.id.hashCode() and 1) == 0)
            val gateSign = if (gateOnRight) 1f else -1f

            if (bolt.isAnchor) {
                drawSphere(su, Vec3(bolt.x - 0.14f, bolt.y, z + 0.06f), 0.055f, 0.80f, 0.82f, 0.84f, 0.14f)
                drawSphere(su, Vec3(bolt.x + 0.14f, bolt.y, z + 0.06f), 0.055f, 0.80f, 0.82f, 0.84f, 0.14f)
                drawCylSegment(su, Vec3(bolt.x - 0.14f, bolt.y, z + 0.06f), Vec3(bolt.x, bolt.y - 0.20f, z + 0.12f), 0.018f, 0.74f, 0.76f, 0.78f, 0.18f)
                drawCylSegment(su, Vec3(bolt.x + 0.14f, bolt.y, z + 0.06f), Vec3(bolt.x, bolt.y - 0.20f, z + 0.12f), 0.018f, 0.74f, 0.76f, 0.78f, 0.18f)
                val ringR = if (isTarget) 0.095f else 0.072f
                drawSphere(
                    su, Vec3(bolt.x, bolt.y - 0.22f, z + 0.13f), ringR,
                    if (isClipped) 0.24f else 0.94f,
                    if (isClipped) 0.78f else 0.72f,
                    if (isClipped) 0.45f else 0.24f,
                    0.18f
                )
            } else {
                // Detailed quickdraw ("Exe"): steel hanger bolt, flat colored sewn dogbone,
                // curved lower carabiner spine, and clearly visible bent gate (Schnapperöffnung)!
                val hanger = Vec3(bolt.x, bolt.y, z + 0.03f)
                drawEllipsoid(su, hanger, 0.048f, 0.034f, 0.018f, 0.74f, 0.76f, 0.79f, 0.18f)
                drawSphere(su, hanger + Vec3(0f, 0f, 0.016f), 0.018f, 0.52f, 0.54f, 0.58f, 0.22f)

                val topBiner = Vec3(bolt.x, bolt.y - 0.065f, z + 0.075f)
                val botBinerTop = Vec3(bolt.x, bolt.y - 0.19f, z + 0.13f)
                val botBinerBot = Vec3(bolt.x, bolt.y - 0.30f, z + 0.145f)

                // Top steel carabiner
                drawCylSegment(su, hanger + Vec3(0f, -0.01f, 0.02f), topBiner, 0.013f, 0.78f, 0.80f, 0.83f, 0.16f)

                // Flat sewn dogbone webbing sling
                val slingR = if (isClipped) 0.24f else if (isTarget) 0.94f else 0.84f
                val slingG = if (isClipped) 0.72f else if (isTarget) 0.56f else 0.38f
                val slingB = if (isClipped) 0.42f else if (isTarget) 0.14f else 0.18f
                val slingMid = (topBiner + botBinerTop) * 0.5f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, slingMid.x, slingMid.y, slingMid.z)
                Matrix.rotateM(modelMatrix, 0, -18f, 1f, 0f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.032f, 0.135f, 0.014f)
                drawSolidMesh(su, boxMesh!!, slingR, slingG, slingB, 0.86f)
                // Black rubber keeper sleeve on bottom of dogbone
                drawCylSegment(su, botBinerTop + Vec3(0f, 0.02f, -0.008f), botBinerTop + Vec3(0f, -0.015f, 0.004f), 0.021f, 0.12f, 0.13f, 0.15f, 0.92f)

                // Lower carabiner body: solid spine on (-gateSign) side, openable bent gate on (+gateSign) side!
                val bScale = if (isTarget && isFpvClip) 1.38f else if (isTarget) 1.15f else 1.0f
                val cMidY = (botBinerTop.y + botBinerBot.y) * 0.5f
                val cZ = botBinerBot.z
                val spineX = bolt.x - gateSign * 0.042f * bScale
                val noseX = bolt.x + gateSign * 0.042f * bScale
                val cTop = Vec3(bolt.x, cMidY + 0.062f * bScale, cZ)
                val cBot = Vec3(bolt.x, cMidY - 0.062f * bScale, cZ)
                val spTop = Vec3(spineX, cMidY + 0.038f * bScale, cZ)
                val spBot = Vec3(spineX, cMidY - 0.038f * bScale, cZ)
                val noseTop = Vec3(noseX, cMidY + 0.038f * bScale, cZ)
                val hingeBot = Vec3(noseX, cMidY - 0.038f * bScale, cZ)

                val metalR = if (isClipped) 0.28f else 0.78f
                val metalG = if (isClipped) 0.82f else 0.81f
                val metalB = if (isClipped) 0.48f else 0.85f
                val segR = 0.0115f * bScale
                // Solid anodized spine + top/bottom baskets
                drawCylSegment(su, cTop, spTop, segR, metalR, metalG, metalB, 0.16f)
                drawCylSegment(su, spTop, spBot, segR * 1.12f, metalR * 0.88f, metalG * 0.88f, metalB * 0.90f, 0.18f)
                drawCylSegment(su, spBot, cBot, segR, metalR, metalG, metalB, 0.16f)
                drawCylSegment(su, cTop, noseTop, segR, metalR, metalG, metalB, 0.16f)
                drawCylSegment(su, cBot, hingeBot, segR, metalR, metalG, metalB, 0.16f)

                // Bent wire/solid gate (Schnapper) — glows bright amber/green on the open side during FPV clipping!
                val gatePush = if (isTarget && isFpvClip) -gateSign * 0.024f * bScale else 0f
                val gateTip = noseTop + Vec3(gatePush, -0.008f * bScale, 0.008f)
                val gR = if (isClipped) 0.24f else if (isTarget) 0.98f else 0.92f
                val gG = if (isClipped) 0.85f else if (isTarget) 0.76f else 0.46f
                val gB = if (isClipped) 0.46f else if (isTarget) 0.18f else 0.16f
                drawCylSegment(su, hingeBot, gateTip, segR * 0.92f, gR, gG, gB, 0.20f)
                // Hinge rivet dot
                drawSphere(su, hingeBot, segR * 1.35f, 0.20f, 0.22f, 0.25f, 0.22f)

                // Subtle pulsing entry beacon right outside the Schnapperöffnung while holding rope in FPV!
                if (isTarget && isFpvClip) {
                    val pulse = 0.018f * kotlin.math.sin(snap.elapsedMs * 0.010f)
                    val entryDot = Vec3(noseX + gateSign * (0.095f + pulse), cMidY, cZ + 0.02f)
                    drawSphere(su, entryDot, 0.022f, 0.26f, 0.92f, 0.54f, 0.28f)
                    drawCylSegment(su, entryDot, Vec3(noseX + gateSign * 0.01f, cMidY, cZ), 0.008f, 0.26f, 0.92f, 0.54f, 0.28f)
                }
            }
        }
    }

    private fun renderIndoorColoredHolds(
        su: SolidUniforms,
        field: RockSurfaceField,
        snap: PhysicsSnapshot,
        activeId: String?
    ) {
        val maxY = field.worldHeight - 0.25f
        for (route in IndoorRoutes.allRoutes) {
            val isActive = (activeId == null) || (route.id == activeId)
            val dim = if (isActive) 1.0f else 0.48f
            val r = (if (isActive) route.r else route.r * dim + 0.18f).coerceIn(0f, 1f)
            val g = (if (isActive) route.g else route.g * dim + 0.18f).coerceIn(0f, 1f)
            val b = (if (isActive) route.b else route.b * dim + 0.18f).coerceIn(0f, 1f)
            for (hold in route.holds) {
                if (hold.y > maxY) continue
                val wz = wallSurfaceZ(field, snap.environmentTheme, hold.x, hold.y)
                val sx = hold.width * 0.44f
                val sy = hold.height * 0.44f
                val sz = when (hold.type) {
                    HoldType.JUG -> 0.115f
                    HoldType.LEDGE -> 0.088f
                    HoldType.PINCH -> 0.098f
                    HoldType.SLOPER -> 0.096f
                    HoldType.OVERHANG_HOLD -> 0.090f
                    HoldType.CRIMP -> 0.056f
                    HoldType.FOOTHOLD -> 0.048f
                }
                val mesh = when (hold.type) {
                    HoldType.JUG -> jugMesh
                    HoldType.LEDGE -> ledgeMesh
                    HoldType.PINCH -> pinchMesh
                    HoldType.CRIMP -> crimpMesh
                    HoldType.SLOPER -> sloperMesh
                    HoldType.FOOTHOLD -> footholdMesh
                    HoldType.OVERHANG_HOLD -> sidepullMesh
                } ?: continue

                // Subtle tight dark contact AO shadow rim tucked behind the hold (NO ugly white sticker halos!)
                su.bindNoTex()
                drawEllipsoid(
                    su,
                    Vec3(hold.x, hold.y - 0.012f, wz + 0.004f),
                    sx * 1.05f,
                    sy * 1.05f,
                    0.012f,
                    0.08f,
                    0.09f,
                    0.11f,
                    0.96f
                )

                // Draw real sculpted 3D hold with grainy polyurethane texture & chalk dust
                su.bindWorldTex(textures.holdResin, 2.8f, 0.58f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, hold.x, hold.y, wz + 0.006f)
                if (hold.rotationDeg != 0f) {
                    Matrix.rotateM(modelMatrix, 0, hold.rotationDeg, 0f, 0f, 1f)
                }
                Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
                val roughness = if (hold.type == HoldType.SLOPER) 0.48f else 0.72f
                drawSolidMesh(su, mesh, r, g, b, roughness)

                // Subtle metallic recessed hex-bolt socket inside the hold center
                su.bindNoTex()
                drawSphere(su, Vec3(hold.x, hold.y, wz + sz * 0.72f), 0.013f, 0.24f, 0.26f, 0.29f, 0.22f)
            }
        }
        su.bindNoTex()
    }

    private fun renderDynamicRope(su: SolidUniforms, field: RockSurfaceField, snap: PhysicsSnapshot) {
        val coreSag = (1f - snap.coreTension) * 0.18f
        val pelvisZ = wallSurfaceZ(field, snap.environmentTheme, snap.pelvis.x, snap.pelvis.y) + 0.24f + coreSag
        val tieIn = Vec3(snap.pelvis.x, snap.pelvis.y, pelvisZ)

        val taut = snap.ropeTension > 0.18f
        val rCol = if (taut) 0.96f else 0.88f
        val gCol = if (taut) 0.54f else 0.38f
        val bCol = if (taut) 0.22f else 0.16f

        val ropeTex = if (EnvironmentRenderer.isIndoor(snap.environmentTheme)) textures.ropeIndoor else textures.ropeOutdoor
        su.bindUvTex(ropeTex, 2.2f, 0.85f)

        if (snap.isTopRope) {
            // Top-Rope: rope runs UP from harness straight through top anchor pulley and back DOWN to the belay side!
            val anchor = snap.route.bolts.firstOrNull { it.isAnchor } ?: snap.route.bolts.lastOrNull()
            if (anchor != null) {
                val az = wallSurfaceZ(field, snap.environmentTheme, anchor.x, anchor.y) + 0.15f
                val pulley = Vec3(anchor.x, anchor.y - 0.16f, az)
                su.bindNoTex()
                drawSphere(su, pulley, 0.068f, 0.88f, 0.72f, 0.22f, 0.18f)
                su.bindUvTex(ropeTex, 2.2f, 0.85f)
                // Climber strand (tie-in -> top pulley)
                drawCylSegment(su, tieIn, pulley, 0.022f, rCol, gCol, bCol, 0.82f)
                // Belayer strand (top pulley -> ground belay side)
                val belayFoot = Vec3(anchor.x + 0.62f, 0.05f, wallSurfaceZ(field, snap.environmentTheme, anchor.x, 0.1f) + 0.52f)
                drawCylSegment(su, pulley, belayFoot, 0.020f, rCol * 0.92f, gCol * 0.92f, bCol * 0.92f, 0.84f)
            }
            su.bindNoTex()
            return
        }

        val clipped = snap.route.bolts.filter { it.id in snap.clippedBoltIds }.sortedByDescending { it.y }

        val pts = mutableListOf(tieIn)
        for (b in clipped) {
            pts += Vec3(b.x, b.y - 0.25f, wallSurfaceZ(field, snap.environmentTheme, b.x, b.y) + 0.15f)
        }
        val groundX = clipped.lastOrNull()?.x ?: snap.pelvis.x
        pts += Vec3(groundX + 0.1f, 0.0f, wallSurfaceZ(field, snap.environmentTheme, groundX, 0.1f) + 0.55f)

        for (i in 0 until pts.size - 1) {
            val a = pts[i]
            val b = pts[i + 1]
            val segs = if (taut) 2 else 4
            var prev = a
            for (s in 1..segs) {
                val t = s.toFloat() / segs
                val sag = if (taut) 0f else sin(t * PI.toFloat()) * 0.16f
                val p = Vec3(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t - sag, a.z + (b.z - a.z) * t + sag * 0.4f)
                drawCylSegment(su, prev, p, 0.020f, rCol, gCol, bCol, 0.85f)
                prev = p
            }
        }

        // Visual climbing rope loop lifted up in climber's hand when clipping a Quickdraw!
        val holdLimb = snap.ropeClip.holdingRopeLimb
        if (holdLimb != null) {
            val handPos = snap.limbs[holdLimb]?.position ?: snap.chest
            val hand3 = Vec3(handPos.x, handPos.y, wallSurfaceZ(field, snap.environmentTheme, handPos.x, handPos.y) + 0.18f)
            val mid = (tieIn + hand3) * 0.5f + Vec3(if (holdLimb.isLeft) -0.14f else 0.14f, -0.06f, 0.14f)
            drawCylSegment(su, tieIn, mid, 0.022f, 0.98f, 0.62f, 0.26f, 0.72f)
            drawCylSegment(su, mid, hand3, 0.022f, 0.98f, 0.62f, 0.26f, 0.72f)
            // Bite loop held right between fingers
            drawSphere(su, hand3, 0.055f, 0.98f, 0.74f, 0.28f, 0.5f)
        }
        su.bindNoTex()
    }

    /**
     * Draws a crisp subtle dotted 3D curved arc/hook path from the rope-holding hand to the Exe gate.
     */
    private fun renderRopeClipArcGuide(su: SolidUniforms, field: RockSurfaceField, snap: PhysicsSnapshot) {
        val rc = snap.ropeClip
        val holdLimb = rc.holdingRopeLimb ?: return
        val boltPos = rc.nearbyBoltPos ?: return
        val handPos = snap.limbs[holdLimb]?.position ?: return

        val start = Vec3(handPos.x, handPos.y, wallSurfaceZ(field, snap.environmentTheme, handPos.x, handPos.y) + 0.20f)
        val end = Vec3(boltPos.x, boltPos.y - 0.24f, wallSurfaceZ(field, snap.environmentTheme, boltPos.x, boltPos.y) + 0.20f)
        val sideSign = if (holdLimb.isLeft) -1f else 1f
        val control = Vec3((start.x + end.x) * 0.5f + sideSign * 0.36f, maxOf(start.y, end.y) + 0.16f, maxOf(start.z, end.z) + 0.16f)

        val dots = 7
        for (i in 1..dots) {
            val t = i.toFloat() / (dots + 1)
            val inv = 1f - t
            val p = start * (inv * inv) + control * (2f * inv * t) + end * (t * t)
            drawSphere(su, p, 0.024f, 0.96f, 0.80f, 0.32f, 0.3f)
        }
    }

    /**
     * Sculpted, anatomically accurate 3D human climber whose height, head proportion, muscle mass,
     * clothing (kid tee / swimwear / gym kit / pro alpine kit + helmet + harness) evolve across the Career!
     * Uses rigid torso-anchored neck/head, rounded shoulder girdle & pelvis/glutes, midpoint rock Z clearance,
     * and FPV translucency on torso/neck/head during quickdraw clipping so the carabiner stays 100% unobstructed.
     */
    private fun renderClimberHuman3D(
        su: SolidUniforms,
        field: RockSurfaceField,
        snap: PhysicsSnapshot,
        visual: CharacterVisualProfile?,
        isFpvClip: Boolean = false
    ) {
        val stage = visual?.lifeStage
        val app = visual?.appearance
        val hs = (visual?.heightScale ?: 1.0f).coerceIn(0.58f, 1.14f)
        val muscle = (visual?.muscleScale ?: 1.0f).coerceIn(0.62f, 1.48f)
        val limbBulk = (0.60f + muscle * 0.42f) * (0.72f + hs * 0.28f)
        val headMult = (stage?.headScale ?: 1.0f) * hs.coerceIn(0.76f, 1.06f)
        val wearsHarness = stage?.wearsHarness ?: snap.hasRope
        val isSwimwear = stage?.isSwimwear ?: false

        // Level 2 Cove celebration:
        val jumpT = snap.jumpAnimationProgress
        val isCheeringOrJumping = snap.environmentTheme == EnvironmentTheme.MEDITERRANEAN_COVE && jumpT > 0f
        val leapU = if (isCheeringOrJumping) ((jumpT - 0.38f) / 0.47f).coerceIn(0f, 1f) else 0f
        val plungeU = if (isCheeringOrJumping) ((jumpT - 0.85f) / 0.15f).coerceIn(0f, 1f) else 0f
        val cheerBounce = if (isCheeringOrJumping && jumpT < 0.38f) kotlin.math.abs(sin(jumpT * 28f)) * 0.12f else 0f
        val jumpArcY = when {
            !isCheeringOrJumping -> 0f
            jumpT < 0.38f -> cheerBounce
            else -> sin(leapU * PI.toFloat()) * 1.12f - leapU * leapU * 2.95f - plungeU * 0.75f
        }
        val jumpArcZ = when {
            !isCheeringOrJumping -> 0f
            jumpT < 0.38f -> 0.28f
            else -> 0.28f + leapU * 2.55f + plungeU * 0.22f
        }

        fun wallZ(x: Float, y: Float): Float = wallSurfaceZ(field, snap.environmentTheme, x, y)
        fun safeWallZ(x: Float, y: Float, clearance: Float): Float = wallZ(x, y) + clearance

        val basePelvisX = if (isCheeringOrJumping) 10.12f else snap.pelvis.x
        val basePelvisY = if (isCheeringOrJumping) 3.82f else snap.pelvis.y
        val baseChestX = if (isCheeringOrJumping) 10.12f else snap.chest.x
        val baseChestY = if (isCheeringOrJumping) (3.82f + 0.50f * hs) else snap.chest.y

        val hipSag = if (isCheeringOrJumping) 0f else (1f - snap.coreTension) * 0.16f
        val chestSag = if (isCheeringOrJumping) 0f else (1f - snap.coreTension) * 0.07f
        val pelvisZ = safeWallZ(basePelvisX, basePelvisY, 0.24f) + hipSag + jumpArcZ
        val chestZ = maxOf(
            safeWallZ(baseChestX, baseChestY, 0.22f) + chestSag + jumpArcZ,
            safeWallZ((basePelvisX + baseChestX) * 0.5f, (basePelvisY + baseChestY) * 0.5f, 0.20f) + jumpArcZ
        )

        val pelvis3 = Vec3(basePelvisX, basePelvisY + jumpArcY, pelvisZ)
        val rawChest3 = Vec3(baseChestX, baseChestY + jumpArcY, chestZ)
        // Rigid spine vector prevents chest/neck from ever stretching!
        val spineRaw = rawChest3 - pelvis3
        val spineLenRaw = spineRaw.length().coerceAtLeast(1e-4f)
        val spineDir = spineRaw * (1f / spineLenRaw)
        val chest3 = Vec3(rawChest3.x, rawChest3.y, maxOf(rawChest3.z, pelvis3.z - 0.10f))

        // Rigidly anchored neck & head along spineDir (completely fixes giraffe-neck bug!)
        val neckBase3 = chest3 + spineDir * (0.045f * hs)
        val headOffset = 0.105f * headMult + 0.045f * hs
        val rawHead3 = neckBase3 + spineDir * headOffset
        val head3 = Vec3(rawHead3.x, rawHead3.y, maxOf(rawHead3.z, safeWallZ(rawHead3.x, rawHead3.y, 0.18f) + jumpArcZ))
        val spineTiltZDeg = (-Math.toDegrees(kotlin.math.atan2(spineDir.x.toDouble(), spineDir.y.coerceAtLeast(0.15f).toDouble()))).toFloat().coerceIn(-45f, 45f)

        val pal = LowPolyCharacterRenderer.resolvePalette(
            characterId = visual?.characterId,
            appearance = app,
            stage = stage,
            fallbackHasHarness = snap.hasRope
        )
        val skinR = pal.skinR; val skinG = pal.skinG; val skinB = pal.skinB
        val shirtR = pal.shirtR; val shirtG = pal.shirtG; val shirtB = pal.shirtB
        val sleeveR = pal.sleeveR; val sleeveG = pal.sleeveG; val sleeveB = pal.sleeveB
        val pantR = pal.pantR; val pantG = pal.pantG; val pantB = pal.pantB
        val isProStage = pal.isProStage

        val torsoR = shirtR; val torsoG = shirtG; val torsoB = shirtB
        val bottomR = pantR; val bottomG = pantG; val bottomB = pantB

        val drawCharMesh: (GlMesh, Vec3, Float, Float, Float, Float, Float, Float, Float, Float) -> Unit = { mesh, p, sx, sy, sz, rotY, r, g, b, ro ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            drawSolidMesh(su, mesh, r, g, b, ro)
        }
        val drawTiltedCharMesh: (GlMesh, Vec3, Float, Float, Float, Float, Float, Float, Float, Float, Float) -> Unit = { mesh, p, sx, sy, sz, rotY, rotZ, r, g, b, ro ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
            if (rotY != 0f) Matrix.rotateM(modelMatrix, 0, rotY, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            drawSolidMesh(su, mesh, r, g, b, ro)
        }
        val drawCharBox: (Vec3, Float, Float, Float, Float, Float, Float, Float) -> Unit = { p, sx, sy, sz, r, g, b, ro ->
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            drawSolidMesh(su, boxMesh!!, r, g, b, ro)
        }
        val drawCharEll: (Vec3, Float, Float, Float, Float, Float, Float, Float) -> Unit = { p, rx, ry, rz, r, g, b, ro ->
            drawEllipsoid(su, p, rx, ry, rz, r, g, b, ro)
        }
        val drawCharCyl: (Vec3, Vec3, Float, Float, Float, Float, Float) -> Unit = { a, b, rad, r, g, bl, ro ->
            drawCylSegment(su, a, b, rad, r, g, bl, ro)
        }

        val pelvisBulk = 0.72f + hs * 0.28f
        val torsoBulk = (0.60f + muscle * 0.44f) * pelvisBulk
        val uArm = charMeshes.upperArm
        val fArm = charMeshes.forearm
        val thighM = charMeshes.thigh
        val calfM = charMeshes.calf
        val clippingLimb = snap.ropeClip.holdingRopeLimb

        // Helper to compute exact rigid 3D limb joints WITH rock-ridge midpoint clearance so limbs NEVER vanish inside the rock!
        fun solveLimb3D(type: LimbType): Triple<Vec3, Vec3, Vec3>? {
            val ls = snap.limbs[type] ?: return null
            val shakeOffX = if (ls.isShaking) sin(ls.shakePhase) * 0.06f else 0f
            val shakeOffY = if (ls.isShaking) cos(ls.shakePhase * 1.3f) * 0.03f else 0f

            val sideSign = if (type.isLeft) -1f else 1f
            val aZ = if (type.isHand) chestZ else pelvisZ
            val rawAnchor = when {
                isCheeringOrJumping && type.isHand -> chest3 + Vec3(sideSign * 0.19f * hs, -0.01f * hs, 0f)
                isCheeringOrJumping -> pelvis3 + Vec3(sideSign * 0.115f * hs, -0.04f * hs, 0f)
                else -> {
                    // Tuck socket slightly inside the rounded shoulder girdle / glutes so zero stuck-on gap shows!
                    val baseAnchor = if (type.isHand) chest3 else pelvis3
                    val rawA = Vec3(ls.anchorPoint.x, ls.anchorPoint.y + jumpArcY, aZ)
                    val offsetY = if (type.isHand) -0.015f * hs else -0.045f * hs
                    Vec3(
                        baseAnchor.x + (rawA.x - baseAnchor.x) * 0.90f,
                        rawA.y + offsetY,
                        aZ
                    )
                }
            }

            val tipX = ls.position.x + shakeOffX
            val tipY = ls.position.y + shakeOffY + jumpArcY
            val tipClear = if (ls.isDragging) 0.15f else 0.085f
            val rawTipZ = safeWallZ(tipX, tipY, tipClear) + jumpArcZ

            val jX = ls.jointPoint.x
            val jY = ls.jointPoint.y + jumpArcY
            val boneClear = if (type.isHand) 0.095f else 0.105f
            val midWallA = maxOf(
                wallZ((rawAnchor.x + jX) * 0.5f, (rawAnchor.y + jY) * 0.5f),
                wallZ(rawAnchor.x * 0.3f + jX * 0.7f, rawAnchor.y * 0.3f + jY * 0.7f)
            )
            val midWallB = maxOf(
                wallZ((jX + tipX) * 0.5f, (jY + tipY) * 0.5f),
                wallZ(jX * 0.7f + tipX * 0.3f, jY * 0.7f + tipY * 0.3f),
                wallZ(jX * 0.3f + tipX * 0.7f, jY * 0.3f + tipY * 0.7f)
            )
            val minJointZ = maxOf(
                safeWallZ(jX, jY, boneClear + 0.02f),
                midWallA + boneClear + 0.03f,
                midWallB + boneClear + 0.04f
            ) + jumpArcZ
            val rawJointZ = if (type.isHand) {
                maxOf((aZ + rawTipZ) * 0.5f + 0.07f, minJointZ)
            } else {
                maxOf((aZ + rawTipZ) * 0.5f + 0.045f, minJointZ)
            }

            val rawJoint3 = when {
                isCheeringOrJumping && type.isHand -> rawAnchor + Vec3(sideSign * 0.18f * hs, 0.34f * hs, 0.04f)
                isCheeringOrJumping && jumpT < 0.38f -> rawAnchor + Vec3(sideSign * 0.04f * hs, -0.46f * hs, 0.06f)
                isCheeringOrJumping -> rawAnchor + Vec3(sideSign * 0.12f * hs, -0.28f * hs, 0.22f)
                else -> Vec3(jX, jY, rawJointZ)
            }
            val rawTip3 = when {
                isCheeringOrJumping && type.isHand -> rawJoint3 + Vec3(sideSign * 0.08f * hs, 0.34f * hs, 0.02f)
                isCheeringOrJumping && jumpT < 0.38f -> rawJoint3 + Vec3(sideSign * 0.02f * hs, -0.44f * hs, -0.02f)
                isCheeringOrJumping -> rawJoint3 + Vec3(sideSign * 0.04f * hs, -0.36f * hs, -0.10f)
                else -> Vec3(tipX, tipY, rawTipZ)
            }

            // Exact rigid 3D bone lengths matching ClimbingPhysicsEngine!
            val lenA = (if (type.isHand) 0.39f else 0.48f) * hs
            val lenB = (if (type.isHand) 0.36f else 0.46f) * hs

            val vA = rawJoint3 - rawAnchor
            val dA = kotlin.math.sqrt(vA.x * vA.x + vA.y * vA.y + vA.z * vA.z).coerceAtLeast(1e-4f)
            var joint3 = rawAnchor + vA * (lenA / dA)
            // Guarantee joint stays outside rock ridges even after length clamp
            val jFinalMinZ = maxOf(
                safeWallZ(joint3.x, joint3.y, boneClear),
                wallZ((rawAnchor.x + joint3.x) * 0.5f, (rawAnchor.y + joint3.y) * 0.5f) + boneClear + 0.015f
            ) + jumpArcZ
            if (joint3.z < jFinalMinZ) {
                joint3 = Vec3(joint3.x, joint3.y, jFinalMinZ)
            }

            val vB = rawTip3 - joint3
            val dB = kotlin.math.sqrt(vB.x * vB.x + vB.y * vB.y + vB.z * vB.z).coerceAtLeast(1e-4f)
            var tip3 = joint3 + vB * (lenB / dB)
            val tFinalMinZ = maxOf(
                safeWallZ(tip3.x, tip3.y, tipClear * 0.85f),
                wallZ((joint3.x + tip3.x) * 0.5f, (joint3.y + tip3.y) * 0.5f) + boneClear * 0.85f
            ) + jumpArcZ
            if (tip3.z < tFinalMinZ) {
                tip3 = Vec3(tip3.x, tip3.y, tFinalMinZ)
            }
            return Triple(rawAnchor, joint3, tip3)
        }

        fun drawSingleLimb(type: LimbType, anchor3: Vec3, joint3: Vec3, tip3: Vec3) {
            val ls = snap.limbs[type] ?: return
            if (type.isHand) {
                if (uArm != null && fArm != null) {
                    val sleeveEnd = anchor3 + (joint3 - anchor3) * (if (isProStage) 0.94f else 0.48f)
                    if (!isSwimwear) {
                        drawTaperedSegment(su, uArm, anchor3, sleeveEnd, sleeveR, sleeveG, sleeveB, 0.86f, limbBulk * 1.14f)
                        drawTaperedSegment(su, uArm, sleeveEnd, joint3, if (isProStage) sleeveR else skinR, if (isProStage) sleeveG else skinG, if (isProStage) sleeveB else skinB, 0.80f, limbBulk)
                    } else {
                        drawTaperedSegment(su, uArm, anchor3, joint3, skinR, skinG, skinB, 0.78f, limbBulk)
                    }
                    // Rounded deltoid cap blending arm straight into shoulder girdle
                    drawSphere(su, anchor3, 0.068f * torsoBulk, if (isSwimwear) skinR else sleeveR, if (isSwimwear) skinG else sleeveG, if (isSwimwear) skinB else sleeveB, 0.86f)
                    // Connected elbow cap + Pro reinforced elbow patch
                    drawSphere(su, joint3, 0.050f * limbBulk, if (isProStage) 0.28f else skinR, if (isProStage) 0.24f else skinG, if (isProStage) 0.22f else skinB, 0.86f)
                    if (isProStage) {
                        val patchEnd = joint3 + (tip3 - joint3) * 0.26f
                        val cuffStart = joint3 + (tip3 - joint3) * 0.78f
                        drawTaperedSegment(su, fArm, joint3, patchEnd, 0.30f, 0.25f, 0.22f, 0.90f, limbBulk * 1.06f)
                        drawTaperedSegment(su, fArm, patchEnd, cuffStart, torsoR, torsoG, torsoB, 0.86f, limbBulk * 1.04f)
                        drawTaperedSegment(su, fArm, cuffStart, tip3, 0.16f, 0.18f, 0.21f, 0.86f, limbBulk * 0.98f)
                    } else {
                        drawTaperedSegment(su, fArm, joint3, tip3, skinR, skinG, skinB, 0.78f, limbBulk)
                    }
                }

                val hr: Float; val hg: Float; val hb: Float
                when {
                    ls.isShaking || ls.hasShakeBoost -> { hr = 0.94f; hg = 0.76f; hb = 0.34f }
                    ls.isLowStamina -> { hr = 0.86f; hg = 0.34f; hb = 0.28f }
                    else -> { hr = skinR * 1.04f; hg = skinG * 1.04f; hb = skinB * 1.06f }
                }
                LowPolyCharacterRenderer.drawHand(charMeshes, tip3, pelvisBulk, -1f, hr, hg, hb, drawCharMesh, drawCharBox)
            } else {
                val thighColR = if (isSwimwear) skinR else bottomR
                val thighColG = if (isSwimwear) skinG else bottomG
                val thighColB = if (isSwimwear) skinB else bottomB
                // Rounded hip/glute socket sphere blending thigh seamlessly into pelvisGlutes!
                drawSphere(su, anchor3, 0.086f * muscle * pelvisBulk, thighColR, thighColG, thighColB, 0.90f)
                if (thighM != null && calfM != null) {
                    val thighStart = if (wearsHarness) {
                        val loopEnd = anchor3 + (joint3 - anchor3) * 0.24f
                        drawTaperedSegment(su, thighM, anchor3, loopEnd, 0.10f, 0.11f, 0.13f, 0.92f, limbBulk * 1.12f)
                        loopEnd
                    } else anchor3
                    if (pal.isChildStage && !isSwimwear) {
                        val shortsEnd = anchor3 + (joint3 - anchor3) * 0.72f
                        drawTaperedSegment(su, thighM, thighStart, shortsEnd, thighColR, thighColG, thighColB, 0.90f, limbBulk * 1.10f)
                        drawTaperedSegment(su, thighM, shortsEnd, joint3, skinR, skinG, skinB, 0.80f, limbBulk * 0.94f)
                    } else {
                        drawTaperedSegment(su, thighM, thighStart, joint3, thighColR, thighColG, thighColB, 0.90f, limbBulk * 1.06f)
                    }
                    // Connected knee cap
                    val kneeColR = if (pal.isChildStage || isSwimwear) skinR else thighColR
                    val kneeColG = if (pal.isChildStage || isSwimwear) skinG else thighColG
                    val kneeColB = if (pal.isChildStage || isSwimwear) skinB else thighColB
                    drawSphere(su, joint3, 0.059f * limbBulk, kneeColR, kneeColG, kneeColB, 0.88f)
                    val calfR = if (pal.hasLongPants) bottomR * 0.92f else skinR
                    val calfG = if (pal.hasLongPants) bottomG * 0.92f else skinG
                    val calfB = if (pal.hasLongPants) bottomB * 0.92f else skinB
                    if (pal.hasLongPants) {
                        val cuffStart = joint3 + (tip3 - joint3) * 0.78f
                        drawTaperedSegment(su, calfM, joint3, cuffStart, calfR, calfG, calfB, 0.92f, limbBulk * 1.08f)
                        drawTaperedSegment(su, calfM, cuffStart, tip3, calfR * 0.84f, calfG * 0.84f, calfB * 0.84f, 0.92f, limbBulk * 1.18f)
                    } else {
                        drawTaperedSegment(su, calfM, joint3, tip3, calfR, calfG, calfB, 0.82f, limbBulk * 0.98f)
                    }
                }
                LowPolyCharacterRenderer.drawBoot(
                    meshes = charMeshes, footPos = tip3, pelvisBulk = pelvisBulk, forwardSignZ = -1f,
                    palette = pal, drawMesh = drawCharMesh, drawBox = drawCharBox
                )
            }
        }

        fun drawBodyTorsoAndHead() {
            // 1. Sculpted Pelvis & Rounded Glutes (buttocks bulge cleanly toward +Z camera!) + Harness
            val gluteMesh = charMeshes.pelvisGlutes
            if (gluteMesh != null) {
                drawTiltedCharMesh(
                    gluteMesh, pelvis3,
                    muscle * pelvisBulk * 0.96f, hs * 1.02f, muscle * pelvisBulk * 1.04f,
                    180f, spineTiltZDeg * 0.45f,
                    bottomR, bottomG, bottomB, 0.90f
                )
            } else {
                drawEllipsoid(su, pelvis3, 0.145f * muscle * pelvisBulk, 0.110f * hs, 0.105f * muscle * pelvisBulk, bottomR, bottomG, bottomB, 0.90f)
            }
            LowPolyCharacterRenderer.drawHarnessDetails(
                meshes = charMeshes, pelvis = pelvis3, hs = hs, muscle = muscle, pelvisBulk = pelvisBulk,
                bagSideZ = 1f, palette = pal,
                drawMesh = drawCharMesh, drawBox = drawCharBox, drawEllipsoid = drawCharEll, drawCyl = drawCharCyl
            )

            // 2. Sculpted Athletic V-Tapered Torso
            charMeshes.torso?.let { tm ->
                drawTaperedSegment(su, tm, pelvis3 + spineDir * (0.02f * hs), chest3, torsoR, torsoG, torsoB, 0.86f, torsoBulk)
            }
            if (isProStage) {
                LowPolyCharacterRenderer.drawProJacketDetails(
                    pelvis = pelvis3, chest = chest3, hs = hs, torsoBulk = torsoBulk, backSignZ = 1f,
                    drawBox = drawCharBox, drawCyl = drawCharCyl
                )
            }

            // 3. Sculpted Upper-Chest / Trapezius / Rounded Deltoid Shoulder Girdle!
            val shGirdle = charMeshes.shoulderGirdle
            val shR = if (isProStage) sleeveR else torsoR
            val shG = if (isProStage) sleeveG else torsoG
            val shB = if (isProStage) sleeveB else torsoB
            if (shGirdle != null) {
                drawTiltedCharMesh(
                    shGirdle, chest3 - spineDir * (0.02f * hs),
                    torsoBulk * 0.98f, hs * 1.02f, torsoBulk * 0.98f,
                    180f, spineTiltZDeg,
                    shR, shG, shB, 0.86f
                )
            } else {
                val lSh3 = chest3 + Vec3(-0.19f * hs, 0f, 0f)
                val rSh3 = chest3 + Vec3(0.19f * hs, 0f, 0f)
                drawCylSegment(su, lSh3, rSh3, 0.068f * torsoBulk, shR, shG, shB, 0.86f)
                drawSphere(su, lSh3, 0.072f * torsoBulk, sleeveR, sleeveG, sleeveB, 0.86f)
                drawSphere(su, rSh3, 0.072f * torsoBulk, sleeveR, sleeveG, sleeveB, 0.86f)
            }

            // 4. Short Rigid Neck & Cohesive Sculpted Head (jaw, nose, ears, hair cap, beard & helmet!)
            drawCylSegment(su, neckBase3, head3 - spineDir * (0.045f * headMult), 0.046f * pelvisBulk, skinR, skinG, skinB, 0.78f)
            LowPolyCharacterRenderer.drawDetailedHead(
                meshes = charMeshes, headPos = head3, headMult = headMult, faceSignZ = -1f, palette = pal,
                drawMesh = drawCharMesh, drawBox = drawCharBox, drawCyl = drawCharCyl
            )
        }

        val solvedLimbs = LimbType.entries.mapNotNull { t -> solveLimb3D(t)?.let { t to it } }

        if (isFpvClip) {
            // PASS 1 (OPAQUE): Draw legs, boots & the active clipping arm/hand crisp and 100% solid!
            GLES30.glUniform1f(su.uAlpha, 1f)
            for ((type, tri) in solvedLimbs) {
                if (!type.isHand || type == clippingLimb) {
                    drawSingleLimb(type, tri.first, tri.second, tri.third)
                }
            }

            // PASS 2 (TRANSLUCENT): Fade torso, pelvis, neck, head & non-clipping arm so the quickdraw stays unobstructed!
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            GLES30.glUniform1f(su.uAlpha, 0.22f)
            for ((type, tri) in solvedLimbs) {
                if (type.isHand && type != clippingLimb) {
                    drawSingleLimb(type, tri.first, tri.second, tri.third)
                }
            }
            drawBodyTorsoAndHead()
            GLES30.glDepthMask(true)
            GLES30.glUniform1f(su.uAlpha, 1f)
            GLES30.glDisable(GLES30.GL_BLEND)
        } else {
            drawBodyTorsoAndHead()
            for ((type, tri) in solvedLimbs) {
                drawSingleLimb(type, tri.first, tri.second, tri.third)
            }
        }
    }

    private fun renderParticles(su: SolidUniforms, field: RockSurfaceField, snap: PhysicsSnapshot) {
        val count = snap.particles.size.coerceAtMost(28)
        for (i in 0 until count) {
            val p = snap.particles[i]
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            GLES30.glUniform1f(su.uAlpha, alpha * if (p.kind == ParticleKind.CHALK) 0.48f else 0.90f)
            val pz = wallSurfaceZ(field, snap.environmentTheme, p.position.x, p.position.y) + 0.18f
            val pos = Vec3(p.position.x, p.position.y, pz)
            when (p.kind) {
                ParticleKind.CHALK -> drawPuff(su, pos, p.radius * 1.15f, 0.94f, 0.93f, 0.90f)
                ParticleKind.PEBBLE -> drawPuff(su, pos, p.radius * 0.7f, 0.34f, 0.31f, 0.28f)
                ParticleKind.SPARK -> drawPuff(su, pos, p.radius * 0.85f, 0.96f, 0.78f, 0.34f)
            }
        }
    }

    private fun wallSurfaceZ(field: RockSurfaceField, theme: EnvironmentTheme, x: Float, y: Float): Float = when {
        theme == EnvironmentTheme.PLAYGROUND_PYRAMID -> 0.04f
        EnvironmentRenderer.isIndoor(theme) -> 0.035f
        else -> field.surfaceZ(x, y)
    }

    private fun setSolidGlobals(su: SolidUniforms, alpha: Float) {
        GLES30.glUniform3f(su.uCamPos, lastCamPos.x, lastCamPos.y, lastCamPos.z)
        GLES30.glUniform3f(su.uSunDir, sunDir.x, sunDir.y, sunDir.z)
        GLES30.glUniform1f(su.uAlpha, alpha)
    }

    private fun drawSphere(su: SolidUniforms, pos: Vec3, radius: Float, r: Float, g: Float, b: Float, roughness: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.scaleM(modelMatrix, 0, radius, radius, radius)
        drawSolidMesh(su, sphereMesh!!, r, g, b, roughness)
    }

    private fun drawEllipsoid(su: SolidUniforms, pos: Vec3, rx: Float, ry: Float, rz: Float, r: Float, g: Float, b: Float, roughness: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.scaleM(modelMatrix, 0, rx, ry, rz)
        drawSolidMesh(su, sphereMesh!!, r, g, b, roughness)
    }

    private fun drawPuff(su: SolidUniforms, pos: Vec3, radius: Float, r: Float, g: Float, b: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.scaleM(modelMatrix, 0, radius, radius, radius)
        drawSolidMesh(su, puffMesh!!, r, g, b, 1.0f)
    }

    private fun drawCylSegment(su: SolidUniforms, from: Vec3, to: Vec3, radius: Float, r: Float, g: Float, b: Float, roughness: Float) {
        val diff = to - from
        val len = diff.length()
        if (len < 1e-4f) return
        val dir = diff * (1f / len)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, from.x, from.y, from.z)
        orientYTo(dir)
        Matrix.scaleM(modelMatrix, 0, radius, len, radius)
        drawSolidMesh(su, cylinderMesh!!, r, g, b, roughness)
    }

    private fun drawTaperedSegment(
        su: SolidUniforms,
        mesh: GlMesh,
        from: Vec3,
        to: Vec3,
        r: Float,
        g: Float,
        b: Float,
        roughness: Float,
        thicknessScale: Float = 1f
    ) {
        val diff = to - from
        val len = diff.length()
        if (len < 1e-4f) return
        val dir = diff * (1f / len)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, from.x, from.y, from.z)
        orientYTo(dir)
        Matrix.scaleM(modelMatrix, 0, thicknessScale, len, thicknessScale)
        drawSolidMesh(su, mesh, r, g, b, roughness)
    }

    private fun orientYTo(dir: Vec3) {
        val dot = dir.y.coerceIn(-1f, 1f)
        if (dot < -0.9999f) {
            Matrix.rotateM(modelMatrix, 0, 180f, 1f, 0f, 0f)
        } else if (dot < 0.9999f) {
            val angleDeg = Math.toDegrees(acos(dot.toDouble())).toFloat()
            Matrix.rotateM(modelMatrix, 0, angleDeg, dir.z, 0f, -dir.x)
        }
    }

    private data class TriPanel(
        val mesh: GlMesh,
        val r: Float,
        val g: Float,
        val b: Float
    )

    private fun drawPineTree(su: SolidUniforms, pos: Vec3, scale: Float) {
        val cm = coneMesh ?: return
        // Brown wooden trunk
        drawCylSegment(su, pos, pos + Vec3(0f, 0.65f * scale, 0f), 0.10f * scale, 0.32f, 0.21f, 0.13f, 0.95f)
        // 3 stacked low-poly faceted pine cone tiers
        val tiers = listOf(
            Triple(0.55f, 0.76f, Triple(0.16f, 0.36f, 0.18f)),
            Triple(1.08f, 0.60f, Triple(0.20f, 0.42f, 0.20f)),
            Triple(1.56f, 0.42f, Triple(0.26f, 0.48f, 0.22f))
        )
        for ((yOff, rad, col) in tiers) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pos.x, pos.y + yOff * scale, pos.z)
            Matrix.scaleM(modelMatrix, 0, rad * scale, 0.88f * scale, rad * scale)
            drawSolidMesh(su, cm, col.first, col.second, col.third, 0.92f)
        }
    }

    private fun drawCloud(su: SolidUniforms, pos: Vec3, scale: Float) {
        drawEllipsoid(su, pos, 0.95f * scale, 0.42f * scale, 0.45f * scale, 0.96f, 0.97f, 0.99f, 1.0f)
        drawEllipsoid(su, pos + Vec3(-0.56f * scale, -0.06f * scale, 0.05f), 0.58f * scale, 0.34f * scale, 0.38f * scale, 0.94f, 0.96f, 0.98f, 1.0f)
        drawEllipsoid(su, pos + Vec3(0.58f * scale, -0.04f * scale, -0.04f), 0.62f * scale, 0.36f * scale, 0.38f * scale, 0.95f, 0.97f, 0.99f, 1.0f)
        drawEllipsoid(su, pos + Vec3(0.12f * scale, 0.24f * scale, 0.02f), 0.52f * scale, 0.32f * scale, 0.34f * scale, 0.98f, 0.99f, 1.00f, 1.0f)
    }

    private fun ensureTriangulatedWall(w: Float, h: Float, isLeadArena: Boolean) {
        val key = "${w.toInt()}_${h.toInt()}_${if (isLeadArena) 1 else 0}"
        if (key == triWallDimsKey && triWallMeshes.isNotEmpty()) return
        triWallMeshes.forEach { it.mesh.release() }
        triWallDimsKey = key

        val palette = if (isLeadArena) {
            listOf(
                Triple(0.24f, 0.28f, 0.35f),
                Triple(0.32f, 0.34f, 0.38f),
                Triple(0.20f, 0.26f, 0.34f),
                Triple(0.42f, 0.38f, 0.32f),
                Triple(0.28f, 0.32f, 0.30f)
            )
        } else {
            // Warm taupe, pale sand, olive-grey, slate-blue & dark steel-blue matching reference top-left!
            listOf(
                Triple(0.70f, 0.62f, 0.50f),
                Triple(0.56f, 0.50f, 0.42f),
                Triple(0.46f, 0.49f, 0.42f),
                Triple(0.32f, 0.42f, 0.52f),
                Triple(0.24f, 0.34f, 0.46f)
            )
        }

        val cols = 4
        val rows = 4
        val dx = w / cols
        val dy = h / rows
        val built = mutableListOf<TriPanel>()
        var idx = 0
        for (ry in 0 until rows) {
            for (cx in 0 until cols) {
                fun jittered(ix: Int, iy: Int): Vec3 {
                    val isEdgeX = ix == 0 || ix == cols
                    val isEdgeY = iy == 0 || iy == rows
                    val jx = if (isEdgeX) 0f else sin((ix * 13 + iy * 7).toFloat()) * dx * 0.16f
                    val jy = if (isEdgeY) 0f else cos((ix * 5 + iy * 17).toFloat()) * dy * 0.14f
                    val jz = if (isEdgeX || isEdgeY) 0.02f else 0.02f + kotlin.math.abs(sin((ix * 3 + iy * 11).toFloat())) * 0.025f
                    return Vec3(ix * dx + jx, iy * dy + jy, jz)
                }
                val bl = jittered(cx, ry)
                val br = jittered(cx + 1, ry)
                val tl = jittered(cx, ry + 1)
                val tr = jittered(cx + 1, ry + 1)
                val flip = ((cx + ry) and 1) == 0
                val c1 = palette[(idx++) % palette.size]
                val c2 = palette[(idx++) % palette.size]
                if (flip) {
                    built += TriPanel(GlMesh(MeshBuilders.buildTriangle(bl, br, tr)), c1.first, c1.second, c1.third)
                    built += TriPanel(GlMesh(MeshBuilders.buildTriangle(bl, tr, tl)), c2.first, c2.second, c2.third)
                } else {
                    built += TriPanel(GlMesh(MeshBuilders.buildTriangle(bl, br, tl)), c1.first, c1.second, c1.third)
                    built += TriPanel(GlMesh(MeshBuilders.buildTriangle(br, tr, tl)), c2.first, c2.second, c2.third)
                }
            }
        }
        triWallMeshes = built
    }

    private fun drawTriangulatedIndoorWall(su: SolidUniforms, w: Float, h: Float, isLeadArena: Boolean) {
        ensureTriangulatedWall(w, h, isLeadArena)
        // Recessed dark seam plane behind panels so crisp panel gaps show between triangles
        su.bindNoTex()
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, w * 0.5f, h * 0.5f, -0.02f)
        Matrix.scaleM(modelMatrix, 0, w + 0.1f, h + 0.1f, 0.04f)
        drawSolidMesh(su, boxMesh!!, 0.10f, 0.11f, 0.13f, 0.98f)

        // Mix Bild 2 perforated M10 T-nut plywood panels & matte unperforated friction panels!
        Matrix.setIdentityM(modelMatrix, 0)
        triWallMeshes.forEachIndexed { i, p ->
            val texId = if ((i % 3) != 0) textures.plywoodTnut else textures.plywoodPlain
            su.bindWorldTex(texId, 0.72f, 0.72f)
            drawSolidMesh(su, p.mesh, p.r, p.g, p.b, 0.90f)
        }
        su.bindNoTex()
    }

    private fun drawSolidMesh(su: SolidUniforms, mesh: GlMesh, r: Float, g: Float, b: Float, roughness: Float) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(su.uMVP, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(su.uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform3f(su.uColor, r, g, b)
        GLES30.glUniform1f(su.uRoughness, roughness)
        mesh.draw()
    }

    private fun getOrLoadRockPhotoTexture(resId: Int): Int {
        rockPhotoTexIds[resId]?.let { return it }
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        val texId = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)

        val bmp = BitmapFactory.decodeResource(context.resources, resId, opts)
        if (bmp != null) {
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
            GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
            bmp.recycle()
        }
        rockPhotoTexIds[resId] = texId
        return texId
    }

    private fun initGripTexture(field: RockSurfaceField) {
        if (gripTexId == 0) {
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            gripTexId = ids[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gripTexId)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        }
        val buf = ByteBuffer.allocateDirect(field.rgbaBytes.size).order(ByteOrder.nativeOrder())
        buf.put(field.rgbaBytes)
        buf.position(0)
        gripBuffer = buf

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gripTexId)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA,
            field.mapWidth, field.mapHeight, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf
        )
        field.markTextureUploaded()
    }

    private fun uploadGripTexture(field: RockSurfaceField) {
        val buf = gripBuffer ?: return
        if (buf.capacity() != field.rgbaBytes.size) {
            initGripTexture(field)
            return
        }
        buf.position(0)
        buf.put(field.rgbaBytes)
        buf.position(0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, gripTexId)
        GLES30.glTexSubImage2D(
            GLES30.GL_TEXTURE_2D, 0, 0, 0,
            field.mapWidth, field.mapHeight,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buf
        )
    }
}
