package com.example.engine.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.engine.world.WorldDimension
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class SoundEffect {
    FOOTSTEP_SOFT,
    FOOTSTEP_STONE,
    WATER_SPLASH,
    BLOCK_BREAK,
    BLOCK_PLACE,
    ATTACK_HIT,
    PLAYER_HURT,
    CRAFT_SUCCESS,
    PORTAL_WARP,
    BOSS_ROAR,
    THUNDER,
    EAT_FOOD,
    GUN_PISTOL,
    GUN_RIFLE,
    GUN_SHOTGUN,
    GUN_ENERGY,
    GUN_FLAMER,
    EXPLOSION,
    ANIMAL_CHIRP,
    ANIMAL_GROWL
}

/**
 * Pure PCM procedural synthesizer that generates deterministic mono 16-bit waveforms
 * without any bundled audio asset files.
 */
object SoundSynth {
    const val SAMPLE_RATE = 22050

    fun synthesizeSfx(effect: SoundEffect): ShortArray {
        val rng = Random(effect.ordinal * 7919 + 42)
        return when (effect) {
            SoundEffect.FOOTSTEP_SOFT -> generateSamples(0.085f) { t, progress ->
                val env = exp(-progress * 9.5f)
                val noise = (rng.nextFloat() * 2f - 1f) * 0.42f
                val thump = sin(2f * PI.toFloat() * (135f - 55f * progress) * t) * 0.45f
                (noise + thump) * env * 0.55f
            }
            SoundEffect.FOOTSTEP_STONE -> generateSamples(0.075f) { t, progress ->
                val env = exp(-progress * 11f)
                val click = sin(2f * PI.toFloat() * (260f - 120f * progress) * t) * 0.55f
                val grit = (rng.nextFloat() * 2f - 1f) * 0.35f
                (click + grit) * env * 0.60f
            }
            SoundEffect.WATER_SPLASH -> generateSamples(0.18f) { t, progress ->
                val env = sin(PI.toFloat() * progress) * exp(-progress * 3.5f)
                val bubble = sin(2f * PI.toFloat() * (340f + 260f * progress) * t) * 0.35f
                val spray = (rng.nextFloat() * 2f - 1f) * 0.65f
                (bubble + spray) * env * 0.60f
            }
            SoundEffect.BLOCK_BREAK -> generateSamples(0.15f) { t, progress ->
                val env = exp(-progress * 7.5f)
                val crunch = (rng.nextFloat() * 2f - 1f) * 0.65f
                val drop = sin(2f * PI.toFloat() * (190f - 110f * progress) * t) * 0.55f
                (crunch + drop) * env * 0.78f
            }
            SoundEffect.BLOCK_PLACE -> generateSamples(0.09f) { t, progress ->
                val env = exp(-progress * 12f)
                val knock = sin(2f * PI.toFloat() * (240f + 70f * (1f - progress)) * t) * 0.70f
                val wood = sin(2f * PI.toFloat() * 480f * t) * 0.25f
                (knock + wood) * env * 0.72f
            }
            SoundEffect.ATTACK_HIT -> generateSamples(0.14f) { t, progress ->
                val env = exp(-progress * 8.5f)
                val slash = (rng.nextFloat() * 2f - 1f) * 0.50f * exp(-progress * 4f)
                val impact = sin(2f * PI.toFloat() * (210f - 135f * progress) * t) * 0.75f
                (slash + impact) * env * 0.85f
            }
            SoundEffect.PLAYER_HURT -> generateSamples(0.20f) { t, progress ->
                val env = exp(-progress * 6.5f)
                val low = sin(2f * PI.toFloat() * (165f - 85f * progress) * t) * 0.70f
                val rasp = (rng.nextFloat() * 2f - 1f) * 0.30f
                (low + rasp) * env * 0.85f
            }
            SoundEffect.CRAFT_SUCCESS -> generateSamples(0.28f) { t, progress ->
                val noteHz = when {
                    progress < 0.33f -> 523.25f // C5
                    progress < 0.66f -> 659.25f // E5
                    else -> 783.99f             // G5
                }
                val localP = (progress * 3f) % 1f
                val env = exp(-localP * 4.5f) * (1f - progress * 0.25f)
                val tone = sin(2f * PI.toFloat() * noteHz * t) * 0.65f +
                    sin(2f * PI.toFloat() * noteHz * 2f * t) * 0.22f
                tone * env * 0.75f
            }
            SoundEffect.PORTAL_WARP -> generateSamples(0.55f) { t, progress ->
                val env = sin(PI.toFloat() * progress)
                val f1 = 220f + 440f * progress
                val f2 = 330f + 580f * progress
                val shimmer = sin(2f * PI.toFloat() * f1 * t) * 0.45f +
                    sin(2f * PI.toFloat() * f2 * t) * 0.35f +
                    (rng.nextFloat() * 2f - 1f) * 0.12f
                shimmer * env * 0.72f
            }
            SoundEffect.BOSS_ROAR -> generateSamples(0.65f) { t, progress ->
                val env = sin(PI.toFloat() * progress.coerceAtMost(0.95f)) * exp(-progress * 1.6f)
                val sub = sin(2f * PI.toFloat() * (72f - 28f * progress) * t) * 0.65f
                val growl = sin(2f * PI.toFloat() * (114f - 36f * progress) * t) * 0.35f
                val grit = (rng.nextFloat() * 2f - 1f) * 0.32f
                (sub + growl + grit) * env * 0.90f
            }
            SoundEffect.THUNDER -> generateSamples(0.95f) { t, progress ->
                val env = exp(-progress * 2.4f) * (0.6f + 0.4f * sin(progress * 18f))
                val rumble = sin(2f * PI.toFloat() * (52f - 18f * progress) * t) * 0.55f
                val crack = (rng.nextFloat() * 2f - 1f) * 0.55f * (if (progress < 0.18f) 1f else 0.55f)
                (rumble + crack) * env * 0.85f
            }
            SoundEffect.EAT_FOOD -> generateSamples(0.16f) { t, progress ->
                val bite = if (progress < 0.45f) progress / 0.45f else (progress - 0.5f) / 0.5f
                val env = if (progress in 0.45f..0.5f) 0f else exp(-bite.coerceAtLeast(0f) * 8f)
                val crunch = (rng.nextFloat() * 2f - 1f) * 0.60f
                val chew = sin(2f * PI.toFloat() * 210f * t) * 0.35f
                (crunch + chew) * env * 0.68f
            }
            SoundEffect.GUN_PISTOL -> generateSamples(0.15f) { t, progress ->
                val env = exp(-progress * 14f)
                val crack = (rng.nextFloat() * 2f - 1f) * 0.78f * exp(-progress * 6f)
                val punch = sin(2f * PI.toFloat() * (310f - 220f * progress) * t) * 0.68f
                (crack + punch) * env * 0.90f
            }
            SoundEffect.GUN_RIFLE -> generateSamples(0.18f) { t, progress ->
                val env = exp(-progress * 11f)
                val snap = (rng.nextFloat() * 2f - 1f) * 0.75f * exp(-progress * 5f)
                val body = sin(2f * PI.toFloat() * (240f - 170f * progress) * t) * 0.70f +
                    sin(2f * PI.toFloat() * (520f - 310f * progress) * t) * 0.25f
                (snap + body) * env * 0.90f
            }
            SoundEffect.GUN_SHOTGUN -> generateSamples(0.28f) { t, progress ->
                val env = exp(-progress * 7.5f)
                val blast = (rng.nextFloat() * 2f - 1f) * 0.85f
                val boom = sin(2f * PI.toFloat() * (145f - 95f * progress) * t) * 0.75f
                (blast + boom) * env * 0.95f
            }
            SoundEffect.GUN_ENERGY -> generateSamples(0.22f) { t, progress ->
                val env = exp(-progress * 8f)
                val freq = 960f - 680f * progress
                val zap = sin(2f * PI.toFloat() * freq * t) * 0.68f +
                    sin(2f * PI.toFloat() * freq * 1.5f * t) * 0.32f
                val fizz = (rng.nextFloat() * 2f - 1f) * 0.14f
                (zap + fizz) * env * 0.82f
            }
            SoundEffect.GUN_FLAMER -> generateSamples(0.16f) { t, progress ->
                val env = sin(PI.toFloat() * progress.coerceAtMost(0.95f)) * exp(-progress * 2.5f)
                val roar = (rng.nextFloat() * 2f - 1f) * 0.78f
                val whoosh = sin(2f * PI.toFloat() * (140f + 90f * progress) * t) * 0.30f
                (roar + whoosh) * env * 0.82f
            }
            SoundEffect.EXPLOSION -> generateSamples(0.55f) { t, progress ->
                val env = exp(-progress * 4.2f)
                val sub = sin(2f * PI.toFloat() * (85f - 48f * progress) * t) * 0.78f
                val debris = (rng.nextFloat() * 2f - 1f) * (if (progress < 0.22f) 0.90f else 0.50f)
                (sub + debris) * env * 0.95f
            }
            SoundEffect.ANIMAL_CHIRP -> generateSamples(0.16f) { t, progress ->
                val env = sin(PI.toFloat() * progress) * exp(-progress * 3.5f)
                val pitch = 680f + sin(progress * PI.toFloat() * 2f) * 260f
                val chirp = sin(2f * PI.toFloat() * pitch * t) * 0.65f +
                    sin(2f * PI.toFloat() * pitch * 2f * t) * 0.22f
                chirp * env * 0.65f
            }
            SoundEffect.ANIMAL_GROWL -> generateSamples(0.28f) { t, progress ->
                val env = sin(PI.toFloat() * progress.coerceAtMost(0.95f)) * exp(-progress * 2.2f)
                val base = sin(2f * PI.toFloat() * (115f - 40f * progress) * t) * 0.62f
                val rasp = (rng.nextFloat() * 2f - 1f) * 0.34f
                (base + rasp) * env * 0.80f
            }
        }
    }

