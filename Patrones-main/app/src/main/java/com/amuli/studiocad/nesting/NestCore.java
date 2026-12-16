package com.amuli.studiocad.nesting;

import java.util.ArrayList;
import java.util.List;

/**
 * Motor de acomodo (nesting) sobre rejilla de ocupacion.
 *
 * Cada pieza se representa por un perfil vertical (arriba/abajo por columna de celdas).
 * Se prueba cada rotacion y cada posicion horizontal; para cada una se busca la altura
 * mas baja libre (incluyendo huecos entre piezas ya colocadas) saltando bloques ocupados.
 * Gana la posicion cuyo borde inferior queda mas arriba (minimo largo de tendido).
 *
 * Java puro (sin Android) para poder probarlo fuera del telefono.
 */
public final class NestCore {

    private NestCore() {
    }

    private static final int NONE = Integer.MAX_VALUE;

    /** Pieza a ubicar: contorno de corte (mm), rotaciones permitidas y si debe pegarse al doblez izquierdo. */
    public static final class Item {
        public double[] x;
        public double[] y;
        public int[] rots;
        /** 0 = libre, 1 = pegada al doblez izquierdo, 2 = al derecho, 3 = a cualquiera de los dos. */
        public int anchor;
        /** Alternativa: este grupo de piezas reemplaza a esta pieza si deja el tendido mas corto. */
        public Item[] group;
    }

    /**
     * Resultado: una entrada por pieza realmente ubicada.
     * src = indice de la pieza pedida, sub = -1 si es ella misma o k si es la pieza k de su grupo alternativo.
     * (px, py) = esquina superior izquierda (mm) del contorno ya rotado.
     */
    public static final class Result {
        public int count;
        public int[] src = new int[0];
        public int[] sub = new int[0];
        public int[] rot = new int[0];
        public boolean[] flip = new boolean[0];
        public double[] px = new double[0];
        public double[] py = new double[0];
        public int unplaced;
    }

    private static final class Prof {
        int pw;
        int pw2;
        int[] top;
        int[] bot;
        int[] top3;
        int[] bot3;
        int maxBot3;
        int rot;
        boolean flip;
        double wMm;
        int xFrom;
        int xTo;
    }

    private static void rotatePoint(double x, double y, int rot, double[] out) {
        if (rot == 90) {
            out[0] = -y;
            out[1] = x;
        } else if (rot == 180) {
            out[0] = -x;
            out[1] = -y;
        } else if (rot == 270) {
            out[0] = y;
            out[1] = -x;
        } else {
            out[0] = x;
            out[1] = y;
        }
    }

