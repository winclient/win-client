package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import pl.win.client.core.Category;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;

import java.util.Random;

/** Tryb "shaderow": gotowe wyglady (korekcja kolorow, winieta, ziarno, poswiata) nakladane na obraz gry. */
public class ShadersModule extends Module {
    // gora, dol (ARGB, alfa = sila bazowa), winieta
    private static final int[][] P = {
            {0x3A2FA3B8, 0x30FF9A4D, 0x40}, // cinematic: teal/orange
            {0x3C7A3CFF, 0x3CFF3CC8, 0x55}, // neon
            {0x28FFC878, 0x30FF8A3C, 0x30}, // warm
            {0x50808080, 0x50808080, 0x50}, // noir (odsycenie)
            {0x30FFB4E6, 0x28B4D2FF, 0x28}, // dream
            {0x18FFFFFF, 0x10FFE0B0, 0x20}, // vivid
    };
    final Setting.Mode preset = add(new Setting.Mode("preset", 0, "cinematic", "neon", "warm", "noir", "dream", "vivid"));
    final Setting.Num intensity = add(new Setting.Num("intensity", 0.8, 0.1, 1.5, 0.05));
    final Setting.Bool vignette = add(new Setting.Bool("vignette", true));
    final Setting.Bool grain = add(new Setting.Bool("grain", false));
    final Setting.Bool glow = add(new Setting.Bool("glow", true));
    private final Random rnd = new Random();

    public ShadersModule() {
        super("shaders", Category.CAMERA);
    }

    private static int scaleA(int argb, float k) {
        int a = (int) Math.min(255, ((argb >>> 24) & 0xFF) * k);
        return (a << 24) | (argb & 0xFFFFFF);
    }

    private void paint(GuiGraphics g, int x, int y, int W, int H, float k, boolean full) {
        int[] p = P[preset.index];
        Draw.gradV(g, x, y, x + W, y + H, scaleA(p[0], k), scaleA(p[1], k));
        if (glow.value) {
            Draw.gradV(g, x, y, x + W, y + H / 3, Draw.argb((int) (34 * k), 255, 244, 220), 0x00FFFFFF);
        }
        if (vignette.value) {
            int n = 14;
            for (int i = 0; i < n; i++) {
                float f = 1f - i / (float) n;
                int a = (int) (p[2] * k * f * f);
                int tx = (int) (W * 0.22f / n), ty = (int) (H * 0.22f / n);
                tx = Math.max(1, tx);
                ty = Math.max(1, ty);
                int col = Draw.argb(a, 0, 0, 0);
                Draw.fill(g, x, y + i * ty, x + W, y + (i + 1) * ty, col);
                Draw.fill(g, x, y + H - (i + 1) * ty, x + W, y + H - i * ty, col);
                Draw.fill(g, x + i * tx, y + (i + 1) * ty, x + (i + 1) * tx, y + H - (i + 1) * ty, col);
                Draw.fill(g, x + W - (i + 1) * tx, y + (i + 1) * ty, x + W - i * tx, y + H - (i + 1) * ty, col);
            }
        }
        if (grain.value) {
            int dots = full ? 140 : 40;
            for (int i = 0; i < dots; i++) {
                int dx = x + rnd.nextInt(W), dy = y + rnd.nextInt(H);
                int v = rnd.nextBoolean() ? 255 : 0;
                Draw.fill(g, dx, dy, dx + 1, dy + 1, Draw.argb(22, v, v, v));
            }
        }
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        paint(g, 0, 0, g.guiWidth(), g.guiHeight(), intensity.f(), true);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF4A86C8, 0xFF2E5A2A);
        Draw.rrect(g, px + w / 4, py + h / 2, w / 2, h / 4, 3, 0xFF7A5A3A);
        Draw.disc(g, px + w - 24, py + 20, 8, 0xFFFFE680);
        paint(g, px, py, w, h, intensity.f(), false);
    }
}
