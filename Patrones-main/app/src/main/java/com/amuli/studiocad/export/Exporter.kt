package com.amuli.studiocad.export

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.amuli.studiocad.cad.Geo
import com.amuli.studiocad.cad.Pt
import com.amuli.studiocad.model.SizeCatalog
import com.amuli.studiocad.nesting.NestConfig
import com.amuli.studiocad.nesting.PlacedGeom
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

enum class Paper(val label: String, val wMm: Double, val hMm: Double) {
    A4("A4", 210.0, 297.0),
    A3("A3", 297.0, 420.0),
    LETTER("Carta", 215.9, 279.4)
}

/** Colores por talla (ARGB). */
object SizePalette {
    private val colors: List<Long> = listOf(
        0xFFE76F51, 0xFFF4A261, 0xFFE9C46A, 0xFF2A9D8F, 0xFF4CC9F0, 0xFF4895EF, 0xFF7B6CF6, 0xFFB5179E,
        0xFFEF476F, 0xFF06D6A0, 0xFF118AB2, 0xFFFFB703, 0xFF8AC926, 0xFFFF595E
    )

    fun argb(sizeLabel: String): Int {
        var idx = SizeCatalog.kids.indexOf(sizeLabel)
        if (idx < 0) {
            val a = SizeCatalog.adults.indexOf(sizeLabel)
            idx = if (a >= 0) SizeCatalog.kids.size + a else Math.abs(sizeLabel.hashCode()) % colors.size
        }
        return colors[idx % colors.size].toInt()
    }
}

object Exporter {
    private val PT: Float = (72.0 / 25.4).toFloat()

    fun exportDir(ctx: Context): File {
        val base = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        val d = File(base, "exports")
        if (!d.exists()) d.mkdirs()
        return d
    }

    private fun safe(s: String): String = s.replace(Regex("[^A-Za-z0-9_-]"), "_")

    private fun f(v: Double): String = String.format(Locale.US, "%.3f", v)

    fun layoutWidth(cfg: NestConfig): Double = if (cfg.folded) cfg.fabricW / 2.0 else cfg.fabricW

    private fun pieceLabel(g: PlacedGeom): String {
        val p = g.pl.piece
        return "T" + p.sizeLabel + " " + p.name
    }

    private fun polyPath(pts: List<Pt>): Path {
        val path = Path()
        if (pts.isEmpty()) return path
        path.moveTo(pts[0].x.toFloat(), pts[0].y.toFloat())
        for (i in 1 until pts.size) path.lineTo(pts[i].x.toFloat(), pts[i].y.toFloat())
        path.close()
        return path
    }

    /** Dibuja la mesa de corte en mm sobre un canvas ya escalado a 1 unidad = 1 mm. */
    private fun drawLayout(canvas: Canvas, gs: List<PlacedGeom>) {
        val cutPaint = Paint()
        cutPaint.isAntiAlias = true
        cutPaint.style = Paint.Style.STROKE
        cutPaint.strokeWidth = 0.4f
        cutPaint.color = 0xFF000000.toInt()
        val sewPaint = Paint()
        sewPaint.isAntiAlias = true
        sewPaint.style = Paint.Style.STROKE
        sewPaint.strokeWidth = 0.25f
        sewPaint.color = 0xFF555555.toInt()
        sewPaint.pathEffect = DashPathEffect(floatArrayOf(3f, 2f), 0f)
        val grainPaint = Paint()
        grainPaint.isAntiAlias = true
        grainPaint.style = Paint.Style.STROKE
        grainPaint.strokeWidth = 0.35f
        grainPaint.color = 0xFF0050A0.toInt()
        val textPaint = Paint()
        textPaint.isAntiAlias = true
        textPaint.color = 0xFF000000.toInt()
        textPaint.textSize = 4.5f
        textPaint.textAlign = Paint.Align.CENTER
        val notchPaint = Paint()
        notchPaint.isAntiAlias = true
        notchPaint.style = Paint.Style.STROKE
        notchPaint.strokeWidth = 0.4f
        notchPaint.color = 0xFFB00020.toInt()

        for (g in gs) {
            canvas.drawPath(polyPath(g.cut), cutPaint)
            canvas.drawPath(polyPath(g.sew), sewPaint)
            // hilo
            val ax = g.grainA.x.toFloat()
            val ay = g.grainA.y.toFloat()
            val bx = g.grainB.x.toFloat()
            val by = g.grainB.y.toFloat()
            canvas.drawLine(ax, ay, bx, by, grainPaint)
            val ang = Math.atan2((by - ay).toDouble(), (bx - ax).toDouble())
            val hl = 6.0
            for (s in listOf(-0.45, 0.45)) {
                val hx = bx - (hl * Math.cos(ang + s)).toFloat()
                val hy = by - (hl * Math.sin(ang + s)).toFloat()
                canvas.drawLine(bx, by, hx, hy, grainPaint)
            }
            // piquetes
            for (n in g.notches) {
                canvas.drawCircle(n.x.toFloat(), n.y.toFloat(), 1.6f, notchPaint)
            }
            // etiqueta
            val b = Geo.bounds(g.cut)
            val cx = ((b.minX + b.maxX) / 2.0).toFloat()
            val cy = ((b.minY + b.maxY) / 2.0).toFloat()
            canvas.drawText(pieceLabel(g), cx, cy, textPaint)
            canvas.drawText("x" + g.pl.piece.cutQty + "  HILO", cx, cy + 6f, textPaint)
        }
    }

