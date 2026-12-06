package com.example.engine.render

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.engine.creature.CreatureRenderData
import com.example.engine.creature.CreatureSpecies
import com.example.engine.world.ChunkCoord
import com.example.engine.world.ChunkData
import com.example.engine.world.ChunkMeshData
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.IntBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ChunkGpuBuffers(
    val coord: ChunkCoord,
    val opaqueVao: Int,
    val opaqueVbo: Int,
    val opaqueIbo: Int,
    val opaqueIndexCount: Int,
    val translucentVao: Int,
    val translucentVbo: Int,
    val translucentIbo: Int,
    val translucentIndexCount: Int
)

data class RenderSnapshot(
    val cameraX: Float = 0f,
    val cameraY: Float = 60f,
    val cameraZ: Float = 0f,
    val yawRad: Float = 0f,
    val pitchRad: Float = 0f,
    val fovDegrees: Float = 72f,
    val timeOfDay: Float = 0.25f, // 0..1 (0.25 = morning, 0.5 = noon, 0.75 = sunset, 0.0 = midnight)
    val renderDistanceChunks: Int = 5,
    val targetFps: Int = 60,
    val isThirdPerson: Boolean = false,
    val playerX: Float = 0f,
    val playerY: Float = 60f,
    val playerZ: Float = 0f,
    val playerYawRad: Float = 0f,
    val walkPhase: Float = 0f,
    val hasTargetBlock: Boolean = false,
    val targetX: Int = 0,
    val targetY: Int = 0,
    val targetZ: Int = 0,
    val breakProgress: Float = 0f,
    val creatures: List<CreatureRenderData> = emptyList()
)

