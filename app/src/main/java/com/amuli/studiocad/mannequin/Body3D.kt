package com.amuli.studiocad.mannequin

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.amuli.studiocad.model.MeasureKey
import java.util.Arrays
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Maniquí infantil / adulto en 3D real, armado desde cero con las medidas de la tabla.
 * Cada parte del cuerpo es un tubo de anillos elípticos suavizados; se dibuja con un
 * renderizador propio (sin librerías 3D): se ordena por profundidad y se sombrea con luz fija,
 * así que se puede girar con el dedo y se ve liso y con volumen.
 * Ejes (mm): x a la derecha, y hacia abajo, z hacia el frente (hacia quien mira).
 */

private const val ROLE_TORSO = 0
private const val ROLE_HEAD = 1
private const val ROLE_NECK = 2
private const val ROLE_ARM = 3
private const val ROLE_HAND = 4
private const val ROLE_LEG = 5
private const val ROLE_FOOT = 6
private const val ROLE_PLATE = 7

/** Alturas y grosores del cuerpo por proporciones reales (más "bebé" en tallas chicas). */
class Anat(bm: BodyModel) {
    private val t = ((bm.H - 900.0) / 800.0).coerceIn(0.0, 1.0)
    /** 1 = niño pequeño, 0 = adolescente o adulto. */
    val k: Double = ((1500.0 - bm.H) / 700.0).coerceIn(0.0, 1.0)
    val wy: Double = max(bm.H * (0.425 - 0.045 * t), bm.armpitY + 30.0)
    val hy: Double = max(bm.H * (0.50 - 0.035 * t), wy + 0.05 * bm.H)
    val cy: Double = max(bm.H * (0.585 - 0.055 * t), hy + 0.05 * bm.H)
    val ky: Double = cy + (bm.ankleY - cy) * 0.5
    val armLen: Double = bm.H * (0.335 - 0.012 * k)
    val handLen: Double = bm.H * 0.11
    val thigh: Double = bm.thighHalf * (1.0 + 0.12 * k)
    val knee: Double = bm.kneeHalf * (1.0 + 0.08 * k)
    val ankle: Double = bm.ankleHalf * (1.0 + 0.10 * k)
    val arm: Double = bm.armHalf * (1.0 + 0.10 * k)
    val wrist: Double = bm.wristHalf * (1.0 + 0.10 * k)
}

private class Spec(val dense: List<DoubleArray>, val seg: Int, val role: Int, val side: Int)


private class MeshData(
    val px: FloatArray, val py: FloatArray, val pz: FloatArray,
    val qi: IntArray, val qn: FloatArray, val qkind: IntArray,
    val tStart: IntArray, val tEnd: IntArray, val tRole: IntArray, val tSide: IntArray,
    val tCx: FloatArray, val tCy: FloatArray, val tCz: FloatArray,
    val torY: DoubleArray, val torA: DoubleArray, val torB: DoubleArray, val torC: DoubleArray
)

private fun crom(a: Double, b: Double, c: Double, d: Double, t: Double): Double {
    val t2 = t * t
    val t3 = t2 * t
    return 0.5 * ((2.0 * b) + (-a + c) * t + (2.0 * a - 5.0 * b + 4.0 * c - d) * t2 + (-a + 3.0 * b - 3.0 * c + d) * t3)
}

/** Reparte más anillos entre los puntos de control con una curva suave (Catmull-Rom). */
private fun densify(c: List<DoubleArray>, sub: Int): List<DoubleArray> {
    val out = ArrayList<DoubleArray>()
    val n = c.size
    for (i in 0 until n - 1) {
        val p0 = c[max(i - 1, 0)]
        val p1 = c[i]
        val p2 = c[i + 1]
        val p3 = c[min(i + 2, n - 1)]
        for (k in 0 until sub) {
            val t = k.toDouble() / sub
            val r = DoubleArray(6)
            for (m in 0 until 6) r[m] = crom(p0[m], p1[m], p2[m], p3[m], t)
            if (r[3] < 0.3) r[3] = 0.3
            if (r[4] < 0.3) r[4] = 0.3
            if (r[5] < 0.3) r[5] = 0.3
            out.add(r)
        }
    }
    out.add(c[n - 1].copyOf())
    return out
}

/**
 * Estación de un tubo: centro x, y, z; semi-ancho a; semi-fondo hacia el frente bf y hacia atrás bb
 * (del anillo horizontal). Con bf y bb distintos salen el pecho, la barriga, los glúteos, etc.
 */
private fun st(cx: Double, y: Double, cz: Double, a: Double, bf: Double, bb: Double): DoubleArray =
    doubleArrayOf(cx, y, cz, a, bf, bb)