    private fun drawCalibration(canvas: Canvas, x: Float, y: Float) {
        val p = Paint()
        p.style = Paint.Style.STROKE
        p.strokeWidth = 0.5f
        p.color = 0xFF000000.toInt()
        canvas.drawRect(x, y, x + 100f, y + 100f, p)
        for (i in 0..10) {
            val d = i * 10f
            canvas.drawLine(x + d, y, x + d, y + 4f, p)
            canvas.drawLine(x, y + d, x + 4f, y + d, p)
        }
        val t = Paint()
        t.isAntiAlias = true
        t.textSize = 5f
        t.color = 0xFF000000.toInt()
        canvas.drawText("CALIBRACION 10 x 10 cm (escala 1:1)", x + 6f, y + 52f, t)
    }

    fun pdfRoll(
        ctx: Context,
        gs: List<PlacedGeom>,
        cfg: NestConfig,
        lengthMm: Double,
        title: String
    ): File {
        val w = layoutWidth(cfg)
        val extra = 130.0
        val pageW = max(1, (w * PT).roundToInt())
        val pageH = max(1, ((lengthMm + extra) * PT).roundToInt())
        val doc = PdfDocument()
        val info = PdfDocument.PageInfo.Builder(pageW, pageH, 1).create()
        val page = doc.startPage(info)
        val canvas = page.canvas
        canvas.scale(PT, PT)
        drawLayout(canvas, gs)
        drawCalibration(canvas, 10f, (lengthMm + 15.0).toFloat())
        val t = Paint()
        t.isAntiAlias = true
        t.textSize = 5f
        t.color = 0xFF000000.toInt()
        canvas.drawText(
            "Amulí Studio CAD - " + title + " - ancho " + w.roundToInt() + " mm - largo " +
                lengthMm.roundToInt() + " mm - escala 1:1",
            125f, (lengthMm + 50.0).toFloat(), t
        )
        doc.finishPage(page)
        val file = File(exportDir(ctx), safe(title) + "_rollo.pdf")
        val os = FileOutputStream(file)
        try {
            doc.writeTo(os)
        } finally {
            os.close()
            doc.close()
        }
        return file
    }

