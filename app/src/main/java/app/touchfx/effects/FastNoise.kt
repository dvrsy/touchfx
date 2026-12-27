package app.touchfx.effects

/**
 * The part of FastNoiseLite that LedFx's Noise and Smoke use (through pyfastnoiselite):
 * OpenSimplex2 noise in 3D with its default rotation, and FBm fractal octaves. Ported from
 * FastNoiseLite's Java version, keeping its constants and hashing, so it gives the same noise.
 *
 * MIT License, Copyright (c) 2023 Jordan Peck (jordan.me2@gmail.com), Copyright (c) 2023
 * Contributors. Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in the Software
 * without restriction, including without limitation the rights to use, copy, modify, merge,
 * publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to
 * whom the Software is furnished to do so, subject to the following conditions: The above
 * copyright notice and this permission notice shall be included in all copies or substantial
 * portions of the Software. THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR
 * A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE
 * LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR
 * OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS
 * IN THE SOFTWARE.
 */
class FastNoise(
    private val frequency: Float = 0.01f,
    /** 1 = a single layer; more = FBm octaves. */
    private val octaves: Int = 1,
    private val lacunarity: Float = 2f,
    private val gain: Float = 0.5f,
    private val seed: Int = 1337,
) {
    private val bounding: Float = run {
        var amp = kotlin.math.abs(gain); var total = 1f
        for (i in 1 until octaves) { total += amp; amp *= kotlin.math.abs(gain) }
        1f / total
    }

    /** Noise at a point, between about -1 and 1. */
    fun get(px: Float, py: Float, pz: Float): Float {
        var x = px * frequency; var y = py * frequency; var z = pz * frequency
        // DefaultOpenSimplex2: a rotation, not a skew.
        val r = (x + y + z) * (2f / 3f)
        x = r - x; y = r - y; z = r - z
        if (octaves <= 1) return single(seed, x, y, z)
        var s = seed; var sum = 0f; var amp = bounding
        repeat(octaves) {
            sum += single(s++, x, y, z) * amp
            x *= lacunarity; y *= lacunarity; z *= lacunarity
            amp *= gain
        }
        return sum
    }

    private fun single(seedIn: Int, x: Float, y: Float, z: Float): Float {
        var seed = seedIn
        var i = round(x); var j = round(y); var k = round(z)
        var x0 = x - i; var y0 = y - j; var z0 = z - k
        var xNSign = (-1f - x0).toInt() or 1
        var yNSign = (-1f - y0).toInt() or 1
        var zNSign = (-1f - z0).toInt() or 1
        var ax0 = xNSign * -x0; var ay0 = yNSign * -y0; var az0 = zNSign * -z0
        i *= PRIME_X; j *= PRIME_Y; k *= PRIME_Z
        var value = 0f
        var a = (0.6f - x0 * x0) - (y0 * y0 + z0 * z0)
        var l = 0
        while (true) {
            if (a > 0) value += (a * a) * (a * a) * grad(seed, i, j, k, x0, y0, z0)
            if (ax0 >= ay0 && ax0 >= az0) {
                var b = a + ax0 + ax0
                if (b > 1) { b -= 1; value += (b * b) * (b * b) * grad(seed, i - xNSign * PRIME_X, j, k, x0 + xNSign, y0, z0) }
            } else if (ay0 > ax0 && ay0 >= az0) {
                var b = a + ay0 + ay0
                if (b > 1) { b -= 1; value += (b * b) * (b * b) * grad(seed, i, j - yNSign * PRIME_Y, k, x0, y0 + yNSign, z0) }
            } else {
                var b = a + az0 + az0
                if (b > 1) { b -= 1; value += (b * b) * (b * b) * grad(seed, i, j, k - zNSign * PRIME_Z, x0, y0, z0 + zNSign) }
            }
            if (l == 1) break
            ax0 = 0.5f - ax0; ay0 = 0.5f - ay0; az0 = 0.5f - az0
            x0 = xNSign * ax0; y0 = yNSign * ay0; z0 = zNSign * az0
            a += (0.75f - ax0) - (ay0 + az0)
            i += (xNSign shr 1) and PRIME_X
            j += (yNSign shr 1) and PRIME_Y
            k += (zNSign shr 1) and PRIME_Z
            xNSign = -xNSign; yNSign = -yNSign; zNSign = -zNSign
            seed = seed.inv()
            l++
        }
        return value * 32.69428253173828125f
    }

    private companion object {
        const val PRIME_X = 501125321
        const val PRIME_Y = 1136930381
        const val PRIME_Z = 1720413743

        fun round(f: Float): Int = if (f >= 0) (f + 0.5f).toInt() else (f - 0.5f).toInt()

        fun grad(seed: Int, xp: Int, yp: Int, zp: Int, xd: Float, yd: Float, zd: Float): Float {
            var hash = (seed xor xp xor yp xor zp) * 0x27d4eb2d
            hash = hash xor (hash shr 15)
            hash = hash and (63 shl 2)
            return xd * GRADIENTS_3D[hash] + yd * GRADIENTS_3D[hash or 1] + zd * GRADIENTS_3D[hash or 2]
        }

        val GRADIENTS_3D = floatArrayOf(
        0f, 1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f,
        1f, 0f, 1f, 0f, -1f, 0f, 1f, 0f, 1f, 0f, -1f, 0f, -1f, 0f, -1f, 0f,
        1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f, 0f,
        0f, 1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f,
        1f, 0f, 1f, 0f, -1f, 0f, 1f, 0f, 1f, 0f, -1f, 0f, -1f, 0f, -1f, 0f,
        1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f, 0f,
        0f, 1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f,
        1f, 0f, 1f, 0f, -1f, 0f, 1f, 0f, 1f, 0f, -1f, 0f, -1f, 0f, -1f, 0f,
        1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f, 0f,
        0f, 1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f,
        1f, 0f, 1f, 0f, -1f, 0f, 1f, 0f, 1f, 0f, -1f, 0f, -1f, 0f, -1f, 0f,
        1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f, 0f,
        0f, 1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f,
        1f, 0f, 1f, 0f, -1f, 0f, 1f, 0f, 1f, 0f, -1f, 0f, -1f, 0f, -1f, 0f,
        1f, 1f, 0f, 0f, -1f, 1f, 0f, 0f, 1f, -1f, 0f, 0f, -1f, -1f, 0f, 0f,
        1f, 1f, 0f, 0f, 0f, -1f, 1f, 0f, -1f, 1f, 0f, 0f, 0f, -1f, -1f, 0f,
        )
    }
}