private fun buildSpecs(bm: BodyModel, sh: Double, an: Anat): List<Spec> {
    val specs = ArrayList<Spec>()
    val t = ((bm.H - 900.0) / 800.0).coerceIn(0.0, 1.0)
    val hh = bm.headH
    val hw = hh * (0.375 - 0.03 * t + 0.035 * an.k)
    val hdy = 0.015 * bm.H * an.k
    val nh = bm.neckHalf
    val ay = bm.armpitY
    val wy = an.wy
    val hy = an.hy
    val cy = an.cy
    val ch = bm.chestHalf
    val wh = bm.waistHalf
    val hp = bm.hipHalf

    // torso (pecho, barriga y glúteos distintos por delante y por detrás)
    val nx0 = nh * 1.0
    val ny0 = bm.shY - 8.0
    val tx = sh * 0.97
    val ty = bm.shY + bm.drop * 0.9 + 4.0
    val pa = doubleArrayOf(
        nx0, nx0 + (tx - nx0) * 0.35, nx0 + (tx - nx0) * 0.72, tx, sh * 1.01, ch * 1.02, ch * 0.995,
        wh, (wh + hp) / 2.0 * 1.02, hp * 0.99, hp * 0.99, hp * 0.97, hp * 0.93, hp * 0.80
    )
    val py = doubleArrayOf(
        ny0, ny0 + (ty - ny0) * 0.15, ny0 + (ty - ny0) * 0.55, ty, ty + (ay - ty) * 0.3, ay - 6.0,
        ay + (wy - ay) * 0.5, wy, wy + (hy - wy) * 0.5, hy, hy + (cy - hy) * 0.5, cy - 26.0, cy - 6.0, cy + 14.0
    )
    val rf = doubleArrayOf(0.62, 0.70, 0.76, 0.78, 0.78, 0.78, 0.84, 0.90, 0.92, 0.88, 0.84, 0.76, 0.60, 0.42)
    val rb = doubleArrayOf(0.62, 0.70, 0.74, 0.76, 0.76, 0.76, 0.72, 0.72, 0.82, 0.94, 0.96, 0.90, 0.70, 0.45)
    val tor = ArrayList<DoubleArray>()
    for (i in pa.indices) {
        val a = pa[i]
        val y = py[i]
        val rfi = if (i in 6..10) rf[i] * (1.0 + 0.12 * an.k) else rf[i]
        var bf = max(a * rfi, nh)
        var bb = max(a * rb[i], nh)
        if (y < ay) {
            bf = min(bf, bm.chestD)
            bb = min(bb, bm.chestD * 0.95)
        }
        tor.add(st(0.0, y, 0.0, a, bf, bb))
    }
    specs.add(Spec(densify(tor, 4), 28, ROLE_TORSO, 0))

    // cabeza: nuca redondeada, frente plana, mejillas y mentón hacia delante
    val hf = doubleArrayOf(0.0, 0.012, 0.10, 0.28, 0.46, 0.62, 0.78, 0.91, 0.985, 1.0)
    val hm = doubleArrayOf(0.03, 0.52, 0.88, 1.0, 0.99, 0.93, 0.78, 0.52, 0.22, 0.03)
    val hfr = doubleArrayOf(0.03, 0.55, 0.86, 0.88, 0.90, 0.96, 0.90, 0.80, 0.45, 0.05)
    val hbk = doubleArrayOf(0.03, 0.62, 0.98, 1.12, 1.08, 0.92, 0.70, 0.45, 0.20, 0.05)
    val head = ArrayList<DoubleArray>()
    for (i in hf.indices) {
        val boost = if (hf[i] == 0.46 || hf[i] == 0.62 || hf[i] == 0.78) 1.0 + 0.05 * an.k else 1.0
        head.add(st(0.0, hh * hf[i] + hdy, hh * 0.01, hw * hm[i] * boost, hw * hfr[i] * (1.0 + 0.04 * an.k), hw * hbk[i]))
    }
    specs.add(Spec(densify(head, 4), 28, ROLE_HEAD, 0))

    // cuello
    val nk = 1.0 + 0.12 * an.k
    val neck = listOf(
        st(0.0, hh * 0.8, hh * 0.02, nh * 0.95 * nk, nh * 0.95 * nk, nh * 0.95 * nk),
        st(0.0, (hh * 0.8 + bm.shY + 10.0) / 2.0, 0.0, nh * nk, nh * nk, nh * nk),
        st(0.0, bm.shY + 10.0, 0.0, nh * 1.12 * nk, nh * 1.12 * nk, nh * 1.12 * nk)
    )
    specs.add(Spec(densify(neck, 3), 16, ROLE_NECK, 0))

    // brazos (con ligero codo hacia delante), manos con palma, 4 dedos y pulgar
    val ang = 0.14
    val ah = an.arm
    val ln = an.armLen
    for (side in listOf(-1.0, 1.0)) {
        val sd = if (side < 0) 0 else 1
        val a0x = side * (sh - ah * 0.9)
        val a0y = bm.shY + bm.drop + ah * 0.6
        val ts = doubleArrayOf(-0.06, 0.0, 0.25, 0.50, 0.74, 0.98)
        val rr = doubleArrayOf(0.55, 1.0, 0.92, 0.80, 0.84, 0.0)
        val zz = doubleArrayOf(0.0, 0.0, 0.0, 6.0, 10.0, 12.0)
        val arm = ArrayList<DoubleArray>()
        for (i in ts.indices) {
            val r = if (rr[i] == 0.0) an.wrist * 1.05 else ah * rr[i]
            arm.add(st(a0x + side * sin(ang) * ln * ts[i], a0y + cos(ang) * ln * ts[i], zz[i], r, r, r))
        }
        specs.add(Spec(densify(arm, 3), 16, ROLE_ARM, sd))

        val wx = a0x + side * sin(ang) * ln * 0.98
        val wy2 = a0y + cos(ang) * ln * 0.98
        val hl = an.handLen
        val hwd = an.wrist * 1.35 * (1.0 + 0.10 * an.k)
        val dx = side * sin(ang)
        val dy = cos(ang)

        val pd = doubleArrayOf(-5.0, 0.12 * hl, 0.30 * hl, 0.52 * hl, 0.58 * hl)
        val pA = doubleArrayOf(an.wrist, hwd * 0.62, hwd * 0.58, hwd * 0.50, hwd * 0.36)
        val pB = doubleArrayOf(an.wrist * 1.05, hwd * 0.90, hwd * 0.95, hwd * 0.88, hwd * 0.72)
        val pZ = doubleArrayOf(12.0, 13.0, 14.0, 15.0, 15.0)
        val palm = ArrayList<DoubleArray>()
        for (i in pd.indices) {
            palm.add(st(wx + dx * pd[i], wy2 + dy * pd[i], pZ[i], pA[i], pB[i], pB[i]))
        }
        specs.add(Spec(densify(palm, 3), 14, ROLE_HAND, sd))

        val flk = 1.0 - 0.12 * an.k
        val fl = doubleArrayOf(0.50 * flk, 0.58 * flk, 0.54 * flk, 0.42 * flk)
        val fz = doubleArrayOf(-0.66, -0.22, 0.22, 0.66)
        val fdf = doubleArrayOf(0.0, 0.5, 0.85, 1.0)
        val fr = doubleArrayOf(0.21, 0.19, 0.15, 0.07)
        val fcurl = doubleArrayOf(0.0, 4.0, 9.0, 12.0)
        for (f in fl.indices) {
            val fing = ArrayList<DoubleArray>()
            for (k in fdf.indices) {
                val d = 0.52 * hl + fl[f] * hl * fdf[k]
                val rad = hwd * fr[k]
                fing.add(st(wx + dx * d, wy2 + dy * d, 15.0 + hwd * 0.74 * fz[f] + fcurl[k], rad, rad, rad))
            }
            specs.add(Spec(densify(fing, 2), 8, ROLE_HAND, sd))
        }
        val tdf = doubleArrayOf(0.0, 0.5, 1.0)
        val tr = doubleArrayOf(0.24, 0.20, 0.12)
        val tz = doubleArrayOf(0.78, 0.98, 1.12)
        val thumb = ArrayList<DoubleArray>()
        for (k in tdf.indices) {
            val d = 0.15 * hl + 0.30 * hl * tdf[k]
            val rad = hwd * tr[k]
            thumb.add(st(wx + dx * d, wy2 + dy * d, 15.0 + hwd * tz[k] + 4.0 * tdf[k], rad, rad, rad))
        }
        specs.add(Spec(densify(thumb, 2), 8, ROLE_HAND, sd))
    }

    // piernas (muslo, rodilla, pantorrilla marcada atrás) y pies
    for (side in listOf(-1.0, 1.0)) {
        val sd = if (side < 0) 0 else 1
        val xt = side * hp * 0.50
        val xm = side * hp * 0.48
        val xk = side * hp * 0.45
        val xa = side * hp * 0.42
        val yMid = cy + (an.ky - cy) * 0.5
        val yCalf = an.ky + (bm.ankleY - an.ky) * 0.30
        val yEnd = bm.H * 0.975
        val tt = an.thigh
        val kk = an.knee
        val aa = an.ankle
        val leg = listOf(
            st(xt, hy + (cy - hy) * 0.3, 0.0, tt * 0.95, tt * 0.95, tt * 1.0),
            st(xt, cy, 0.0, tt, tt, tt * 1.08),
            st(xm, yMid, 0.0, tt * 0.88, tt * 0.88, tt * 0.92),
            st(xk, an.ky, 0.0, kk, kk * 1.02, kk * 0.95),
            st(xk * 0.98 + xa * 0.02, yCalf, 0.0, kk * 0.96, kk * 0.90, kk * 1.12),
            st(xa, bm.ankleY, 0.0, aa * 1.05, aa * 1.05, aa * 1.05),
            st(xa, yEnd, 0.0, aa * 0.95, aa * 0.95, aa * 0.95)
        )
        specs.add(Spec(densify(leg, 3), 16, ROLE_LEG, sd))

        val lf = bm.H * 0.15
        val fc = xa + side * aa * 0.30
        val y1 = bm.ankleY + 2.0
        val y2 = bm.H * 0.992
        val foot = listOf(
            st(xa, y1, 0.0, aa, aa * 1.05, aa * 1.25),
            st(fc, y1 + (y2 - y1) * 0.45, 0.0, aa * 1.1, lf * 0.55, lf * 0.20),
            st(fc, y2 - 4.0, 0.0, aa * 1.2, lf * 0.78, lf * 0.22),
            st(fc, y2, 0.0, aa * 1.12, lf * 0.80, lf * 0.22)
        )
        specs.add(Spec(densify(foot, 3), 16, ROLE_FOOT, sd))
    }
    return specs
}