    fun pdfMosaic(
        ctx: Context,
        gs: List<PlacedGeom>,
        cfg: NestConfig,
        lengthMm: Double,
        title: String,
        paper: Paper
    ): File {
        val w = layoutWidth(cfg)
        val margin = 8.0
        val overlap = 10.0
        val printW = paper.wMm - 2 * margin
        val printH = paper.hMm - 2 * margin
        val stepX = printW - overlap
        val stepY = printH - overlap
        val nx = if (w <= printW) 1 else ceil((w - printW) / stepX).toInt() + 1
        val ny = if (lengthMm <= printH) 1 else ceil((lengthMm - printH) / stepY).toInt() + 1
        val total = nx * ny + 1
        val pageW = (paper.wMm * PT).roundToInt()
        val pageH = (paper.hMm * PT).roundToInt()
        val doc = PdfDocument()
        val glue = Paint()
        glue.style = Paint.Style.FILL
        glue.color = 0x22000000
        val mark = Paint()
        mark.style = Paint.Style.STROKE
        mark.strokeWidth = 0.3f
        mark.color = 0xFF000000.toInt()
        val txt = Paint()
        txt.isAntiAlias = true
        txt.textSize = 3.4f
        txt.color = 0xFF000000.toInt()
        var pageNo = 1
        for (r in 0 until ny) {
            for (c in 0 until nx) {
                val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create()
                val page = doc.startPage(info)
                val canvas = page.canvas
                canvas.scale(PT, PT)
                canvas.translate(margin.toFloat(), margin.toFloat())
                canvas.save()
                canvas.clipRect(0f, 0f, printW.toFloat(), printH.toFloat())
                canvas.save()
                canvas.translate((-c * stepX).toFloat(), (-r * stepY).toFloat())
                drawLayout(canvas, gs)
                canvas.restore()
                if (c < nx - 1) {
                    canvas.drawRect((printW - overlap).toFloat(), 0f, printW.toFloat(), printH.toFloat(), glue)
                }
                if (r < ny - 1) {
                    canvas.drawRect(0f, (printH - overlap).toFloat(), printW.toFloat(), printH.toFloat(), glue)
                }
                canvas.restore()
                // marcas de cruce en las 4 esquinas
                val pw = printW.toFloat()
                val ph = printH.toFloat()
                val corners = listOf(
                    Pair(0f, 0f), Pair(pw, 0f), Pair(0f, ph), Pair(pw, ph)
                )
                for (cn in corners) {
                    canvas.drawLine(cn.first - 5f, cn.second, cn.first + 5f, cn.second, mark)
                    canvas.drawLine(cn.first, cn.second - 5f, cn.first, cn.second + 5f, mark)
                }
                canvas.drawText(
                    "Fila " + (r + 1) + "/" + ny + "  Col " + (c + 1) + "/" + nx + "   Pág " + pageNo + "/" + total + "   " + title,
                    2f, ph + 5f, txt
                )
                if (c < nx - 1) canvas.drawText("PEGAR ->", pw - 30f, 6f, txt)
                if (r < ny - 1) canvas.drawText("PEGAR (abajo)", 4f, ph - 12f, txt)
                doc.finishPage(page)
                pageNo += 1
            }
        }
        // página de calibración
        val info = PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create()
        val page = doc.startPage(info)
        val canvas = page.canvas
        canvas.scale(PT, PT)
        drawCalibration(canvas, 20f, 30f)
        canvas.drawText("Imprime al 100% (sin ajustar a la página) y verifica el cuadro.", 20f, 20f, txt)
        doc.finishPage(page)
        val file = File(exportDir(ctx), safe(title) + "_mosaico_" + paper.label + ".pdf")
        val os = FileOutputStream(file)
        try {
            doc.writeTo(os)
        } finally {
            os.close()
            doc.close()
        }
        return file
    }

    private fun svgPoints(pts: List<Pt>): String {
        val sb = StringBuilder()
        for (i in pts.indices) {
            sb.append(if (i == 0) "M" else "L")
            sb.append(f(pts[i].x)).append(' ').append(f(pts[i].y)).append(' ')
        }
        sb.append("Z")
        return sb.toString()
    }

    private fun hex(argb: Int): String = String.format(Locale.US, "#%06X", argb and 0xFFFFFF)

    fun svg(ctx: Context, gs: List<PlacedGeom>, cfg: NestConfig, lengthMm: Double, title: String): File {
        val w = layoutWidth(cfg)
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(f(w)).append("mm\" height=\"")
            .append(f(lengthMm)).append("mm\" viewBox=\"0 0 ").append(f(w)).append(' ').append(f(lengthMm)).append("\">\n")
        sb.append("<title>").append(title).append("</title>\n")
        for (g in gs) {
            val p = g.pl.piece
            val col = hex(SizePalette.argb(p.sizeLabel))
            sb.append("<g id=\"").append(safe(p.id)).append("_").append(g.pl.uid).append("\">\n")
            sb.append("<path d=\"").append(svgPoints(g.cut)).append("\" fill=\"none\" stroke=\"").append(col)
                .append("\" stroke-width=\"0.4\"/>\n")
            sb.append("<path d=\"").append(svgPoints(g.sew)).append("\" fill=\"none\" stroke=\"#555555\" stroke-width=\"0.25\" stroke-dasharray=\"3,2\"/>\n")
            sb.append("<line x1=\"").append(f(g.grainA.x)).append("\" y1=\"").append(f(g.grainA.y))
                .append("\" x2=\"").append(f(g.grainB.x)).append("\" y2=\"").append(f(g.grainB.y))
                .append("\" stroke=\"#0050A0\" stroke-width=\"0.35\"/>\n")
            for (n in g.notches) {
                sb.append("<circle cx=\"").append(f(n.x)).append("\" cy=\"").append(f(n.y))
                    .append("\" r=\"1.6\" fill=\"none\" stroke=\"#B00020\" stroke-width=\"0.4\"/>\n")
            }
            val b = Geo.bounds(g.cut)
            sb.append("<text x=\"").append(f((b.minX + b.maxX) / 2.0)).append("\" y=\"").append(f((b.minY + b.maxY) / 2.0))
                .append("\" font-size=\"4.5\" text-anchor=\"middle\">").append(pieceLabel(g)).append(" x")
                .append(p.cutQty).append("</text>\n")
            sb.append("</g>\n")
        }
        sb.append("</svg>\n")
        val file = File(exportDir(ctx), safe(title) + ".svg")
        file.writeText(sb.toString())
        return file
    }

    private fun dxfLine(sb: StringBuilder, code: Int, value: String) {
        sb.append(code).append('\n').append(value).append('\n')
    }

