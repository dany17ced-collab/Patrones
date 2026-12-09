package com.amuli.studiocad.cad

enum class MarkKind(val label: String) {
    BUTTON("Botón"),
    POCKET("Bolsillo"),
    DRILL("Taladro"),
    NOTE("Nota")
}

/** Piquete: marca de unión sobre una arista (t entre 0 y 1). */
data class Notch(val edge: Int, val t: Double)

/** Marca interna (ubicación de bolsillos, botones...). */
data class Mark(val kind: MarkKind, val x: Double, val y: Double, val label: String = "")

/** Línea de hilo de la tela. locked = rotación bloqueada a 0°/180°. */
data class GrainLine(
    val x1: Double,
    val y1: Double,
    val x2: Double,
    val y2: Double,
    val locked: Boolean = true
)

data class PatternPiece(
    val id: String,
    val name: String,
    val nodes: List<BezierNode>,
    val seam: List<Double>,
    val grain: GrainLine,
    val notches: List<Notch> = emptyList(),
    val marks: List<Mark> = emptyList(),
    val cutQty: Int = 1,
    val onFold: Boolean = false,
    val foldEdge: Int = -1,
    val sizeLabel: String = "",
    val group: String = ""
) {
    val rotationFree: Boolean get() = !grain.locked

    fun seamAt(edge: Int): Double = if (edge in seam.indices) seam[edge] else 0.0

    fun flat(steps: Int): FlatPath = Geo.flatten(nodes, true, steps)

    /** Contorno de costura (línea de puntada). Si mirror y onFold -> pieza completa. */
    fun fullFlat(mirror: Boolean, steps: Int): Pair<List<Pt>, List<Double>> {
        val fp = flat(steps)
        val n = fp.pts.size
        val dists = ArrayList<Double>()
        for (k in 0 until n) dists.add(seamAt(fp.segEdge[k]))
        if (!(mirror && onFold && foldEdge >= 0 && foldEdge < nodes.size) || n < 4) {
            return Pair(fp.pts, dists)
        }
        // índice del nodo de inicio de la arista de pliegue
        var s0 = -1
        for (k in 0 until n) {
            if (fp.segEdge[k] == foldEdge) {
                s0 = k
                break
            }
        }
        if (s0 < 0) return Pair(fp.pts, dists)
        val foldX = nodes[foldEdge].x
        // S: puntos desde s0+1 (cíclico) hasta s0
        val s = ArrayList<Pt>()
        val sd = ArrayList<Double>()
        for (j in 0 until n) {
            val idx = (s0 + 1 + j) % n
            s.add(fp.pts[idx])
            sd.add(dists[idx])
        }
        val full = ArrayList<Pt>(s)
        val fd = ArrayList<Double>()
        for (j in 0 until n - 1) fd.add(sd[j])
        // espejo: M_j = mirror(S[n-1-j]) para j = 1..n-2
        for (j in 1..(n - 2)) {
            val p = s[n - 1 - j]
            full.add(Pt(2.0 * foldX - p.x, p.y))
        }
        // distancias: [d0..d_{n-2}] + [d_{n-2}, ..., d_0]
        for (j in n - 2 downTo 0) fd.add(sd[j])
        return Pair(full, fd)
    }

    fun sewPolygon(mirror: Boolean, steps: Int): List<Pt> = fullFlat(mirror, steps).first

    /** Contorno de corte = línea de costura + margen de costura. */
    fun cutPolygon(mirror: Boolean, steps: Int): List<Pt> {
        val ff = fullFlat(mirror, steps)
        return Geo.offsetPolygon(ff.first, ff.second)
    }

    fun notchPoint(nt: Notch): Pt {
        val n = nodes.size
        val a = nodes[nt.edge.coerceIn(0, n - 1)]
        val b = nodes[(nt.edge + 1) % n]
        return Geo.edgePoint(a, b, nt.t)
    }

    fun bounds(): Bounds = Geo.bounds(sewPolygon(false, 12))

    fun edgeLen(edge: Int): Double {
        val n = nodes.size
        return Geo.edgeLength(nodes[edge % n], nodes[(edge + 1) % n])
    }

    fun scaled(kx: Double, ky: Double): PatternPiece {
        val nn = nodes.map {
            BezierNode(
                it.x * kx, it.y * ky,
                it.inX * kx, it.inY * ky,
                it.outX * kx, it.outY * ky,
                it.smooth
            )
        }
        val g = GrainLine(grain.x1 * kx, grain.y1 * ky, grain.x2 * kx, grain.y2 * ky, grain.locked)
        val mm = marks.map { Mark(it.kind, it.x * kx, it.y * ky, it.label) }
        return copy(nodes = nn, grain = g, marks = mm)
    }
}

