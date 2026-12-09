package com.bella.app.orb

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Android port of the desktop `ui/orb_render.py` shader.
 *
 * Same colours, same math, same look: a glassy glowing sphere rendered
 * per-pixel into a premultiplied ARGB frame.
 */
class OrbRenderer(
    private val size: Int,
    coreRadius: Float,
    private val supersample: Int = 2,
) {
    private val n = size * supersample
    private val corePx = coreRadius * supersample
    private val count = n * n

    private val x = FloatArray(count)
    private val y = FloatArray(count)
    private val r = FloatArray(count)
    private val ang = FloatArray(count)
    private val edgeFade = FloatArray(count)

    private val lutStandby = Array(256) { FloatArray(3) }
    private val lutListen = Array(256) { FloatArray(3) }
    private val dither = FloatArray(size * size * 4)

    private val tempR = FloatArray(count)
    private val tempG = FloatArray(count)
    private val tempB = FloatArray(count)
    private val tempA = FloatArray(count)

    init {
        val centre = (n - 1) / 2f
        for (j in 0 until n) {
            for (i in 0 until n) {
                val index = j * n + i
                val nx = (i - centre) / corePx
                val ny = (j - centre) / corePx
                x[index] = nx
                y[index] = ny
                r[index] = hypot(nx, ny)
                ang[index] = atan2(ny, nx)
            }
        }

        val limit = (n / 2f) / corePx
        for (index in 0 until count) {
            edgeFade[index] = 1f - smooth(limit * 0.62f, limit * 0.98f, r[index])
        }

        val random = Random(11)
        for (index in dither.indices) {
            dither[index] = (random.nextFloat() - 0.5f) / 255f
        }

        for (k in 0 until 256) {
            val f = k / 255f
            for (channel in 0 until 3) {
                lutStandby[k][channel] = ramp(f, channel, STANDBY)
                lutListen[k][channel] = ramp(f, channel, LISTEN)
            }
        }
    }

    fun render(
        t: Float,
        mix: Float,
        level: Float,
        press: Float,
        burst: Float?,
        appear: Float,
        ambientMix: Float = 0f,
    ): IntArray {
        val m = mix
        val speed = 0.55f + 0.9f * m
        val breathHz = 1f / (4.2f - 2.6f * m)
        val breath = 0.5f + 0.5f * sin(t * 2f * PI.toFloat() * breathHz)
        val organic = 0.5f + 0.25f * sin(t * 7.3f) + 0.25f * sin(t * 11.9f + 1.3f)
        val energy = m * (0.35f * organic + 0.65f * level)
        val scale = (0.965f + 0.035f * breath + 0.05f * energy) *
            (1f - 0.08f * press) * (0.7f + 0.3f * appear)

        val w = t * speed
        val a = w * 0.42f
        val ca = cos(a)
        val sa = sin(a)
        val invScale = 1f / scale
        val filmicNorm = 1f / (1f - exp(-2.2f))
        val rippleM = max(m, ambientMix)

        for (index in 0 until count) {
            val ru = r[index] * invScale
            val nx = x[index] * invScale
            val ny = y[index] * invScale
            val z = sqrt((1f - ru * ru).coerceIn(0f, 1f))

            val px = nx * ca + z * sa
            val pz = -nx * sa + z * ca

            var f = sin(2.6f * px + 1.8f * sin(2.1f * ny + 0.9f * w) + 0.7f * w)
            f += sin(2.9f * ny + 1.6f * sin(2.4f * pz - 0.8f * w) - 0.6f * w)
            f += sin(3.1f * pz + 1.7f * sin(2.0f * px + 0.7f * w) + 0.5f * w)
            f = f * (1f / 6f) + 0.5f

            val lutIndex = (f.coerceIn(0f, 1f) * 255f).toInt()
            var cr = lutStandby[lutIndex][0] * (1f - m) + lutListen[lutIndex][0] * m
            var cg = lutStandby[lutIndex][1] * (1f - m) + lutListen[lutIndex][1] * m
            var cb = lutStandby[lutIndex][2] * (1f - m) + lutListen[lutIndex][2] * m

            var body = 0.30f + 0.80f * z.pow(1.15f)
            body *= 0.62f + 0.30f * m + 0.15f * energy
            cr *= body
            cg *= body
            cb *= body

            val core = exp(-(ru / 0.58f).pow(2f))
            val coreGain = 0.10f + 0.20f * breath * (1f - m) + m * (0.12f + 0.30f * energy)
            cr += core * coreGain * 0.85f
            cg += core * coreGain * 0.90f
            cb += core * coreGain * 1.00f

            val fres = (1f - z).pow(2.4f)
            val fresGain = fres * (0.55f + 0.45f * m + 0.25f * energy)
            cr += (RIM_STANDBY[0] * (1f - m) + RIM_LISTEN[0] * m) * fresGain
            cg += (RIM_STANDBY[1] * (1f - m) + RIM_LISTEN[1] * m) * fresGain
            cb += (RIM_STANDBY[2] * (1f - m) + RIM_LISTEN[2] * m) * fresGain

            val bd = (nx - 0.34f).pow(2f) + (ny - 0.60f).pow(2f)
            val bounce = exp(-bd / 0.10f) * (1f - z).pow(1.1f) * (0.35f + 0.35f * m)
            cr += BOUNCE[0] * bounce
            cg += BOUNCE[1] * bounce
            cb += BOUNCE[2] * bounce

            val gd = ((nx + 0.30f) / 0.46f).pow(2f) + ((ny + 0.44f) / 0.24f).pow(2f)
            val gloss = exp(-gd * 1.7f) * smooth(0f, 0.35f, z)
            val pin = exp(-(((nx + 0.42f).pow(2f) + (ny + 0.52f).pow(2f)) / 0.010f))
            val spec = (0.38f + 0.17f * m) * gloss + 0.55f * pin
            cr += spec
            cg += spec
            cb += spec

            cr = ((1f - exp(-2.2f * cr)) * filmicNorm).coerceIn(0f, 1f)
            cg = ((1f - exp(-2.2f * cg)) * filmicNorm).coerceIn(0f, 1f)
            cb = ((1f - exp(-2.2f * cb)) * filmicNorm).coerceIn(0f, 1f)

            val cov = ((1f - ru) * corePx * scale + 0.5f).coerceIn(0f, 1f)

            val d = max(ru - 0.85f, 0f)
            val fall = exp(-((d / (0.58f + 0.22f * m + 0.15f * energy))).pow(1.5f))
            val hue = 0.5f + 0.5f * sin(ang[index] + t * 0.55f * speed + 1.7f * f)
            val hueIndex = (hue * 255f).toInt().coerceIn(0, 255)
            val bAlphaRaw = fall *
                (0.20f + 0.10f * breath * (1f - m) + 0.42f * m + 0.30f * energy)
            val bAlpha = (bAlphaRaw * edgeFade[index]).coerceIn(0f, 1f)
            val bR = (lutStandby[hueIndex][0] * (1f - m) + lutListen[hueIndex][0] * m) * 1.15f
            val bG = (lutStandby[hueIndex][1] * (1f - m) + lutListen[hueIndex][1] * m) * 1.15f
            val bB = (lutStandby[hueIndex][2] * (1f - m) + lutListen[hueIndex][2] * m) * 1.15f

            var ring = 0f
            if (rippleM > 0.01f) {
                for (k in 0 until 3) {
                    val ph = (t * 0.50f + k / 3f) % 1f
                    val rad = 1.08f + ph * 1.35f
                    val wid = 0.05f + 0.09f * ph
                    ring += exp(-((ru - rad) / wid).pow(2f)) * (1f - ph).pow(1.6f) * 0.38f * rippleM
                }
            }
            if (burst != null && burst < 1f) {
                val rad = 1f + burst * 1.6f
                val wid = 0.06f + 0.12f * burst
                ring += exp(-((ru - rad) / wid).pow(2f)) * (1f - burst).pow(1.4f) * 0.75f
            }
            ring = (ring * edgeFade[index]).coerceIn(0f, 1f)

            val layerA = bAlpha + ring - bAlpha * ring
            val layerR = bR * (bAlpha * (1f - ring)) + RIPPLE[0] * ring
            val layerG = bG * (bAlpha * (1f - ring)) + RIPPLE[1] * ring
            val layerB = bB * (bAlpha * (1f - ring)) + RIPPLE[2] * ring

            val alpha = cov + layerA * (1f - cov)
            val rgbR = cr * cov + layerR * (1f - cov)
            val rgbG = cg * cov + layerG * (1f - cov)
            val rgbB = cb * cov + layerB * (1f - cov)

            val outA = alpha * appear
            tempA[index] = outA
            tempR[index] = min(rgbR * appear, outA)
            tempG[index] = min(rgbG * appear, outA)
            tempB[index] = min(rgbB * appear, outA)
        }

        val out = IntArray(size * size)
        val inv = 1f / (supersample * supersample)
        for (oy in 0 until size) {
            for (ox in 0 until size) {
                var sr = 0f
                var sg = 0f
                var sb = 0f
                var sa = 0f
                for (jy in 0 until supersample) {
                    val row = (oy * supersample + jy) * n
                    for (jx in 0 until supersample) {
                        val index = row + ox * supersample + jx
                        sr += tempR[index]
                        sg += tempG[index]
                        sb += tempB[index]
                        sa += tempA[index]
                    }
                }
                val outIndex = oy * size + ox
                val a8 = quantize(sa * inv, dither[outIndex * 4 + 3])
                val r8 = min(quantize(sr * inv, dither[outIndex * 4]), a8)
                val g8 = min(quantize(sg * inv, dither[outIndex * 4 + 1]), a8)
                val b8 = min(quantize(sb * inv, dither[outIndex * 4 + 2]), a8)
                out[outIndex] = (a8 shl 24) or (r8 shl 16) or (g8 shl 8) or b8
            }
        }
        return out
    }

    private fun ramp(value: Float, channel: Int, colors: Array<FloatArray>): Float {
        if (value <= POS[0]) return colors[0][channel]
        for (index in 1 until POS.size) {
            if (value <= POS[index]) {
                val t = (value - POS[index - 1]) / (POS[index] - POS[index - 1])
                return colors[index - 1][channel] +
                    (colors[index][channel] - colors[index - 1][channel]) * t
            }
        }
        return colors.last()[channel]
    }

    private fun quantize(value: Float, ditherValue: Float): Int =
        ((value + ditherValue).coerceIn(0f, 1f) * 255f + 0.5f).toInt().coerceIn(0, 255)

    companion object {
        private val POS = floatArrayOf(0f, 0.33f, 0.62f, 1f)

        private val STANDBY = arrayOf(
            rgb("#1a1a4a"), rgb("#3b3290"), rgb("#6b52d6"), rgb("#8fa4f0"),
        )
        private val LISTEN = arrayOf(
            rgb("#2a3cd8"), rgb("#2fa8ff"), rgb("#a77bff"), rgb("#ff7ac8"),
        )

        private val RIM_STANDBY = rgb("#9a94ff")
        private val RIM_LISTEN = rgb("#b8f0ff")
        private val RIPPLE = rgb("#c7ecff")
        private val BOUNCE = rgb("#7fd8ff")

        private fun rgb(hex: String): FloatArray {
            val h = hex.trimStart('#')
            return floatArrayOf(
                h.substring(0, 2).toInt(16) / 255f,
                h.substring(2, 4).toInt(16) / 255f,
                h.substring(4, 6).toInt(16) / 255f,
            )
        }
    }
}

internal fun smooth(edge0: Float, edge1: Float, value: Float): Float {
    val t = ((value - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
