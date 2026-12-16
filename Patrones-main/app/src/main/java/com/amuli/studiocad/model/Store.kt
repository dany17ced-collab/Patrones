package com.amuli.studiocad.model

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.amuli.studiocad.cad.BezierNode
import com.amuli.studiocad.cad.GrainLine
import com.amuli.studiocad.cad.Mark
import com.amuli.studiocad.cad.MarkKind
import com.amuli.studiocad.cad.Notch
import com.amuli.studiocad.nesting.FabricMode
import com.amuli.studiocad.nesting.GrainMode
import com.amuli.studiocad.nesting.NestStrategy
import com.amuli.studiocad.cad.PatternPiece
import com.amuli.studiocad.parametric.BottomConfig
import com.amuli.studiocad.parametric.Built
import com.amuli.studiocad.parametric.CollarStyle
import com.amuli.studiocad.parametric.CuffStyle
import com.amuli.studiocad.parametric.GarmentConfig
import com.amuli.studiocad.parametric.GarmentGroup
import com.amuli.studiocad.parametric.HemStyle
import com.amuli.studiocad.parametric.HoodStyle
import com.amuli.studiocad.parametric.LegStyle
import com.amuli.studiocad.parametric.PatternEngine
import com.amuli.studiocad.parametric.PlacketStyle
import com.amuli.studiocad.parametric.PocketStyle
import com.amuli.studiocad.parametric.Presets
import com.amuli.studiocad.parametric.Season
import com.amuli.studiocad.parametric.SleeveStyle
import com.amuli.studiocad.parametric.TopConfig
import com.amuli.studiocad.parametric.WaistStyle
import org.json.JSONArray
import org.json.JSONObject

object Codec {

    inline fun <reified T : Enum<T>> enumOf(name: String?, def: T): T {
        if (name == null) return def
        return try {
            enumValueOf<T>(name)
        } catch (e: Exception) {
            def
        }
    }

    fun encodeTable(t: SizeTable): JSONObject {
        val o = JSONObject()
        o.put("id", t.id)
        o.put("name", t.name)
        val sizes = JSONArray()
        for (s in t.sizes) sizes.put(s)
        o.put("sizes", sizes)
        val vals = JSONObject()
        for (s in t.sizes) {
            val row = JSONObject()
            for (k in MeasureKey.values()) row.put(k.name, t.get(s, k))
            vals.put(s, row)
        }
        o.put("values", vals)
        return o
    }

    fun decodeTable(o: JSONObject): SizeTable {
        val sizes = ArrayList<String>()
        val sa = o.getJSONArray("sizes")
        for (i in 0 until sa.length()) sizes.add(sa.getString(i))
        val vals = HashMap<String, Map<MeasureKey, Double>>()
        val vo = o.getJSONObject("values")
        for (s in sizes) {
            val row = HashMap<MeasureKey, Double>()
            val ro = vo.optJSONObject(s)
            for (k in MeasureKey.values()) {
                row[k] = if (ro != null) ro.optDouble(k.name, 0.0) else 0.0
            }
            vals[s] = row
        }
        return SizeTable(o.getString("id"), o.getString("name"), sizes, vals)
    }

    fun encodeFabric(f: Fabric): JSONObject {
        val o = JSONObject()
        o.put("id", f.id)
        o.put("name", f.name)
        o.put("cat", f.category.name)
        o.put("sw", f.shrinkW)
        o.put("sl", f.shrinkL)
        o.put("st", f.stretch)
        o.put("col", f.color)
        return o
    }

    fun decodeFabric(o: JSONObject): Fabric {
        return Fabric(
            o.getString("id"), o.getString("name"),
            enumOf(o.optString("cat"), FabricCategory.KNIT),
            o.optDouble("sw", 0.0), o.optDouble("sl", 0.0), o.optDouble("st", 0.0),
            o.optLong("col", 0xFFCCCCCC)
        )
    }

    private fun encPockets(l: List<PocketStyle>): JSONArray {
        val a = JSONArray()
        for (p in l) a.put(p.name)
        return a
    }