object PieceOps {

    /** Inserta un nodo dividiendo la arista [edge] en el parámetro t (De Casteljau). */
    fun insertNode(p: PatternPiece, edge: Int, t: Double): PatternPiece {
        val n = p.nodes.size
        if (edge < 0 || edge >= n) return p
        val a = p.nodes[edge]
        val b = p.nodes[(edge + 1) % n]
        val p0 = a.pt()
        val p1 = a.ctrlOut()
        val p2 = b.ctrlIn()
        val p3 = b.pt()
        val q0 = Geo.lerp(p0, p1, t)
        val q1 = Geo.lerp(p1, p2, t)
        val q2 = Geo.lerp(p2, p3, t)
        val r0 = Geo.lerp(q0, q1, t)
        val r1 = Geo.lerp(q1, q2, t)
        val s = Geo.lerp(r0, r1, t)
        val curved = Geo.edgeIsCurved(a, b)
        val na = if (curved) a.copy(outX = q0.x - p0.x, outY = q0.y - p0.y) else a
        val nb = if (curved) b.copy(inX = q2.x - p3.x, inY = q2.y - p3.y) else b
        val mid = if (curved) {
            BezierNode(s.x, s.y, r0.x - s.x, r0.y - s.y, r1.x - s.x, r1.y - s.y, true)
        } else {
            BezierNode(s.x, s.y)
        }
        val nodes = ArrayList<BezierNode>()
        for (i in 0 until n) {
            if (i == edge) {
                nodes.add(na)
                nodes.add(mid)
            } else if (i == (edge + 1) % n) {
                nodes.add(nb)
            } else {
                nodes.add(p.nodes[i])
            }
        }
        // si edge es la última arista, el nodo 0 (b) quedó al inicio: ya reemplazado en su posición
        val seam = ArrayList<Double>()
        for (i in 0 until n) {
            seam.add(p.seamAt(i))
            if (i == edge) seam.add(p.seamAt(i))
        }
        val notches = ArrayList<Notch>()
        for (nt in p.notches) {
            if (nt.edge < edge) notches.add(nt)
            else if (nt.edge == edge) {
                if (nt.t < t) notches.add(Notch(edge, nt.t / t))
                else notches.add(Notch(edge + 1, (nt.t - t) / (1.0 - t)))
            } else notches.add(Notch(nt.edge + 1, nt.t))
        }
        var fe = p.foldEdge
        if (fe > edge) fe += 1
        // ajustar nodo 0 cuando edge == n-1 (el nodo nuevo se añade al final)
        return p.copy(nodes = nodes, seam = seam, notches = notches, foldEdge = fe)
    }

    /** Elimina el nodo k (si quedan al menos 3 y no es adyacente al pliegue). */
    fun deleteNode(p: PatternPiece, k: Int): PatternPiece {
        val n = p.nodes.size
        if (n <= 3 || k < 0 || k >= n) return p
        if (p.onFold && p.foldEdge >= 0) {
            val fe = p.foldEdge
            if (k == fe || k == (fe + 1) % n) return p
        }
        val prevEdge = (k + n - 1) % n
        val nodes = ArrayList<BezierNode>()
        for (i in 0 until n) if (i != k) nodes.add(p.nodes[i])
        val seam = ArrayList<Double>()
        for (i in 0 until n) if (i != k) seam.add(p.seamAt(i))
        val notches = ArrayList<Notch>()
        for (nt in p.notches) {
            if (nt.edge == k) {
                notches.add(Notch(newEdgeIndex(prevEdge, k), 0.5 + nt.t / 2.0))
            } else if (nt.edge == prevEdge) {
                notches.add(Notch(newEdgeIndex(prevEdge, k), nt.t / 2.0))
            } else {
                notches.add(Notch(newEdgeIndex(nt.edge, k), nt.t))
            }
        }
        var fe = p.foldEdge
        if (fe >= 0) fe = newEdgeIndex(fe, k)
        return p.copy(nodes = nodes, seam = seam, notches = notches, foldEdge = fe)
    }