private fun buildMesh(bm: BodyModel, sh: Double, an: Anat): MeshData {
    val specs = buildSpecs(bm, sh, an)
    val vX = ArrayList<Float>()
    val vY = ArrayList<Float>()
    val vZ = ArrayList<Float>()
    val nX = ArrayList<Float>()
    val nY = ArrayList<Float>()
    val nZ = ArrayList<Float>()
    val qIdx = ArrayList<Int>()
    val qKind = ArrayList<Int>()
    val nt = specs.size + 1
    val tStart = IntArray(nt)
    val tEnd = IntArray(nt)
    val tRole = IntArray(nt)
    val tSide = IntArray(nt)
    val tCx = FloatArray(nt)
    val tCy = FloatArray(nt)
    val tCz = FloatArray(nt)

    for (ti in specs.indices) {
        val sp = specs[ti]
        val dense = sp.dense
        val seg = sp.seg
        val rr = dense.size
        val base = vX.size
        val pos = DoubleArray(rr * seg * 3)
        for (i in 0 until rr) {
            val d = dense[i]
            for (j in 0 until seg) {
                val p = 2.0 * Math.PI * j / seg
                val sn = sin(p)
                val k = (i * seg + j) * 3
                pos[k] = d[0] + d[3] * cos(p)
                pos[k + 1] = d[1]
                pos[k + 2] = d[2] + (if (sn >= 0.0) d[4] else d[5]) * sn
            }
        }
        tStart[ti] = qIdx.size / 4
        for (i in 0 until rr) {
            val d = dense[i]
            val i0 = max(i - 1, 0)
            val i1 = min(i + 1, rr - 1)
            for (j in 0 until seg) {
                val j0 = (j + seg - 1) % seg
                val j1 = (j + 1) % seg
                val ka = (i1 * seg + j) * 3
                val kb = (i0 * seg + j) * 3
                val kc = (i * seg + j1) * 3
                val kd = (i * seg + j0) * 3
                val ux = pos[ka] - pos[kb]
                val uy = pos[ka + 1] - pos[kb + 1]
                val uz = pos[ka + 2] - pos[kb + 2]
                val wx = pos[kc] - pos[kd]
                val wy = pos[kc + 1] - pos[kd + 1]
                val wz = pos[kc + 2] - pos[kd + 2]
                var gx = uy * wz - uz * wy
                var gy = uz * wx - ux * wz
                var gz = ux * wy - uy * wx
                val gl = sqrt(gx * gx + gy * gy + gz * gz)
                if (gl < 1e-6) {
                    gx = 0.0
                    gy = if (i == 0) -1.0 else 1.0
                    gz = 0.0
                } else {
                    gx /= gl
                    gy /= gl
                    gz /= gl
                    val k = (i * seg + j) * 3
                    val rx = pos[k] - d[0]
                    val rz = pos[k + 2] - d[2]
                    if (gx * rx + gz * rz < 0.0) {
                        gx = -gx
                        gy = -gy
                        gz = -gz
                    }
                }
                val k = (i * seg + j) * 3
                vX.add(pos[k].toFloat())
                vY.add(pos[k + 1].toFloat())
                vZ.add(pos[k + 2].toFloat())
                nX.add(gx.toFloat())
                nY.add(gy.toFloat())
                nZ.add(gz.toFloat())
            }
        }
        for (i in 0 until rr - 1) {
            for (j in 0 until seg) {
                val j1 = (j + 1) % seg
                qIdx.add(base + i * seg + j)
                qIdx.add(base + i * seg + j1)
                qIdx.add(base + (i + 1) * seg + j1)
                qIdx.add(base + (i + 1) * seg + j)
                qKind.add(0)
            }
        }
        tEnd[ti] = qIdx.size / 4
        tRole[ti] = sp.role
        tSide[ti] = sp.side
        var sx = 0.0
        var sy = 0.0
        var sz = 0.0
        for (d in dense) {
            sx += d[0]
            sy += d[1]
            sz += d[2]
        }
        tCx[ti] = (sx / dense.size).toFloat()
        tCy[ti] = (sy / dense.size).toFloat()
        tCz[ti] = (sz / dense.size).toFloat()
    }

    // base plana de metal (caras planas con su propia normal)
    val plate = specs.size
    tStart[plate] = qIdx.size / 4
    val bw = bm.hipHalf * 1.9
    val zh = bm.H * 0.13
    val yT = bm.H * 0.992
    val yB = bm.H * 1.006
    fun face(p: DoubleArray, nx: Double, ny: Double, nz: Double) {
        val b0 = vX.size
        for (k in 0 until 4) {
            vX.add(p[k * 3].toFloat())
            vY.add(p[k * 3 + 1].toFloat())
            vZ.add(p[k * 3 + 2].toFloat())
            nX.add(nx.toFloat())
            nY.add(ny.toFloat())
            nZ.add(nz.toFloat())
        }
        qIdx.add(b0)
        qIdx.add(b0 + 1)
        qIdx.add(b0 + 2)
        qIdx.add(b0 + 3)
        qKind.add(1)
    }
    face(doubleArrayOf(-bw, yT, -zh, bw, yT, -zh, bw, yT, zh, -bw, yT, zh), 0.0, -1.0, 0.0)
    face(doubleArrayOf(-bw, yT, zh, bw, yT, zh, bw, yB, zh, -bw, yB, zh), 0.0, 0.0, 1.0)
    face(doubleArrayOf(-bw, yT, -zh, bw, yT, -zh, bw, yB, -zh, -bw, yB, -zh), 0.0, 0.0, -1.0)
    face(doubleArrayOf(bw, yT, -zh, bw, yT, zh, bw, yB, zh, bw, yB, -zh), 1.0, 0.0, 0.0)
    face(doubleArrayOf(-bw, yT, -zh, -bw, yT, zh, -bw, yB, zh, -bw, yB, -zh), -1.0, 0.0, 0.0)
    tEnd[plate] = qIdx.size / 4
    tRole[plate] = ROLE_PLATE

    val px = vX.toFloatArray()
    val pyy = vY.toFloatArray()
    val pz = vZ.toFloatArray()
    val qi = qIdx.toIntArray()
    val nq = qi.size / 4
    val qn = FloatArray(nq * 3)
    for (q in 0 until nq) {
        var ax = 0f
        var ay = 0f
        var az = 0f
        for (k in 0 until 4) {
            val v = qi[q * 4 + k]
            ax += nX[v]
            ay += nY[v]
            az += nZ[v]
        }
        val l = sqrt(ax * ax + ay * ay + az * az) + 1e-9f
        qn[q * 3] = ax / l
        qn[q * 3 + 1] = ay / l
        qn[q * 3 + 2] = az / l
    }

    val torso = specs[0].dense
    val torY = DoubleArray(torso.size)
    val torA = DoubleArray(torso.size)
    val torB = DoubleArray(torso.size)
    val torC = DoubleArray(torso.size)
    for (i in torso.indices) {
        torY[i] = torso[i][1]
        torA[i] = torso[i][3]
        torB[i] = torso[i][4]
        torC[i] = torso[i][5]
    }
    return MeshData(
        px, pyy, pz, qi, qn, qKind.toIntArray(), tStart, tEnd, tRole, tSide, tCx, tCy, tCz,
        torY, torA, torB, torC
    )
}

