package com.example.engine.render

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.engine.block.BlockType
import com.example.engine.block.GunCatalog
import com.example.engine.block.ItemKind
import com.example.engine.block.ItemType
import com.example.engine.creature.CreatureRenderData
import com.example.engine.creature.CreatureSpecies
import com.example.engine.player.BackAccessory
import com.example.engine.player.HeadgearStyle
import com.example.engine.player.PlayerSkin
import com.example.engine.world.ChunkCoord
import com.example.engine.world.ChunkData
import com.example.engine.world.ChunkMeshData
import com.example.engine.world.ParticleRenderData
import com.example.engine.world.WeatherType
import com.example.engine.world.WorldDimension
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
import kotlin.math.floor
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

data class RemotePlayerRenderData(
    val playerId: String,
    val name: String,
    val skin: PlayerSkin,
    val x: Float,
    val y: Float,
    val z: Float,
    val yawRad: Float,
    val walkPhase: Float,
    val heldItemId: Int,
    val isBreaking: Boolean,
    val isSneaking: Boolean,
    val isSprinting: Boolean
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
    val playerSkin: PlayerSkin = PlayerSkin.RANGER,
    val heldItemId: Int = 0,
    val isBreaking: Boolean = false,
    val isSneaking: Boolean = false,
    val isSprinting: Boolean = false,
    val isInWater: Boolean = false,
    val isFlying: Boolean = false,
    val actionSwingProgress: Float = 0f,
    val equipDipProgress: Float = 0f,
    val hasTargetBlock: Boolean = false,
    val targetX: Int = 0,
    val targetY: Int = 0,
    val targetZ: Int = 0,
    val breakProgress: Float = 0f,
    val dimension: WorldDimension = WorldDimension.OVERLAND,
    val weatherType: WeatherType = WeatherType.CLEAR,
    val weatherIntensity: Float = 0f,
    val lightningFlash: Float = 0f,
    val particles: List<ParticleRenderData> = emptyList(),
    val creatures: List<CreatureRenderData> = emptyList(),
    val remotePlayers: List<RemotePlayerRenderData> = emptyList()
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

        // Atmosphere & Day/Night cycle (with dimension overrides)
        val angle = (snap.timeOfDay - 0.25f) * (2f * PI.toFloat())
        val sunDirX = cos(angle) * 0.7f
        val sunDirY = sin(angle)
        val sunDirZ = 0.4f
        val baseDayFactor = ((sunDirY + 0.25f) / 1.25f).coerceIn(0f, 1f)
        val duskFactor = (1f - kotlin.math.abs(sunDirY) * 3.5f).coerceIn(0f, 1f)

        val dayFactor: Float
        val nightFactor: Float
        val baseZenithR: Float; val baseZenithG: Float; val baseZenithB: Float
        val baseHorizonR: Float; val baseHorizonG: Float; val baseHorizonB: Float
        val baseSunR: Float; val baseSunG: Float; val baseSunB: Float
        val baseAmbR: Float; val baseAmbG: Float; val baseAmbB: Float
        val baseFogScale: Float

        when (snap.dimension) {
            WorldDimension.OVERLAND -> {
                dayFactor = baseDayFactor
                nightFactor = (1f - dayFactor * 1.4f).coerceIn(0f, 1f)
                baseZenithR = lerp(0.04f, 0.24f, dayFactor) + duskFactor * 0.10f
                baseZenithG = lerp(0.06f, 0.42f, dayFactor)
                baseZenithB = lerp(0.11f, 0.56f, dayFactor)
                baseHorizonR = lerp(0.08f, 0.49f, dayFactor) + duskFactor * 0.24f
                baseHorizonG = lerp(0.10f, 0.56f, dayFactor) + duskFactor * 0.08f
                baseHorizonB = lerp(0.14f, 0.54f, dayFactor) - duskFactor * 0.12f
                baseSunR = lerp(0.18f, 0.96f, dayFactor) + duskFactor * 0.08f
                baseSunG = lerp(0.20f, 0.90f, dayFactor) - duskFactor * 0.16f
                baseSunB = lerp(0.30f, 0.78f, dayFactor) - duskFactor * 0.28f
                baseAmbR = lerp(0.15f, 0.42f, dayFactor)
                baseAmbG = lerp(0.17f, 0.45f, dayFactor)
                baseAmbB = lerp(0.24f, 0.44f, dayFactor)
                baseFogScale = 1.65f
            }
            WorldDimension.ASHEN_DEPTHS -> {
                dayFactor = 0.55f
                nightFactor = 0.0f
                baseZenithR = 0.14f; baseZenithG = 0.04f; baseZenithB = 0.04f
                baseHorizonR = 0.44f; baseHorizonG = 0.15f; baseHorizonB = 0.07f
                baseSunR = 0.92f; baseSunG = 0.44f; baseSunB = 0.22f
                baseAmbR = 0.40f; baseAmbG = 0.23f; baseAmbB = 0.18f
                baseFogScale = 2.05f
            }
            WorldDimension.VOID_EXPANSE -> {
                dayFactor = 0.48f
                nightFactor = 1.0f
                baseZenithR = 0.03f; baseZenithG = 0.02f; baseZenithB = 0.08f
                baseHorizonR = 0.14f; baseHorizonG = 0.08f; baseHorizonB = 0.26f
                baseSunR = 0.62f; baseSunG = 0.48f; baseSunB = 0.88f
                baseAmbR = 0.32f; baseAmbG = 0.28f; baseAmbB = 0.44f
                baseFogScale = 1.55f
            }
            WorldDimension.DROWNED_KINGDOM -> {
                dayFactor = 0.72f
                nightFactor = 0.0f
                baseZenithR = 0.06f; baseZenithG = 0.26f; baseZenithB = 0.36f
                baseHorizonR = 0.14f; baseHorizonG = 0.46f; baseHorizonB = 0.52f
                baseSunR = 0.52f; baseSunG = 0.86f; baseSunB = 0.92f
                baseAmbR = 0.28f; baseAmbG = 0.44f; baseAmbB = 0.48f
                baseFogScale = 2.10f
            }
        }

        val wDarken = (snap.weatherType.skyDarken * snap.weatherIntensity).coerceIn(0f, 0.75f)
        val flash = (snap.lightningFlash * 0.55f).coerceIn(0f, 0.6f)
        val zenithR = (lerp(baseZenithR, 0.16f, wDarken) + flash * 0.55f).coerceIn(0f, 1f)
        val zenithG = (lerp(baseZenithG, 0.19f, wDarken) + flash * 0.60f).coerceIn(0f, 1f)
        val zenithB = (lerp(baseZenithB, 0.24f, wDarken) + flash * 0.72f).coerceIn(0f, 1f)
        val horizonR = (lerp(baseHorizonR, 0.24f, wDarken) + flash * 0.48f).coerceIn(0f, 1f)
        val horizonG = (lerp(baseHorizonG, 0.28f, wDarken) + flash * 0.52f).coerceIn(0f, 1f)
        val horizonB = (lerp(baseHorizonB, 0.33f, wDarken) + flash * 0.64f).coerceIn(0f, 1f)
        val sunR = (baseSunR * (1f - wDarken * 0.55f) + flash * 0.5f).coerceIn(0f, 1f)
        val sunG = (baseSunG * (1f - wDarken * 0.55f) + flash * 0.55f).coerceIn(0f, 1f)
        val sunB = (baseSunB * (1f - wDarken * 0.45f) + flash * 0.65f).coerceIn(0f, 1f)
        val ambR = (baseAmbR * (1f - wDarken * 0.25f) + flash * 0.40f).coerceIn(0f, 1f)
        val ambG = (baseAmbG * (1f - wDarken * 0.25f) + flash * 0.42f).coerceIn(0f, 1f)
        val ambB = (baseAmbB * (1f - wDarken * 0.20f) + flash * 0.50f).coerceIn(0f, 1f)
        val fogScale = baseFogScale * lerp(1f, snap.weatherType.fogMultiplier, snap.weatherIntensity)

        // Deep atmospheric fog tuned to render distance & weather
        val fogDensity = (fogScale / farPlane).coerceIn(0.008f, 0.042f)

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Sky Dome
        renderSky(
            zenithR, zenithG, zenithB,
            horizonR, horizonG, horizonB,
            sunDirX, sunDirY, sunDirZ,
            (nightFactor * (1f - wDarken * 0.7f)).coerceIn(0f, 1f)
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

        // 3. Third-person Player Voxel Avatar & Same-Wi-Fi Remote Peers
        if (snap.isThirdPerson) {
            renderPlayerAvatar(snap)
        }
        if (snap.remotePlayers.isNotEmpty()) {
            renderRemotePlayers(snap.remotePlayers)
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

        // 4b. Block Break / Combat World Particles & 3D Weather Precipitation
        if (snap.particles.isNotEmpty()) {
            renderWorldParticles(snap.particles)
        }
        if (snap.weatherIntensity > 0.04f && snap.weatherType != WeatherType.CLEAR) {
            renderWeather(snap)
        }

        // 5. Target Block Outline & Break Progress
        if (snap.hasTargetBlock) {
            renderTargetOutline(snap.targetX, snap.targetY, snap.targetZ, snap.breakProgress)
        }

        // 6. First-Person Held Hand / Block / Tool Viewmodel
        if (!snap.isThirdPerson) {
            renderFirstPersonHeldItem(snap, dayFactor)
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

    private fun renderWorldParticles(particles: List<ParticleRenderData>) {
        val sp = simpleShader ?: return
        sp.use()
        val mvpLoc = sp.uniformLocation("uModelViewProj")
        val colorLoc = sp.uniformLocation("uColor")

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glBindVertexArray(unitCubeVao)

        for (p in particles) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, p.y, p.z)
            Matrix.rotateM(modelMatrix, 0, (elapsedTime * 180f + p.x * 40f), 0.4f, 1f, 0.2f)
            Matrix.scaleM(modelMatrix, 0, p.size, p.size, p.size)
            Matrix.translateM(modelMatrix, 0, -0.5f, -0.5f, -0.5f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(colorLoc, p.r, p.g, p.b, p.alpha * 0.9f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        }

        GLES30.glBindVertexArray(0)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderWeather(snap: RenderSnapshot) {
        val sp = simpleShader ?: return
        val w = snap.weatherType
        val intensity = snap.weatherIntensity.coerceIn(0f, 1f)
        val count = (150 * intensity).toInt().coerceAtLeast(1)

        val fallSpeed: Float
        val sx: Float
        val sy: Float
        val sz: Float
        val tiltZ: Float
        val r: Float
        val g: Float
        val b: Float
        val alpha: Float

        when (w) {
            WeatherType.RAIN -> {
                fallSpeed = 16.5f
                sx = 0.032f; sy = 0.68f; sz = 0.032f; tiltZ = 9f
                r = 0.62f; g = 0.78f; b = 0.96f; alpha = 0.48f
            }
            WeatherType.STORM -> {
                fallSpeed = 21.0f
                sx = 0.036f; sy = 0.85f; sz = 0.036f; tiltZ = 16f
                r = 0.54f; g = 0.70f; b = 0.92f; alpha = 0.56f
            }
            WeatherType.SNOW -> {
                fallSpeed = 2.6f
                sx = 0.13f; sy = 0.13f; sz = 0.13f; tiltZ = 0f
                r = 0.94f; g = 0.97f; b = 1.0f; alpha = 0.78f
            }
            WeatherType.ASH_FALL -> {
                fallSpeed = -1.8f // rising ember ash
                sx = 0.10f; sy = 0.10f; sz = 0.10f; tiltZ = 0f
                r = 0.98f; g = 0.46f; b = 0.18f; alpha = 0.75f
            }
            WeatherType.VOID_SPORES -> {
                fallSpeed = -0.9f
                sx = 0.11f; sy = 0.11f; sz = 0.11f; tiltZ = 0f
                r = 0.82f; g = 0.44f; b = 0.98f; alpha = 0.68f
            }
            WeatherType.ABYSSAL_BUBBLES -> {
                fallSpeed = -2.2f
                sx = 0.12f; sy = 0.12f; sz = 0.12f; tiltZ = 0f
                r = 0.42f; g = 0.92f; b = 0.94f; alpha = 0.62f
            }
            WeatherType.CLEAR -> return
        }

        sp.use()
        val mvpLoc = sp.uniformLocation("uModelViewProj")
        val colorLoc = sp.uniformLocation("uColor")

        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        GLES30.glBindVertexArray(unitCubeVao)

        val spanX = 24f
        val spanY = 16f
        val spanZ = 24f

        for (i in 0 until count) {
            val h1 = ((i * 73856093) xor 0x1934F) and 0xFFFF
            val h2 = ((i * 19349663) xor 0x5A21B) and 0xFFFF
            val h3 = ((i * 83492791) xor 0x3C7E9) and 0xFFFF
            val seedX = (h1 / 65535f) * spanX
            val seedY = (h2 / 65535f) * spanY
            val seedZ = (h3 / 65535f) * spanZ

            val swayX = if (w == WeatherType.RAIN || w == WeatherType.STORM) {
                elapsedTime * 2.2f
            } else {
                sin(elapsedTime * 1.4f + i) * 0.9f
            }
            val swayZ = if (w == WeatherType.RAIN || w == WeatherType.STORM) 0f else cos(elapsedTime * 1.1f + i) * 0.7f

            val rawX = seedX + swayX - snap.cameraX
            val rawY = seedY - elapsedTime * fallSpeed - snap.cameraY
            val rawZ = seedZ + swayZ - snap.cameraZ

            val wx = snap.cameraX + (rawX - floor(rawX / spanX) * spanX) - spanX * 0.5f
            val wy = snap.cameraY + (rawY - floor(rawY / spanY) * spanY) - spanY * 0.5f
            val wz = snap.cameraZ + (rawZ - floor(rawZ / spanZ) * spanZ) - spanZ * 0.5f

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, wx, wy, wz)
            if (tiltZ != 0f) Matrix.rotateM(modelMatrix, 0, tiltZ, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.translateM(modelMatrix, 0, -0.5f, -0.5f, -0.5f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(colorLoc, r, g, b, alpha * intensity)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        }

        GLES30.glBindVertexArray(0)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun renderPlayerAvatar(snap: RenderSnapshot) {
        renderCharacterRig(
            px = snap.playerX,
            py = snap.playerY,
            pz = snap.playerZ,
            yawRad = snap.playerYawRad,
            walkPhase = snap.walkPhase,
            skin = snap.playerSkin,
            heldItemId = snap.heldItemId,
            isBreaking = snap.isBreaking,
            isSneaking = snap.isSneaking,
            isSprinting = snap.isSprinting,
            isFlying = snap.isFlying,
            isInWater = snap.isInWater,
            actionSwingProgress = snap.actionSwingProgress,
            showPeerBeacon = false
        )
    }

    private fun renderRemotePlayers(peers: List<RemotePlayerRenderData>) {
        for (peer in peers) {
            renderCharacterRig(
                px = peer.x,
                py = peer.y,
                pz = peer.z,
                yawRad = peer.yawRad,
                walkPhase = peer.walkPhase,
                skin = peer.skin,
                heldItemId = peer.heldItemId,
                isBreaking = peer.isBreaking,
                isSneaking = peer.isSneaking,
                isSprinting = peer.isSprinting,
                isFlying = false,
                isInWater = false,
                actionSwingProgress = 0f,
                showPeerBeacon = true
            )
        }
    }

    private fun renderCharacterRig(
        px: Float,
        py: Float,
        pz: Float,
        yawRad: Float,
        walkPhase: Float,
        skin: PlayerSkin,
        heldItemId: Int,
        isBreaking: Boolean,
        isSneaking: Boolean,
        isSprinting: Boolean,
        isFlying: Boolean,
        isInWater: Boolean,
        actionSwingProgress: Float,
        showPeerBeacon: Boolean
    ) {
        val sp = simpleShader ?: return
        sp.use()
        val mvpLoc = sp.uniformLocation("uModelViewProj")
        val colorLoc = sp.uniformLocation("uColor")

        val yawDeg = Math.toDegrees(-yawRad.toDouble()).toFloat()
        val swingAmp = if (isSprinting) 36f else 28f
        val swing = sin(walkPhase) * swingAmp
        val actionArc = sin(actionSwingProgress * PI.toFloat()) * -52f
        val breakSwing = if (isBreaking) -sin(elapsedTime * 16f) * 32f - 28f else actionArc
        val breathBob = sin(elapsedTime * 2.4f) * 0.015f
        val bodyTiltX = when {
            isFlying || isInWater -> -24f
            isSneaking -> -18f
            else -> 0f
        }
        val crouchDrop = if (isSneaking) -0.14f else 0f

        fun drawPart(
            ox: Float, oy: Float, oz: Float,
            sx: Float, sy: Float, sz: Float,
            rotX: Float, pivotY: Float,
            argb: Long,
            shade: Float = 1f,
            applyUpperTilt: Boolean = false
        ) {
            val (r, g, b) = skin.rgb(argb)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, py, pz)
            Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
            if (applyUpperTilt && bodyTiltX != 0f) {
                Matrix.translateM(modelMatrix, 0, 0f, 0.72f + crouchDrop, 0f)
                Matrix.rotateM(modelMatrix, 0, bodyTiltX, 1f, 0f, 0f)
                Matrix.translateM(modelMatrix, 0, 0f, -(0.72f + crouchDrop), 0f)
            }
            Matrix.translateM(modelMatrix, 0, ox, oy + pivotY + (if (applyUpperTilt) crouchDrop + breathBob else 0f), oz)
            if (rotX != 0f) Matrix.rotateM(modelMatrix, 0, rotX, 1f, 0f, 0f)
            Matrix.translateM(modelMatrix, 0, -sx * 0.5f, -pivotY, -sz * 0.5f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(colorLoc, r * shade, g * shade, b * shade, 1f)
            GLES30.glBindVertexArray(unitCubeVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        }

        // Boots (lower) & Trousers (upper)
        drawPart(-0.12f, 0.0f, 0f, 0.23f, 0.22f, 0.24f, swing, 0.68f, skin.bootColor)
        drawPart(0.12f, 0.0f, 0f, 0.23f, 0.22f, 0.24f, -swing, 0.68f, skin.bootColor)
        drawPart(-0.12f, 0.22f, 0f, 0.22f, 0.46f, 0.22f, swing, 0.46f, skin.trouserColor)
        drawPart(0.12f, 0.22f, 0f, 0.22f, 0.46f, 0.22f, -swing, 0.46f, skin.trouserColor)

        // Torso & Belt / Tunic Accent
        drawPart(0f, 0.68f, 0f, 0.48f, 0.68f, 0.26f, 0f, 0f, skin.tunicColor, applyUpperTilt = true)
        drawPart(0f, 0.72f, 0f, 0.50f, 0.10f, 0.28f, 0f, 0f, skin.tunicAccentColor, applyUpperTilt = true)
        drawPart(0f, 1.24f, -0.01f, 0.34f, 0.12f, 0.28f, 0f, 0f, skin.tunicAccentColor, 0.92f, applyUpperTilt = true)

        // Back Accessory
        when (skin.backAccessory) {
            BackAccessory.TRAVEL_PACK -> {
                drawPart(0f, 0.74f, 0.20f, 0.36f, 0.46f, 0.16f, 0f, 0f, skin.backAccessoryColor, applyUpperTilt = true)
                drawPart(0f, 1.06f, 0.22f, 0.38f, 0.12f, 0.18f, 0f, 0f, skin.tunicAccentColor, applyUpperTilt = true)
            }
            BackAccessory.CAPE -> {
                val capeSway = 10f + kotlin.math.abs(swing) * 0.45f + (if (isSprinting) 12f else 0f)
                drawPart(0f, 0.42f, 0.17f, 0.44f, 0.88f, 0.06f, capeSway, 0.88f, skin.backAccessoryColor, applyUpperTilt = true)
            }
            BackAccessory.QUIVER -> {
                drawPart(-0.08f, 0.80f, 0.18f, 0.16f, 0.48f, 0.14f, 0f, 0f, skin.backAccessoryColor, applyUpperTilt = true)
                drawPart(-0.10f, 1.28f, 0.18f, 0.08f, 0.12f, 0.08f, 0f, 0f, skin.tunicAccentColor, applyUpperTilt = true)
            }
        }

        // Left Arm (Sleeve + Hand)
        val idleArm = sin(elapsedTime * 2.1f) * 3f
        drawPart(-0.34f, 0.94f, 0f, 0.19f, 0.38f, 0.19f, -swing * 0.8f - idleArm, 0.38f, skin.sleeveColor, applyUpperTilt = true)
        drawPart(-0.34f, 0.68f, 0f, 0.18f, 0.26f, 0.18f, -swing * 0.8f - idleArm, 0.64f, skin.skinColor, applyUpperTilt = true)

        // Right Arm (Sleeve + Hand)
        val rightRot = swing * 0.8f + breakSwing + idleArm
        drawPart(0.34f, 0.94f, 0f, 0.19f, 0.38f, 0.19f, rightRot, 0.38f, skin.sleeveColor, applyUpperTilt = true)
        drawPart(0.34f, 0.68f, 0f, 0.18f, 0.26f, 0.18f, rightRot, 0.64f, skin.skinColor, applyUpperTilt = true)

        // Right-hand Held Item in 3rd-person
        if (heldItemId > 0) {
            val block = BlockType.fromItemId(heldItemId)
            val item = ItemType.fromId(heldItemId)
            val heldArgb = block?.swatchColor ?: item?.swatchColor ?: 0xFFA0A0A0L
            val weaponParts = if (item != null) WeaponModels3D.partsFor(item) else emptyList()
            if (block != null) {
                drawPart(0.36f, 0.56f, -0.18f, 0.22f, 0.22f, 0.22f, rightRot, 0.76f, heldArgb, applyUpperTilt = true)
            } else if (weaponParts.isNotEmpty()) {
                GLES30.glBindVertexArray(unitCubeVao)
                for (part in weaponParts) {
                    val (pr, pg, pb) = skin.rgb(part.argb)
                    val factor = if (part.emissive) 1.0f else part.shade * 0.96f
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, px, py, pz)
                    Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
                    if (bodyTiltX != 0f) {
                        Matrix.translateM(modelMatrix, 0, 0f, 0.72f + crouchDrop, 0f)
                        Matrix.rotateM(modelMatrix, 0, bodyTiltX, 1f, 0f, 0f)
                        Matrix.translateM(modelMatrix, 0, 0f, -(0.72f + crouchDrop), 0f)
                    }
                    Matrix.translateM(modelMatrix, 0, 0.34f, 1.32f + crouchDrop + breathBob, 0f)
                    if (rightRot != 0f) Matrix.rotateM(modelMatrix, 0, rightRot, 1f, 0f, 0f)
                    Matrix.translateM(modelMatrix, 0, 0.0f, -0.58f, -0.05f)
                    Matrix.rotateM(modelMatrix, 0, -72f, 1f, 0f, 0f)
                    Matrix.rotateM(modelMatrix, 0, -8f, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 0.84f, 0.84f, 0.84f)
                    Matrix.translateM(modelMatrix, 0, part.ox, part.oy, part.oz)
                    if (part.rx != 0f) Matrix.rotateM(modelMatrix, 0, part.rx, 1f, 0f, 0f)
                    if (part.ry != 0f) Matrix.rotateM(modelMatrix, 0, part.ry, 0f, 1f, 0f)
                    if (part.rz != 0f) Matrix.rotateM(modelMatrix, 0, part.rz, 0f, 0f, 1f)
                    Matrix.scaleM(modelMatrix, 0, part.sx, part.sy, part.sz)
                    Matrix.translateM(modelMatrix, 0, -0.5f, -0.5f, -0.5f)
                    Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                    GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
                    GLES30.glUniform4f(colorLoc, pr * factor, pg * factor, pb * factor, 1f)
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
                }
            } else if (item != null) {
                drawPart(0.35f, 0.52f, -0.22f, 0.08f, 0.08f, 0.34f, rightRot - 18f, 0.80f, heldArgb, applyUpperTilt = true)
            }
        }

        // Head & Eyes (-Z faces forward)
        drawPart(0f, 1.36f, 0f, 0.42f, 0.42f, 0.42f, 0f, 0f, skin.skinColor, applyUpperTilt = true)
        drawPart(-0.10f, 1.54f, -0.215f, 0.07f, 0.06f, 0.03f, 0f, 0f, skin.eyeColor, applyUpperTilt = true)
        drawPart(0.10f, 1.54f, -0.215f, 0.07f, 0.06f, 0.03f, 0f, 0f, skin.eyeColor, applyUpperTilt = true)

        // Headgear
        when (skin.headgearStyle) {
            HeadgearStyle.HAIR_CAP -> {
                drawPart(0f, 1.66f, 0.01f, 0.44f, 0.14f, 0.44f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
                drawPart(0f, 1.40f, 0.20f, 0.43f, 0.30f, 0.06f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
            }
            HeadgearStyle.VISOR_HELM -> {
                drawPart(0f, 1.64f, 0f, 0.46f, 0.16f, 0.46f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
                drawPart(0f, 1.42f, 0.16f, 0.45f, 0.28f, 0.14f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
                drawPart(0f, 1.78f, 0f, 0.12f, 0.10f, 0.34f, 0f, 0f, skin.tunicAccentColor, applyUpperTilt = true)
            }
            HeadgearStyle.HOOD, HeadgearStyle.FUR_HOOD -> {
                drawPart(0f, 1.66f, 0.02f, 0.46f, 0.16f, 0.46f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
                drawPart(-0.22f, 1.38f, 0.02f, 0.06f, 0.36f, 0.44f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
                drawPart(0.22f, 1.38f, 0.02f, 0.06f, 0.36f, 0.44f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
                drawPart(0f, 1.38f, 0.20f, 0.46f, 0.36f, 0.08f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
            }
            HeadgearStyle.BANDANA -> {
                drawPart(0f, 1.62f, 0f, 0.45f, 0.14f, 0.45f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
                drawPart(0f, 1.56f, 0.24f, 0.16f, 0.14f, 0.08f, 0f, 0f, skin.tunicAccentColor, applyUpperTilt = true)
            }
            HeadgearStyle.WORK_CAP -> {
                drawPart(0f, 1.68f, 0f, 0.44f, 0.12f, 0.44f, 0f, 0f, skin.hairOrHelmColor, applyUpperTilt = true)
                drawPart(0f, 1.64f, -0.24f, 0.38f, 0.05f, 0.14f, 0f, 0f, skin.tunicAccentColor, applyUpperTilt = true)
            }
        }

        // Overhead spinning LAN beacon crystal for Same-Wi-Fi teammates
        if (showPeerBeacon) {
            val bob = sin(elapsedTime * 3.2f) * 0.06f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, px, py + 2.08f + crouchDrop + bob, pz)
            Matrix.rotateM(modelMatrix, 0, elapsedTime * 110f, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, 45f, 1f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 0.16f, 0.16f, 0.16f)
            Matrix.translateM(modelMatrix, 0, -0.5f, -0.5f, -0.5f)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(colorLoc, 0.24f, 0.92f, 0.74f, 1f)
            GLES30.glBindVertexArray(unitCubeVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        }
        GLES30.glBindVertexArray(0)
    }

    private fun renderFirstPersonHeldItem(snap: RenderSnapshot, dayFactor: Float) {
        val sp = simpleShader ?: return
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        sp.use()
        val mvpLoc = sp.uniformLocation("uModelViewProj")
        val colorLoc = sp.uniformLocation("uColor")

        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        val fpProj = FloatArray(16)
        Matrix.perspectiveM(fpProj, 0, 58f, aspect, 0.05f, 12f)

        val idleBreath = sin(elapsedTime * 2.2f) * 0.008f
        val bobX = cos(snap.walkPhase * 0.5f) * 0.026f
        val bobY = kotlin.math.abs(sin(snap.walkPhase * 0.5f)) * 0.028f + idleBreath
        val equipDip = sin(snap.equipDipProgress * PI.toFloat()) * 0.24f
        val actionArc = sin(snap.actionSwingProgress * PI.toFloat())
        val swingAngle = if (snap.isBreaking) {
            -sin(elapsedTime * 15f) * 28f - 18f
        } else {
            -actionArc * 38f
        }
        val swingPush = if (snap.isBreaking) {
            kotlin.math.abs(sin(elapsedTime * 15f)) * 0.08f
        } else {
            actionArc * 0.11f
        }
        val lightScale = 0.48f + 0.52f * dayFactor
        val skin = snap.playerSkin

        fun drawViewBox(
            tx: Float, ty: Float, tz: Float,
            sx: Float, sy: Float, sz: Float,
            rx: Float, ry: Float, rz: Float,
            argb: Long,
            shade: Float = 1f
        ) {
            val (r, g, b) = skin.rgb(argb)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, tx + bobX, ty - bobY - equipDip, tz - swingPush)
            if (rx != 0f) Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
            if (ry != 0f) Matrix.rotateM(modelMatrix, 0, ry, 0f, 1f, 0f)
            if (rz != 0f) Matrix.rotateM(modelMatrix, 0, rz, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
            Matrix.translateM(modelMatrix, 0, -0.5f, -0.5f, -0.5f)
            Matrix.multiplyMM(mvpMatrix, 0, fpProj, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(colorLoc, r * shade * lightScale, g * shade * lightScale, b * shade * lightScale, 1f)
            GLES30.glBindVertexArray(unitCubeVao)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
        }

        val itemId = snap.heldItemId
        val block = BlockType.fromItemId(itemId)
        val item = ItemType.fromId(itemId)

        if (block != null) {
            // Held 3D Block Cube in bottom-right corner
            drawViewBox(
                tx = 0.56f, ty = -0.36f, tz = -0.92f,
                sx = 0.28f, sy = 0.28f, sz = 0.28f,
                rx = 16f + swingAngle, ry = -34f, rz = -8f,
                argb = block.swatchColor,
                shade = 1f
            )
            // Subtle hand cradling below
            drawViewBox(
                tx = 0.64f, ty = -0.56f, tz = -0.98f,
                sx = 0.16f, sy = 0.24f, sz = 0.18f,
                rx = -22f + swingAngle * 0.6f, ry = -16f, rz = 12f,
                argb = skin.skinColor,
                shade = 0.94f
            )
        } else if (item != null) {
            // Arm forearm
            drawViewBox(
                tx = 0.66f, ty = -0.54f, tz = -0.96f,
                sx = 0.16f, sy = 0.26f, sz = 0.24f,
                rx = -28f + swingAngle * 0.5f, ry = -18f, rz = 14f,
                argb = skin.skinColor
            )
            val weaponParts = WeaponModels3D.partsFor(item)
            if (weaponParts.isNotEmpty()) {
                val isGun = GunCatalog.isFirearm(item)
                GLES30.glBindVertexArray(unitCubeVao)
                for (part in weaponParts) {
                    val (pr, pg, pb) = skin.rgb(part.argb)
                    val factor = if (part.emissive) 1.0f else part.shade * lightScale
                    Matrix.setIdentityM(modelMatrix, 0)
                    if (isGun) {
                        val recoilKick = actionArc * 0.09f
                        val recoilRise = actionArc * 11f
                        Matrix.translateM(modelMatrix, 0, 0.36f + bobX * 0.6f, -0.26f - bobY * 0.7f - equipDip, -0.78f + recoilKick)
                        Matrix.rotateM(modelMatrix, 0, -76f + recoilRise, 1f, 0f, 0f)
                        Matrix.rotateM(modelMatrix, 0, -7f, 0f, 1f, 0f)
                        Matrix.rotateM(modelMatrix, 0, 4f, 0f, 0f, 1f)
                    } else {
                        Matrix.translateM(modelMatrix, 0, 0.48f + bobX, -0.34f - bobY - equipDip, -0.92f - swingPush)
                        Matrix.rotateM(modelMatrix, 0, -20f + swingAngle, 1f, 0f, 0f)
                        Matrix.rotateM(modelMatrix, 0, -24f, 0f, 1f, 0f)
                        Matrix.rotateM(modelMatrix, 0, 22f, 0f, 0f, 1f)
                    }
                    Matrix.translateM(modelMatrix, 0, part.ox, part.oy, part.oz)
                    if (part.rx != 0f) Matrix.rotateM(modelMatrix, 0, part.rx, 1f, 0f, 0f)
                    if (part.ry != 0f) Matrix.rotateM(modelMatrix, 0, part.ry, 0f, 1f, 0f)
                    if (part.rz != 0f) Matrix.rotateM(modelMatrix, 0, part.rz, 0f, 0f, 1f)
                    Matrix.scaleM(modelMatrix, 0, part.sx, part.sy, part.sz)
                    Matrix.translateM(modelMatrix, 0, -0.5f, -0.5f, -0.5f)
                    Matrix.multiplyMM(mvpMatrix, 0, fpProj, 0, modelMatrix, 0)
                    GLES30.glUniformMatrix4fv(mvpLoc, 1, false, mvpMatrix, 0)
                    GLES30.glUniform4f(colorLoc, pr * factor, pg * factor, pb * factor, 1f)
                    GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 36)
                }
            } else {
                // Food / Mineral held item
                drawViewBox(
                    tx = 0.52f, ty = -0.34f, tz = -0.90f,
                    sx = 0.18f, sy = 0.14f, sz = 0.18f,
                    rx = 18f + swingAngle, ry = -28f, rz = 10f,
                    argb = item.swatchColor
                )
            }
        } else {
            // Bare voxel forearm + sleeve cuff matching player skin
            drawViewBox(
                tx = 0.62f, ty = -0.44f, tz = -0.94f,
                sx = 0.18f, sy = 0.18f, sz = 0.46f,
                rx = -24f + swingAngle, ry = -22f, rz = 16f,
                argb = skin.skinColor
            )
            drawViewBox(
                tx = 0.67f, ty = -0.52f, tz = -0.78f,
                sx = 0.20f, sy = 0.20f, sz = 0.22f,
                rx = -24f + swingAngle, ry = -22f, rz = 16f,
                argb = skin.sleeveColor
            )
        }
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
            val breath = sin(elapsedTime * 2.6f + cx * 0.7f) * 0.014f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cx, cy + breath, cz)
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
                CreatureSpecies.WOOL_SHEEP -> {
                    // Slender dark hooves & legs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.15f, 0f, 0.22f, 0.13f, 0.42f, 0.13f, swing, 0f, 0.42f, 0.28f, 0.22f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.15f, 0f, 0.22f, 0.13f, 0.42f, 0.13f, -swing, 0f, 0.42f, 0.28f, 0.22f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.15f, 0f, -0.22f, 0.13f, 0.42f, 0.13f, -swing, 0f, 0.42f, 0.28f, 0.22f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.15f, 0f, -0.22f, 0.13f, 0.42f, 0.13f, swing, 0f, 0.42f, 0.28f, 0.22f, 0.18f, f)
                    // Fluffy cream wool coat
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.40f, 0f, 0.56f, 0.48f, 0.78f, 0f, 0f, 0f, 0.94f, 0.92f, 0.87f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.46f, 0f, 0.64f, 0.34f, 0.60f, 0f, 0f, 0f, 0.88f, 0.85f, 0.80f, f)
                    // Dark face, woolly crest & side ears
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.56f, -0.46f, 0.28f, 0.28f, 0.30f, 0f, 0f, 0f, 0.36f, 0.29f, 0.24f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.82f, -0.44f, 0.30f, 0.12f, 0.26f, 0f, 0f, 0f, 0.94f, 0.92f, 0.87f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 0.66f, -0.44f, 0.10f, 0.08f, 0.14f, 0f, 18f, 0f, 0.30f, 0.24f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 0.66f, -0.44f, 0.10f, 0.08f, 0.14f, 0f, -18f, 0f, 0.30f, 0.24f, 0.20f, f)
                }
                CreatureSpecies.MEADOW_RABBIT -> {
                    // Hopping hind paws & tiny forepaws
                    drawBox(c.x, c.y, c.z, yawDeg, -0.11f, 0f, 0.12f, 0.09f, 0.12f, 0.18f, swing * 0.8f, 0f, 0.12f, 0.72f, 0.60f, 0.46f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.11f, 0f, 0.12f, 0.09f, 0.12f, 0.18f, swing * 0.8f, 0f, 0.12f, 0.72f, 0.60f, 0.46f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.08f, 0f, 0.26f, 0.24f, 0.34f, 0f, 0f, 0f, 0.78f, 0.65f, 0.50f, f)
                    // White fluffy bobtail
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.16f, 0.20f, 0.10f, 0.10f, 0.10f, 0f, 0f, 0f, 0.96f, 0.95f, 0.92f, f)
                    // Head, nose & tall ears
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.28f, -0.18f, 0.22f, 0.20f, 0.22f, 0f, 0f, 0f, 0.82f, 0.69f, 0.54f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.34f, -0.30f, 0.06f, 0.05f, 0.04f, 0f, 0f, 0f, 0.94f, 0.62f, 0.65f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.06f, 0.46f, -0.14f, 0.06f, 0.20f, 0.06f, -8f, 8f, 0f, 0.78f, 0.65f, 0.50f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.06f, 0.46f, -0.14f, 0.06f, 0.20f, 0.06f, -8f, -8f, 0f, 0.78f, 0.65f, 0.50f, f)
                }
                CreatureSpecies.TIMBER_WOLF -> {
                    val tailWag = sin(elapsedTime * 7f + c.x) * 20f
                    // 4 wolf legs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.13f, 0f, 0.24f, 0.12f, 0.40f, 0.12f, swing, 0f, 0.40f, 0.54f, 0.55f, 0.58f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.13f, 0f, 0.24f, 0.12f, 0.40f, 0.12f, -swing, 0f, 0.40f, 0.54f, 0.55f, 0.58f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.13f, 0f, -0.22f, 0.12f, 0.40f, 0.12f, -swing, 0f, 0.40f, 0.54f, 0.55f, 0.58f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.13f, 0f, -0.22f, 0.12f, 0.40f, 0.12f, swing, 0f, 0.40f, 0.54f, 0.55f, 0.58f, f)
                    // Wolf torso & chest ruff
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.38f, 0f, 0.38f, 0.34f, 0.70f, 0f, 0f, 0f, 0.60f, 0.61f, 0.64f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.40f, -0.24f, 0.44f, 0.38f, 0.30f, 0f, 0f, 0f, 0.72f, 0.72f, 0.74f, f)
                    // Bushy wagging tail
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.52f, 0.44f, 0.12f, 0.14f, 0.36f, -24f, tailWag, 0f, 0.52f, 0.53f, 0.56f, f)
                    // Head, muzzle, pointed ears
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.56f, -0.46f, 0.28f, 0.26f, 0.28f, 0f, 0f, 0f, 0.62f, 0.63f, 0.66f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.58f, -0.64f, 0.16f, 0.12f, 0.16f, 0f, 0f, 0f, 0.46f, 0.47f, 0.50f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.09f, 0.80f, -0.42f, 0.08f, 0.12f, 0.06f, 0f, 0f, 0f, 0.48f, 0.49f, 0.52f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.09f, 0.80f, -0.42f, 0.08f, 0.12f, 0.06f, 0f, 0f, 0f, 0.48f, 0.49f, 0.52f, f)
                }
                CreatureSpecies.HIGHLAND_BEAR -> {
                    // Heavy grizzly limbs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.24f, 0f, 0.30f, 0.22f, 0.46f, 0.22f, swing * 0.75f, 0f, 0.46f, 0.34f, 0.22f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.24f, 0f, 0.30f, 0.22f, 0.46f, 0.22f, -swing * 0.75f, 0f, 0.46f, 0.34f, 0.22f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.24f, 0f, -0.30f, 0.22f, 0.46f, 0.22f, -swing * 0.75f, 0f, 0.46f, 0.34f, 0.22f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.24f, 0f, -0.30f, 0.22f, 0.46f, 0.22f, swing * 0.75f, 0f, 0.46f, 0.34f, 0.22f, 0.14f, f)
                    // Massive torso & shoulder hump
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.44f, 0f, 0.74f, 0.64f, 1.02f, 0f, 0f, 0f, 0.42f, 0.28f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.92f, -0.20f, 0.60f, 0.22f, 0.46f, 0f, 0f, 0f, 0.38f, 0.25f, 0.16f, f)
                    // Bear head, pale muzzle & round ears
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.68f, -0.60f, 0.46f, 0.42f, 0.40f, 0f, 0f, 0f, 0.40f, 0.26f, 0.17f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.72f, -0.84f, 0.24f, 0.18f, 0.18f, 0f, 0f, 0f, 0.62f, 0.46f, 0.34f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 1.08f, -0.56f, 0.11f, 0.11f, 0.08f, 0f, 0f, 0f, 0.36f, 0.23f, 0.15f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 1.08f, -0.56f, 0.11f, 0.11f, 0.08f, 0f, 0f, 0f, 0.36f, 0.23f, 0.15f, f)
                }
                CreatureSpecies.FROST_FOX -> {
                    val tailSwish = sin(elapsedTime * 6f + c.z) * 18f
                    // Dark arctic paws
                    drawBox(c.x, c.y, c.z, yawDeg, -0.11f, 0f, 0.18f, 0.10f, 0.28f, 0.10f, swing, 0f, 0.28f, 0.22f, 0.24f, 0.30f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.11f, 0f, 0.18f, 0.10f, 0.28f, 0.10f, -swing, 0f, 0.28f, 0.22f, 0.24f, 0.30f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.11f, 0f, -0.18f, 0.10f, 0.28f, 0.10f, -swing, 0f, 0.28f, 0.22f, 0.24f, 0.30f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.11f, 0f, -0.18f, 0.10f, 0.28f, 0.10f, swing, 0f, 0.28f, 0.22f, 0.24f, 0.30f, f)
                    // Snow-white torso
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.26f, 0f, 0.32f, 0.26f, 0.56f, 0f, 0f, 0f, 0.92f, 0.95f, 0.98f, f)
                    // Fluffy frost tail
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.34f, 0.40f, 0.16f, 0.16f, 0.38f, -12f, tailSwish, 0f, 0.85f, 0.91f, 0.96f, f)
                    // Fox head, pointed snout & tall ears
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.38f, -0.36f, 0.26f, 0.22f, 0.24f, 0f, 0f, 0f, 0.94f, 0.96f, 0.99f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.40f, -0.52f, 0.14f, 0.10f, 0.14f, 0f, 0f, 0f, 0.78f, 0.84f, 0.90f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.09f, 0.58f, -0.34f, 0.08f, 0.12f, 0.06f, 0f, 0f, 0f, 0.74f, 0.82f, 0.90f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.09f, 0.58f, -0.34f, 0.08f, 0.12f, 0.06f, 0f, 0f, 0f, 0.74f, 0.82f, 0.90f, f)
                }
                CreatureSpecies.GLACIER_PENGUIN -> {
                    val flap = sin(elapsedTime * 7f + c.x) * 18f
                    // Orange webbed feet
                    drawBox(c.x, c.y, c.z, yawDeg, -0.10f, 0f, -0.04f, 0.12f, 0.08f, 0.18f, swing * 0.6f, 0f, 0.08f, 0.92f, 0.58f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.10f, 0f, -0.04f, 0.12f, 0.08f, 0.18f, -swing * 0.6f, 0f, 0.08f, 0.92f, 0.58f, 0.18f, f)
                    // Plump tuxedo back & snow belly
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.08f, 0.02f, 0.34f, 0.46f, 0.28f, 0f, 0f, 0f, 0.16f, 0.20f, 0.28f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.12f, -0.12f, 0.26f, 0.38f, 0.08f, 0f, 0f, 0f, 0.94f, 0.96f, 0.98f, f)
                    // Flippers
                    drawBox(c.x, c.y, c.z, yawDeg, -0.21f, 0.18f, 0f, 0.07f, 0.32f, 0.16f, 0f, 12f + flap, 0.32f, 0.18f, 0.22f, 0.30f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.21f, 0.18f, 0f, 0.07f, 0.32f, 0.16f, 0f, -12f - flap, 0.32f, 0.18f, 0.22f, 0.30f, f)
                    // Head & orange beak
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.54f, 0f, 0.28f, 0.24f, 0.26f, 0f, 0f, 0f, 0.16f, 0.20f, 0.28f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.60f, -0.18f, 0.12f, 0.07f, 0.12f, 0f, 0f, 0f, 0.94f, 0.62f, 0.18f, false)
                }
                CreatureSpecies.MOUNTAIN_GOAT -> {
                    // Sturdy slate hooves
                    drawBox(c.x, c.y, c.z, yawDeg, -0.14f, 0f, 0.22f, 0.12f, 0.40f, 0.12f, swing, 0f, 0.40f, 0.32f, 0.33f, 0.35f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.14f, 0f, 0.22f, 0.12f, 0.40f, 0.12f, -swing, 0f, 0.40f, 0.32f, 0.33f, 0.35f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.14f, 0f, -0.22f, 0.12f, 0.40f, 0.12f, -swing, 0f, 0.40f, 0.32f, 0.33f, 0.35f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.14f, 0f, -0.22f, 0.12f, 0.40f, 0.12f, swing, 0f, 0.40f, 0.32f, 0.33f, 0.35f, f)
                    // Cream/slate cliff goat coat
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.38f, 0f, 0.40f, 0.38f, 0.68f, 0f, 0f, 0f, 0.86f, 0.85f, 0.80f, f)
                    // Head, goat beard, curved horns
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.62f, -0.40f, 0.24f, 0.26f, 0.30f, 0f, 0f, 0f, 0.78f, 0.76f, 0.72f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.48f, -0.48f, 0.08f, 0.14f, 0.08f, 0f, 0f, 0f, 0.62f, 0.60f, 0.56f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.09f, 0.84f, -0.32f, 0.07f, 0.22f, 0.08f, -28f, 10f, 0f, 0.42f, 0.38f, 0.32f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.09f, 0.84f, -0.32f, 0.07f, 0.22f, 0.08f, -28f, -10f, 0f, 0.42f, 0.38f, 0.32f, f)
                }
                CreatureSpecies.DESERT_CAMEL -> {
                    // Long desert legs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 0f, 0.34f, 0.16f, 0.78f, 0.16f, swing * 0.8f, 0f, 0.78f, 0.76f, 0.62f, 0.38f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 0f, 0.34f, 0.16f, 0.78f, 0.16f, -swing * 0.8f, 0f, 0.78f, 0.76f, 0.62f, 0.38f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 0f, -0.34f, 0.16f, 0.78f, 0.16f, -swing * 0.8f, 0f, 0.78f, 0.76f, 0.62f, 0.38f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 0f, -0.34f, 0.16f, 0.78f, 0.16f, swing * 0.8f, 0f, 0.78f, 0.76f, 0.62f, 0.38f, f)
                    // Sandy body & twin humps
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.76f, 0f, 0.56f, 0.46f, 1.02f, 0f, 0f, 0f, 0.84f, 0.69f, 0.42f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.20f, -0.16f, 0.38f, 0.28f, 0.32f, 0f, 0f, 0f, 0.78f, 0.62f, 0.36f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.20f, 0.24f, 0.38f, 0.28f, 0.32f, 0f, 0f, 0f, 0.78f, 0.62f, 0.36f, f)
                    // Long curved neck & camel head
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.12f, -0.58f, 0.22f, 0.56f, 0.22f, -18f, 0f, 0f, 0.82f, 0.67f, 0.40f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.56f, -0.78f, 0.28f, 0.26f, 0.40f, 0f, 0f, 0f, 0.86f, 0.71f, 0.44f, f)
                }
                CreatureSpecies.JUNGLE_PARROT -> {
                    val flap = sin(elapsedTime * 13f + c.x) * 34f
                    // Scarlet body & cobalt-emerald wings
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.14f, 0f, 0.20f, 0.22f, 0.32f, 0f, 0f, 0f, 0.88f, 0.24f, 0.22f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.30f, -0.16f, 0.18f, 0.18f, 0.18f, 0f, 0f, 0f, 0.92f, 0.28f, 0.24f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.34f, -0.28f, 0.08f, 0.08f, 0.10f, 0f, 0f, 0f, 0.95f, 0.80f, 0.22f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.14f, 0.20f, 0f, 0.06f, 0.16f, 0.28f, 0f, flap, 0.16f, 0.18f, 0.48f, 0.86f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.14f, 0.20f, 0f, 0.06f, 0.16f, 0.28f, 0f, -flap, 0.16f, 0.18f, 0.48f, 0.86f, f)
                    // Golden tail feathers
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.12f, 0.24f, 0.10f, 0.08f, 0.26f, 16f, 0f, 0f, 0.24f, 0.72f, 0.40f, f)
                }
                CreatureSpecies.JUNGLE_PANTHER -> {
                    val tailSway = sin(elapsedTime * 5f + c.z) * 20f
                    // Sleek prowling obsidian feline
                    drawBox(c.x, c.y, c.z, yawDeg, -0.15f, 0f, 0.26f, 0.13f, 0.42f, 0.13f, swing, 0f, 0.42f, 0.16f, 0.16f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.15f, 0f, 0.26f, 0.13f, 0.42f, 0.13f, -swing, 0f, 0.42f, 0.16f, 0.16f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.15f, 0f, -0.26f, 0.13f, 0.42f, 0.13f, -swing, 0f, 0.42f, 0.16f, 0.16f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.15f, 0f, -0.26f, 0.13f, 0.42f, 0.13f, swing, 0f, 0.42f, 0.16f, 0.16f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.40f, 0f, 0.40f, 0.34f, 0.84f, 0f, 0f, 0f, 0.20f, 0.20f, 0.25f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.56f, -0.48f, 0.28f, 0.24f, 0.28f, 0f, 0f, 0f, 0.18f, 0.18f, 0.23f, f)
                    // Jade eyes & sweeping tail
                    drawBox(c.x, c.y, c.z, yawDeg, -0.08f, 0.66f, -0.63f, 0.06f, 0.05f, 0.04f, 0f, 0f, 0f, 0.36f, 0.92f, 0.52f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.08f, 0.66f, -0.63f, 0.06f, 0.05f, 0.04f, 0f, 0f, 0f, 0.36f, 0.92f, 0.52f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.48f, 0.52f, 0.10f, 0.10f, 0.44f, -18f, tailSway, 0f, 0.16f, 0.16f, 0.20f, f)
                }
                CreatureSpecies.SWAMP_FROG -> {
                    // Squat emerald frog body, throat & bulging golden eyes
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 0f, 0.10f, 0.12f, 0.16f, 0.20f, swing * 0.7f, 0f, 0.16f, 0.24f, 0.56f, 0.26f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 0f, 0.10f, 0.12f, 0.16f, 0.20f, swing * 0.7f, 0f, 0.16f, 0.24f, 0.56f, 0.26f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.08f, 0f, 0.34f, 0.20f, 0.36f, 0f, 0f, 0f, 0.32f, 0.68f, 0.34f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.04f, -0.14f, 0.26f, 0.12f, 0.14f, 0f, 0f, 0f, 0.84f, 0.78f, 0.46f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.11f, 0.26f, -0.10f, 0.10f, 0.10f, 0.10f, 0f, 0f, 0f, 0.94f, 0.76f, 0.24f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.11f, 0.26f, -0.10f, 0.10f, 0.10f, 0.10f, 0f, 0f, 0f, 0.94f, 0.76f, 0.24f, false)
                }
                CreatureSpecies.SEA_TURTLE -> {
                    val stroke = sin(elapsedTime * 5f + c.x) * 26f
                    // Domed sea shell + belly plate
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.10f, 0f, 0.58f, 0.16f, 0.68f, 0f, 0f, 0f, 0.78f, 0.74f, 0.52f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.24f, 0f, 0.50f, 0.20f, 0.60f, 0f, 0f, 0f, 0.24f, 0.52f, 0.34f, f)
                    // 4 rowing flippers
                    drawBox(c.x, c.y, c.z, yawDeg, -0.40f, 0.12f, -0.18f, 0.28f, 0.08f, 0.16f, 0f, stroke, 0f, 0.30f, 0.62f, 0.42f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.40f, 0.12f, -0.18f, 0.28f, 0.08f, 0.16f, 0f, -stroke, 0f, 0.30f, 0.62f, 0.42f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.34f, 0.12f, 0.24f, 0.20f, 0.07f, 0.14f, 0f, -stroke * 0.7f, 0f, 0.28f, 0.58f, 0.40f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.34f, 0.12f, 0.24f, 0.20f, 0.07f, 0.14f, 0f, stroke * 0.7f, 0f, 0.28f, 0.58f, 0.40f, f)
                    // Head
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.16f, -0.44f, 0.22f, 0.18f, 0.24f, 0f, 0f, 0f, 0.34f, 0.66f, 0.44f, f)
                }
                CreatureSpecies.HONEY_BEE -> {
                    val buzz = sin(elapsedTime * 22f + c.z) * 32f
                    // Fuzzy gold-and-ebony striped bee torso
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.14f, -0.10f, 0.24f, 0.22f, 0.18f, 0f, 0f, 0f, 0.94f, 0.76f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.14f, 0.06f, 0.24f, 0.22f, 0.14f, 0f, 0f, 0f, 0.18f, 0.15f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.14f, 0.18f, 0.20f, 0.18f, 0.12f, 0f, 0f, 0f, 0.94f, 0.76f, 0.20f, f)
                    // Translucent-look pale wings & tiny stinger
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 0.34f, 0f, 0.22f, 0.04f, 0.16f, 0f, buzz, 0f, 0.88f, 0.94f, 0.98f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 0.34f, 0f, 0.22f, 0.04f, 0.16f, 0f, -buzz, 0f, 0.88f, 0.94f, 0.98f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.20f, 0.28f, 0.05f, 0.05f, 0.09f, 0f, 0f, 0f, 0.20f, 0.18f, 0.16f, f)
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
                CreatureSpecies.ASH_STALKER -> {
                    // Volcanic basalt predator with glowing ember core & eyes
                    drawBox(c.x, c.y, c.z, yawDeg, -0.16f, 0f, 0.22f, 0.16f, 0.52f, 0.16f, swing, 0f, 0.52f, 0.19f, 0.16f, 0.16f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.16f, 0f, 0.22f, 0.16f, 0.52f, 0.16f, -swing, 0f, 0.52f, 0.19f, 0.16f, 0.16f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.16f, 0f, -0.22f, 0.16f, 0.52f, 0.16f, -swing, 0f, 0.52f, 0.19f, 0.16f, 0.16f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.16f, 0f, -0.22f, 0.16f, 0.52f, 0.16f, swing, 0f, 0.52f, 0.19f, 0.16f, 0.16f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.50f, 0f, 0.50f, 0.48f, 0.74f, 0f, 0f, 0f, 0.24f, 0.18f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.96f, -0.12f, 0.36f, 0.36f, 0.38f, 0f, 0f, 0f, 0.20f, 0.16f, 0.16f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.68f, 0f, 0.26f, 0.20f, 0.26f, 0f, 0f, 0f, 0.96f, 0.42f, 0.14f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.10f, 1.12f, -0.32f, 0.07f, 0.07f, 0.05f, 0f, 0f, 0f, 0.98f, 0.56f, 0.18f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.10f, 1.12f, -0.32f, 0.07f, 0.07f, 0.05f, 0f, 0f, 0f, 0.98f, 0.56f, 0.18f, false)
                }
                CreatureSpecies.VOID_DRIFTER -> {
                    val hover = sin(elapsedTime * 3.5f + c.x) * 0.12f
                    // Floating obsidian/violet astral entity
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.28f + hover, 0f, 0.34f, 0.68f, 0.34f, 0f, 0f, 0f, 0.18f, 0.14f, 0.28f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.28f, 0.46f + hover, 0f, 0.12f, 0.52f, 0.14f, -swing * 0.5f, 12f, 0.26f, 0.54f, 0.28f, 0.84f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.28f, 0.46f + hover, 0f, 0.12f, 0.52f, 0.14f, swing * 0.5f, -12f, 0.26f, 0.54f, 0.28f, 0.84f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.00f + hover, 0f, 0.34f, 0.34f, 0.34f, 0f, 0f, 0f, 0.22f, 0.18f, 0.36f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.14f + hover, -0.18f, 0.20f, 0.07f, 0.05f, 0f, 0f, 0f, 0.86f, 0.48f, 0.98f, false)
                }
                CreatureSpecies.TIDE_SERPENT -> {
                    val wave1 = sin(elapsedTime * 6f + c.z) * 18f
                    val wave2 = sin(elapsedTime * 6f + c.z + 1.2f) * 24f
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.24f, -0.28f, 0.32f, 0.28f, 0.40f, 0f, 0f, 0f, 0.14f, 0.44f, 0.48f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.24f, 0.12f, 0.26f, 0.24f, 0.42f, 0f, wave1, 0f, 0.18f, 0.56f, 0.58f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.24f, 0.52f, 0.16f, 0.18f, 0.38f, 0f, wave2, 0f, 0.28f, 0.78f, 0.76f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.42f, -0.26f, 0.06f, 0.16f, 0.22f, 0f, 0f, 0f, 0.38f, 0.90f, 0.86f, false)
                }
                CreatureSpecies.ELDERROOT -> {
                    val armLift = if (c.isCharging) -78f else swing * 0.75f
                    val pulse = if (c.isCharging || c.isPhase2) 1.0f else 0.78f
                    // Heavy root legs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.26f, 0f, 0f, 0.28f, 0.92f, 0.30f, swing * 0.7f, 0f, 0.92f, 0.34f, 0.24f, 0.15f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.26f, 0f, 0f, 0.28f, 0.92f, 0.30f, -swing * 0.7f, 0f, 0.92f, 0.34f, 0.24f, 0.15f, f)
                    // Massive timber torso & moss shoulders
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.92f, 0f, 0.96f, 1.18f, 0.58f, 0f, 0f, 0f, 0.38f, 0.27f, 0.17f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.94f, 0f, 1.12f, 0.26f, 0.66f, 0f, 0f, 0f, 0.28f, 0.54f, 0.25f, f)
                    // Glowing amber/emerald heart core
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.38f, -0.28f, 0.32f, 0.32f, 0.14f, 0f, 0f, 0f, 0.56f * pulse, 0.94f * pulse, 0.30f, false)
                    // Long sweeping bough arms
                    drawBox(c.x, c.y, c.z, yawDeg, -0.66f, 1.02f, 0f, 0.26f, 1.06f, 0.28f, if (c.isCharging) armLift else -armLift, 0f, 0.96f, 0.32f, 0.23f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.66f, 1.02f, 0f, 0.26f, 1.06f, 0.28f, armLift, 0f, 0.96f, 0.32f, 0.23f, 0.14f, f)
                    // Head, eyes, and branching stag antlers
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 2.14f, -0.04f, 0.52f, 0.48f, 0.48f, 0f, 0f, 0f, 0.36f, 0.26f, 0.16f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.12f, 2.38f, -0.29f, 0.09f, 0.08f, 0.04f, 0f, 0f, 0f, 0.96f, 0.78f, 0.22f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.12f, 2.38f, -0.29f, 0.09f, 0.08f, 0.04f, 0f, 0f, 0f, 0.96f, 0.78f, 0.22f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.34f, 2.52f, 0f, 0.12f, 0.44f, 0.12f, 0f, 22f, 0f, 0.46f, 0.34f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.34f, 2.52f, 0f, 0.12f, 0.44f, 0.12f, 0f, -22f, 0f, 0.46f, 0.34f, 0.20f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.48f, 2.80f, 0f, 0.26f, 0.20f, 0.26f, 0f, 0f, 0f, 0.34f, 0.62f, 0.26f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.48f, 2.80f, 0f, 0.26f, 0.20f, 0.26f, 0f, 0f, 0f, 0.34f, 0.62f, 0.26f, f)
                }
                CreatureSpecies.CINDER_TITAN -> {
                    val armLift = if (c.isCharging) -85f else swing * 0.75f
                    val glow = if (c.isCharging || c.isPhase2) 1.0f else 0.82f
                    // Basalt armored legs
                    drawBox(c.x, c.y, c.z, yawDeg, -0.28f, 0f, 0f, 0.32f, 0.96f, 0.34f, swing * 0.65f, 0f, 0.96f, 0.18f, 0.15f, 0.16f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.28f, 0f, 0f, 0.32f, 0.96f, 0.34f, -swing * 0.65f, 0f, 0.96f, 0.18f, 0.15f, 0.16f, f)
                    // Obsidian torso & glowing molten core
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.96f, 0f, 1.04f, 1.24f, 0.64f, 0f, 0f, 0f, 0.20f, 0.17f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.40f, -0.30f, 0.40f, 0.38f, 0.14f, 0f, 0f, 0f, 0.98f * glow, 0.45f * glow, 0.12f, false)
                    // Jagged volcanic shoulder pauldrons
                    drawBox(c.x, c.y, c.z, yawDeg, -0.68f, 2.00f, 0f, 0.42f, 0.36f, 0.46f, 0f, 12f, 0f, 0.28f, 0.20f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.68f, 2.00f, 0f, 0.42f, 0.36f, 0.46f, 0f, -12f, 0f, 0.28f, 0.20f, 0.18f, f)
                    // Heavy molten-fist arms
                    drawBox(c.x, c.y, c.z, yawDeg, -0.72f, 1.02f, 0f, 0.30f, 1.04f, 0.32f, if (c.isCharging) armLift else -armLift, 0f, 0.94f, 0.24f, 0.18f, 0.18f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.72f, 1.02f, 0f, 0.30f, 1.04f, 0.32f, armLift, 0f, 0.94f, 0.24f, 0.18f, 0.18f, f)
                    // Horned furnace head
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 2.22f, -0.04f, 0.56f, 0.52f, 0.54f, 0f, 0f, 0f, 0.18f, 0.15f, 0.16f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 2.46f, -0.32f, 0.34f, 0.10f, 0.05f, 0f, 0f, 0f, 1.0f, 0.66f, 0.18f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.26f, 2.68f, 0f, 0.14f, 0.36f, 0.14f, 0f, 18f, 0f, 0.92f, 0.38f, 0.14f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.26f, 2.68f, 0f, 0.14f, 0.36f, 0.14f, 0f, -18f, 0f, 0.92f, 0.38f, 0.14f, f)
                }
                CreatureSpecies.TIDE_SOVEREIGN -> {
                    val finSweep = if (c.isCharging) -45f else sin(elapsedTime * 5f) * 20f
                    val tailWave = sin(elapsedTime * 5.5f + c.z) * 18f
                    // Armored lower serpent body & undulating tail
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.16f, 0.36f, 0.52f, 0.42f, 0.66f, 0f, tailWave, 0f, 0.14f, 0.42f, 0.48f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.20f, 0.96f, 0.34f, 0.28f, 0.56f, 0f, -tailWave, 0f, 0.22f, 0.66f, 0.68f, f)
                    // Sovereign chestplate & glowing abyssal jewel
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.54f, 0f, 0.84f, 0.96f, 0.58f, 0f, 0f, 0f, 0.16f, 0.48f, 0.54f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.96f, -0.28f, 0.28f, 0.28f, 0.12f, 0f, 0f, 0f, 0.34f, 0.96f, 0.92f, false)
                    // Fin-blade arms
                    drawBox(c.x, c.y, c.z, yawDeg, -0.58f, 0.72f, 0f, 0.20f, 0.84f, 0.32f, finSweep, 14f, 0.72f, 0.24f, 0.72f, 0.74f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.58f, 0.72f, 0f, 0.20f, 0.84f, 0.32f, finSweep, -14f, 0.72f, 0.24f, 0.72f, 0.74f, f)
                    // Head, eyes & golden-coral crown crest
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.54f, -0.06f, 0.50f, 0.48f, 0.52f, 0f, 0f, 0f, 0.18f, 0.56f, 0.60f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.12f, 1.78f, -0.33f, 0.10f, 0.08f, 0.04f, 0f, 0f, 0f, 0.56f, 0.98f, 0.94f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.12f, 1.78f, -0.33f, 0.10f, 0.08f, 0.04f, 0f, 0f, 0f, 0.56f, 0.98f, 0.94f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 2.02f, -0.04f, 0.56f, 0.22f, 0.16f, 0f, 0f, 0f, 0.88f, 0.68f, 0.26f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 2.18f, -0.04f, 0.14f, 0.28f, 0.14f, 0f, 0f, 0f, 0.38f, 0.95f, 0.90f, false)
                }
                CreatureSpecies.VOIDWING -> {
                    val hover = sin(elapsedTime * 3.8f + c.x) * 0.20f
                    val flap = sin(elapsedTime * if (c.isCharging || c.isPhase2) 9.5f else 6.5f) * 32f
                    // Sleek obsidian-violet dragon torso
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.58f + hover, 0f, 0.68f, 0.66f, 1.12f, 0f, 0f, 0f, 0.17f, 0.12f, 0.26f, f)
                    // Astral core
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.72f + hover, -0.54f, 0.32f, 0.28f, 0.12f, 0f, 0f, 0f, 0.88f, 0.42f, 1.0f, false)
                    // Articulated Crystal Wings (left & right)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.78f, 1.02f + hover, 0.04f, 0.92f, 0.12f, 0.54f, 0f, flap, 0.10f, 0.36f, 0.20f, 0.56f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.78f, 1.02f + hover, 0.04f, 0.92f, 0.12f, 0.54f, 0f, -flap, 0.10f, 0.36f, 0.20f, 0.56f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, -1.48f, 1.04f + hover, 0.12f, 0.72f, 0.08f, 0.38f, 0f, flap * 1.25f, 0.08f, 0.76f, 0.38f, 0.96f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 1.48f, 1.04f + hover, 0.12f, 0.72f, 0.08f, 0.38f, 0f, -flap * 1.25f, 0.08f, 0.76f, 0.38f, 0.96f, f)
                    // Neck, Horned Dragon Head & Visor Eyes
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.18f + hover, -0.48f, 0.32f, 0.46f, 0.34f, -18f, 0f, 0f, 0.20f, 0.14f, 0.32f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.54f + hover, -0.72f, 0.46f, 0.40f, 0.58f, 0f, 0f, 0f, 0.18f, 0.13f, 0.30f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 1.72f + hover, -1.02f, 0.32f, 0.09f, 0.05f, 0f, 0f, 0f, 0.92f, 0.50f, 1.0f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, -0.18f, 1.92f + hover, -0.60f, 0.10f, 0.32f, 0.12f, 18f, 14f, 0f, 0.80f, 0.44f, 0.98f, false)
                    drawBox(c.x, c.y, c.z, yawDeg, 0.18f, 1.92f + hover, -0.60f, 0.10f, 0.32f, 0.12f, 18f, -14f, 0f, 0.80f, 0.44f, 0.98f, false)
                    // Segmented Tail
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.74f + hover, 0.78f, 0.24f, 0.22f, 0.52f, 8f, 0f, 0f, 0.22f, 0.16f, 0.36f, f)
                    drawBox(c.x, c.y, c.z, yawDeg, 0f, 0.78f + hover, 1.24f, 0.16f, 0.16f, 0.42f, 12f, 0f, 0f, 0.78f, 0.38f, 0.96f, false)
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
