package pl.win.client.module;

import net.minecraft.client.Camera;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;

import java.util.Random;

/**
 * Wlasne niebo rysowane od zera (bez tekstur gry): gradient, gwiazdy, ksiezyc, chmury, spadajace gwiazdy.
 * Rysuje sie tylko tam, gdzie promien z kamery wylatuje w niebo (maska z raycastow), wiec nie zaslania terenu.
 */
public class SkyModule extends Module {
    final Setting.Mode palette = add(new Setting.Mode("palette", 0, "midnight", "sunset", "galaxy", "ice"));
    final Setting.Mode time = add(new Setting.Mode("sky_time", 0, "auto", "night", "sunset"));
    final Setting.Num strength = add(new Setting.Num("intensity", 0.65, 0.1, 1.0, 0.05));
    final Setting.Bool stars = add(new Setting.Bool("stars", true));
    final Setting.Bool moon = add(new Setting.Bool("moon", true));
    final Setting.Bool clouds = add(new Setting.Bool("clouds", true));
    final Setting.Bool shooting = add(new Setting.Bool("shooting_stars", true));

    private static final int GW = 48, GH = 27;
    private final boolean[] sky = new boolean[GW * GH];
    private final float[] alpha = new float[GW * GH];
    private int tickN;
    private final float[][] starDir = new float[260][4];
    private float shootT = -1, shootX, shootY, shootNext = 4;

    public SkyModule() {
        super("sky", Category.AMBIENCE);
        Random r = new Random(4242);
        for (float[] s : starDir) {
            double az = r.nextDouble() * Math.PI * 2, el = Math.asin(r.nextDouble() * 2 - 1);
            s[0] = (float) (Math.cos(el) * Math.cos(az));
            s[1] = (float) Math.sin(el);
            s[2] = (float) (Math.cos(el) * Math.sin(az));
            s[3] = 0.4f + r.nextFloat() * 0.6f;
        }
    }

    // ---------------------------------------------------------------- kamera -> ekran
    private float fx, fy, fz, rx, rz, ux, uy, uz, vt, ht;

    private void setupCamera(float yaw, float pitch, float fov, float aspect) {
        double y = Math.toRadians(yaw), p = Math.toRadians(pitch);
        fx = (float) (-Math.sin(y) * Math.cos(p));
        fy = (float) -Math.sin(p);
        fz = (float) (Math.cos(y) * Math.cos(p));
        rx = (float) -Math.cos(y);
        rz = (float) -Math.sin(y);
        // u = r x f  (r ma y = 0)
        ux = -0f * fz - 0f * fy;           // 0 * ... = 0
        uy = rz * fx - rx * fz;
        uz = rx * fy - 0f * fx;
        ux = 0f * fz - rz * fy;
        vt = (float) Math.tan(Math.toRadians(fov) / 2.0);
        ht = vt * aspect;
    }

    /** Rzutuje kierunek swiata na ekran; zwraca false, gdy za kamera. */
    private boolean project(float dx, float dy, float dz, int W, int H, float[] out) {
        float df = dx * fx + dy * fy + dz * fz;
        if (df < 0.05f) return false;
        float dr = dx * rx + dz * rz;
        float du = dx * ux + dy * uy + dz * uz;
        out[0] = W / 2f + dr / df / ht * W / 2f;
        out[1] = H / 2f - du / df / vt * H / 2f;
        return true;
    }