    private fun dxfPoly(sb: StringBuilder, layer: String, pts: List<Pt>, lengthMm: Double) {
        dxfLine(sb, 0, "POLYLINE")
        dxfLine(sb, 8, layer)
        dxfLine(sb, 66, "1")
        dxfLine(sb, 70, "1")
        for (p in pts) {
            dxfLine(sb, 0, "VERTEX")
            dxfLine(sb, 8, layer)
            dxfLine(sb, 10, f(p.x))
            dxfLine(sb, 20, f(lengthMm - p.y))
            dxfLine(sb, 30, "0.0")
        }
        dxfLine(sb, 0, "SEQEND")
        dxfLine(sb, 8, layer)
    }

    fun dxf(ctx: Context, gs: List<PlacedGeom>, cfg: NestConfig, lengthMm: Double, title: String): File {
        val layers = LinkedHashSet<String>()
        for (g in gs) {
            val s = safe(g.pl.piece.sizeLabel)
            layers.add("CORTE_T$s")
            layers.add("COSTURA_T$s")
        }
        layers.add("HILO")
        layers.add("PIQUETES")
        layers.add("TEXTO")
        val sb = StringBuilder()
        dxfLine(sb, 0, "SECTION")
        dxfLine(sb, 2, "HEADER")
        dxfLine(sb, 9, "\$ACADVER")
        dxfLine(sb, 1, "AC1009")
        dxfLine(sb, 0, "ENDSEC")
        dxfLine(sb, 0, "SECTION")
        dxfLine(sb, 2, "TABLES")
        dxfLine(sb, 0, "TABLE")
        dxfLine(sb, 2, "LAYER")
        dxfLine(sb, 70, layers.size.toString())
        var colorIdx = 1
        for (l in layers) {
            dxfLine(sb, 0, "LAYER")
            dxfLine(sb, 2, l)
            dxfLine(sb, 70, "0")
            dxfLine(sb, 62, colorIdx.toString())
            dxfLine(sb, 6, "CONTINUOUS")
            colorIdx = if (colorIdx >= 9) 1 else colorIdx + 1
        }
        dxfLine(sb, 0, "ENDTAB")
        dxfLine(sb, 0, "ENDSEC")
        dxfLine(sb, 0, "SECTION")
        dxfLine(sb, 2, "ENTITIES")
        for (g in gs) {
            val s = safe(g.pl.piece.sizeLabel)
            dxfPoly(sb, "CORTE_T$s", g.cut, lengthMm)
            dxfPoly(sb, "COSTURA_T$s", g.sew, lengthMm)
            dxfLine(sb, 0, "LINE")
            dxfLine(sb, 8, "HILO")
            dxfLine(sb, 10, f(g.grainA.x))
            dxfLine(sb, 20, f(lengthMm - g.grainA.y))
            dxfLine(sb, 30, "0.0")
            dxfLine(sb, 11, f(g.grainB.x))
            dxfLine(sb, 21, f(lengthMm - g.grainB.y))
            dxfLine(sb, 31, "0.0")
            for (n in g.notches) {
                dxfLine(sb, 0, "CIRCLE")
                dxfLine(sb, 8, "PIQUETES")
                dxfLine(sb, 10, f(n.x))
                dxfLine(sb, 20, f(lengthMm - n.y))
                dxfLine(sb, 30, "0.0")
                dxfLine(sb, 40, "1.6")
            }
            val b = Geo.bounds(g.cut)
            dxfLine(sb, 0, "TEXT")
            dxfLine(sb, 8, "TEXTO")
            dxfLine(sb, 10, f((b.minX + b.maxX) / 2.0 - 15.0))
            dxfLine(sb, 20, f(lengthMm - (b.minY + b.maxY) / 2.0))
            dxfLine(sb, 30, "0.0")
            dxfLine(sb, 40, "4.5")
            dxfLine(sb, 1, pieceLabel(g))
        }
        dxfLine(sb, 0, "ENDSEC")
        dxfLine(sb, 0, "EOF")
        val file = File(exportDir(ctx), safe(title) + ".dxf")
        file.writeText(sb.toString())
        return file
    }

    fun mimeOf(file: File): String {
        val n = file.name.lowercase()
        return when {
            n.endsWith(".pdf") -> "application/pdf"
            n.endsWith(".svg") -> "image/svg+xml"
            n.endsWith(".dxf") -> "application/dxf"
            else -> "application/octet-stream"
        }
    }

    fun share(ctx: Context, file: File) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val send = Intent(Intent.ACTION_SEND)
        send.type = mimeOf(file)
        send.putExtra(Intent.EXTRA_STREAM, uri)
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val chooser = Intent.createChooser(send, "Compartir archivo")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(chooser)
    }
}
