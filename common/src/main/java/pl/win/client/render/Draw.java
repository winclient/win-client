package pl.win.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Prymitywy rysowania oparte wylacznie o GuiGraphics.fill/fillGradient/drawString,
 * dzieki czemu dzialaja identycznie na 1.21.4 i 1.21.11 (zaokraglone rogi liczone scanline).
 */
public final class Draw {
    private static final int[][] CORNERS = new int[48][];

    private Draw() {}

    // ------------------------------------------------------------------ kolory

    public static int argb(int a, int r, int g, int b) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public static int argb(float a, int rgb) {
        return (clamp((int) (a * 255)) << 24) | (rgb & 0xFFFFFF);
    }

    public static int alpha(int color, float mul) {
        int a = (int) (((color >>> 24) & 0xFF) * Math.max(0, Math.min(1, mul)));
        return (a << 24) | (color & 0xFFFFFF);
    }

    public static int withAlpha(int color, int a) {
        return (clamp(a) << 24) | (color & 0xFFFFFF);
    }

    public static int lerp(int c1, int c2, float t) {
        t = Math.max(0, Math.min(1, t));
        int a = (int) (((c1 >>> 24) & 0xFF) * (1 - t) + ((c2 >>> 24) & 0xFF) * t);
        int r = (int) (((c1 >> 16) & 0xFF) * (1 - t) + ((c2 >> 16) & 0xFF) * t);
        int g = (int) (((c1 >> 8) & 0xFF) * (1 - t) + ((c2 >> 8) & 0xFF) * t);
        int b = (int) ((c1 & 0xFF) * (1 - t) + (c2 & 0xFF) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public static int hsv(float h, float s, float v, float a) {
        h = h - (float) Math.floor(h);
        float c = v * s;
        float x = c * (1 - Math.abs((h * 6) % 2 - 1));
        float m = v - c;
        float r, g, b;
        int seg = (int) (h * 6);
        switch (seg) {
            case 0 -> { r = c; g = x; b = 0; }
            case 1 -> { r = x; g = c; b = 0; }
            case 2 -> { r = 0; g = c; b = x; }
            case 3 -> { r = 0; g = x; b = c; }
            case 4 -> { r = x; g = 0; b = c; }
            default -> { r = c; g = 0; b = x; }
        }
        return argb((int) (a * 255), (int) ((r + m) * 255), (int) ((g + m) * 255), (int) ((b + m) * 255));
    }

    private static int clamp(int v) {
        return v < 0 ? 0 : Math.min(v, 255);
    }

    // ------------------------------------------------------------------ proste prostokaty

    public static void fill(GuiGraphics g, int x1, int y1, int x2, int y2, int color) {
        if ((color >>> 24) == 0 || x2 <= x1 || y2 <= y1) return;
        g.fill(x1, y1, x2, y2, color);
    }

    public static void gradV(GuiGraphics g, int x1, int y1, int x2, int y2, int top, int bottom) {
        if (x2 <= x1 || y2 <= y1) return;
        g.fillGradient(x1, y1, x2, y2, top, bottom);
    }

    public static void gradH(GuiGraphics g, int x1, int y1, int x2, int y2, int left, int right) {
        if (x2 <= x1 || y2 <= y1) return;
        int w = x2 - x1;
        int steps = Math.min(w, 24);
        for (int i = 0; i < steps; i++) {
            int a = x1 + w * i / steps;
            int b = x1 + w * (i + 1) / steps;
            fill(g, a, y1, b, y2, lerp(left, right, (i + 0.5f) / steps));
        }
    }

    // ------------------------------------------------------------------ zaokraglone rogi

    private static int[] corner(int r) {
        r = Math.max(0, Math.min(r, CORNERS.length - 1));
        int[] t = CORNERS[r];
        if (t == null) {
            t = new int[r];
            for (int k = 0; k < r; k++) {
                double dy = r - (k + 0.5);
                double v = r - Math.sqrt(Math.max(0, (double) r * r - dy * dy));
                t[k] = (int) Math.ceil(v - 0.5);
            }
            CORNERS[r] = t;
        }
        return t;
    }

    private static int clampR(int r, int w, int h) {
        return Math.max(0, Math.min(r, Math.min(w, h) / 2));
    }

    public static void rrect(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) return;
        r = clampR(r, w, h);
        if (r <= 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        int[] t = corner(r);
        int k = 0;
        while (k < r) {
            int j = k;
            while (j + 1 < r && t[j + 1] == t[k]) j++;
            g.fill(x + t[k], y + k, x + w - t[k], y + j + 1, color);
            g.fill(x + t[k], y + h - 1 - j, x + w - t[k], y + h - k, color);
            k = j + 1;
        }
        g.fill(x, y + r, x + w, y + h - r, color);
    }

    /** Zaokraglony prostokat z pionowym gradientem. */
    public static void rrectGrad(GuiGraphics g, int x, int y, int w, int h, int r, int top, int bottom) {
        if (w <= 0 || h <= 0) return;
        r = clampR(r, w, h);
        int[] t = corner(r);
        for (int k = 0; k < r; k++) {
            g.fill(x + t[k], y + k, x + w - t[k], y + k + 1, lerp(top, bottom, (k + 0.5f) / h));
            int kb = h - 1 - k;
            g.fill(x + t[k], y + kb, x + w - t[k], y + kb + 1, lerp(top, bottom, (kb + 0.5f) / h));
        }
        if (h - 2 * r > 0) {
            g.fillGradient(x, y + r, x + w, y + h - r,
                    lerp(top, bottom, (float) r / h), lerp(top, bottom, (float) (h - r) / h));
        }
    }

    public static void rrectOutline(GuiGraphics g, int x, int y, int w, int h, int r, int thick, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) return;
        r = clampR(r, w, h);
        thick = Math.max(1, thick);
        if (r <= 0) {
            g.fill(x, y, x + w, y + thick, color);
            g.fill(x, y + h - thick, x + w, y + h, color);
            g.fill(x, y + thick, x + thick, y + h - thick, color);
            g.fill(x + w - thick, y + thick, x + w, y + h - thick, color);
            return;
        }
        int[] outer = corner(r);
        int r2 = Math.max(0, r - thick);
        int[] inner = corner(r2);
        for (int k = 0; k < r; k++) {
            int o = outer[k];
            boolean full = k < thick;
            for (int side = 0; side < 2; side++) {
                int row = side == 0 ? y + k : y + h - 1 - k;
                if (full) {
                    g.fill(x + o, row, x + w - o, row + 1, color);
                } else {
                    int j = k - thick;
                    int n = thick + (j < r2 ? inner[j] : 0);
                    if (n > o) {
                        g.fill(x + o, row, x + n, row + 1, color);
                        g.fill(x + w - n, row, x + w - o, row + 1, color);
                    }
                }
            }
        }
        // proste krawedzie
        g.fill(x, y + r, x + thick, y + h - r, color);
        g.fill(x + w - thick, y + r, x + w, y + h - r, color);
        // gdy grubosc wieksza od promienia, domknij gore/dol
        if (thick > r) {
            g.fill(x + r, y + r, x + w - r, y + thick, color);
            g.fill(x + r, y + h - thick, x + w - r, y + h - r, color);
        }
    }

    // ------------------------------------------------------------------ panele (Normal / Glass)

    public static void glass(GuiGraphics g, int x, int y, int w, int h, int r, float a) {
        rrectGrad(g, x, y, w, h, r, argb((int) (62 * a), 235, 240, 255), argb((int) (20 * a), 150, 170, 220));
        rrectOutline(g, x, y, w, h, r, 1, argb((int) (110 * a), 255, 255, 255));
        fill(g, x + r, y + 1, x + w - r, y + 2, argb((int) (90 * a), 255, 255, 255));
        fill(g, x + r + 2, y + h - 2, x + w - r - 2, y + h - 1, argb((int) (30 * a), 255, 255, 255));
    }

    public static void solid(GuiGraphics g, int x, int y, int w, int h, int r, float a, int accent) {
        rrect(g, x, y, w, h, r, argb((int) (236 * a), 13, 13, 20));
        rrectOutline(g, x, y, w, h, r, 1, alpha(withAlpha(accent, 70), a));
    }

    /** Panel zgodny z aktualnym trybem (Glass albo Normal). */
    public static void panel(GuiGraphics g, int x, int y, int w, int h, int r, float a) {
        if (Theme.glass()) glass(g, x, y, w, h, r, a);
        else solid(g, x, y, w, h, r, a, Theme.accent());
    }

    // ------------------------------------------------------------------ kola

    public static void disc(GuiGraphics g, int cx, int cy, int r, int color) {
        for (int dy = -r; dy < r; dy++) {
            double yy = dy + 0.5;
            int half = (int) Math.round(Math.sqrt(Math.max(0, r * r - yy * yy)));
            if (half > 0) g.fill(cx - half, cy + dy, cx + half, cy + dy + 1, color);
        }
    }

    public static void ring(GuiGraphics g, int cx, int cy, int r, int thick, int color) {
        for (int dy = -r; dy < r; dy++) {
            double yy = dy + 0.5;
            int outer = (int) Math.round(Math.sqrt(Math.max(0, r * r - yy * yy)));
            int ri = r - thick;
            int inner = Math.abs(yy) < ri ? (int) Math.round(Math.sqrt(ri * ri - yy * yy)) : 0;
            if (inner <= 0) {
                if (outer > 0) g.fill(cx - outer, cy + dy, cx + outer, cy + dy + 1, color);
            } else {
                g.fill(cx - outer, cy + dy, cx - inner, cy + dy + 1, color);
                g.fill(cx + inner, cy + dy, cx + outer, cy + dy + 1, color);
            }
        }
    }

    public static void line(GuiGraphics g, float x1, float y1, float x2, float y2, int color) {
        float dx = x2 - x1, dy = y2 - y1;
        int steps = (int) Math.max(Math.abs(dx), Math.abs(dy));
        if (steps <= 0) {
            g.fill((int) x1, (int) y1, (int) x1 + 1, (int) y1 + 1, color);
            return;
        }
        for (int i = 0; i <= steps; i++) {
            int px = (int) (x1 + dx * i / steps);
            int py = (int) (y1 + dy * i / steps);
            g.fill(px, py, px + 1, py + 1, color);
        }
    }

    // ------------------------------------------------------------------ tekst

    public static Font font() {
        return Minecraft.getInstance().font;
    }

    public static int width(String s) {
        return font().width(s);
    }

    public static void text(GuiGraphics g, String s, int x, int y, int color, boolean shadow) {
        if ((color >>> 24) < 4) return;
        g.drawString(font(), s, x, y, color, shadow);
    }

    public static void textCentered(GuiGraphics g, String s, int cx, int y, int color, boolean shadow) {
        text(g, s, cx - width(s) / 2, y, color, shadow);
    }

    public static void textRight(GuiGraphics g, String s, int rx, int y, int color, boolean shadow) {
        text(g, s, rx - width(s), y, color, shadow);
    }

    public static String ellipsize(String s, int maxWidth) {
        if (width(s) <= maxWidth) return s;
        String e = "...";
        int n = s.length();
        while (n > 0 && width(s.substring(0, n)) + width(e) > maxWidth) n--;
        return s.substring(0, Math.max(0, n)) + e;
    }

    public static void scissor(GuiGraphics g, int x, int y, int w, int h) {
        g.enableScissor(x, y, x + w, y + h);
    }

    public static void endScissor(GuiGraphics g) {
        g.disableScissor();
    }

    public static boolean inside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