    private void direction(float sx, float sy, float[] d) {
        // odwrotnie: punkt na ekranie (ndc) -> kierunek swiata
        float a = sx * ht, b = sy * vt;
        d[0] = fx + a * rx + b * ux;
        d[1] = fy + b * uy;
        d[2] = fz + a * rz + b * uz;
        float l = (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
        d[0] /= l; d[1] /= l; d[2] /= l;
    }

    // ---------------------------------------------------------------- maska nieba
    @Override
    public void onTick() {
        if (mc.level == null || mc.player == null) return;
        tickN++;
        Camera cam = mc.gameRenderer.getMainCamera();
        float W = mc.getWindow().getGuiScaledWidth(), H = mc.getWindow().getGuiScaledHeight();
        setupCamera(cam.getYRot(), cam.getXRot(), mc.options.fov().get(), W / H);
        Vec3 eye = cam.getPosition();
        float[] d = new float[3];
        int slice = tickN % 4;
        for (int gy = slice; gy < GH; gy += 4) {
            for (int gx = 0; gx < GW; gx++) {
                direction(((gx + .5f) / GW) * 2 - 1, 1 - ((gy + .5f) / GH) * 2, d);
                boolean s;
                if (d[1] < -0.05f) s = false;
                else {
                    Vec3 to = eye.add(d[0] * 150.0, d[1] * 150.0, d[2] * 150.0);
                    s = mc.level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player)).getType() == HitResult.Type.MISS;
                }
                sky[gy * GW + gx] = s;
            }
        }
    }

    // ---------------------------------------------------------------- paleta / pora dnia
    private float sunAngle() {
        if (time.index == 1) return (float) (Math.PI * 1.5);          // polnoc
        if (time.index == 2) return (float) (Math.PI * 0.97);         // zachod
        long t = mc.level != null ? mc.level.getDayTime() % 24000L : 18000L;
        return (float) (t / 24000.0 * Math.PI * 2);
    }

    private int[] colors(float dayF) {
        // [zenit noc, horyzont noc, zenit dzien, horyzont dzien]
        int[][] P = {
                {0xFF050A1E, 0xFF2A2060, 0xFF2F6FD8, 0xFFA8D4FF},
                {0xFF1A0F3C, 0xFFFF7A59, 0xFF5A4FCF, 0xFFFFB07A},
                {0xFF0B0420, 0xFFB5179E, 0xFF5B2CC9, 0xFFFF7AD9},
                {0xFF03121F, 0xFF1AA6C9, 0xFF2B8FD6, 0xFFCFF6FF}};
        int[] p = P[palette.index];
        if (Theme.christmas()) p = new int[]{0xFF08122A, 0xFF8B1E2D, 0xFF3A6EA5, 0xFFEAF4FF};
        return new int[]{Draw.lerp(p[0], p[2], dayF), Draw.lerp(p[1], p[3], dayF)};
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (mc.level == null || mc.player == null || mc.level.dimension() != Level.OVERWORLD) return;
        int W = g.guiWidth(), H = g.guiHeight();
        Camera cam = mc.gameRenderer.getMainCamera();
        setupCamera(cam.getYRot(), cam.getXRot(), mc.options.fov().get(), W / (float) H);
        float ang = sunAngle();
        float sunY = (float) Math.sin(ang);
        float dayF = Anim.clamp01((sunY + 0.1f) / 0.5f);
        if (time.index == 2) dayF = 0.45f;
        float a0 = strength.f();
        int[] c = colors(dayF);
        float cw = W / (float) GW, ch = H / (float) GH;
        // gradient w komorkach nieba
        float[] d = new float[3];
        for (int gy = 0; gy < GH; gy++) {
            for (int gx = 0; gx < GW; gx++) {
                int i = gy * GW + gx;
                alpha[i] += ((sky[i] ? 1f : 0f) - alpha[i]) * 0.25f;
                if (alpha[i] < 0.02f) continue;
                direction(((gx + .5f) / GW) * 2 - 1, 1 - ((gy + .5f) / GH) * 2, d);
                float el = Anim.clamp01(d[1] * 1.4f);
                int col = Draw.lerp(c[1], c[0], (float) Math.pow(el, 0.7));
                int x1 = (int) (gx * cw), y1 = (int) (gy * ch), x2 = (int) Math.ceil((gx + 1) * cw), y2 = (int) Math.ceil((gy + 1) * ch);
                Draw.fill(g, x1, y1, x2, y2, Draw.alpha(col | 0xFF000000, a0 * alpha[i] * 0.85f));
            }
        }
        float t = Anim.time();
        float nightF = 1f - dayF;
        float[] sp = new float[2];
        if (stars.value && nightF > 0.05f) {
            float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
            for (int i = 0; i < starDir.length; i++) {
                float[] s = starDir[i];
                float x = s[0] * ca - s[1] * sa, y = s[0] * sa + s[1] * ca, z = s[2];
                if (y < 0.02f || !project(x, y, z, W, H, sp) || !isSky(sp[0], sp[1], W, H)) continue;
                float tw = 0.55f + 0.45f * (float) Math.sin(t * (1.5f + s[3] * 2) + i);
                int a = (int) (255 * s[3] * tw * nightF);
                int px = (int) sp[0], py = (int) sp[1];
                int col = (i % 7 == 0) ? Draw.argb(a, 190, 210, 255) : (i % 11 == 0 ? Draw.argb(a, 255, 220, 190) : Draw.argb(a, 255, 255, 255));
                Draw.fill(g, px, py, px + 1, py + 1, col);
                if (s[3] > 0.9f) {
                    Draw.fill(g, px - 1, py, px + 2, py + 1, Draw.withAlpha(col, a / 3));
                    Draw.fill(g, px, py - 1, px + 1, py + 2, Draw.withAlpha(col, a / 3));
                }
            }
        }
        if (moon.value) {
            float mx = -(float) Math.cos(ang), my = -(float) Math.sin(ang);
            if (my > 0.03f && project(mx, my, 0f, W, H, sp) && isSky(sp[0], sp[1], W, H)) {
                int r = Math.max(8, H / 22);
                float al = Anim.clamp01(my * 4);
                int cx = (int) sp[0], cy = (int) sp[1];
                for (int k = 5; k >= 1; k--) Draw.disc(g, cx, cy, r + k * 5, Draw.argb((int) (14 * al), 190, 200, 255));
                Draw.disc(g, cx, cy, r, Draw.argb((int) (255 * al), 238, 240, 252));
                Draw.disc(g, cx - r / 3, cy - r / 4, r / 4, Draw.argb((int) (70 * al), 150, 155, 180));
                Draw.disc(g, cx + r / 3, cy + r / 3, r / 5, Draw.argb((int) (60 * al), 150, 155, 180));
                Draw.disc(g, cx + r / 4, cy - r / 2, r / 6, Draw.argb((int) (55 * al), 150, 155, 180));
            }
        }
        if (clouds.value) {
            Random r = new Random(99);
            for (int i = 0; i < 9; i++) {
                float az = (float) (r.nextDouble() * Math.PI * 2) + t * 0.004f * (1 + i % 3);
                float el = (float) Math.toRadians(14 + r.nextDouble() * 38);
                float dx = (float) (Math.cos(el) * Math.sin(az)), dz = (float) (Math.cos(el) * Math.cos(az)), dy = (float) Math.sin(el);
                if (!project(dx, dy, dz, W, H, sp) || !isSky(sp[0], sp[1], W, H)) continue;
                int base = Draw.lerp(0xFF8A94C8, 0xFFFFFFFF, dayF);
                float s = H / 14f * (0.8f + r.nextFloat() * 0.8f);
                for (int k = 0; k < 5; k++) {
                    float ox = (k - 2) * s * 0.55f, oy = (k % 2 == 0 ? 0 : -s * 0.18f);
                    int w = (int) (s * (1.1f - Math.abs(k - 2) * 0.18f)), hh = (int) (s * 0.42f);
                    Draw.rrect(g, (int) (sp[0] + ox - w / 2f), (int) (sp[1] + oy - hh / 2f), w, hh, hh / 2, Draw.alpha(base | 0xFF000000, 0.22f * a0));
                }
            }
        }
        if (shooting.value && nightF > 0.5f) {
            if (shootT < 0 && t > shootNext) {
                shootT = 0;
                shootX = 0.15f + (float) Math.random() * 0.7f;
                shootY = 0.05f + (float) Math.random() * 0.3f;
                shootNext = t + 5 + (float) Math.random() * 9;
            }
            if (shootT >= 0) {
                shootT += 0.025f;
                if (shootT > 1f) shootT = -1;
                else if (isSky(shootX * W, shootY * H, W, H)) {
                    float px = shootX * W + shootT * W * 0.22f, py = shootY * H + shootT * H * 0.12f;
                    for (int k = 0; k < 14; k++) {
                        float f = k / 14f;
                        Draw.fill(g, (int) (px - f * W * 0.07f), (int) (py - f * H * 0.038f), (int) (px - f * W * 0.07f) + 2, (int) (py - f * H * 0.038f) + 1,
                                Draw.argb((int) (230 * (1 - f) * (1 - shootT)), 255, 255, 255));
                    }
                }
            }
        }
    }

    private boolean isSky(float x, float y, int W, int H) {
        int gx = (int) (x / W * GW), gy = (int) (y / H * GH);
        if (gx < 0 || gy < 0 || gx >= GW || gy >= GH) return false;
        return alpha[gy * GW + gx] > 0.5f;
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        int[] c = colors(0f);
        Draw.gradV(g, px, py, px + w, py + h, c[0], c[1]);
        Random r = new Random(7);
        for (int i = 0; i < 60; i++) {
            float tw = 0.4f + 0.6f * (float) Math.sin(t * 2 + i);
            Draw.fill(g, px + r.nextInt(w), py + r.nextInt(h * 3 / 4), px + 1 + 0, py + 1, 0);
        }
        r = new Random(7);
        for (int i = 0; i < 60; i++) {
            int x = px + r.nextInt(w), y = py + r.nextInt(h * 3 / 4);
            float tw = 0.4f + 0.6f * (float) Math.sin(t * 2 + i);
            Draw.fill(g, x, y, x + 1, y + 1, Draw.argb((int) (255 * tw), 255, 255, 255));
        }
        if (moon.value) {
            int cx = px + w * 3 / 4, cy = py + h / 3;
            for (int k = 4; k >= 1; k--) Draw.disc(g, cx, cy, 8 + k * 4, Draw.argb(16, 190, 200, 255));
            Draw.disc(g, cx, cy, 8, 0xFFEEF0FC);
        }
        if (clouds.value) {
            float ox = (t * 6) % (w + 40) - 20;
            Draw.rrect(g, (int) (px + ox), py + h / 2, 34, 9, 4, Draw.argb(60, 255, 255, 255));
            Draw.rrect(g, (int) (px + ox) + 8, py + h / 2 - 4, 22, 9, 4, Draw.argb(60, 255, 255, 255));
        }
        Draw.gradV(g, px, py + h - 16, px + w, py + h, 0x00000000, 0xFF0A0A12);
    }
}
