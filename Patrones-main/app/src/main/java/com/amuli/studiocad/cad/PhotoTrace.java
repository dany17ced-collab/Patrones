package com.amuli.studiocad.cad;

import java.util.Arrays;

/**
 * Detecta la silueta de una prenda o molde en una foto.
 *
 * 1. Estima el color del fondo con los bordes de la imagen.
 * 2. Marca como objeto lo que se aleja del fondo (sirve para prenda de color o para molde dibujado con linea).
 * 3. Cierra huecos pequenos, rellena el interior, se queda con el objeto mas grande.
 * 4. Recorre el contorno (Moore), lo suaviza y lo simplifica (Ramer-Douglas-Peucker).
 *
 * Java puro (sin Android) para poder probarlo fuera del telefono.
 */
public final class PhotoTrace {

    private PhotoTrace() {
    }

    public static final class Result {
        public double[] x = new double[0];
        public double[] y = new double[0];
        public String error = "";
        public int objectPixels;
    }

    private static final int[] DX = {1, 1, 0, -1, -1, -1, 0, 1};
    private static final int[] DY = {0, 1, 1, 1, 0, -1, -1, -1};

    /** Resuelve el sistema 3x3 de minimos cuadrados (a + b*u + c*v). */
    private static double[] solve3(double[][] m, double[] r) {
        double[][] a = new double[3][4];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) a[i][j] = m[i][j];
            a[i][3] = r[i];
        }
        for (int col = 0; col < 3; col++) {
            int piv = col;
            for (int i = col + 1; i < 3; i++) if (Math.abs(a[i][col]) > Math.abs(a[piv][col])) piv = i;
            double[] t = a[col];
            a[col] = a[piv];
            a[piv] = t;
            if (Math.abs(a[col][col]) < 1e-9) return new double[]{r[0] / Math.max(1e-9, m[0][0]), 0, 0};
            for (int i = 0; i < 3; i++) {
                if (i == col) continue;
                double f = a[i][col] / a[col][col];
                for (int j = col; j < 4; j++) a[i][j] -= f * a[col][j];
            }
        }
        return new double[]{a[0][3] / a[0][0], a[1][3] / a[1][1], a[2][3] / a[2][2]};
    }

    /**
     * Modelo del fondo: plano de color (a + b*u + c*v por canal) ajustado con el borde de la foto.
     * Asi un fondo con degradado no se confunde con la prenda.
     */
    private static double[][] backgroundModel(int[] argb, int w, int h) {
        int fw = Math.max(3, Math.min(w, h) / 40);
        double[][] coef = new double[3][3];
        boolean[] keep = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (x < fw || y < fw || x >= w - fw || y >= h - fw) keep[y * w + x] = true;
            }
        }
        for (int iter = 0; iter < 3; iter++) {
            double n = 0, su = 0, sv = 0, suu = 0, suv = 0, svv = 0;
            double[] sc = new double[3];
            double[] scu = new double[3];
            double[] scv = new double[3];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (!keep[i]) continue;
                    double u = (x - w / 2.0) / (w / 2.0);
                    double v = (y - h / 2.0) / (h / 2.0);
                    int c = argb[i];
                    double[] ch = {(c >> 16) & 255, (c >> 8) & 255, c & 255};
                    n += 1;
                    su += u;
                    sv += v;
                    suu += u * u;
                    suv += u * v;
                    svv += v * v;
                    for (int k = 0; k < 3; k++) {
                        sc[k] += ch[k];
                        scu[k] += ch[k] * u;
                        scv[k] += ch[k] * v;
                    }
                }
            }
            if (n < 10) break;
            double[][] m = {{n, su, sv}, {su, suu, suv}, {sv, suv, svv}};
            for (int k = 0; k < 3; k++) {
                coef[k] = solve3(m, new double[]{sc[k], scu[k], scv[k]});
            }
            // descarta los puntos del borde que no se parecen al fondo (por ejemplo la prenda tocando el borde)
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    int i = y * w + x;
                    if (!(x < fw || y < fw || x >= w - fw || y >= h - fw)) continue;
                    double u = (x - w / 2.0) / (w / 2.0);
                    double v = (y - h / 2.0) / (h / 2.0);
                    int c = argb[i];
                    double dr = ((c >> 16) & 255) - (coef[0][0] + coef[0][1] * u + coef[0][2] * v);
                    double dg = ((c >> 8) & 255) - (coef[1][0] + coef[1][1] * u + coef[1][2] * v);
                    double db = (c & 255) - (coef[2][0] + coef[2][1] * u + coef[2][2] * v);
                    keep[i] = Math.sqrt(dr * dr + dg * dg + db * db) < 28.0;
                }
            }
        }
        return coef;
    }

    private static int[] distances(int[] argb, int w, int h) {
        double[][] cf = backgroundModel(argb, w, h);
        int[] d = new int[w * h];
        for (int y = 0; y < h; y++) {
            double v = (y - h / 2.0) / (h / 2.0);
            for (int x = 0; x < w; x++) {
                double u = (x - w / 2.0) / (w / 2.0);
                int c = argb[y * w + x];
                double r = (c >> 16) & 255;
                double g = (c >> 8) & 255;
                double b = c & 255;
                double br = cf[0][0] + cf[0][1] * u + cf[0][2] * v;
                double bg = cf[1][0] + cf[1][1] * u + cf[1][2] * v;
                double bb = cf[2][0] + cf[2][1] * u + cf[2][2] * v;
                double dr = r - br;
                double dg = g - bg;
                double db = b - bb;
                double dist = Math.sqrt(dr * dr + dg * dg + db * db);
                // sombra: mas oscuro que el fondo pero con el mismo tono -> casi fondo
                double s1 = r + g + b + 1.0;
                double s2 = br + bg + bb + 1.0;
                if (s1 < s2 * 0.93) {
                    double cd = Math.abs(r / s1 - br / s2) + Math.abs(g / s1 - bg / s2) + Math.abs(b / s1 - bb / s2);
                    if (cd < 0.045) dist *= 0.35;
                }
                d[y * w + x] = (int) dist;
            }
        }
        return d;
    }

    /** Umbral sugerido (metodo de Otsu sobre la distancia al fondo). */
    public static int suggestThreshold(int[] argb, int w, int h) {
        int[] d = distances(argb, w, h);
        int[] hist = new int[443];
        for (int i = 0; i < d.length; i++) hist[Math.min(442, d[i])]++;
        long total = d.length;
        double sum = 0;
        for (int i = 0; i < 443; i++) sum += (double) i * hist[i];
        double sumB = 0;
        long wB = 0;
        double best = -1;
        int tFirst = 40;
        int tLast = 40;
        for (int t = 0; t < 443; t++) {
            wB += hist[t];
            if (wB == 0) continue;
            long wF = total - wB;
            if (wF == 0) break;
            sumB += (double) t * hist[t];
            double mB = sumB / wB;
            double mF = (sum - sumB) / wF;
            double between = (double) wB * (double) wF * (mB - mF) * (mB - mF);
            if (between > best * (1.0 + 1e-12)) {
                best = between;
                tFirst = t;
                tLast = t;
            } else if (Math.abs(between - best) <= best * 1e-12) {
                tLast = t;
            }
        }
        int thr = (tFirst + tLast) / 2;
        if (thr < 14) thr = 14;
        if (thr > 160) thr = 160;
        return thr;
    }

    private static boolean[] dilate(boolean[] m, int w, int h, int r) {
        if (r <= 0) return m;
        boolean[] tmp = new boolean[w * h];
        boolean[] out = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            int run = -1000000;
            // barrido izquierda->derecha: distancia al ultimo verdadero
            for (int x = 0; x < w; x++) {
                if (m[y * w + x]) run = x;
                if (x - run <= r) tmp[y * w + x] = true;
            }
            run = 1000000;
            for (int x = w - 1; x >= 0; x--) {
                if (m[y * w + x]) run = x;
                if (run - x <= r) tmp[y * w + x] = true;
            }
        }
        for (int x = 0; x < w; x++) {
            int run = -1000000;
            for (int y = 0; y < h; y++) {
                if (tmp[y * w + x]) run = y;
                if (y - run <= r) out[y * w + x] = true;
            }
            run = 1000000;
            for (int y = h - 1; y >= 0; y--) {
                if (tmp[y * w + x]) run = y;
                if (run - y <= r) out[y * w + x] = true;
            }
        }
        return out;
    }

    private static boolean[] erode(boolean[] m, int w, int h, int r) {
        if (r <= 0) return m;
        boolean[] inv = new boolean[w * h];
        for (int i = 0; i < inv.length; i++) inv[i] = !m[i];
        // los bordes de la imagen cuentan como fondo
        boolean[] big = dilate(inv, w, h, r);
        boolean[] out = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                boolean edge = x < r || y < r || x >= w - r || y >= h - r;
                out[y * w + x] = m[y * w + x] && !big[y * w + x] && !edge;
            }
        }
        return out;
    }

    private static boolean[] fillHoles(boolean[] m, int w, int h) {
        boolean[] outside = new boolean[w * h];
        int[] q = new int[w * h];
        int head = 0;
        int tail = 0;
        for (int x = 0; x < w; x++) {
            int a = x;
            int b = (h - 1) * w + x;
            if (!m[a] && !outside[a]) {
                outside[a] = true;
                q[tail++] = a;
            }
            if (!m[b] && !outside[b]) {
                outside[b] = true;
                q[tail++] = b;
            }
        }
        for (int y = 0; y < h; y++) {
            int a = y * w;
            int b = y * w + w - 1;
            if (!m[a] && !outside[a]) {
                outside[a] = true;
                q[tail++] = a;
            }
            if (!m[b] && !outside[b]) {
                outside[b] = true;
                q[tail++] = b;
            }
        }
        while (head < tail) {
            int p = q[head++];
            int px = p % w;
            int py = p / w;
            for (int k = 0; k < 8; k += 2) {
                int nx = px + DX[k];
                int ny = py + DY[k];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                int ni = ny * w + nx;
                if (m[ni] || outside[ni]) continue;
                outside[ni] = true;
                q[tail++] = ni;
            }
        }
        boolean[] out = new boolean[w * h];
        for (int i = 0; i < out.length; i++) out[i] = !outside[i];
        return out;
    }

    private static boolean[] largestComponent(boolean[] m, int w, int h) {
        int[] label = new int[w * h];
        int[] q = new int[w * h];
        int bestLabel = 0;
        int bestSize = 0;
        int next = 1;
        for (int s = 0; s < m.length; s++) {
            if (!m[s] || label[s] != 0) continue;
            int head = 0;
            int tail = 0;
            q[tail++] = s;
            label[s] = next;
            while (head < tail) {
                int p = q[head++];
                int px = p % w;
                int py = p / w;
                for (int k = 0; k < 8; k++) {
                    int nx = px + DX[k];
                    int ny = py + DY[k];
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue;
                    int ni = ny * w + nx;
                    if (!m[ni] || label[ni] != 0) continue;
                    label[ni] = next;
                    q[tail++] = ni;
                }
            }
            if (tail > bestSize) {
                bestSize = tail;
                bestLabel = next;
            }
            next++;
        }
        boolean[] out = new boolean[w * h];
        if (bestLabel == 0) return out;
        for (int i = 0; i < out.length; i++) out[i] = label[i] == bestLabel;
        return out;
    }

    private static int dirIndex(int dx, int dy) {
        for (int k = 0; k < 8; k++) {
            if (DX[k] == dx && DY[k] == dy) return k;
        }
        return 0;
    }

    private static int[][] traceBoundary(boolean[] m, int w, int h) {
        int sx = -1;
        int sy = -1;
        for (int i = 0; i < m.length && sx < 0; i++) {
            if (m[i]) {
                sx = i % w;
                sy = i / w;
            }
        }
        if (sx < 0) return new int[][]{new int[0], new int[0]};
        int cap = 8 * (w + h) + 16;
        int[] xs = new int[cap];
        int[] ys = new int[cap];
        int n = 0;
        int cx = sx;
        int cy = sy;
        int b = 4;
        xs[n] = cx;
        ys[n] = cy;
        n++;
        int firstDir = -1;
        int guard = 0;
        int maxSteps = w * h * 4 + 16;
        while (guard++ < maxSteps) {
            int found = -1;
            for (int k = 1; k <= 8; k++) {
                int d = (b + k) % 8;
                int nx = cx + DX[d];
                int ny = cy + DY[d];
                if (nx >= 0 && ny >= 0 && nx < w && ny < h && m[ny * w + nx]) {
                    found = d;
                    break;
                }
            }
            if (found < 0) break;
            if (cx == sx && cy == sy) {
                if (firstDir < 0) {
                    firstDir = found;
                } else if (found == firstDir) {
                    break;
                }
            }
            int prev = (found + 7) % 8;
            int bgx = cx + DX[prev];
            int bgy = cy + DY[prev];
            int nx = cx + DX[found];
            int ny = cy + DY[found];
            b = dirIndex(bgx - nx, bgy - ny);
            cx = nx;
            cy = ny;
            if (n >= cap) break;
            xs[n] = cx;
            ys[n] = cy;
            n++;
        }
        // el ultimo punto puede repetir el primero
        if (n > 1 && xs[n - 1] == xs[0] && ys[n - 1] == ys[0]) n--;
        return new int[][]{Arrays.copyOf(xs, n), Arrays.copyOf(ys, n)};
    }

    private static double segDist(double px, double py, double ax, double ay, double bx, double by) {
        double dx = bx - ax;
        double dy = by - ay;
        double l2 = dx * dx + dy * dy;
        double t = l2 < 1e-12 ? 0.0 : ((px - ax) * dx + (py - ay) * dy) / l2;
        if (t < 0) t = 0;
        if (t > 1) t = 1;
        double cx = ax + dx * t;
        double cy = ay + dy * t;
        return Math.sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy));
    }

    private static void rdp(double[] x, double[] y, int a, int b, double eps, boolean[] keep) {
        if (b <= a + 1) return;
        double maxD = -1;
        int idx = -1;
        for (int i = a + 1; i < b; i++) {
            double d = segDist(x[i], y[i], x[a], y[a], x[b], y[b]);
            if (d > maxD) {
                maxD = d;
                idx = i;
            }
        }
        if (maxD > eps && idx > 0) {
            keep[idx] = true;
            rdp(x, y, a, idx, eps, keep);
            rdp(x, y, idx, b, eps, keep);
        }
    }

    private static double[][] simplifyClosed(double[] x, double[] y, double eps) {
        int n = x.length;
        if (n < 4) return new double[][]{x, y};
        int far = 0;
        double fd = -1;
        for (int i = 1; i < n; i++) {
            double d = (x[i] - x[0]) * (x[i] - x[0]) + (y[i] - y[0]) * (y[i] - y[0]);
            if (d > fd) {
                fd = d;
                far = i;
            }
        }
        boolean[] keep = new boolean[n];
        keep[0] = true;
        keep[far] = true;
        rdp(x, y, 0, far, eps, keep);
        // segunda mitad: far .. n-1 y de vuelta al 0
        double[] x2 = new double[n - far + 1];
        double[] y2 = new double[n - far + 1];
        for (int i = far; i < n; i++) {
            x2[i - far] = x[i];
            y2[i - far] = y[i];
        }
        x2[n - far] = x[0];
        y2[n - far] = y[0];
        boolean[] keep2 = new boolean[n - far + 1];
        rdp(x2, y2, 0, n - far, eps, keep2);
        for (int i = 1; i < n - far; i++) {
            if (keep2[i]) keep[far + i] = true;
        }
        int cnt = 0;
        for (int i = 0; i < n; i++) if (keep[i]) cnt++;
        double[] ox = new double[cnt];
        double[] oy = new double[cnt];
        int k = 0;
        for (int i = 0; i < n; i++) {
            if (keep[i]) {
                ox[k] = x[i];
                oy[k] = y[i];
                k++;
            }
        }
        return new double[][]{ox, oy};
    }

    /**
     * @param threshold  distancia de color al fondo para considerar "objeto" (ver suggestThreshold)
     * @param epsPx      tolerancia de simplificacion en pixeles (mayor = menos nodos)
     * @param maxPts     maximo de nodos del contorno final
     */
    public static Result trace(int[] argb, int w, int h, int threshold, double epsPx, int maxPts) {
        Result res = new Result();
        if (w < 16 || h < 16) {
            res.error = "La imagen es demasiado pequena.";
            return res;
        }
        int[] d = distances(argb, w, h);
        boolean[] m = new boolean[w * h];
        for (int i = 0; i < m.length; i++) m[i] = d[i] > threshold;
        int r = Math.max(1, Math.min(w, h) / 220);
        boolean[] closed = dilate(m, w, h, r);
        boolean[] filled = fillHoles(closed, w, h);
        boolean[] big = largestComponent(filled, w, h);
        boolean[] obj = erode(big, w, h, r);
        int cnt = 0;
        for (int i = 0; i < obj.length; i++) if (obj[i]) cnt++;
        res.objectPixels = cnt;
        if (cnt < 200) {
            res.error = "No se detecta ninguna prenda o molde. Prueba con otro umbral o un fondo liso.";
            return res;
        }
        if (cnt > (long) w * h * 0.97) {
            res.error = "El objeto ocupa toda la foto. Usa un fondo liso que contraste.";
            return res;
        }
        int[][] raw = traceBoundary(obj, w, h);
        int n = raw[0].length;
        if (n < 8) {
            res.error = "No se pudo trazar el contorno.";
            return res;
        }
        // suavizado cclico (promedio de 5 puntos)
        double[] sx = new double[n];
        double[] sy = new double[n];
        for (int i = 0; i < n; i++) {
            double ax = 0;
            double ay = 0;
            for (int k = -2; k <= 2; k++) {
                int j = ((i + k) % n + n) % n;
                ax += raw[0][j];
                ay += raw[1][j];
            }
            sx[i] = ax / 5.0;
            sy[i] = ay / 5.0;
        }
        double eps = epsPx < 0.3 ? 0.3 : epsPx;
        double[][] s = simplifyClosed(sx, sy, eps);
        int guard = 0;
        while (s[0].length > maxPts && guard < 40) {
            eps *= 1.3;
            s = simplifyClosed(sx, sy, eps);
            guard++;
        }
        if (s[0].length < 3) {
            res.error = "El contorno es demasiado simple.";
            return res;
        }
        res.x = s[0];
        res.y = s[1];
        return res;
    }
}