class Body3D(val bm: BodyModel) {
    /** Semi-ancho de hombros de la figura (el mismo que usa la figura 2D). */
    val sh: Double = figShoulderHalf(bm)
    /** Alturas del cuerpo por proporciones reales. */
    val an: Anat = Anat(bm)
    private val m: MeshData = buildMesh(bm, sh, an)
    private val nv = m.px.size
    private val nq = m.qkind.size
    private val xs = FloatArray(nv)
    private val ys = FloatArray(nv)
    private val zs = FloatArray(nv)
    private val keys = LongArray(nq)
    private val path = Path()
    /** Altura sobre la que se inclina el maniquí al mirarlo desde arriba o desde abajo. */
    val pivotY: Double = bm.H * 0.5

    private fun interp(arr: DoubleArray, y: Double): Double {
        val yy = m.torY
        val n = yy.size
        if (y <= yy[0]) return arr[0]
        if (y >= yy[n - 1]) return arr[n - 1]
        var i = 0
        while (i < n - 2 && yy[i + 1] < y) i++
        val span = yy[i + 1] - yy[i]
        val f = if (span > 1e-9) (y - yy[i]) / span else 0.0
        return arr[i] + (arr[i + 1] - arr[i]) * f
    }

    /** Semi-ancho del torso a la altura y (mm). */
    fun torsoA(y: Double): Double = interp(m.torA, y)