    private static Prof profile(double[] xs, double[] ys, int rot, double cell, int h) {
        int n = xs.length;
        double[] rx = new double[n];
        double[] ry = new double[n];
        double[] tmp = new double[2];
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            rotatePoint(xs[i], ys[i], rot, tmp);
            rx[i] = tmp[0];
            ry[i] = tmp[1];
            if (rx[i] < minX) minX = rx[i];
            if (ry[i] < minY) minY = ry[i];
            if (rx[i] > maxX) maxX = rx[i];
        }
        for (int i = 0; i < n; i++) {
            rx[i] -= minX;
            ry[i] -= minY;
        }
        double w = maxX - minX;
        int pw = (int) Math.ceil(w / cell - 1e-9);
        if (pw < 1) pw = 1;
        int[] top = new int[pw];
        int[] bot = new int[pw];
        double[] samples = {0.04, 0.5, 0.96};
        for (int c = 0; c < pw; c++) {
            double mn = Double.MAX_VALUE;
            double mx = -Double.MAX_VALUE;
            boolean found = false;
            for (int s = 0; s < samples.length; s++) {
                double xc = (c + samples[s]) * cell;
                if (xc > w - 1e-6) xc = w - 1e-6;
                if (xc < 1e-6) xc = 1e-6;
                for (int i = 0; i < n; i++) {
                    int k = (i + 1) % n;
                    double px = rx[i];
                    double qx = rx[k];
                    if ((px <= xc) != (qx <= xc)) {
                        double t = (xc - px) / (qx - px);
                        double yy = ry[i] + (ry[k] - ry[i]) * t;
                        if (yy < mn) mn = yy;
                        if (yy > mx) mx = yy;
                        found = true;
                    }
                }
            }
            if (found) {
                top[c] = (int) Math.floor(mn / cell + 1e-9);
                bot[c] = (int) Math.ceil(mx / cell - 1e-9);
                if (bot[c] <= top[c]) bot[c] = top[c] + 1;
            } else {
                top[c] = NONE;
                bot[c] = NONE;
            }
        }
        int pw2 = pw + 2 * h;
        int[] top3 = new int[pw2];
        int[] bot3 = new int[pw2];
        int maxBot3 = 0;
        for (int c2 = 0; c2 < pw2; c2++) {
            int mnT = NONE;
            int mxB = -1;
            for (int j = c2 - 2 * h; j <= c2; j++) {
                if (j < 0 || j >= pw) continue;
                if (top[j] == NONE) continue;
                if (top[j] < mnT) mnT = top[j];
                if (bot[j] > mxB) mxB = bot[j];
            }
            if (mnT == NONE) {
                top3[c2] = NONE;
                bot3[c2] = NONE;
            } else {
                top3[c2] = mnT;
                bot3[c2] = mxB + 2 * h;
                if (bot3[c2] > maxBot3) maxBot3 = bot3[c2];
            }
        }
        Prof p = new Prof();
        p.pw = pw;
        p.pw2 = pw2;
        p.top = top;
        p.bot = bot;
        p.top3 = top3;
        p.bot3 = bot3;
        p.maxBot3 = maxBot3;
        p.rot = rot;
        p.wMm = w;
        return p;
    }

    private static double area(double[] xs, double[] ys) {
        double s = 0.0;
        int n = xs.length;
        for (int i = 0; i < n; i++) {
            int k = (i + 1) % n;
            s += xs[i] * ys[k] - xs[k] * ys[i];
        }
        return Math.abs(s) / 2.0;
    }

    private static double extent(double[] xs, double[] ys) {
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (int i = 0; i < xs.length; i++) {
            if (xs[i] < minX) minX = xs[i];
            if (xs[i] > maxX) maxX = xs[i];
            if (ys[i] < minY) minY = ys[i];
            if (ys[i] > maxY) maxY = ys[i];
        }
        return Math.max(maxX - minX, maxY - minY);
    }

    /**
     * Ubica las piezas en el orden recibido.
     *
     * @param layoutW     ancho de la mesa de corte (mm)
     * @param leftMargin  margen izquierdo (0 si hay doblez)
     * @param rightMargin margen derecho
     * @param topMargin   margen superior
     * @param gap         separacion minima entre piezas (mm)
     * @param cell        tamano de celda (mm): menor = mas fino y mas lento
     */
    public static Result run(List<Item> units, double layoutW, double leftMargin, double rightMargin,
                             double topMargin, double gap, double cell) {
        if (cell < 2.0) cell = 2.0;
        int cols = (int) Math.floor((layoutW - leftMargin - rightMargin) / cell);
        if (cols < 1) cols = 1;
        int h = gap <= 0.0 ? 0 : (int) Math.ceil(gap / cell);
        double total = 0.0;
        double maxExt = 0.0;
        for (int i = 0; i < units.size(); i++) {
            Item u = units.get(i);
            total += area(u.x, u.y);
            double e = extent(u.x, u.y);
            if (e > maxExt) maxExt = e;
        }
        int maxExtCells = (int) Math.ceil(maxExt / cell) + 2 * h + 2;
        int capRows = Math.max(maxExtCells + 10, 6000000 / cols);
        if (capRows > 30000) capRows = 30000;
        int rows = (int) (total / ((double) cols * cell * cell) * 3.2) + maxExtCells * 2 + 60;
        if (rows > capRows) rows = capRows;
        Result r = place(units, cols, rows, h, cell, leftMargin, rightMargin, layoutW, topMargin);
        int guard = 0;
        while (r.unplaced > 0 && rows < capRows && guard < 2) {
            rows = Math.min(capRows, rows * 2);
            r = place(units, cols, rows, h, cell, leftMargin, rightMargin, layoutW, topMargin);
            guard++;
        }
        return r;
    }

    private static void rebuildColumn(boolean[] occ, int[] nextOcc, int[] nextFree, int rows) {
        nextOcc[rows] = rows;
        nextFree[rows] = rows;
        for (int r = rows - 1; r >= 0; r--) {
            if (occ[r]) {
                nextOcc[r] = r;
                nextFree[r] = nextFree[r + 1];
            } else {
                nextOcc[r] = nextOcc[r + 1];
                nextFree[r] = r;
            }
        }
    }

    private static double[] negate(double[] a) {
        double[] r = new double[a.length];
        for (int i = 0; i < a.length; i++) r[i] = -a[i];
        return r;
    }

    private static final class Grid {
        int cols;
        int rows;
        boolean[][] occ;
        int[][] nextOcc;
        int[][] nextFree;
    }

    private static final class Pos {
        Prof p;
        int x;
        int y;
        int bottom;
    }

    private static Grid newGrid(int cols, int rows) {
        Grid g = new Grid();
        g.cols = cols;
        g.rows = rows;
        g.occ = new boolean[cols][rows];
        g.nextOcc = new int[cols][rows + 1];
        g.nextFree = new int[cols][rows + 1];
        for (int c = 0; c < cols; c++) {
            rebuildColumn(g.occ[c], g.nextOcc[c], g.nextFree[c], rows);
        }
        return g;
    }

    /** Busca la mejor posicion (menor borde inferior) que sea estrictamente menor que limit. */
    private static Pos findBest(Grid g, Item u, double cell, int h, int limit) {
        int cols = g.cols;
        int rows = g.rows;
        int bestBottom = limit;
        Pos best = null;
        ArrayList<Prof> cands = new ArrayList<Prof>();
        if (u.anchor == 0) {
            for (int ri = 0; ri < u.rots.length; ri++) {
                Prof pr = profile(u.x, u.y, u.rots[ri], cell, h);
                pr.xFrom = -h;
                pr.xTo = cols - pr.pw - h;
                cands.add(pr);
            }
        } else {
            if (u.anchor == 1 || u.anchor == 3) {
                Prof pl = profile(u.x, u.y, 0, cell, h);
                pl.xFrom = -h;
                pl.xTo = -h;
                cands.add(pl);
            }
            if (u.anchor == 2 || u.anchor == 3) {
                Prof pr = profile(negate(u.x), u.y, 0, cell, h);
                pr.flip = true;
                pr.xFrom = cols - pr.pw - h;
                pr.xTo = pr.xFrom;
                cands.add(pr);
            }
        }
        for (int ci = 0; ci < cands.size(); ci++) {
            Prof p = cands.get(ci);
            if (p.pw > cols) continue;
            for (int x = p.xFrom; x <= p.xTo; x++) {
                int y = -h;
                boolean found = false;
                while (true) {
                    if (y + p.maxBot3 >= bestBottom) break;
                    if (y + p.maxBot3 > rows) break;
                    boolean blocked = false;
                    for (int c2 = 0; c2 < p.pw2; c2++) {
                        int t3 = p.top3[c2];
                        if (t3 == NONE) continue;
                        int col = x + c2;
                        if (col < 0 || col >= cols) continue;
                        int a = y + t3;
                        int b = y + p.bot3[c2];
                        if (b <= 0) continue;
                        if (a < 0) a = 0;
                        int no = g.nextOcc[col][a];
                        if (no < b) {
                            int nf = g.nextFree[col][no];
                            int ny = nf - t3;
                            if (ny <= y) ny = y + 1;
                            y = ny;
                            blocked = true;
                            break;
                        }
                    }
                    if (!blocked) {
                        found = true;
                        break;
                    }
                }
                if (found) {
                    int bottom = y + p.maxBot3;
                    if (bottom < bestBottom) {
                        bestBottom = bottom;
                        best = new Pos();
                        best.p = p;
                        best.x = x;
                        best.y = y;
                        best.bottom = bottom;
                    }
                }
            }
        }
        return best;
    }

    private static void mark(Grid g, Pos pos, int h, boolean value) {
        Prof p = pos.p;
        for (int j = 0; j < p.pw; j++) {
            if (p.top[j] == NONE) continue;
            int col = pos.x + h + j;
            if (col < 0 || col >= g.cols) continue;
            int r0 = pos.y + h + p.top[j];
            int r1 = pos.y + h + p.bot[j];
            if (r0 < 0) r0 = 0;
            if (r1 > g.rows) r1 = g.rows;
            for (int r = r0; r < r1; r++) g.occ[col][r] = value;
            rebuildColumn(g.occ[col], g.nextOcc[col], g.nextFree[col], g.rows);
        }
    }

    private static int rawBottom(Pos pos, int h) {
        int m = 0;
        for (int j = 0; j < pos.p.pw; j++) {
            if (pos.p.top[j] == NONE) continue;
            if (pos.p.bot[j] > m) m = pos.p.bot[j];
        }
        return pos.y + h + m;
    }

    private static final class Entry {
        Item item;
        Pos pos;
        int src;
        int sub;
    }

    private static Entry entry(Item it, Pos pos, int src, int sub) {
        Entry e = new Entry();
        e.item = it;
        e.pos = pos;
        e.src = src;
        e.sub = sub;
        return e;
    }

    private static Result place(List<Item> units, int cols, int rows, int h, double cell,
                                double leftMargin, double rightMargin, double layoutW, double topMargin) {
        int n = units.size();
        int unplaced = 0;
        Grid g = newGrid(cols, rows);
        ArrayList<Entry> entries = new ArrayList<Entry>();
        for (int ui = 0; ui < n; ui++) {
            Item u = units.get(ui);
            Pos a = findBest(g, u, cell, h, Integer.MAX_VALUE);
            if (u.group == null || u.group.length == 0) {
                if (a == null) {
                    unplaced++;
                    continue;
                }
                mark(g, a, h, true);
                entries.add(entry(u, a, ui, -1));
                continue;
            }
            // alternativa: probar el grupo y quedarse con lo que deje el borde inferior mas arriba
            ArrayList<Pos> bp = new ArrayList<Pos>();
            boolean ok = true;
            int bMax = 0;
            for (int k = 0; k < u.group.length; k++) {
                Pos q = findBest(g, u.group[k], cell, h, Integer.MAX_VALUE);
                if (q == null) {
                    ok = false;
                    break;
                }
                bp.add(q);
                mark(g, q, h, true);
                if (q.bottom > bMax) bMax = q.bottom;
            }
            for (int k = 0; k < bp.size(); k++) mark(g, bp.get(k), h, false);
            boolean useA = a != null && (!ok || a.bottom <= bMax);
            if (useA) {
                mark(g, a, h, true);
                entries.add(entry(u, a, ui, -1));
            } else if (ok) {
                for (int k = 0; k < bp.size(); k++) {
                    mark(g, bp.get(k), h, true);
                    entries.add(entry(u.group[k], bp.get(k), ui, k));
                }
            } else {
                unplaced++;
            }
        }
        // mejora: se retiran las piezas mas bajas y se vuelven a ubicar si caben mas arriba
        int m = entries.size();
        for (int pass = 0; pass < 8 && m > 0; pass++) {
            boolean improved = false;
            Integer[] idx = new Integer[m];
            for (int i = 0; i < m; i++) idx[i] = i;
            final int[] rb = new int[m];
            for (int i = 0; i < m; i++) rb[i] = rawBottom(entries.get(i).pos, h);
            java.util.Arrays.sort(idx, new java.util.Comparator<Integer>() {
                public int compare(Integer a, Integer b) {
                    return rb[b] - rb[a];
                }
            });
            int tried = 0;
            for (int k = 0; k < m && tried < 10; k++) {
                Entry en = entries.get(idx[k]);
                tried++;
                Pos old = en.pos;
                mark(g, old, h, false);
                Pos nu = findBest(g, en.item, cell, h, old.bottom);
                if (nu != null) {
                    en.pos = nu;
                    mark(g, nu, h, true);
                    improved = true;
                } else {
                    mark(g, old, h, true);
                }
            }
            if (!improved) break;
        }
        Result res = new Result();
        res.count = m;
        res.unplaced = unplaced;
        res.src = new int[m];
        res.sub = new int[m];
        res.rot = new int[m];
        res.flip = new boolean[m];
        res.px = new double[m];
        res.py = new double[m];
        for (int i = 0; i < m; i++) {
            Entry en = entries.get(i);
            Prof p = en.pos.p;
            res.src[i] = en.src;
            res.sub[i] = en.sub;
            res.rot[i] = p.rot;
            res.flip[i] = p.flip;
            res.px[i] = p.flip ? layoutW - rightMargin - p.wMm : leftMargin + (en.pos.x + h) * cell;
            res.py[i] = topMargin + (en.pos.y + h) * cell;
        }
        return res;
    }
}