    /**
     * Generates a streaming ambient/music buffer slice for [dimension] and weather/combat state.
     */
    fun fillAmbientChunk(
        out: ShortArray,
        phaseSeconds: Double,
        dimension: WorldDimension,
        rainIntensity: Float,
        isBossActive: Boolean,
        isInWater: Boolean,
        rng: Random
    ): Double {
        val dt = 1.0 / SAMPLE_RATE
        var t = phaseSeconds
        val rainAmt = rainIntensity.coerceIn(0f, 1f)
        var filteredNoise = 0f

        for (i in out.indices) {
            val chordRoots = when (dimension) {
                WorldDimension.OVERLAND -> doubleArrayOf(196.0, 220.0, 261.63, 293.66, 329.63) // G pentatonic
                WorldDimension.ASHEN_DEPTHS -> doubleArrayOf(110.0, 123.47, 146.83, 164.81, 185.0)
                WorldDimension.VOID_EXPANSE -> doubleArrayOf(246.94, 293.66, 369.99, 440.0, 493.88)
                WorldDimension.DROWNED_KINGDOM -> doubleArrayOf(146.83, 174.61, 220.0, 261.63, 293.66)
            }
            val barIdx = ((t / 3.2).toInt()) % chordRoots.size
            val barProg = (t % 3.2) / 3.2
            val noteEnv = sin(PI * barProg).toFloat()
            val freq = chordRoots[barIdx]
            val pad = (
                sin(2.0 * PI * freq * t) * 0.40 +
                    sin(2.0 * PI * freq * 1.5 * t) * 0.22 +
                    sin(2.0 * PI * (freq * 0.5) * t) * 0.25
                ).toFloat() * noteEnv * 0.42f

            // Filtered wind / rain / underwater ambiance
            val white = rng.nextFloat() * 2f - 1f
            val lpCoeff = if (isInWater) 0.04f else if (rainAmt > 0.1f) 0.18f else 0.08f
            filteredNoise += (white - filteredNoise) * lpCoeff
            val windLevel = when {
                isInWater -> 0.34f
                rainAmt > 0.05f -> 0.12f + rainAmt * 0.42f
                else -> 0.07f
            }

            // Boss rhythmic heartbeat pulse when guardian is nearby
            val bossPulse = if (isBossActive) {
                val beat = (t * 2.2) % 1.0
                val pEnv = exp(-beat * 6.5).toFloat()
                sin(2.0 * PI * 68.0 * t).toFloat() * pEnv * 0.45f
            } else 0f

            val sample = (pad + filteredNoise * windLevel + bossPulse).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE * 0.55f).toInt().toShort()
            t += dt
        }
        return t
    }

    private inline fun generateSamples(
        durationSeconds: Float,
        sampleFn: (t: Float, progress: Float) -> Float
    ): ShortArray {
        val count = (SAMPLE_RATE * durationSeconds).toInt().coerceAtLeast(1)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / SAMPLE_RATE
            val progress = i.toFloat() / count.toFloat()
            val clamped = sampleFn(t, progress).coerceIn(-1f, 1f)
            out[i] = (clamped * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }
}