    private fun decPockets(a: JSONArray?): List<PocketStyle> {
        val out = ArrayList<PocketStyle>()
        if (a == null) return out
        for (i in 0 until a.length()) out.add(enumOf(a.optString(i), PocketStyle.PATCH_ROUND))
        return out
    }

    fun encodeGarment(g: GarmentConfig): JSONObject {
        val o = JSONObject()
        o.put("id", g.id)
        o.put("name", g.name)
        o.put("group", g.group.name)
        val ss = JSONArray()
        for (s in g.seasons) ss.put(s.name)
        o.put("seasons", ss)
        o.put("isTop", g.isTop)
        val t = JSONObject()
        t.put("sleeve", g.top.sleeve.name)
        t.put("cuff", g.top.cuff.name)
        t.put("collar", g.top.collar.name)
        t.put("placket", g.top.placket.name)
        t.put("pockets", encPockets(g.top.pockets))
        t.put("hem", g.top.hem.name)
        t.put("hood", g.top.hood.name)
        t.put("lf", g.top.lengthFactor)
        t.put("ease", g.top.easeBase)
        o.put("top", t)
        val b = JSONObject()
        b.put("leg", g.bottom.leg.name)
        b.put("waist", g.bottom.waist.name)
        b.put("pockets", encPockets(g.bottom.pockets))
        b.put("ease", g.bottom.easeHip)
        o.put("bottom", b)
        return o
    }

    fun decodeGarment(o: JSONObject): GarmentConfig {
        val seasons = HashSet<Season>()
        val sa = o.optJSONArray("seasons")
        if (sa != null) for (i in 0 until sa.length()) seasons.add(enumOf(sa.optString(i), Season.MID))
        val t = o.getJSONObject("top")
        val top = TopConfig(
            sleeve = enumOf(t.optString("sleeve"), SleeveStyle.SHORT),
            cuff = enumOf(t.optString("cuff"), CuffStyle.NONE),
            collar = enumOf(t.optString("collar"), CollarStyle.ROUND_RIB),
            placket = enumOf(t.optString("placket"), PlacketStyle.NONE),
            pockets = decPockets(t.optJSONArray("pockets")),
            hem = enumOf(t.optString("hem"), HemStyle.PLAIN),
            hood = enumOf(t.optString("hood"), HoodStyle.NONE),
            lengthFactor = t.optDouble("lf", 1.45),
            easeBase = t.optDouble("ease", 90.0)
        )
        val b = o.getJSONObject("bottom")
        val bottom = BottomConfig(
            leg = enumOf(b.optString("leg"), LegStyle.STRAIGHT),
            waist = enumOf(b.optString("waist"), WaistStyle.ELASTIC),
            pockets = decPockets(b.optJSONArray("pockets")),
            easeHip = b.optDouble("ease", 50.0)
        )
        return GarmentConfig(
            o.getString("id"), o.getString("name"),
            enumOf(o.optString("group"), GarmentGroup.TOP),
            seasons, o.optBoolean("isTop", true), top, bottom
        )
    }

    fun encodePiece(p: PatternPiece): JSONObject {
        val o = JSONObject()
        o.put("id", p.id)
        o.put("name", p.name)
        val nodes = JSONArray()
        for (n in p.nodes) {
            val a = JSONArray()
            a.put(n.x); a.put(n.y); a.put(n.inX); a.put(n.inY); a.put(n.outX); a.put(n.outY)
            a.put(n.smooth)
            nodes.put(a)
        }
        o.put("nodes", nodes)
        val seam = JSONArray()
        for (s in p.seam) seam.put(s)
        o.put("seam", seam)
        val g = JSONArray()
        g.put(p.grain.x1); g.put(p.grain.y1); g.put(p.grain.x2); g.put(p.grain.y2); g.put(p.grain.locked)
        o.put("grain", g)
        val nt = JSONArray()
        for (n in p.notches) {
            val a = JSONArray()
            a.put(n.edge); a.put(n.t)
            nt.put(a)
        }
        o.put("notches", nt)
        val mk = JSONArray()
        for (m in p.marks) {
            val a = JSONArray()
            a.put(m.kind.name); a.put(m.x); a.put(m.y); a.put(m.label)
            mk.put(a)
        }
        o.put("marks", mk)
        o.put("qty", p.cutQty)
        o.put("fold", p.onFold)
        o.put("foldEdge", p.foldEdge)
        o.put("size", p.sizeLabel)
        o.put("group", p.group)
        return o
    }