class VoxelRenderer(
    private val onTickFrame: (dtSeconds: Float) -> RenderSnapshot,
    private val onFpsMeasured: (fps: Int) -> Unit
) : GLSurfaceView.Renderer {

    private var terrainShader: ShaderProgram? = null
    private var skyShader: ShaderProgram? = null
    private var simpleShader: ShaderProgram? = null
    private var atlasTextureId = 0

    private var skyVao = 0
    private var skyVbo = 0
    private var boxWireVao = 0
    private var boxWireVbo = 0
    private var unitCubeVao = 0
    private var unitCubeVbo = 0

    private val gpuChunks = ConcurrentHashMap<ChunkCoord, ChunkGpuBuffers>()
    private val pendingUploads = ConcurrentLinkedQueue<Pair<ChunkCoord, ChunkMeshData>>()
    private val pendingRemovals = ConcurrentLinkedQueue<ChunkCoord>()

    private val frustum = FrustumCuller()
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var viewportWidth = 1280
    private var viewportHeight = 720
    private var lastFrameNanos = System.nanoTime()
    private var fpsTimer = 0f
    private var fpsFrames = 0
    private var elapsedTime = 0f

    fun enqueueMeshUpload(coord: ChunkCoord, meshData: ChunkMeshData) {
        pendingUploads.add(coord to meshData)
    }

    fun enqueueChunkUnload(coord: ChunkCoord) {
        pendingRemovals.add(coord)
    }

    fun clearAllChunkMeshes() {
        pendingUploads.clear()
        pendingRemovals.addAll(gpuChunks.keys)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glClearColor(0.08f, 0.11f, 0.10f, 1f)

        terrainShader = ShaderProgram(ShaderProgram.TERRAIN_VERT, ShaderProgram.TERRAIN_FRAG)
        skyShader = ShaderProgram(ShaderProgram.SKY_VERT, ShaderProgram.SKY_FRAG)
        simpleShader = ShaderProgram(ShaderProgram.SIMPLE_VERT, ShaderProgram.SIMPLE_FRAG)

        atlasTextureId = uploadAtlasTexture(ProceduralTextureAtlas.createAtlasBitmap())
        initSkyQuad()
        initWireBox()
        initUnitCube()
        gpuChunks.clear()
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES30.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val rawDt = ((now - lastFrameNanos) / 1_000_000_000.0).toFloat()
        lastFrameNanos = now
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        elapsedTime += dt

        fpsTimer += rawDt
        fpsFrames++
        if (fpsTimer >= 0.75f) {
            onFpsMeasured((fpsFrames / fpsTimer).toInt())
            fpsTimer = 0f
            fpsFrames = 0
        }

        val snap = onTickFrame(dt)

        processRemovals()
        processUploads(maxPerFrame = 4)

        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        val farPlane = (snap.renderDistanceChunks * 16f + 48f).coerceAtLeast(96f)
        Matrix.perspectiveM(projMatrix, 0, snap.fovDegrees, aspect, 0.12f, farPlane)

        val lookX = cos(snap.pitchRad) * sin(snap.yawRad)
        val lookY = sin(snap.pitchRad)
        val lookZ = -cos(snap.pitchRad) * cos(snap.yawRad)
        Matrix.setLookAtM(
            viewMatrix, 0,
            snap.cameraX, snap.cameraY, snap.cameraZ,
            snap.cameraX + lookX, snap.cameraY + lookY, snap.cameraZ + lookZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.invertM(invVpMatrix, 0, vpMatrix, 0)
        frustum.update(vpMatrix)

        // Atmosphere & Day/Night cycle
        val angle = (snap.timeOfDay - 0.25f) * (2f * PI.toFloat())
        val sunDirX = cos(angle) * 0.7f
        val sunDirY = sin(angle)
        val sunDirZ = 0.4f
        val dayFactor = ((sunDirY + 0.25f) / 1.25f).coerceIn(0f, 1f)
        val duskFactor = (1f - kotlin.math.abs(sunDirY) * 3.5f).coerceIn(0f, 1f)
        val nightFactor = (1f - dayFactor * 1.4f).coerceIn(0f, 1f)

        val zenithR = lerp(0.04f, 0.24f, dayFactor) + duskFactor * 0.10f
        val zenithG = lerp(0.06f, 0.42f, dayFactor)
        val zenithB = lerp(0.11f, 0.56f, dayFactor)

        val horizonR = lerp(0.08f, 0.49f, dayFactor) + duskFactor * 0.24f
        val horizonG = lerp(0.10f, 0.56f, dayFactor) + duskFactor * 0.08f
        val horizonB = lerp(0.14f, 0.54f, dayFactor) - duskFactor * 0.12f

        val sunR = lerp(0.18f, 0.96f, dayFactor) + duskFactor * 0.08f
        val sunG = lerp(0.20f, 0.90f, dayFactor) - duskFactor * 0.16f
        val sunB = lerp(0.30f, 0.78f, dayFactor) - duskFactor * 0.28f

        val ambR = lerp(0.15f, 0.42f, dayFactor)
        val ambG = lerp(0.17f, 0.45f, dayFactor)
        val ambB = lerp(0.24f, 0.44f, dayFactor)

        // Deep atmospheric fog tuned to render distance
        val fogDensity = (1.65f / farPlane).coerceIn(0.008f, 0.028f)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Sky Dome
        renderSky(
            zenithR, zenithG, zenithB,
            horizonR, horizonG, horizonB,
            sunDirX, sunDirY, sunDirZ,
            nightFactor
        )

        // Collect visible chunks sorted roughly front-to-back
        val pCx = ChunkData.worldToChunk(snap.cameraX.toInt())
        val pCz = ChunkData.worldToChunk(snap.cameraZ.toInt())
        val visibleChunks = ArrayList<ChunkGpuBuffers>(gpuChunks.size)
        for (buf in gpuChunks.values) {
            val dx = kotlin.math.abs(buf.coord.cx - pCx)
            val dz = kotlin.math.abs(buf.coord.cz - pCz)
            if (dx > snap.renderDistanceChunks || dz > snap.renderDistanceChunks) continue
            val minX = buf.coord.cx * 16f
            val minZ = buf.coord.cz * 16f
            if (frustum.isBoxVisible(minX, 0f, minZ, minX + 16f, 128f, minZ + 16f)) {
                visibleChunks.add(buf)
            }
        }

        // 2. Opaque Chunks
        val ts = terrainShader ?: return
        ts.use()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTextureId)
        GLES30.glUniform1i(ts.uniformLocation("uAtlas"), 0)
        GLES30.glUniformMatrix4fv(ts.uniformLocation("uViewProj"), 1, false, vpMatrix, 0)
        GLES30.glUniform3f(ts.uniformLocation("uCameraPos"), snap.cameraX, snap.cameraY, snap.cameraZ)
        GLES30.glUniform3f(ts.uniformLocation("uSunDir"), sunDirX, sunDirY, sunDirZ)
        GLES30.glUniform3f(ts.uniformLocation("uSunColor"), sunR, sunG, sunB)
        GLES30.glUniform3f(ts.uniformLocation("uAmbientColor"), ambR, ambG, ambB)
        GLES30.glUniform3f(ts.uniformLocation("uFogColor"), horizonR, horizonG, horizonB)
        GLES30.glUniform1f(ts.uniformLocation("uFogDensity"), fogDensity)
        GLES30.glUniform1f(ts.uniformLocation("uTime"), elapsedTime)
        GLES30.glUniform1f(ts.uniformLocation("uIsTranslucent"), 0f)

        val chunkOffsetLoc = ts.uniformLocation("uChunkOffset")
        for (buf in visibleChunks) {
            if (buf.opaqueIndexCount <= 0) continue
            GLES30.glUniform3f(chunkOffsetLoc, buf.coord.cx * 16f, 0f, buf.coord.cz * 16f)
            GLES30.glBindVertexArray(buf.opaqueVao)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, buf.opaqueIndexCount, GLES30.GL_UNSIGNED_INT, 0)
        }
        GLES30.glBindVertexArray(0)

        // 3. Third-person Player Voxel Avatar
        if (snap.isThirdPerson) {
            renderPlayerAvatar(snap)
        }

        // 3b. Original 3D Voxel Wildlife
        if (snap.creatures.isNotEmpty()) {
            renderCreatures(snap.creatures, dayFactor)
        }

        // 4. Translucent Pass (Water & Glass)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        ts.use()
        GLES30.glUniform1f(ts.uniformLocation("uIsTranslucent"), 1f)
        for (buf in visibleChunks) {
            if (buf.translucentIndexCount <= 0) continue
            GLES30.glUniform3f(chunkOffsetLoc, buf.coord.cx * 16f, 0f, buf.coord.cz * 16f)
            GLES30.glBindVertexArray(buf.translucentVao)
            GLES30.glDrawElements(GLES30.GL_TRIANGLES, buf.translucentIndexCount, GLES30.GL_UNSIGNED_INT, 0)
        }
        GLES30.glBindVertexArray(0)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)

        // 5. Target Block Outline & Break Progress
        if (snap.hasTargetBlock) {
            renderTargetOutline(snap.targetX, snap.targetY, snap.targetZ, snap.breakProgress)
        }

        // Frame pacing for 30 FPS Low preset / battery saving
        if (snap.targetFps <= 35) {
            val frameMs = (System.nanoTime() - now) / 1_000_000L
            val sleepMs = 33L - frameMs
            if (sleepMs > 1L) {
                try {
                    Thread.sleep(sleepMs)
                } catch (_: InterruptedException) {
                }
            }
        }
    }

    private fun renderSky(
        zr: Float, zg: Float, zb: Float,
        hr: Float, hg: Float, hb: Float,
        sdx: Float, sdy: Float, sdz: Float,
        nightFactor: Float
    ) {
        val ss = skyShader ?: return
        GLES30.glDepthMask(false)
        GLES30.glDisable(GLES30.GL_CULL_FACE)
        ss.use()
        GLES30.glUniformMatrix4fv(ss.uniformLocation("uInvViewProj"), 1, false, invVpMatrix, 0)
        GLES30.glUniform3f(ss.uniformLocation("uZenithColor"), zr, zg, zb)
        GLES30.glUniform3f(ss.uniformLocation("uHorizonColor"), hr, hg, hb)
        GLES30.glUniform3f(ss.uniformLocation("uSunDir"), sdx, sdy, sdz)
        GLES30.glUniform1f(ss.uniformLocation("uNightFactor"), nightFactor)
        GLES30.glUniform1f(ss.uniformLocation("uTime"), elapsedTime)

        GLES30.glBindVertexArray(skyVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glDepthMask(true)
    }

    private fun renderTargetOutline(bx: Int, by: Int, bz: Int, breakProgress: Float) {
        val sp = simpleShader ?: return
        sp.use()
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, bx - 0.004f, by - 0.004f, bz - 0.004f)
        Matrix.scaleM(modelMatrix, 0, 1.008f, 1.008f, 1.008f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES30.glUniformMatrix4fv(sp.uniformLocation("uModelViewProj"), 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(sp.uniformLocation("uColor"), 0.96f, 0.78f, 0.35f, 0.92f)
        GLES30.glLineWidth(3.0f)
        GLES30.glBindVertexArray(boxWireVao)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
        GLES30.glBindVertexArray(0)

        if (breakProgress > 0.02f) {
            val s = 1.006f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, bx + 0.5f, by + 0.5f, bz + 0.5f)
            Matrix.scaleM(modelMatrix, 0, s, s, s)
            Matrix.translateM(modelMatrix, 0, -0.5f, -0.5f, -0.5f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(sp.uniformLocation("uModelViewProj"), 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(sp.uniformLocation("uColor"), 0.12f, 0.09f, 0.07f, 0.2f + breakProgress * 0.55f)
            GLES30.glBindVertexArray(unitCubeVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
            GLES30.glBindVertexArray(0)
        }
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderPlayerAvatar(snap: RenderSnapshot) {
        val sp = simpleShader ?: return
        sp.use()
        val mvpLoc = sp.uniformLocation("uModelViewProj")
        val colorLoc = sp.uniformLocation("uColor")

        val yawDeg = Math.toDegrees(-snap.playerYawRad.toDouble()).toFloat()
        val swing = sin(snap.walkPhase) * 28f

        fun drawPart(
            ox: Float, oy: Float, oz: Float,
            sx: Float, sy: Float, sz: Float,
            rotX: Float, pivotY: Float,
            r: Float, g: Float, b: Float
        ) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, snap.playerX, snap.playerY, snap.playerZ)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, ox, oy + pivotY, oz)
            if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, -sx * 0.5f, -pivotY, -sz * 0.5f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(colorLoc, r, g, b, 1f)
            GLES30.glBindVertexArray(unitCubeVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        }

        // Boots & Legs (earthy timber brown)
        drawPart(-0.12f, 0.0f, 0f, 0.22f, 0.68f, 0.22f, swing, 0.68f, 0.36f, 0.26f, 0.19f)
        drawPart(0.12f, 0.0f, 0f, 0.22f, 0.68f, 0.22f, -swing, 0.68f, 0.36f, 0.26f, 0.19f)
        // Explorer Tunic Torso (moss green)
        drawPart(0f, 0.68f, 0f, 0.48f, 0.68f, 0.26f, 0f, 0f, 0.29f, 0.49f, 0.33f)
        // Travel Pack (warm leather)
        drawPart(0f, 0.74f, 0.19f, 0.36f, 0.46f, 0.16f, 0f, 0f, 0.56f, 0.39f, 0.22f)
        // Arms
        drawPart(-0.34f, 0.68f, 0f, 0.18f, 0.64f, 0.18f, -swing * 0.8f, 0.64f, 0.78f, 0.64f, 0.50f)
        drawPart(0.34f, 0.68f, 0f, 0.18f, 0.64f, 0.18f, swing * 0.8f, 0.64f, 0.78f, 0.64f, 0.50f)
        // Head & Hood
        drawPart(0f, 1.36f, 0f, 0.42f, 0.42f, 0.42f, 0f, 0f, 0.82f, 0.68f, 0.55f)
        GLES30.glBindVertexArray(0)
    }

    private fun renderCreatures(creatures: List<CreatureRenderData>, dayFactor: Float) {
        val sp = simpleShader ?: return
        sp.use()
        val mvpLoc = sp.uniformLocation("uModelViewProj")
        val colorLoc = sp.uniformLocation("uColor")
        val lightScale = 0.35f + 0.65f * dayFactor

        fun drawBox(
            cx: Float, cy: Float, cz: Float, yawDeg: Float,
            ox: Float, oy: Float, oz: Float,
            sx: Float, sy: Float, sz: Float,
            rotX: Float, rotZ: Float, pivotY: Float,
            r: Float, g: Float, b: Float, flash: Boolean
        ) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cx, cy, cz)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, ox, oy + pivotY, oz)
            if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
            if (rotZ != 0f) Matrix.rotateM(modelMatrix, 0, rotZ, 0f, 0f, 1f)
            Matrix.translateM(modelMatrix, 0, -sx * 0.5f, -pivotY, -sz * 0.5f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            val fr = if (flash) 0.96f else r * lightScale
            val fg = if (flash) 0.52f else g * lightScale
            val fb = if (flash) 0.38f else b * lightScale
            GLES30.glUniform4f(colorLoc, fr, fg, fb, 1f)
            GLES30.glBindVertexArray(unitCubeVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        }

        for (c in creatures) {
            val yawDeg = Math.toDegrees(-c.yawRad.toDouble()).toFloat()
            val swing = sin(c.walkPhase) * 26f
            val f = c.hurtFlash
            when (c.species) {
                CreatureSpecies.MOSSBUCK -> {
                    // Slender legs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.15f, 0f, 0.25f, 0.14f, 0.58f, 0.14f, swing, 0f, 0.58f, 0.42f, 0.30f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.15f, 0f, 0.25f, 0.14f, 0.58f, 0.14f, -swing, 0f, 0.58f, 0.42f, 0.30f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.15f, 0f, -0.25f, 0.14f, 0.58f, 0.14f, -swing, 0f, 0.58f, 0.42f, 0.30f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.15f, 0f, -0.25f, 0.14f, 0.58f, 0.14f, swing, 0f, 0.58f, 0.42f, 0.30f, 0.20f, f)
                    // Fawn body
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.56f, 0f, 0.46f, 0.44f, 0.82f, 0f, 0f, 0f, 0.58f, 0.43f, 0.28f, f)
                    // Neck & head
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.92f, -0.34f, 0.24f, 0.40f, 0.24f, -12f, 0f, 0f, 0.55f, 0.41f, 0.26f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.18f, -0.46f, 0.28f, 0.26f, 0.38f, 0f, 0f, 0f, 0.62f, 0.47f, 0.31f, f)
                    // Ivory antlers
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 1.42f, -0.40f, 0.08f, 0.28f, 0.08f, 0f, 18f, 0f, 0.85f, 0.79f, 0.66f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 1.42f, -0.40f, 0.08f, 0.28f, 0.08f, 0f, -18f, 0f, 0.85f, 0.79f, 0.66f, f)
                }
                CreatureSpecies.TIMBERBOAR -> {
                    // Stocky legs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 0f, 0.22f, 0.16f, 0.32f, 0.16f, swing, 0f, 0.32f, 0.26f, 0.18f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 0f, 0.22f, 0.16f, 0.32f, 0.16f, -swing, 0f, 0.32f, 0.26f, 0.18f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 0f, -0.22f, 0.16f, 0.32f, 0.16f, -swing, 0f, 0.32f, 0.26f, 0.18f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 0f, -0.22f, 0.16f, 0.32f, 0.16f, swing, 0f, 0.32f, 0.26f, 0.18f, 0.14f, f)
                    // Russet barrel torso
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.30f, 0f, 0.56f, 0.46f, 0.76f, 0f, 0f, 0f, 0.38f, 0.25f, 0.18f, f)
                    // Snout & tusks
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.34f, -0.44f, 0.34f, 0.30f, 0.28f, 0f, 0f, 0f, 0.44f, 0.30f, 0.23f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.12f, 0.30f, -0.56f, 0.06f, 0.12f, 0.06f, 0f, 0f, 0f, 0.88f, 0.84f, 0.75f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.12f, 0.30f, -0.56f, 0.06f, 0.12f, 0.06f, 0f, 0f, 0f, 0.88f, 0.84f, 0.75f, f)
                }
                CreatureSpecies.MEADOWBIRD -> {
                    val flap = sin(elapsedTime * 11f + c.x) * 32f
                    // Body
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.14f, 0f, 0.24f, 0.22f, 0.32f, 0f, 0f, 0f, 0.31f, 0.46f, 0.58f, f)
                    // Warm chest & head
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.32f, -0.14f, 0.18f, 0.18f, 0.18f, 0f, 0f, 0f, 0.78f, 0.54f, 0.29f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.36f, -0.26f, 0.08f, 0.06f, 0.10f, 0f, 0f, 0f, 0.88f, 0.72f, 0.28f, f)
                    // Wings
                    drawBox(c.x, c.y, c.z, yawDeg, -0.16f, 0.22f, 0f, 0.06f, 0.16f, 0.26f, 0f, flap, 0.16f, 0.24f, 0.38f, 0.48f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.16f, 0.22f, 0f, 0.06f, 0.16f, 0.26f, 0f, -flap, 0.16f, 0.24f, 0.38f, 0.48f, f)
                }
                CreatureSpecies.REEFFISH -> {
                    val tailWag = sin(elapsedTime * 8f + c.z) * 24f
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.16f, 0f, 0.16f, 0.22f, 0.42f, 0f, 0f, 0f, 0.86f, 0.48f, 0.24f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.16f, 0.28f, 0.06f, 0.26f, 0.18f, 0f, tailWag, 0f, 0.32f, 0.68f, 0.78f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.30f, -0.02f, 0.04f, 0.10f, 0.18f, 0f, 0f, 0f, 0.94f, 0.78f, 0.36f, f)
                }
                CreatureSpecies.SHROOMLING -> {
                    // Cute pale stalk body & spotted crimson cap
                    drawBox(c.x, c.y, c.z, yawDeg, -0.08f, 0f, 0f, 0.12f, 0.22f, 0.12f, swing, 0f, 0.22f, 0.80f, 0.76f, 0.68f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.08f, 0f, 0f, 0.12f, 0.22f, 0.12f, -swing, 0f, 0.22f, 0.80f, 0.76f, 0.68f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.22f, 0f, 0.32f, 0.28f, 0.32f, 0f, 0f, 0f, 0.85f, 0.81f, 0.72f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.48f, 0f, 0.56f, 0.24f, 0.56f, 0f, 0f, 0f, 0.64f, 0.25f, 0.22f, f)
                }
                CreatureSpecies.VILLAGER, CreatureSpecies.TRADER -> {
                    val isTrader = c.species == CreatureSpecies.TRADER
                    val tunicR = if (isTrader) 0.72f else 0.24f
                    val tunicG = if (isTrader) 0.50f else 0.48f
                    val tunicB = if (isTrader) 0.22f else 0.34f
                    // Legs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.11f, 0f, 0f, 0.18f, 0.64f, 0.20f, swing, 0f, 0.64f, 0.28f, 0.22f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.11f, 0f, 0f, 0.18f, 0.64f, 0.20f, -swing, 0f, 0.64f, 0.28f, 0.22f, 0.18f, f)
                    // Tunic torso
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.64f, 0f, 0.44f, 0.64f, 0.26f, 0f, 0f, 0f, tunicR, tunicG, tunicB, f)
                    if (isTrader) {
                        // Caravan Pack
                        drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.72f, 0.20f, 0.36f, 0.46f, 0.18f, 0f, 0f, 0f, 0.52f, 0.34f, 0.20f, f)
                    }
                    // Arms & Head & Hat
                    drawBox(c.x, c.y, c.z, yawDeg, -0.31f, 0.66f, 0f, 0.16f, 0.56f, 0.16f, -swing * 0.6f, 0f, 0.56f, tunicR * 0.9f, tunicG * 0.9f, tunicB * 0.9f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.31f, 0.66f, 0f, 0.16f, 0.56f, 0.16f, swing * 0.6f, 0f, 0.56f, tunicR * 0.9f, tunicG * 0.9f, tunicB * 0.9f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.28f, 0f, 0.38f, 0.40f, 0.38f, 0f, 0f, 0f, 0.80f, 0.66f, 0.52f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.66f, 0f, 0.48f, 0.14f, 0.48f, 0f, 0f, 0f, if (isTrader) 0.84f else 0.46f, if (isTrader) 0.62f else 0.34f, if (isTrader) 0.24f else 0.22f, f)
                }
                CreatureSpecies.DUSK_PROWLER -> {
                    // Sleek nocturnal dark hound with glowing amber eyes
                    drawBox(c.x, c.y, c.z, yawDeg, -0.15f, 0f, 0.24f, 0.14f, 0.48f, 0.14f, swing, 0f, 0.48f, 0.14f, 0.14f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.15f, 0f, 0.24f, 0.14f, 0.48f, 0.14f, -swing, 0f, 0.48f, 0.14f, 0.14f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.15f, 0f, -0.24f, 0.14f, 0.48f, 0.14f, -swing, 0f, 0.48f, 0.14f, 0.14f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.15f, 0f, -0.24f, 0.14f, 0.48f, 0.14f, swing, 0f, 0.48f, 0.14f, 0.14f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.46f, 0f, 0.44f, 0.38f, 0.78f, 0f, 0f, 0f, 0.18f, 0.19f, 0.24f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.76f, -0.44f, 0.32f, 0.28f, 0.34f, 0f, 0f, 0f, 0.20f, 0.21f, 0.26f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.09f, 0.88f, -0.62f, 0.06f, 0.06f, 0.04f, 0f, 0f, 0f, 0.96f, 0.68f, 0.18f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.09f, 0.88f, -0.62f, 0.06f, 0.06f, 0.04f, 0f, 0f, 0f, 0.96f, 0.68f, 0.18f, false)
                }
                CreatureSpecies.MOSS_CRAWLER -> {
                    // Heavy slate-and-moss cavern golem crawler
                    drawBox(c.x, c.y, c.z, yawDeg, -0.24f, 0f, 0.22f, 0.18f, 0.34f, 0.18f, swing, 0f, 0.34f, 0.30f, 0.34f, 0.31f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.24f, 0f, 0.22f, 0.18f, 0.34f, 0.18f, -swing, 0f, 0.34f, 0.30f, 0.34f, 0.31f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.24f, 0f, -0.22f, 0.18f, 0.34f, 0.18f, -swing, 0f, 0.34f, 0.30f, 0.34f, 0.31f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.24f, 0f, -0.22f, 0.18f, 0.34f, 0.18f, swing, 0f, 0.34f, 0.30f, 0.34f, 0.31f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.32f, 0f, 0.64f, 0.42f, 0.68f, 0f, 0f, 0f, 0.38f, 0.44f, 0.39f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.70f, -0.10f, 0.42f, 0.20f, 0.42f, 0f, 0f, 0f, 0.28f, 0.56f, 0.48f, f)
                }
            }
        }
        GLES30.glBindVertexArray(0)
    }

    private fun processRemovals() {
        while (true) {
            val coord = pendingRemovals.poll() ?: break
            gpuChunks.remove(coord)?.let { deleteChunkGpu(it) }
        }
    }

    private fun processUploads(maxPerFrame: Int) {
        var count = 0
        while (count < maxPerFrame) {
            val pair = pendingUploads.poll() ?: break
            val (coord, mesh) = pair
            gpuChunks.remove(coord)?.let { deleteChunkGpu(it) }
            if (!mesh.isEmpty) {
                gpuChunks[coord] = uploadChunkMesh(coord, mesh)
            }
            count++
        }
    }

    private fun uploadChunkMesh(coord: ChunkCoord, mesh: ChunkMeshData): ChunkGpuBuffers {
        val (oVao, oVbo, oIbo) = uploadPass(mesh.opaqueVertices, mesh.opaqueIndices)
        val (tVao, tVbo, tIbo) = uploadPass(mesh.translucentVertices, mesh.translucentIndices)
        return ChunkGpuBuffers(
            coord = coord,
            opaqueVao = oVao,
            opaqueVbo = oVbo,
            opaqueIbo = oIbo,
            opaqueIndexCount = mesh.opaqueIndices.size,
            translucentVao = tVao,
            translucentVbo = tVbo,
            translucentIbo = tIbo,
            translucentIndexCount = mesh.translucentIndices.size
        )
    }

    private fun uploadPass(vertices: FloatArray, indices: IntArray): Triple<Int, Int, Int> {
        if (indices.isEmpty() || vertices.isEmpty()) return Triple(0, 0, 0)

        val vaoArr = IntArray(1)
        val bufArr = IntArray(2)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(2, bufArr, 0)

        val vao = vaoArr[0]
        val vbo = bufArr[0]
        val ibo = bufArr[1]

        val vBuf: FloatBuffer = ByteBuffer
            .allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertices)
        vBuf.position(0)

        val iBuf: IntBuffer = ByteBuffer
            .allocateDirect(indices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asIntBuffer()
            .put(indices)
        iBuf.position(0)

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, vBuf, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 4, iBuf, GLES30.GL_STATIC_DRAW)

        val stride = 12 * 4
        // aPos (3)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        // aLocalUv (2)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, stride, 3 * 4)
        // aTileOrigin (2)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 5 * 4)
        // aNormal (3)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 3, GLES30.GL_FLOAT, false, stride, 7 * 4)
        // aAo (1)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, stride, 10 * 4)
        // aEmissive (1)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, stride, 11 * 4)

        GLES30.glBindVertexArray(0)
        return Triple(vao, vbo, ibo)
    }

    private fun deleteChunkGpu(buf: ChunkGpuBuffers) {
        val vaos = intArrayOf(buf.opaqueVao, buf.translucentVao).filter { it != 0 }.toIntArray()
        val vbos = intArrayOf(buf.opaqueVbo, buf.opaqueIbo, buf.translucentVbo, buf.translucentIbo)
            .filter { it != 0 }.toIntArray()
        if (vaos.isNotEmpty()) GLES30.glDeleteVertexArrays(vaos.size, vaos, 0)
        if (vbos.isNotEmpty()) GLES30.glDeleteBuffers(vbos.size, vbos, 0)
    }

    private fun uploadAtlasTexture(bitmap: Bitmap): Int {
        val tex = IntArray(1)
        GLES30.glGenTextures(1, tex, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
        bitmap.recycle()
        return tex[0]
    }

    private fun initSkyQuad() {
        val verts = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        skyVao = vao[0]
        skyVbo = vbo[0]
        val fb = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(verts)
        fb.position(0)
        GLES30.glBindVertexArray(skyVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, skyVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, fb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun initWireBox() {
        val lines = floatArrayOf(
            0f,0f,0f, 1f,0f,0f,  1f,0f,0f, 1f,0f,1f,  1f,0f,1f, 0f,0f,1f,  0f,0f,1f, 0f,0f,0f,
            0f,1f,0f, 1f,1f,0f,  1f,1f,0f, 1f,1f,1f,  1f,1f,1f, 0f,1f,1f,  0f,1f,1f, 0f,1f,0f,
            0f,0f,0f, 0f,1f,0f,  1f,0f,0f, 1f,1f,0f,  1f,0f,1f, 1f,1f,1f,  0f,0f,1f, 0f,1f,1f
        )
        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        boxWireVao = vao[0]
        boxWireVbo = vbo[0]
        val fb = ByteBuffer.allocateDirect(lines.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(lines)
        fb.position(0)
        GLES30.glBindVertexArray(boxWireVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, boxWireVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, lines.size * 4, fb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun initUnitCube() {
        val cube = floatArrayOf(
            0f,0f,0f, 0f,1f,0f, 1f,1f,0f, 0f,0f,0f, 1f,1f,0f, 1f,0f,0f,
            0f,0f,1f, 1f,0f,1f, 1f,1f,1f, 0f,0f,1f, 1f,1f,1f, 0f,1f,1f,
            0f,1f,0f, 0f,1f,1f, 1f,1f,1f, 0f,1f,0f, 1f,1f,1f, 1f,1f,0f,
            0f,0f,0f, 1f,0f,0f, 1f,0f,1f, 0f,0f,0f, 1f,0f,1f, 0f,0f,1f,
            0f,0f,0f, 0f,0f,1f, 0f,1f,1f, 0f,0f,0f, 0f,1f,1f, 0f,1f,0f,
            1f,0f,0f, 1f,1f,0f, 1f,1f,1f, 1f,0f,0f, 1f,1f,1f, 1f,0f,1f
        )
        val vao = IntArray(1)
        val vbo = IntArray(1)
        GLES30.glGenVertexArrays(1, vao, 0)
        GLES30.glGenBuffers(1, vbo, 0)
        unitCubeVao = vao[0]
        unitCubeVbo = vbo[0]
        val fb = ByteBuffer.allocateDirect(cube.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().put(cube)
        fb.position(0)
        GLES30.glBindVertexArray(unitCubeVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, unitCubeVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, cube.size * 4, fb, GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
