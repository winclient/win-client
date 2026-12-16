package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import pl.win.client.compat.Compat;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;
import java.util.Random;

public class AuroraModule extends Module {
    final Setting.Mode palette = add(new Setting.Mode("palette", 0, "green", "purple", "blue", "rainbow"));
    final Setting.Num intensity = add(new Setting.Num("intensity", 0.7, 0.1, 1.0, 0.05));
    final Setting.Num speed = add(new Setting.Num("speed", 1.0, 0.2, 3.0, 0.1));
    final Setting.Num bands = add(new Setting.Num("bands", 3, 1, 5, 1));
    final Setting.Bool nightOnly = add(new Setting.Bool("night_only", false));
    final Setting.Bool stars = add(new Setting.Bool("stars", true));

    public AuroraModule() {
        super("aurora", Category.AMBIENCE);
    }

    private int color(int band, float ax, float t, float a) {
        if (Theme.christmas()) {
            return Draw.lerp(0xFFE5484D, 0xFF3FB950, 0.5f + 0.5f * (float) Math.sin(ax * 0.03f + band + t * 0.2f)) & 0xFFFFFF | ((int) (a * 255) << 24);
        }
        float h;
        switch (palette.index) {
            case 1 -> h = 0.74f + 0.06f * (float) Math.sin(ax * 0.02f + band);
            case 2 -> h = 0.55f + 0.06f * (float) Math.sin(ax * 0.02f + band);
            case 3 -> h = (ax * 0.002f + band * 0.18f + t * 0.03f);
            default -> h = 0.36f + 0.09f * (float) Math.sin(ax * 0.015f + band * 1.3f);
        }
        return Draw.hsv(h, 0.75f, 1f, a);
    }

    /** Rysuje zorze w prostokacie (caly ekran albo okno podgladu). */
    public void paint(GuiGraphics g, int rx, int ry, int rw, int rh, float pitch, float yaw, float fov, float amount, float t) {
        float vt = (float) Math.tan(Math.toRadians(fov) / 2.0);
        float ht = vt * rw / (float) rh;
        float horizon = ry + rh / 2f - (float) Math.tan(Math.toRadians(pitch)) / vt * rh / 2f;
        if (horizon <= ry + 2) return;
        g.enableScissor(rx, ry, rx + rw, (int) Math.min(ry + rh, horizon));
        int step = 3;
        int nb = bands.i();
        for (int band = 0; band < nb; band++) {
            for (int px = 0; px < rw; px += step) {
                float ax = yaw + (float) Math.toDegrees(Math.atan((px - rw / 2f) / (rw / 2f) * ht));
                float flick = 0.55f + 0.45f * (float) Math.sin(ax * 0.9f + t * 2.3f + band);
                float eb = 14 + band * 9 + 6 * (float) Math.sin(ax * 0.055f + t * 0.35f + band * 2.1f);
                float eh = 16 + 8 * (float) Math.sin(ax * 0.12f - t * 0.27f + band);
                float yb = ry + rh / 2f - (float) Math.tan(Math.toRadians(Math.min(84, Math.max(-80, eb + pitch)))) / vt * rh / 2f;
                float yt = ry + rh / 2f - (float) Math.tan(Math.toRadians(Math.min(84, Math.max(-80, eb + eh + pitch)))) / vt * rh / 2f;
                if (yb < ry || yt > horizon) continue;
                float a = amount * flick * (0.5f + 0.5f * (float) Math.sin(ax * 0.03f + t * 0.15f + band));
                int top = color(band, ax, t, 0f);
                int bot = color(band, ax, t, Math.max(0f, Math.min(0.55f, a * 0.55f)));
                Draw.gradV(g, rx + px, (int) yt, rx + Math.min(rw, px + step), (int) yb, top, bot);
                Draw.gradV(g, rx + px, (int) yb, rx + Math.min(rw, px + step), (int) yb + 4, bot, Draw.withAlpha(bot, 0));
            }
        }
        if (stars.value) {
            Random r = new Random(1337);
            for (int i = 0; i < 70; i++) {
                float sx = r.nextFloat() * rw, el = 8 + r.nextFloat() * 70, az = r.nextFloat() * 360f;
                float sy = ry + rh / 2f - (float) Math.tan(Math.toRadians(Math.min(84, el + pitch))) / vt * rh / 2f;
                float tw = 0.4f + 0.6f * (float) Math.sin(t * 2 + i);
                if (az < 0) continue;
                Draw.fill(g, (int) (rx + sx), (int) sy, (int) (rx + sx) + 1, (int) sy + 1, Draw.argb((int) (170 * tw * amount), 255, 255, 255));
            }
        }
        g.disableScissor();
    }

    private float night() {
        if (!nightOnly.value || mc.level == null) return 1f;
        long d = mc.level.getDayTime() % 24000L;
        if (d >= 13000 && d <= 23000) {
            float edge = Math.min(d - 13000, 23000 - d) / 1500f;
            return Anim.clamp01(edge);
        }
        return 0f;
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (mc.player == null) return;
        float n = night();
        if (n <= 0.01f) return;
        paint(g, 0, 0, g.guiWidth(), g.guiHeight(), mc.player.getXRot(), mc.player.getYRot(),
                mc.options.fov().get(), intensity.f() * n, Anim.time() * speed.f());
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF050818, 0xFF101830);
        paint(g, px, py, w, h, -28, t * 4f, 70, Math.max(0.55f, intensity.f()), t * speed.f());
        Draw.gradV(g, px, py + h - 18, px + w, py + h, 0x00000000, 0xFF0A0A12);
    }
}
