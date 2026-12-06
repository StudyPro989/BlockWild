package com.example.engine.render

/**
 * Extracts 6 frustum planes from a column-major 4x4 View-Projection matrix
 * and tests chunk AABBs for rapid frustum culling.
 */
class FrustumCuller {
    private val planes = Array(6) { FloatArray(4) }

    fun update(vp: FloatArray) {
        // Left: row3 + row0
        setPlane(0, vp[3] + vp[0], vp[7] + vp[4], vp[11] + vp[8], vp[15] + vp[12])
        // Right: row3 - row0
        setPlane(1, vp[3] - vp[0], vp[7] - vp[4], vp[11] - vp[8], vp[15] - vp[12])
        // Bottom: row3 + row1
        setPlane(2, vp[3] + vp[1], vp[7] + vp[5], vp[11] + vp[9], vp[15] + vp[13])
        // Top: row3 - row1
        setPlane(3, vp[3] - vp[1], vp[7] - vp[5], vp[11] - vp[9], vp[15] - vp[13])
        // Near: row3 + row2
        setPlane(4, vp[3] + vp[2], vp[7] + vp[6], vp[11] + vp[10], vp[15] + vp[14])
        // Far: row3 - row2
        setPlane(5, vp[3] - vp[2], vp[7] - vp[6], vp[11] - vp[10], vp[15] - vp[14])
    }

    private fun setPlane(idx: Int, a: Float, b: Float, c: Float, d: Float) {
        val len = kotlin.math.sqrt(a * a + b * b + c * c)
        if (len > 1e-6f) {
            planes[idx][0] = a / len
            planes[idx][1] = b / len
            planes[idx][2] = c / len
            planes[idx][3] = d / len
        }
    }

    fun isBoxVisible(minX: Float, minY: Float, minZ: Float, maxX: Float, maxY: Float, maxZ: Float): Boolean {
        for (i in 0 until 6) {
            val p = planes[i]
            val px = if (p[0] >= 0f) maxX else minX
            val py = if (p[1] >= 0f) maxY else minY
            val pz = if (p[2] >= 0f) maxZ else minZ
            if (p[0] * px + p[1] * py + p[2] * pz + p[3] < 0f) {
                return false
            }
        }
        return true
    }
}