    /** Semi-fondo del torso hacia el frente a la altura y (mm). */
    fun torsoB(y: Double): Double = interp(m.torB, y)

    /** Semi-fondo del torso hacia la espalda a la altura y (mm). */
    fun torsoC(y: Double): Double = interp(m.torC, y)

    /** Gira primero de lado (yaw) y luego inclina (pitch > 0: se mira desde arriba). */
    fun draw(ds: DrawScope, sc: Scene, yaw: Float, pitch: Float, dark: Boolean) {
        val c = cos(yaw.toDouble()).toFloat()
        val s = sin(yaw.toDouble()).toFloat()
        val cp = cos(pitch.toDouble()).toFloat()
        val sp = sin(pitch.toDouble()).toFloat()
        val yc = pivotY.toFloat()
        for (v in 0 until nv) {
            val x1 = m.px[v] * c + m.pz[v] * s
            val z1 = -m.px[v] * s + m.pz[v] * c
            val dy = m.py[v] - yc
            xs[v] = x1
            ys[v] = yc + dy * cp + z1 * sp
            zs[v] = -dy * sp + z1 * cp
        }
        val nt = m.tRole.size
        val legs = ArrayList<Int>()
        val arms = ArrayList<Int>()
        var torso = -1
        var head = -1
        var neck = -1
        for (t in 0 until nt) {
            when (m.tRole[t]) {
                ROLE_LEG -> legs.add(t)
                ROLE_ARM -> arms.add(t)
                ROLE_TORSO -> torso = t
                ROLE_HEAD -> head = t
                ROLE_NECK -> neck = t
            }
        }
        fun czr(t: Int): Float {
            val z1 = -m.tCx[t] * s + m.tCz[t] * c
            return -(m.tCy[t] - yc) * sp + z1 * cp
        }
        legs.sortBy { czr(it) }
        arms.sortBy { czr(it) }

        val seq = ArrayList<Int>()
        seq.add(nt - 1)
        for (lg in legs) {
            seq.add(lg)
            for (u in 0 until nt) {
                if (m.tRole[u] == ROLE_FOOT && m.tSide[u] == m.tSide[lg]) seq.add(u)
            }
        }
        if (neck >= 0) seq.add(neck)

        fun addArm(a: Int) {
            seq.add(a)
            val hs = ArrayList<Int>()
            for (u in 0 until nt) {
                if (m.tRole[u] == ROLE_HAND && m.tSide[u] == m.tSide[a]) hs.add(u)
            }
            if (hs.isNotEmpty()) {
                seq.add(hs[0])
                val rest = ArrayList<Int>()
                for (k in 1 until hs.size) rest.add(hs[k])
                rest.sortBy { czr(it) }
                seq.addAll(rest)
            }
        }
        for (a in arms) {
            if (czr(a) < 30f) addArm(a)
        }
        if (torso >= 0) seq.add(torso)
        for (a in arms) {
            if (czr(a) >= 30f) addArm(a)
        }
        if (head >= 0) seq.add(head)

        val bodyR = if (dark) 0.850f else 0.860f
        val bodyG = if (dark) 0.865f else 0.872f
        val bodyB = if (dark) 0.885f else 0.890f
        val lx = -0.451f
        val ly = -0.551f
        val lz = 0.702f

        for (t in seq) {
            var cnt = 0
            for (q in m.tStart[t] until m.tEnd[t]) {
                val n0 = m.qn[q * 3]
                val n1 = m.qn[q * 3 + 1]
                val n2 = m.qn[q * 3 + 2]
                val nz1 = -n0 * s + n2 * c
                val nzr = -n1 * sp + nz1 * cp
                if (nzr < -0.03f) continue
                val zc = (zs[m.qi[q * 4]] + zs[m.qi[q * 4 + 1]] + zs[m.qi[q * 4 + 2]] + zs[m.qi[q * 4 + 3]]) * 0.25f
                keys[cnt] = (((zc + 4000f) * 50f).toLong() shl 20) or q.toLong()
                cnt++
            }
            Arrays.sort(keys, 0, cnt)
            for (k in 0 until cnt) {
                val q = (keys[k] and 0xFFFFFL).toInt()
                val n0 = m.qn[q * 3]
                val n1 = m.qn[q * 3 + 1]
                val n2 = m.qn[q * 3 + 2]
                val nxr = n0 * c + n2 * s
                val nz1 = -n0 * s + n2 * c
                val nyr = n1 * cp + nz1 * sp
                val nzr = -n1 * sp + nz1 * cp
                var d = nxr * lx + nyr * ly + nzr * lz
                if (d < 0f) d = 0f
                val d2 = d * d
                val d4 = d2 * d2
                val d8 = d4 * d4
                var tone = 0.46f + 0.54f * d + 0.12f * d8
                tone *= 0.82f + 0.18f * max(nzr, 0f)
                val r: Float
                val g: Float
                val b: Float
                if (m.qkind[q] == 0) {
                    r = bodyR
                    g = bodyG
                    b = bodyB
                } else {
                    r = 0.635f
                    g = 0.663f
                    b = 0.702f
                }
                val col = Color(min(r * tone, 1f), min(g * tone, 1f), min(b * tone, 1f), 1f)
                val i0 = m.qi[q * 4]
                val i1 = m.qi[q * 4 + 1]
                val i2 = m.qi[q * 4 + 2]
                val i3 = m.qi[q * 4 + 3]
                val x0 = sc.x(xs[i0].toDouble())
                val y0 = sc.y(ys[i0].toDouble())
                val x1 = sc.x(xs[i1].toDouble())
                val y1 = sc.y(ys[i1].toDouble())
                val x2 = sc.x(xs[i2].toDouble())
                val y2 = sc.y(ys[i2].toDouble())
                val x3 = sc.x(xs[i3].toDouble())
                val y3 = sc.y(ys[i3].toDouble())
                // se agranda un poco cada cara para que no queden líneas finas entre caras vecinas
                val mx = (x0 + x1 + x2 + x3) * 0.25f
                val my = (y0 + y1 + y2 + y3) * 0.25f
                val e = 1.07f
                path.reset()
                path.moveTo(mx + (x0 - mx) * e, my + (y0 - my) * e)
                path.lineTo(mx + (x1 - mx) * e, my + (y1 - my) * e)
                path.lineTo(mx + (x2 - mx) * e, my + (y2 - my) * e)
                path.lineTo(mx + (x3 - mx) * e, my + (y3 - my) * e)
                path.close()
                ds.drawPath(path, col)
            }
        }
    }
}