    fun decodePiece(o: JSONObject): PatternPiece {
        val nodes = ArrayList<BezierNode>()
        val na = o.getJSONArray("nodes")
        for (i in 0 until na.length()) {
            val a = na.getJSONArray(i)
            nodes.add(
                BezierNode(
                    a.getDouble(0), a.getDouble(1), a.getDouble(2), a.getDouble(3),
                    a.getDouble(4), a.getDouble(5), a.getBoolean(6)
                )
            )
        }
        val seam = ArrayList<Double>()
        val sa = o.getJSONArray("seam")
        for (i in 0 until sa.length()) seam.add(sa.getDouble(i))
        val ga = o.getJSONArray("grain")
        val grain = GrainLine(ga.getDouble(0), ga.getDouble(1), ga.getDouble(2), ga.getDouble(3), ga.getBoolean(4))
        val notches = ArrayList<Notch>()
        val nta = o.getJSONArray("notches")
        for (i in 0 until nta.length()) {
            val a = nta.getJSONArray(i)
            notches.add(Notch(a.getInt(0), a.getDouble(1)))
        }
        val marks = ArrayList<Mark>()
        val ma = o.getJSONArray("marks")
        for (i in 0 until ma.length()) {
            val a = ma.getJSONArray(i)
            marks.add(Mark(enumOf(a.getString(0), MarkKind.NOTE), a.getDouble(1), a.getDouble(2), a.getString(3)))
        }
        return PatternPiece(
            o.getString("id"), o.getString("name"), nodes, seam, grain, notches, marks,
            o.optInt("qty", 1), o.optBoolean("fold", false), o.optInt("foldEdge", -1),
            o.optString("size", ""), o.optString("group", "")
        )
    }
}