    private fun newEdgeIndex(edge: Int, removedNode: Int): Int {
        return if (edge > removedNode) edge - 1 else edge
    }

    fun setNode(p: PatternPiece, i: Int, nn: BezierNode): PatternPiece {
        if (i < 0 || i >= p.nodes.size) return p
        val list = ArrayList<BezierNode>(p.nodes)
        list[i] = nn
        return p.copy(nodes = list)
    }

    fun setSeam(p: PatternPiece, edge: Int, v: Double): PatternPiece {
        if (edge < 0 || edge >= p.nodes.size) return p
        val list = ArrayList<Double>()
        for (i in p.nodes.indices) list.add(if (i == edge) v else p.seamAt(i))
        return p.copy(seam = list)
    }

    fun setAllSeams(p: PatternPiece, v: Double): PatternPiece {
        val list = ArrayList<Double>()
        for (i in p.nodes.indices) {
            val isFold = p.onFold && i == p.foldEdge
            list.add(if (isFold) 0.0 else v)
        }
        return p.copy(seam = list)
    }

    /** Convierte el nodo en esquina (sin manejadores). */
    fun makeCorner(p: PatternPiece, i: Int): PatternPiece {
        val nd = p.nodes[i]
        return setNode(p, i, BezierNode(nd.x, nd.y))
    }

    /** Convierte el nodo en suave: manejadores colineales según vecinos. */
    fun makeSmooth(p: PatternPiece, i: Int): PatternPiece {
        val n = p.nodes.size
        val nd = p.nodes[i]
        val prev = p.nodes[(i + n - 1) % n].pt()
        val next = p.nodes[(i + 1) % n].pt()
        val tx = next.x - prev.x
        val ty = next.y - prev.y
        val tl = Math.sqrt(tx * tx + ty * ty)
        if (tl < 1e-6) return p
        val ux = tx / tl
        val uy = ty / tl
        val l = Math.min(nd.pt().dist(prev), nd.pt().dist(next)) / 3.0
        return setNode(p, i, BezierNode(nd.x, nd.y, -ux * l, -uy * l, ux * l, uy * l, true))
    }

    fun moveAll(p: PatternPiece, dx: Double, dy: Double): PatternPiece {
        val nn = p.nodes.map { it.copy(x = it.x + dx, y = it.y + dy) }
        val g = GrainLine(p.grain.x1 + dx, p.grain.y1 + dy, p.grain.x2 + dx, p.grain.y2 + dy, p.grain.locked)
        val mm = p.marks.map { it.copy(x = it.x + dx, y = it.y + dy) }
        return p.copy(nodes = nn, grain = g, marks = mm)
    }

    /** Construye una pieza cerrada suave a partir de puntos (Catmull-Rom -> Bézier). */
    fun fromPoints(
        id: String,
        name: String,
        pts: List<Pt>,
        smoothCorners: Boolean
    ): PatternPiece {
        val n = pts.size
        val nodes = ArrayList<BezierNode>()
        for (i in 0 until n) {
            val prev = pts[(i + n - 1) % n]
            val cur = pts[i]
            val next = pts[(i + 1) % n]
            if (smoothCorners) {
                val ox = (next.x - prev.x) / 6.0
                val oy = (next.y - prev.y) / 6.0
                nodes.add(BezierNode(cur.x, cur.y, -ox, -oy, ox, oy, true))
            } else {
                nodes.add(BezierNode(cur.x, cur.y))
            }
        }
        val b = Geo.bounds(pts)
        val cx = (b.minX + b.maxX) / 2.0
        val grain = GrainLine(cx, b.minY + b.h * 0.2, cx, b.minY + b.h * 0.8, true)
        val seam = ArrayList<Double>()
        for (i in 0 until n) seam.add(10.0)
        return PatternPiece(id, name, nodes, seam, grain)
    }