/** Segmentos 3D de una marca de medida (anillos y líneas que giran con el maniquí). */
private class Segs {
    val list = ArrayList<DoubleArray>()

    fun add(x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double) {
        list.add(doubleArrayOf(x0, y0, z0, x1, y1, z1))
    }

    /** Tope en cruz (visible desde cualquier ángulo) en un extremo de línea vertical. */
    fun cross(x: Double, y: Double, z: Double) {
        add(x - 14.0, y, z, x + 14.0, y, z)
        add(x, y, z - 14.0, x, y, z + 14.0)
    }

    /** Anillo: semi-ancho a, semi-fondo bf por delante y bb por detrás. */
    fun ring(cx: Double, y: Double, cz: Double, a: Double, bf: Double, bb: Double) {
        val n = 40
        var px = cx + a
        var pz = cz
        for (k in 1..n) {
            val p = 2.0 * Math.PI * k / n
            val sn = sin(p)
            val x = cx + a * cos(p)
            val z = cz + (if (sn >= 0.0) bf else bb) * sn
            add(px, y, pz, x, y, z)
            px = x
            pz = z
        }
    }

    fun ring(cx: Double, y: Double, cz: Double, a: Double, b: Double) {
        ring(cx, y, cz, a, b, b)
    }
}

fun DrawScope.drawOverlay3D(
    b: Body3D, key: MeasureKey, row: Map<MeasureKey, Double>, sc: Scene, yaw: Float, pitch: Float, col: Color
) {
    val bm = b.bm
    val value = row[key] ?: 0.0
    val sh = b.sh
    val g = Segs()
    val ang = 0.14
    val an = b.an
    val ah = an.arm
    val armX = sh - ah * 0.9
    val armY = bm.shY + bm.drop + ah * 0.6
    val rightEdge = sh + ah * 2.0 + an.armLen * 0.2

    fun vline(x: Double, y0: Double, y1: Double, z: Double) {
        g.add(x, y0, z, x, y1, z)
        g.cross(x, y0, z)
        g.cross(x, y1, z)
    }

    fun surfZ(x: Double, y: Double, sign: Double): Double {
        val a = b.torsoA(y)
        val bb = if (sign > 0.0) b.torsoB(y) else b.torsoC(y)
        val u = if (a > 1.0) min(abs(x) / a, 0.999) else 0.0
        return sign * (bb * sqrt(1.0 - u * u) + 4.0)
    }

    // línea que sigue la superficie del torso (por delante o por detrás)
    fun surfLine(x: Double, y0: Double, y1: Double, sign: Double) {
        val n = 14
        var qx = x
        var qy = y0
        var qz = surfZ(x, y0, sign)
        g.cross(qx, qy, qz)
        for (k in 1..n) {
            val y = y0 + (y1 - y0) * k / n
            val z = surfZ(x, y, sign)
            g.add(qx, qy, qz, x, y, z)
            qx = x
            qy = y
            qz = z
        }
        g.cross(qx, qy, qz)
    }

    when (key) {
        MeasureKey.HEIGHT -> vline(rightEdge, 0.0, bm.H, 0.0)
        MeasureKey.CHEST -> {
            val y = bm.armpitY + 20.0
            g.ring(0.0, y, 0.0, b.torsoA(y) + 4.0, b.torsoB(y) + 4.0, b.torsoC(y) + 4.0)
        }
        MeasureKey.WAIST -> {
            val y = an.wy
            g.ring(0.0, y, 0.0, b.torsoA(y) + 4.0, b.torsoB(y) + 4.0, b.torsoC(y) + 4.0)
        }
        MeasureKey.HIP -> {
            val y = an.hy
            g.ring(0.0, y, 0.0, b.torsoA(y) + 4.0, b.torsoB(y) + 4.0, b.torsoC(y) + 4.0)
        }
        MeasureKey.BACK_WIDTH -> {
            val y = bm.shY + (bm.armpitY - bm.shY) * 0.45
            val n = 12
            var qx = -sh * 0.85
            var qz = surfZ(qx, y, -1.0)
            g.add(qx, y - 14.0, qz, qx, y + 14.0, qz)
            for (k in 1..n) {
                val x = -sh * 0.85 + sh * 1.7 * k / n
                val z = surfZ(x, y, -1.0)
                g.add(qx, y, qz, x, y, z)
                qx = x
                qz = z
            }
            g.add(qx, y - 14.0, qz, qx, y + 14.0, qz)
        }
        MeasureKey.SHOULDER_DROP -> {
            g.add(bm.neckHalf, bm.shY, 0.0, sh * 0.95, bm.shY, 0.0)
            g.add(bm.neckHalf, bm.shY - 12.0, 0.0, bm.neckHalf, bm.shY + 12.0, 0.0)
            vline(sh * 0.92, bm.shY, bm.shY + bm.drop, 0.0)
        }
        MeasureKey.NECK -> g.ring(0.0, bm.shY - 18.0, 0.0, bm.neckHalf * 1.12 + 3.0, bm.neckHalf * 1.12 + 3.0)
        MeasureKey.FRONT_LENGTH -> surfLine(bm.chestHalf * 0.55, bm.shY, an.wy, 1.0)
        MeasureKey.BACK_LENGTH -> surfLine(-bm.chestHalf * 0.55, bm.shY, an.wy, -1.0)
        MeasureKey.SLEEVE_SHORT, MeasureKey.SLEEVE_LONG -> {
            val x0 = armX
            val y0 = bm.shY + bm.drop * 0.8
            val z0 = ah * 0.9 + 3.0
            val longSleeve = max(row[MeasureKey.SLEEVE_LONG] ?: 1.0, 1.0)
            val f = min(value / longSleeve, 1.0)
            val x1 = x0 + sin(ang) * an.armLen * 0.98 * f
            val y1 = y0 + cos(ang) * an.armLen * 0.98 * f
            g.add(x0, y0, z0, x1, y1, z0)
            g.cross(x0, y0, z0)
            g.cross(x1, y1, z0)
        }
        MeasureKey.ARM -> {
            for (sg in listOf(1.0, -1.0)) {
                g.ring(
                    sg * (armX + sin(ang) * an.armLen * 0.3), armY + cos(ang) * an.armLen * 0.3,
                    0.0, ah * 0.9 + 3.0, ah * 0.9 + 3.0
                )
            }
        }
        MeasureKey.CUFF -> {
            for (sg in listOf(1.0, -1.0)) {
                g.ring(
                    sg * (armX + sin(ang) * an.armLen * 0.97), armY + cos(ang) * an.armLen * 0.97,
                    0.0, an.wrist * 1.05 + 3.0, an.wrist * 1.05 + 3.0
                )
            }
        }
        MeasureKey.PANTS_LENGTH, MeasureKey.SHORT_LENGTH -> {
            val longPants = max(row[MeasureKey.PANTS_LENGTH] ?: 1.0, 1.0)
            val f = min(value / longPants, 1.0)
            vline(bm.hipHalf * 0.5 + an.thigh + 10.0, an.wy, an.wy + (bm.ankleY - an.wy) * f, 0.0)
        }
        MeasureKey.RISE_FRONT -> surfLine(0.0, an.wy, an.cy + 10.0, 1.0)
        MeasureKey.RISE_BACK -> surfLine(0.0, an.wy, an.cy + 10.0, -1.0)
        MeasureKey.THIGH -> {
            for (sg in listOf(1.0, -1.0)) {
                g.ring(sg * bm.hipHalf * 0.5, an.cy + 25.0, 0.0, an.thigh + 3.0, an.thigh + 3.0)
            }
        }
        MeasureKey.KNEE -> {
            for (sg in listOf(1.0, -1.0)) {
                g.ring(sg * bm.hipHalf * 0.45, an.ky, 0.0, an.knee + 3.0, an.knee + 3.0)
            }
        }
        MeasureKey.HEM -> {
            for (sg in listOf(1.0, -1.0)) {
                g.ring(
                    sg * bm.hipHalf * 0.42, bm.ankleY - 6.0, 0.0,
                    an.ankle * 1.05 + 3.0, an.ankle * 1.05 + 3.0
                )
            }
        }
    }

    val c = cos(yaw.toDouble())
    val s = sin(yaw.toDouble())
    val cp = cos(pitch.toDouble())
    val sp = sin(pitch.toDouble())
    val yc = b.pivotY
    for (pass in 0..1) {
        for (sg in g.list) {
            val xr0 = sg[0] * c + sg[2] * s
            val z10 = -sg[0] * s + sg[2] * c
            val yr0 = yc + (sg[1] - yc) * cp + z10 * sp
            val zr0 = -(sg[1] - yc) * sp + z10 * cp
            val xr1 = sg[3] * c + sg[5] * s
            val z11 = -sg[3] * s + sg[5] * c
            val yr1 = yc + (sg[4] - yc) * cp + z11 * sp
            val zr1 = -(sg[4] - yc) * sp + z11 * cp
            val p0 = Offset(sc.x(xr0), sc.y(yr0))
            val p1 = Offset(sc.x(xr1), sc.y(yr1))
            val alpha = if ((zr0 + zr1) / 2.0 >= -15.0) 1f else 0.35f
            if (pass == 0) {
                drawLine(Color.Black.copy(alpha = 0.45f * alpha), p0, p1, strokeWidth = 9f)
            } else {
                drawLine(col.copy(alpha = alpha), p0, p1, strokeWidth = 5f)
            }
        }
    }
}