class AppStore(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("amuli_studio_cad", Context.MODE_PRIVATE)

    var dark by mutableStateOf(true)
    var unitCm by mutableStateOf(true)
    val tables = mutableStateListOf<SizeTable>()
    var tableId by mutableStateOf("")
    var size by mutableStateOf("8")
    val fabrics = mutableStateListOf<Fabric>()
    var fabricId by mutableStateOf("")
    var garment by mutableStateOf(Presets.all[0])
    val customPieces = mutableStateListOf<PatternPiece>()
    /** Orden de piezas aprendido de tus tendidos editados a mano (clave: prenda + forma de tender + tela). */
    val hints = mutableStateMapOf<String, List<String>>()
    val overrides = mutableStateMapOf<String, PatternPiece>()
    val cutQty = mutableStateMapOf<String, Int>()
    var fabricW by mutableStateOf(1500.0)
    var margin by mutableStateOf(10.0)
    var gap by mutableStateOf(6.0)
    var fabricMode by mutableStateOf(FabricMode.OPEN)
    var strategy by mutableStateOf(NestStrategy.AUTO)
    var effort by mutableStateOf(2)
    var tryAll by mutableStateOf(false)
    var oneWay by mutableStateOf(false)
    var tubeFold by mutableStateOf(false)
    var smart by mutableStateOf(true)
    var grainMode by mutableStateOf(GrainMode.ALONG)
    var ribSame by mutableStateOf(false)
    var ribW by mutableStateOf(400.0)
    var ribTubular by mutableStateOf(true)
    var gsm by mutableStateOf(160.0)
    var includeCustom by mutableStateOf(false)
    var machineAuto by mutableStateOf(true)
    val machines = mutableStateMapOf<String, String>()

    init {
        load()
        if (tables.isEmpty()) tables.addAll(Defaults.tables())
        if (fabrics.isEmpty()) fabrics.addAll(Defaults.fabrics())
        if (tables.none { it.id == tableId }) tableId = tables[0].id
        if (fabrics.none { it.id == fabricId }) fabricId = fabrics[0].id
        if (!table().sizes.contains(size)) size = table().sizes[0]
    }

    fun table(): SizeTable {
        for (t in tables) if (t.id == tableId) return t
        return tables[0]
    }

    fun fabric(): Fabric {
        for (f in fabrics) if (f.id == fabricId) return f
        return fabrics[0]
    }

    fun built(sz: String, compensate: Boolean): Built =
        PatternEngine.build(garment, table(), sz, fabric(), compensate)

    /** Piezas de una talla (con compensación de tela y ediciones del usuario). */
    fun piecesFor(sz: String): List<PatternPiece> {
        val base = PatternEngine.pieces(garment, table(), sz, fabric())
        return base.map { overrides[it.id] ?: it }
    }

    fun setTable(id: String) {
        tableId = id
        if (!table().sizes.contains(size)) size = table().sizes[0]
        overrides.clear()
        save()
    }

    fun updateTable(t: SizeTable) {
        val i = tables.indexOfFirst { it.id == t.id }
        if (i >= 0) tables[i] = t
        overrides.clear()
        save()
    }

    fun addTable(t: SizeTable) {
        tables.add(t)
        tableId = t.id
        size = t.sizes[0]
        overrides.clear()
        save()
    }

    fun deleteTable(id: String) {
        if (tables.size <= 1) return
        tables.removeAll { it.id == id }
        if (tableId == id) tableId = tables[0].id
        if (!table().sizes.contains(size)) size = table().sizes[0]
        save()
    }

    fun updateSize(s: String) {
        size = s
        save()
    }

    fun setFabric(id: String) {
        fabricId = id
        overrides.clear()
        save()
    }

    fun updateFabric(f: Fabric) {
        val i = fabrics.indexOfFirst { it.id == f.id }
        if (i >= 0) fabrics[i] = f else fabrics.add(f)
        overrides.clear()
        save()
    }

    fun deleteFabric(id: String) {
        if (fabrics.size <= 1) return
        fabrics.removeAll { it.id == id }
        if (fabricId == id) fabricId = fabrics[0].id
        save()
    }

    fun updateGarment(g: GarmentConfig) {
        garment = g
        overrides.clear()
        save()
    }

    fun setOverride(p: PatternPiece) {
        overrides[p.id] = p
        save()
    }

    fun clearOverrides() {
        overrides.clear()
        save()
    }

    fun addCustom(p: PatternPiece) {
        val i = customPieces.indexOfFirst { it.id == p.id }
        if (i >= 0) customPieces[i] = p else customPieces.add(p)
        save()
    }

    fun removeCustom(id: String) {
        customPieces.removeAll { it.id == id }
        save()
    }

    fun updateDark(v: Boolean) {
        dark = v
        save()
    }

    fun setUnit(cm: Boolean) {
        unitCm = cm
        save()
    }

    fun qty(sz: String): Int = cutQty[sz] ?: 0

    fun setQty(sz: String, q: Int) {
        cutQty[sz] = q.coerceIn(0, 99)
        save()
    }

    fun save() {
        val e = prefs.edit()
        e.putBoolean("dark", dark)
        e.putBoolean("unitCm", unitCm)
        val ta = JSONArray()
        for (t in tables) ta.put(Codec.encodeTable(t))
        e.putString("tables", ta.toString())
        e.putString("tableId", tableId)
        e.putString("size", size)
        val fa = JSONArray()
        for (f in fabrics) fa.put(Codec.encodeFabric(f))
        e.putString("fabrics", fa.toString())
        e.putString("fabricId", fabricId)
        e.putString("garment", Codec.encodeGarment(garment).toString())
        val ca = JSONArray()
        for (p in customPieces) ca.put(Codec.encodePiece(p))
        e.putString("custom", ca.toString())
        val ho = JSONObject()
        for (en in hints.entries) {
            val arr = JSONArray()
            for (x in en.value) arr.put(x)
            ho.put(en.key, arr)
        }
        e.putString("hints", ho.toString())
        val qo = JSONObject()
        for ((k, v) in cutQty) qo.put(k, v)
        e.putString("qty", qo.toString())
        e.putFloat("fabricW", fabricW.toFloat())
        e.putFloat("margin", margin.toFloat())
        e.putFloat("gap", gap.toFloat())
        e.putString("fabricMode", fabricMode.name)
        e.putString("strategy", strategy.name)
        e.putInt("effort", effort)
        e.putBoolean("tryAll2", tryAll)
        e.putBoolean("oneWay", oneWay)
        e.putBoolean("tubeFold2", tubeFold)
        e.putBoolean("smart2", smart)
        e.putString("grainMode", grainMode.name)
        e.putBoolean("ribSame", ribSame)
        e.putFloat("ribW", ribW.toFloat())
        e.putBoolean("ribTubular", ribTubular)
        e.putFloat("gsm", gsm.toFloat())
        e.putBoolean("includeCustom", includeCustom)
        e.putBoolean("machineAuto", machineAuto)
        val mo = JSONObject()
        for ((k, v) in machines) mo.put(k, v)
        e.putString("machines", mo.toString())
        e.apply()
    }

    private fun load() {
        try {
            dark = prefs.getBoolean("dark", true)
            unitCm = prefs.getBoolean("unitCm", true)
            val ts = prefs.getString("tables", null)
            if (ts != null) {
                val a = JSONArray(ts)
                for (i in 0 until a.length()) tables.add(Codec.decodeTable(a.getJSONObject(i)))
            }
            tableId = prefs.getString("tableId", "") ?: ""
            size = prefs.getString("size", "8") ?: "8"
            val fs = prefs.getString("fabrics", null)
            if (fs != null) {
                val a = JSONArray(fs)
                for (i in 0 until a.length()) fabrics.add(Codec.decodeFabric(a.getJSONObject(i)))
            }
            fabricId = prefs.getString("fabricId", "") ?: ""
            val gs = prefs.getString("garment", null)
            if (gs != null) garment = Codec.decodeGarment(JSONObject(gs))
            val hs = prefs.getString("hints", null)
            if (hs != null) {
                val ho = JSONObject(hs)
                val ks = ho.keys()
                while (ks.hasNext()) {
                    val k = ks.next()
                    val arr = ho.getJSONArray(k)
                    val l = ArrayList<String>()
                    for (x in 0 until arr.length()) l.add(arr.getString(x))
                    hints[k] = l
                }
            }
            val cs = prefs.getString("custom", null)
            if (cs != null) {
                val a = JSONArray(cs)
                for (i in 0 until a.length()) customPieces.add(Codec.decodePiece(a.getJSONObject(i)))
            }
            val qs = prefs.getString("qty", null)
            if (qs != null) {
                val o = JSONObject(qs)
                val it = o.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    cutQty[k] = o.getInt(k)
                }
            }
            fabricW = prefs.getFloat("fabricW", 1500f).toDouble()
            margin = prefs.getFloat("margin", 10f).toDouble()
            gap = prefs.getFloat("gap", 6f).toDouble()
            val legacyFolded = prefs.getBoolean("folded", false)
            fabricMode = Codec.enumOf(prefs.getString("fabricMode", null), if (legacyFolded) FabricMode.FOLDED else FabricMode.OPEN)
            strategy = Codec.enumOf(prefs.getString("strategy", null), NestStrategy.AUTO)
            effort = prefs.getInt("effort", 2)
            tryAll = prefs.getBoolean("tryAll2", false)
            oneWay = prefs.getBoolean("oneWay", false)
            tubeFold = prefs.getBoolean("tubeFold2", false)
            smart = prefs.getBoolean("smart2", true)
            grainMode = Codec.enumOf(prefs.getString("grainMode", null), GrainMode.ALONG)
            ribSame = prefs.getBoolean("ribSame", false)
            ribW = prefs.getFloat("ribW", 400f).toDouble()
            ribTubular = prefs.getBoolean("ribTubular", true)
            gsm = prefs.getFloat("gsm", 160f).toDouble()
            includeCustom = prefs.getBoolean("includeCustom", false)
            machineAuto = prefs.getBoolean("machineAuto", true)
            val ms = prefs.getString("machines", null)
            if (ms != null) {
                val o = JSONObject(ms)
                val it = o.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    machines[k] = o.getString(k)
                }
            }
        } catch (e: Exception) {
            // datos corruptos: se reinicia con valores por defecto
            tables.clear()
            fabrics.clear()
            customPieces.clear()
            cutQty.clear()
            machines.clear()
        }
    }
}
