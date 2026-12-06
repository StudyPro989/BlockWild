package com.example.engine.world

import kotlin.math.floor

class SeededNoise(seed: Long) {
    private val perm = IntArray(512)

    init {
        val base = IntArray(256) { it }
        var state = seed xor 0x5DEECE66DL
        for (i in 255 downTo 1) {
            state = state * 6364136223846793005L + 1442695040888963407L
            val j = (((state ushr 33).toInt() and 0x7FFFFFFF) % (i + 1))
            val tmp = base[i]
            base[i] = base[j]
            base[j] = tmp
        }
        for (i in 0 until 512) {
            perm[i] = base[i and 255]
        }
    }

    private fun fade(t: Double): Double = t * t * t * (t * (t * 6.0 - 15.0) + 10.0)

    private fun lerp(a: Double, b: Double, t: Double): Double = a + t * (b - a)

    private fun grad2(hash: Int, x: Double, y: Double): Double {
        return when (hash and 7) {
            0 -> x + y
            1 -> -x + y
            2 -> x - y
            3 -> -x - y
            4 -> x
            5 -> -x
            6 -> y
            else -> -y
        }
    }

    private fun grad3(hash: Int, x: Double, y: Double, z: Double): Double {
        val h = hash and 15
        val u = if (h < 8) x else y
        val v = if (h < 4) y else if (h == 12 || h == 14) x else z
        return (if ((h and 1) == 0) u else -u) + (if ((h and 2) == 0) v else -v)
    }

    fun noise2D(x: Double, y: Double): Double {
        val xi = floor(x).toInt() and 255
        val yi = floor(y).toInt() and 255
        val xf = x - floor(x)
        val yf = y - floor(y)
        val u = fade(xf)
        val v = fade(yf)

        val aa = perm[perm[xi] + yi]
        val ab = perm[perm[xi] + yi + 1]
        val ba = perm[perm[xi + 1] + yi]
        val bb = perm[perm[xi + 1] + yi + 1]

        val x1 = lerp(grad2(aa, xf, yf), grad2(ba, xf - 1.0, yf), u)
        val x2 = lerp(grad2(ab, xf, yf - 1.0), grad2(bb, xf - 1.0, yf - 1.0), u)
        return lerp(x1, x2, v)
    }

    fun noise3D(x: Double, y: Double, z: Double): Double {
        val xi = floor(x).toInt() and 255
        val yi = floor(y).toInt() and 255
        val zi = floor(z).toInt() and 255
        val xf = x - floor(x)
        val yf = y - floor(y)
        val zf = z - floor(z)
        val u = fade(xf)
        val v = fade(yf)
        val w = fade(zf)

        val a = perm[xi] + yi
        val aa = perm[a] + zi
        val ab = perm[a + 1] + zi
        val b = perm[xi + 1] + yi
        val ba = perm[b] + zi
        val bb = perm[b + 1] + zi

        val x1 = lerp(grad3(perm[aa], xf, yf, zf), grad3(perm[ba], xf - 1.0, yf, zf), u)
        val x2 = lerp(grad3(perm[ab], xf, yf - 1.0, zf), grad3(perm[bb], xf - 1.0, yf - 1.0, zf), u)
        val y1 = lerp(x1, x2, v)

        val x3 = lerp(grad3(perm[aa + 1], xf, yf, zf - 1.0), grad3(perm[ba + 1], xf - 1.0, yf, zf - 1.0), u)
        val x4 = lerp(grad3(perm[ab + 1], xf, yf - 1.0, zf - 1.0), grad3(perm[bb + 1], xf - 1.0, yf - 1.0, zf - 1.0), u)
        val y2 = lerp(x3, x4, v)

        return lerp(y1, y2, w)
    }

    fun fbm2D(x: Double, y: Double, octaves: Int = 4, persistence: Double = 0.5, lacunarity: Double = 2.0): Double {
        var total = 0.0
        var amplitude = 1.0
        var frequency = 1.0
        var maxVal = 0.0
        for (i in 0 until octaves) {
            total += noise2D(x * frequency, y * frequency) * amplitude
            maxVal += amplitude
            amplitude *= persistence
            frequency *= lacunarity
        }
        return total / maxVal
    }

    fun fbm3D(x: Double, y: Double, z: Double, octaves: Int = 3): Double {
        var total = 0.0
        var amplitude = 1.0
        var frequency = 1.0
        var maxVal = 0.0
        for (i in 0 until octaves) {
            total += noise3D(x * frequency, y * frequency, z * frequency) * amplitude
            maxVal += amplitude
            amplitude *= 0.5
            frequency *= 2.0
        }
        return total / maxVal
    }
}