    private fun normalizeOrigin(p: PatternPiece): PatternPiece {
        val b = Geo.bounds(p.sewPolygon(false, 12))
        return moveAll(p, -b.minX, -b.minY)
    }

    /** Espejo horizontal (izquierda <-> derecha). */
    fun flipH(p: PatternPiece): PatternPiece {
        val nn = p.nodes.map { BezierNode(-it.x, it.y, -it.inX, it.inY, -it.outX, it.outY, it.smooth) }
        val g = GrainLine(-p.grain.x1, p.grain.y1, -p.grain.x2, p.grain.y2, p.grain.locked)
        val mm = p.marks.map { Mark(it.kind, -it.x, it.y, it.label) }
        return normalizeOrigin(p.copy(nodes = nn, grain = g, marks = mm))
    }

    /** Gira 90° (no aplica a piezas con doblez: el pliegue debe quedar vertical). */
    fun rotate90(p: PatternPiece): PatternPiece {
        if (p.onFold) return p
        val nn = p.nodes.map { BezierNode(-it.y, it.x, -it.inY, it.inX, -it.outY, it.outX, it.smooth) }
        val g = GrainLine(-p.grain.y1, p.grain.x1, -p.grain.y2, p.grain.x2, p.grain.locked)
        val mm = p.marks.map { Mark(it.kind, -it.y, it.x, it.label) }
        return normalizeOrigin(p.copy(nodes = nn, grain = g, marks = mm))
    }

    /** Lleva la pieza a un ancho y alto exactos (mm), medidos sobre su contorno de costura. */
    fun scaleTo(p: PatternPiece, widthMm: Double, heightMm: Double): PatternPiece {
        val b = p.bounds()
        if (b.w < 1.0 || b.h < 1.0 || widthMm < 1.0 || heightMm < 1.0) return p
        return normalizeOrigin(p.scaled(widthMm / b.w, heightMm / b.h))
    }

    fun canFold(p: PatternPiece, edge: Int): Boolean {
        val n = p.nodes.size
        if (edge < 0 || edge >= n) return false
        val a = p.nodes[edge]
        val b = p.nodes[(edge + 1) % n]
        return Math.abs(a.x - b.x) < 1.0 && !Geo.edgeIsCurved(a, b)
    }

    /** Marca una arista recta y vertical como doblez (sin margen de costura). */
    fun setFold(p: PatternPiece, edge: Int): PatternPiece {
        if (!canFold(p, edge)) return p
        return setSeam(p.copy(onFold = true, foldEdge = edge), edge, 0.0)
    }

    fun unfold(p: PatternPiece): PatternPiece {
        if (!p.onFold) return p
        return setSeam(p.copy(onFold = false, foldEdge = -1), p.foldEdge, 10.0)
    }