class ProceduralAudioEngine {
    private val sfxBank = ConcurrentHashMap<SoundEffect, ShortArray>()
    private val activeEffects = ConcurrentHashMap<SoundEffect, Long>()
    private val sfxExecutor: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "BlockWild-SFX").apply { isDaemon = true }
    }

    private val running = AtomicBoolean(false)
    private var ambientThread: Thread? = null

    @Volatile var masterVolume: Float = 0.75f
    @Volatile var musicVolume: Float = 0.45f
    @Volatile var isPaused: Boolean = false
    @Volatile var dimension: WorldDimension = WorldDimension.OVERLAND
    @Volatile var rainIntensity: Float = 0f
    @Volatile var isBossActive: Boolean = false
    @Volatile var isInWater: Boolean = false

    fun start() {
        if (running.getAndSet(true)) return
        // Pre-warm common SFX bank in background
        sfxExecutor.execute {
            for (sfx in SoundEffect.entries) {
                sfxBank.putIfAbsent(sfx, SoundSynth.synthesizeSfx(sfx))
            }
        }
        ambientThread = Thread({
            runAmbientLoop()
        }, "BlockWild-Ambient").apply {
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running.set(false)
        ambientThread?.interrupt()
        ambientThread = null
        sfxExecutor.shutdownNow()
    }

    fun play(effect: SoundEffect, volumeScale: Float = 1f) {
        val vol = (masterVolume * volumeScale).coerceIn(0f, 1f)
        if (vol <= 0.01f) return
        val nowMs = System.currentTimeMillis()
        val lastMs = activeEffects[effect] ?: 0L
        val minCooldownMs = when (effect) {
            SoundEffect.FOOTSTEP_SOFT, SoundEffect.FOOTSTEP_STONE -> 240L
            SoundEffect.WATER_SPLASH -> 340L
            else -> 45L
        }
        if (nowMs - lastMs < minCooldownMs) return
        activeEffects[effect] = nowMs

        if (sfxExecutor.isShutdown) return
        sfxExecutor.execute {
            try {
                val pcm = sfxBank.getOrPut(effect) { SoundSynth.synthesizeSfx(effect) }
                playStaticTrack(pcm, vol)
            } catch (_: Throwable) {
                // Gracefully no-op on headless JVM or unsupported audio device
            }
        }
    }

    private fun playStaticTrack(pcm: ShortArray, volume: Float) {
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SoundSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.setVolume(volume)
        track.write(pcm, 0, pcm.size)
        track.play()
        val durationMs = ((pcm.size * 1000L) / SoundSynth.SAMPLE_RATE).coerceIn(40L, 1200L)
        Thread.sleep(durationMs + 25L)
        track.stop()
        track.release()
    }

    private fun runAmbientLoop() {
        var track: AudioTrack? = null
        try {
            val chunkSamples = SoundSynth.SAMPLE_RATE / 4 // 250ms slices
            val minBuf = AudioTrack.getMinBufferSize(
                SoundSynth.SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(chunkSamples * 4)

            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SoundSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track.play()
            val buffer = ShortArray(chunkSamples)
            var phase = 0.0
            val rng = Random(98765L)

            while (running.get() && !Thread.currentThread().isInterrupted) {
                val vol = if (isPaused) 0f else (masterVolume * musicVolume).coerceIn(0f, 1f)
                track.setVolume(vol)
                if (vol <= 0.005f) {
                    Thread.sleep(160L)
                    continue
                }
                phase = SoundSynth.fillAmbientChunk(
                    out = buffer,
                    phaseSeconds = phase,
                    dimension = dimension,
                    rainIntensity = rainIntensity,
                    isBossActive = isBossActive,
                    isInWater = isInWater,
                    rng = rng
                )
                track.write(buffer, 0, buffer.size)
            }
        } catch (_: Throwable) {
            // Headless JVM / interrupted
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }
}
