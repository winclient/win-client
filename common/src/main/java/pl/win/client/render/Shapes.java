package pl.win.client.render;

import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/** Wypelnianie wielokatow (scanline) i budowa ksztaltow noza w 2D. */
public final class Shapes {
    private Shapes() {}

    /** Wielokat jako lista punktow. */
    public static final class Poly {
        public final List<float[]> pts = new ArrayList<>();

        public Poly add(float x, float y) {
            pts.add(new float[]{x, y});
            return this;
        }

        public Poly transform(float cx, float cy, float rot, float scale, float tx, float ty) {
            Poly out = new Poly();
            float cs = (float) Math.cos(rot), sn = (float) Math.sin(rot);
            for (float[] p : pts) {
                float x = (p[0] - cx) * scale, y = (p[1] - cy) * scale;
                out.add(tx + x * cs - y * sn, ty + x * sn + y * cs);
            }
            return out;
        }

        public float minY() {
            float m = Float.MAX_VALUE;
            for (float[] p : pts) m = Math.min(m, p[1]);
            return m;
        }

        public float maxY() {
            float m = -Float.MAX_VALUE;
            for (float[] p : pts) m = Math.max(m, p[1]);
            return m;
        }
    }

    /** Wypelnia wielokat (dowolny, nie musi byc wypukly) z pionowym gradientem. */
    public static void fill(GuiGraphics g, Poly poly, int top, int bottom) {
        int n = poly.pts.size();
        if (n < 3) return;
        int y0 = (int) Math.floor(poly.minY());
        int y1 = (int) Math.ceil(poly.maxY());
        float span = Math.max(1, y1 - y0);
        float[] xs = new float[n];
        for (int y = y0; y < y1; y++) {
            float sy = y + 0.5f;
            int c = 0;
            for (int i = 0; i < n; i++) {
                float[] a = poly.pts.get(i);
                float[] b = poly.pts.get((i + 1) % n);
                if ((a[1] <= sy && b[1] > sy) || (b[1] <= sy && a[1] > sy)) {
                    xs[c++] = a[0] + (sy - a[1]) / (b[1] - a[1]) * (b[0] - a[0]);
                }
            }
            java.util.Arrays.sort(xs, 0, c);
            int col = Draw.lerp(top, bottom, (y - y0) / span);
            for (int k = 0; k + 1 < c; k += 2) {
                int xa = Math.round(xs[k]);
                int xb = Math.round(xs[k + 1]);
                if (xb > xa) g.fill(xa, y, xb, y + 1, col);
            }
        }
    }

    public static void outline(GuiGraphics g, Poly poly, int color, int thick) {
        int n = poly.pts.size();
        for (int i = 0; i < n; i++) {
            float[] a = poly.pts.get(i);
            float[] b = poly.pts.get((i + 1) % n);
            for (int t = 0; t < thick; t++) {
                Draw.line(g, a[0] + t * 0.5f, a[1], b[0] + t * 0.5f, b[1], color);
            }
        }
    }

    // ------------------------------------------------------------------ karambit

    /** Ostrze karambitu: sierp (zewnetrzny i wewnetrzny luk). Uklad lokalny: rekojesc u dolu, ostrze zakrzywione w prawo. */
    public static Poly karambitBlade() {
        Poly p = new Poly();
        int seg = 18;
        // luk zewnetrzny (grzbiet) od podstawy do czubka
        for (int i = 0; i <= seg; i++) {
            float t = i / (float) seg;
            float ang = (float) (Math.PI * (0.05 + 0.80 * t));
            float r = 30f - 4f * t;
            p.add(-18f + (float) Math.sin(ang) * r, 4f - (float) Math.cos(ang) * r);
        }
        // luk wewnetrzny (krawedz tnaca) z powrotem
        for (int i = seg; i >= 0; i--) {
            float t = i / (float) seg;
            float ang = (float) (Math.PI * (0.05 + 0.80 * t));
            float r = 17f - 9f * t * t;
            p.add(-18f + (float) Math.sin(ang) * r, 4f - (float) Math.cos(ang) * r);
        }
        return p;
    }

    public static Poly karambitHandle() {
        Poly p = new Poly();
        p.add(-24, 4).add(-12, 4).add(-9, 40).add(-21, 44);
        return p;
    }

    // ------------------------------------------------------------------ butterfly

    public static Poly butterflyBlade() {
        Poly p = new Poly();
        p.add(-4, 0).add(4, 0).add(5.5f, -32).add(0, -46).add(-5.5f, -32);
        return p;
    }

    public static Poly butterflyHandle(boolean left) {
        float s = left ? -1 : 1;
        Poly p = new Poly();
        p.add(s * 1, 2).add(s * 8, 2).add(s * 9, 36).add(s * 2, 38);
        return p;
    }
}