    /**
     * Pieza a partir de un contorno detectado: las esquinas marcadas (giro mayor a cornerDeg)
     * quedan rectas y el resto se suaviza. Si foldX es un numero, los puntos sobre esa vertical
     * forman el doblez de una pieza que es la mitad de la prenda.
     */
    fun fromContour(id: String, name: String, pts: List<Pt>, cornerDeg: Double, foldX: Double): PatternPiece {
        val n = pts.size
        val hasFold = !foldX.isNaN()
        val nodes = ArrayList<BezierNode>()
        for (i in 0 until n) {
            val prev = pts[(i + n - 1) % n]
            val cur = pts[i]
            val next = pts[(i + 1) % n]
            val ax = cur.x - prev.x
            val ay = cur.y - prev.y
            val bx = next.x - cur.x
            val by = next.y - cur.y
            val la = Math.sqrt(ax * ax + ay * ay)
            val lb = Math.sqrt(bx * bx + by * by)
            var corner = true
            if (la > 1e-9 && lb > 1e-9) {
                val cosA = ((ax * bx + ay * by) / (la * lb)).coerceIn(-1.0, 1.0)
                corner = Math.toDegrees(Math.acos(cosA)) > cornerDeg
            }
            if (hasFold && Math.abs(cur.x - foldX) < 0.6) corner = true
            if (corner) {
                nodes.add(BezierNode(cur.x, cur.y))
            } else {
                val dx = next.x - prev.x
                val dy = next.y - prev.y
                val dl = Math.sqrt(dx * dx + dy * dy)
                val k = Math.min(la, lb) / 3.0
                val ox = if (dl > 1e-9) dx / dl * k else 0.0
                val oy = if (dl > 1e-9) dy / dl * k else 0.0
                nodes.add(BezierNode(cur.x, cur.y, -ox, -oy, ox, oy, true))
            }
        }
        val b = Geo.bounds(pts)
        val cx = (b.minX + b.maxX) / 2.0
        val grain = GrainLine(cx, b.minY + b.h * 0.2, cx, b.minY + b.h * 0.8, true)
        val seam = ArrayList<Double>()
        for (i in 0 until n) seam.add(10.0)
        var piece = PatternPiece(id, name, nodes, seam, grain)
        if (hasFold) {
            var bestEdge = -1
            var bestLen = 0.0
            for (i in 0 until n) {
                val a = pts[i]
                val c = pts[(i + 1) % n]
                if (Math.abs(a.x - foldX) < 0.6 && Math.abs(c.x - foldX) < 0.6) {
                    val l = Math.abs(a.y - c.y)
                    if (l > bestLen) {
                        bestLen = l
                        bestEdge = i
                    }
                }
            }
            if (bestEdge >= 0) {
                piece = piece.copy(onFold = true, foldEdge = bestEdge)
                piece = setSeam(piece, bestEdge, 0.0)
                val gx = foldX + (if (b.maxX - foldX > foldX - b.minX) 1.0 else -1.0) * Math.min(b.w, 1.0e6) * 0.15
                piece = piece.copy(grain = GrainLine(gx, b.minY + b.h * 0.2, gx, b.minY + b.h * 0.8, true))
            }
        }
        return piece
    }

    /**
     * Mitad de una pieza rectangular (pretina, puño, tira) para tenderla doblada contra el borde del tubo:
     * el doblez queda en el centro de la pieza y al abrirla sale entera. Devuelve null si no es rectangular.
     */
    fun halfRect(p: PatternPiece, along: Boolean = true): PatternPiece? {
        if (p.nodes.size != 4 || p.onFold) return null
        for (i in 0 until 4) {
            val a = p.nodes[i]
            val c = p.nodes[(i + 1) % 4]
            if (Geo.edgeIsCurved(a, c)) return null
            if (Math.abs(a.x - c.x) > 0.5 && Math.abs(a.y - c.y) > 0.5) return null
        }
        val b = p.bounds()
        val w = b.w
        val h = b.h
        if (w < 5.0 || h < 5.0) return null
        val sa = p.seamAt(0)
        if (along) {
            // doblez vertical (paralelo al hilo): se corta la mitad del ancho
            val nodes = listOf(
                BezierNode(0.0, 0.0), BezierNode(w / 2.0, 0.0),
                BezierNode(w / 2.0, h), BezierNode(0.0, h)
            )
            val gx = w / 4.0
            val half = PatternPiece(p.id + "|half", p.name, nodes, listOf(sa, sa, sa, 0.0), GrainLine(gx, h * 0.2, gx, h * 0.8, true))
            return half.copy(sizeLabel = p.sizeLabel, group = p.group, onFold = true, foldEdge = 3, cutQty = 1)
        }
        // doblez horizontal (en contra del hilo): se corta la mitad del alto; al tenderla gira 90 grados
        val nodes = listOf(
            BezierNode(0.0, 0.0), BezierNode(w, 0.0),
            BezierNode(w, h / 2.0), BezierNode(0.0, h / 2.0)
        )
        val gx = w / 2.0
        val half = PatternPiece(p.id + "|halfx", p.name, nodes, listOf(sa, sa, 0.0, sa), GrainLine(gx, h * 0.05, gx, h * 0.45, true))
        return half.copy(sizeLabel = p.sizeLabel, group = p.group, onFold = true, foldEdge = 2, cutQty = 1)
    }
}
