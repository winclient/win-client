package pl.win.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import pl.win.client.compat.Compat;
import pl.win.client.compat.InputScreen;
import pl.win.client.core.Anim;
import pl.win.client.core.I18n;
import pl.win.client.core.ModuleManager;
import pl.win.client.module.AuroraModule;
import pl.win.client.module.ClientModule;
import pl.win.client.module.KnivesModule;
import pl.win.client.module.TitleModule;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;

import java.util.Random;

/**
 * Ekran startowy WIN Client: postac Minecrafta z korona i nozem stoi na obracajacej sie planecie.
 * Multiplayer = postac skacze w dol, Singleplayer = wyjmuje perle z kieszeni i rzuca ja do przodu.
 */
public class WinTitleScreen extends InputScreen {
    private enum State { IDLE, JUMP, PEARL }

    private State state = State.IDLE;
    private final Anim.Timeline jump = new Anim.Timeline(1.35f);
    private final Anim.Timeline pearl = new Anim.Timeline(1.75f);
    private final Anim.Timeline land = new Anim.Timeline(0.7f);
    private final Anim.Timeline intro = new Anim.Timeline(0.9f);
    private boolean navigated;
    private float navTime;
    private Runnable pending;
    private final AuroraModule aurora = new AuroraModule();
    private final Random rnd = new Random(7);
    private final float[][] blobs = new float[70][5];
    private final float[][] stars = new float[110][3];
    private int bx, by, bw, bh;
    private final String[] ids = {"single", "multi", "options", "quit"};
    private final Anim.Smooth[] hover = new Anim.Smooth[4];

    public WinTitleScreen() {
        super("WIN Client");
        for (int i = 0; i < blobs.length; i++) {
            blobs[i][0] = rnd.nextFloat() * 6.2832f;       // kat
            blobs[i][1] = 0.15f + rnd.nextFloat() * 0.8f;   // promien wzgledny
            blobs[i][2] = 6 + rnd.nextFloat() * 20;         // rozmiar
            blobs[i][3] = rnd.nextInt(3);                  // odmiana koloru
            blobs[i][4] = rnd.nextFloat();
        }
        for (float[] s : stars) {
            s[0] = rnd.nextFloat();
            s[1] = rnd.nextFloat() * 0.72f;
            s[2] = rnd.nextFloat() * 6.28f;
        }
        for (int i = 0; i < hover.length; i++) hover[i] = new Anim.Smooth(0, 16);
        intro.start();
    }

    private TitleModule cfg() {
        return ModuleManager.title;
    }

    // ================================================================== rysowanie

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float partial) {
        float t = Anim.time();
        if (navigated && t - navTime > 0.4f) {
            // wrocilismy z innego ekranu - postac laduje ponownie
            navigated = false;
            state = State.IDLE;
            jump.reset();
            pearl.reset();
            land.start();
        }
        int W = width, H = height;

        // tlo
        Draw.gradV(g, 0, 0, W, H, 0xFF07040F, 0xFF1A0E33);
        Draw.disc(g, (int) (W * 0.78f), (int) (H * 0.24f), (int) (H * 0.30f), Draw.argb(14, 180, 90, 255));
        Draw.disc(g, (int) (W * 0.78f), (int) (H * 0.24f), (int) (H * 0.18f), Draw.argb(16, 180, 90, 255));
        if (cfg() == null || cfg().stars.value) {
            for (float[] s : stars) {
                float tw = 0.35f + 0.65f * (float) Math.abs(Math.sin(t * 1.4f + s[2]));
                int sx = (int) (s[0] * W), sy = (int) (s[1] * H);
                Draw.fill(g, sx, sy, sx + 1, sy + 1, Draw.argb((int) (230 * tw), 255, 255, 255));
            }
        }
        aurora.paint(g, 0, 0, W, (int) (H * 0.8f), -26, t * 2f, 75, 0.85f, t);

        // planeta i postac
        float R = Math.min(W, H) * 0.78f;
        float cx = W / 2f;
        float topY = H * 0.70f + (float) Math.sin(t * 0.6f) * 2f;
        float cy = topY + R;
        drawPlanet(g, W, H, cx, cy, R, topY, t);

        float u = Math.max(2f, Math.min(W / 120f, H / 75f));
        float feet = topY + u * 0.5f;
        drawCharacter(g, cx, feet, u, t);

        if (pearl.started() && pearl.progress() > 0.58f) drawPearlFlight(g, cx, feet, u);

        // wejscie (fade z czerni)
        float in = Anim.outCubic(intro.progress());
        if (in < 1f) Draw.fill(g, 0, 0, W, H, Draw.argb(1f - in, 0x000000));

        // logo
        drawLogo(g, W, H, t, in);

        // przyciski
        drawButtons(g, W, H, mx, my);

        if (Theme.christmas()) ModuleManager.christmas.onHud(g, partial);

        // przejscie do innego ekranu po animacji
        if (pending != null) {
            boolean done = (state == State.JUMP && jump.progress() >= 1f) || (state == State.PEARL && pearl.progress() >= 1f);
            if (done) {
                Runnable r = pending;
                pending = null;
                navigated = true;
                navTime = t;
                r.run();
            }
        }
        // pelnoekranowy blysk teleportu
        if (state == State.PEARL) {
            float p = pearl.progress();
            if (p > 0.78f) {
                float f = Anim.clamp01((p - 0.78f) / 0.22f);
                Draw.fill(g, 0, 0, W, H, Draw.argb((float) Math.sin(f * Math.PI) * 0.9f, 0xB06BFF));
            }
        }
    }

    private void drawPlanet(GuiGraphics g, int W, int H, float cx, float cy, float R, float topY, float t) {
        int style = cfg() != null ? cfg().planet.index : 0;
        float speed = cfg() != null ? cfg().planetSpeed.f() : 1f;
        int[][] pal = {
                {0xFF1C6B66, 0xFF0A2C3C, 0xFF7FFFE0, 0xFF2E9C8F, 0xFFE8FFFF},
                {0xFFB9BDCB, 0xFF4B4F66, 0xFF8A8EA3, 0xFF6C7087, 0xFFDDE0EA},
                {0xFFC25A30, 0xFF4B1E16, 0xFF8F3A1E, 0xFFE0824F, 0xFFFFC9A0},
                {0xFF160B30, 0xFF06030F, 0xFFB06BFF, 0xFF4DA3FF, 0xFFFF6FB5}};
        int[] c = pal[style];
        // poswiata atmosfery
        for (int k = 8; k >= 1; k--) {
            Draw.ring(g, (int) cx, (int) cy, (int) R + k * 3, 3, Draw.argb(7 + (9 - k) * 2, (c[2] >> 16) & 0xFF, (c[2] >> 8) & 0xFF, c[2] & 0xFF));
        }
        // dysk planety (wiersz po wierszu, widoczna tylko gorna czesc)
        int y0 = (int) topY - 2, y1 = H;
        for (int y = y0; y < y1; y++) {
            float dy = y + 0.5f - cy;
            float half = (float) Math.sqrt(Math.max(0, R * R - dy * dy));
            if (half <= 0) continue;
            float k = Anim.clamp01((y - topY) / Math.max(1, H - topY));
            Draw.fill(g, (int) (cx - half), y, (int) (cx + half), y + 1, Draw.lerp(c[0], c[1], k));
        }
        // powierzchnia obraca sie wokol srodka planety
        float rot = t * 0.07f * speed;
        g.enableScissor(0, (int) topY - 2, W, H);
        for (float[] b : blobs) {
            float a = b[0] + rot;
            float rr = b[1] * (R - b[2] * 1.5f);
            float bx0 = cx + (float) Math.cos(a) * rr;
            float by0 = cy + (float) Math.sin(a) * rr;
            if (by0 < topY - 30 || by0 > H + 30) continue;
            int sz = (int) b[2];
            switch (style) {
                case 1 -> { // krater
                    Draw.disc(g, (int) bx0, (int) by0, sz, Draw.alpha(c[3], 0.55f));
                    Draw.disc(g, (int) bx0 + 1, (int) by0 + 1, Math.max(1, sz - 2), Draw.alpha(c[1], 0.45f));
                }
                case 3 -> Draw.ring(g, (int) bx0, (int) by0, sz, 1, Draw.alpha(c[(int) b[3] % 3 + 2], 0.5f));
                default -> Draw.disc(g, (int) bx0, (int) by0, sz, Draw.alpha(c[2 + (int) b[3]], 0.30f + 0.2f * b[4]));
            }
        }
        if (style == 3) {
            for (int i = 0; i < 28; i++) {
                float a = i * 6.2832f / 28 + rot;
                Draw.line(g, cx, cy, cx + (float) Math.cos(a) * R, cy + (float) Math.sin(a) * R, Draw.argb(60, 176, 107, 255));
            }
            for (int k = 1; k <= 6; k++) Draw.ring(g, (int) cx, (int) cy, (int) (R * k / 6f), 1, Draw.argb(50, 77, 163, 255));
        }
        g.disableScissor();
        // jasna krawedz (rim light)
        Draw.ring(g, (int) cx, (int) cy, (int) R, 2, Draw.alpha(c[4], 0.75f));
        Draw.ring(g, (int) cx, (int) cy, (int) R - 2, 2, Draw.alpha(c[2], 0.35f));
    }

    // ------------------------------------------------------------------ postac

    private void part(GuiGraphics g, float x, float y, float w, float h, int top, int bottom, int rim) {
        int ix = Math.round(x), iy = Math.round(y), iw = Math.round(w), ih = Math.round(h);
        Draw.rrectGrad(g, ix, iy, iw, ih, 1, top, bottom);
        Draw.fill(g, ix, iy, ix + iw, iy + 1, rim);
        Draw.fill(g, ix, iy, ix + 1, iy + ih, Draw.alpha(rim, 0.5f));
    }

    private void drawCharacter(GuiGraphics g, float cx, float feet, float u, float t) {
        float rim = 0;
        int accent = Theme.accent();
        int rimC = Draw.withAlpha(Draw.lerp(accent, 0xFFFFFFFF, 0.35f), 200);

        float bob = (float) Math.sin(t * 2.2f) * 0.35f * u;
        float dy = 0, squat = 0, armL = (float) Math.sin(t * 1.6f) * 0.08f, armR = -armL;
        boolean knifeOut = cfg() == null || cfg().knife.value;
        float handX = 0, handY = 0;
        float armRAngle = armR;
        boolean pearlInHand = false;
        float introDrop = 0;

        if (land.started() && land.progress() < 1f) {
            float p = land.progress();
            introDrop = -(1f - Anim.outBounce(p)) * u * 40f;
        }
        if (state == State.JUMP) {
            float s = jump.seconds();
            if (s < 0.2f) {
                squat = (s / 0.2f) * 2.2f * u;
            } else {
                float ty = s - 0.2f;
                float v = -u * 75f, a = u * 300f;
                dy = v * ty + 0.5f * a * ty * ty;
                squat = Math.max(0, 2.2f * u * (1 - ty * 6));
            }
            armL = -2.6f;
            armRAngle = 2.6f;
        } else if (state == State.PEARL) {
            float s = pearl.seconds();
            if (s < 0.35f) armRAngle = Anim.lerp(armR, 0.85f, Anim.outCubic(s / 0.35f));
            else if (s < 0.6f) {
                armRAngle = Anim.lerp(0.85f, -2.7f, Anim.inOutCubic((s - 0.35f) / 0.25f));
                pearlInHand = true;
            } else if (s < 0.78f) {
                armRAngle = Anim.lerp(-2.7f, -1.2f, Anim.outCubic((s - 0.6f) / 0.18f));
            } else armRAngle = Anim.lerp(-1.2f, armR, Anim.outCubic(Math.min(1f, (s - 0.78f) / 0.3f)));
            if (s >= 0.35f && s < 0.6f) pearlInHand = true;
            knifeOut = false;
        }

        float y = feet + dy + bob + introDrop;
        float legH = 12 * u - squat;
        float bodyTop = y - legH - 12 * u;
        float headTop = bodyTop - 8 * u;

        // cien na planecie
        if (dy > -u * 10 && state != State.JUMP) {
            Draw.rrect(g, (int) (cx - 6 * u), (int) (feet + 0.2f * u), (int) (12 * u), Math.max(2, (int) (u * 0.9f)), 2, Draw.argb(70, 0, 0, 0));
        }

        int pants = 0xFF1B1830, pantsB = 0xFF0F0D1C;
        part(g, cx - 4 * u, y - legH, 4 * u, legH, pants, pantsB, rimC);
        part(g, cx, y - legH, 4 * u, legH, pants, pantsB, rimC);
        // buty
        part(g, cx - 4 * u, y - 2 * u, 4 * u, 2 * u, 0xFF24203A, 0xFF121022, rimC);
        part(g, cx, y - 2 * u, 4 * u, 2 * u, 0xFF24203A, 0xFF121022, rimC);
        // tulow (bluza)
        part(g, cx - 4 * u, bodyTop, 8 * u, 12 * u, 0xFF2F2650, 0xFF18132E, rimC);
        Draw.fill(g, Math.round(cx - 0.5f * u), Math.round(bodyTop + 1 * u), Math.round(cx + 0.5f * u), Math.round(bodyTop + 10 * u), Draw.argb(40, 255, 255, 255));
        // lewa reka (z perspektywy widza po lewej)
        drawArm(g, cx - 4 * u, bodyTop + 0.5f * u, u, armL, false, rimC);
        // prawa reka
        float[] hand = drawArm(g, cx + 4 * u, bodyTop + 0.5f * u, u, armRAngle, true, rimC);
        handX = hand[0];
        handY = hand[1];
        // glowa (widok od tylu: kaptur / wlosy)
        part(g, cx - 4 * u, headTop, 8 * u, 8 * u, 0xFF231C3D, 0xFF120E22, rimC);
        Draw.fill(g, Math.round(cx - 4 * u), Math.round(headTop), Math.round(cx + 4 * u), Math.round(headTop + 1.2f * u), Draw.argb(50, 255, 255, 255));
        // korona
        if (cfg() == null || cfg().crown.value) drawCrown(g, cx, headTop, u, t);

        if (pearlInHand) {
            float pr = 1.1f * u;
            Draw.disc(g, (int) handX, (int) handY, (int) (pr * 2.2f), Draw.argb(40, 60, 255, 200));
            Draw.disc(g, (int) handX, (int) handY, (int) pr, 0xFF1FB89A);
            Draw.disc(g, (int) (handX - pr * 0.3f), (int) (handY - pr * 0.3f), Math.max(1, (int) (pr * 0.4f)), 0xFFB5FFEA);
        }
        if (knifeOut) {
            int style = cfg() != null ? cfg().knifeStyle.index : 0;
            float rot = -0.75f + 0.12f * (float) Math.sin(t * 1.8f);
            float open = style == 1 ? 0.55f + 0.08f * (float) Math.sin(t * 1.8f) : 0f;
            if (jump.running()) rot += jump.progress() * 6f;
            KnivesModule.drawKnife(g, style, ModuleManager.knives != null ? ModuleManager.knives.material.index : 0,
                    ModuleManager.knives != null ? ModuleManager.knives.color.argb : accent, handX + u * 3.0f, handY - u * 3.0f, rot, u * 0.2f, open);
        }
    }

    /** Rysuje reke obracana wokol barku; zwraca pozycje dloni. */
    private float[] drawArm(GuiGraphics g, float sx, float sy, float u, float angle, boolean right, int rim) {
        float ax = right ? sx : sx - 4 * u;
        Compat.push(g, right ? sx : sx, sy, 1f);
        Compat.rotate(g, angle);
        float ox = right ? 0 : -4 * u;
        part(g, ox, 0, 4 * u, 12 * u, 0xFF2F2650, 0xFF18132E, rim);
        part(g, ox, 10 * u, 4 * u, 2 * u, 0xFFE0B48C, 0xFFB98A5E, Draw.alpha(rim, 0.6f));
        Compat.pop(g);
        // pozycja dloni po obrocie wokol (sx, sy); srodek dloni: (ox + 2u, 11u)
        float lx = ox + 2 * u, ly = 11 * u;
        float cs = (float) Math.cos(angle), sn = (float) Math.sin(angle);
        return new float[]{sx + lx * cs - ly * sn, sy + lx * sn + ly * cs};
    }

    private void drawCrown(GuiGraphics g, float cx, float headTop, float u, float t) {
        int gold = 0xFFFFD24D, goldD = 0xFFC9962B;
        float w = 7 * u;
        float x = cx - w / 2;
        float y = headTop - 2.2f * u;
        part(g, x, y + 1.2f * u, w, 1.4f * u, gold, goldD, 0xFFFFF3B0);
        for (int i = 0; i < 4; i++) {
            float px = x + i * (w - 1.6f * u) / 3f;
            part(g, px, y - 0.3f * u, 1.6f * u, 1.7f * u, gold, goldD, 0xFFFFF3B0);
        }
        int gem = Theme.accent();
        Draw.disc(g, Math.round(cx), Math.round(y + 1.9f * u), Math.max(1, (int) (0.55f * u)), Draw.lerp(gem, 0xFFFFFFFF, 0.3f + 0.3f * (float) Math.sin(t * 3)));
        // poswiata korony
        Draw.disc(g, Math.round(cx), Math.round(y + 1f * u), (int) (u * 5), Draw.argb(16, 255, 210, 77));
    }

    private void drawPearlFlight(GuiGraphics g, float cx, float feet, float u) {
        float s = pearl.seconds();
        float f = Anim.clamp01((s - 1.0f) / 0.75f);
        float p = Anim.inCubic(f);
        // start: reka wzniesiona nad glowa, cel: horyzont przed postacia (w glab sceny)
        float x0 = cx + 4 * u + (float) Math.cos(-1.2f) * 0, y0 = feet - 30 * u;
        float x1 = cx + height * 0.05f, y1 = feet - height * 0.38f;
        float x = Anim.lerp(x0, x1, p), y = Anim.lerp(y0, y1, p) - (float) Math.sin(f * Math.PI) * u * 8;
        float r = Anim.lerp(1.1f * u, 0.25f * u, p);
        for (int i = 8; i >= 1; i--) {
            float q = Math.max(0, p - i * 0.05f);
            float tx = Anim.lerp(x0, x1, q), ty = Anim.lerp(y0, y1, q) - (float) Math.sin(Math.max(0, f - i * 0.05f) * Math.PI) * u * 8;
            Draw.disc(g, (int) tx, (int) ty, Math.max(1, (int) (r * (1 - i / 10f))), Draw.argb((int) (120 * (1 - i / 9f)), 60, 255, 200));
        }
        Draw.disc(g, (int) x, (int) y, Math.max(2, (int) (r * 2.2f)), Draw.argb(40, 60, 255, 200));
        Draw.disc(g, (int) x, (int) y, Math.max(1, (int) r), 0xFF1FB89A);
        if (f >= 1f) {
            float k = Anim.clamp01((s - 1.75f + 0.25f) / 0.25f);
            Draw.ring(g, (int) x1, (int) y1, (int) (4 + k * 60), 2, Draw.argb((int) (200 * (1 - k)), 176, 107, 255));
        }
    }

    private void drawLogo(GuiGraphics g, int W, int H, float t, float in) {
        float s = Math.max(2f, Math.min(W / 150f, 4.2f));
        String txt = "WIN";
        int w = Draw.width(txt);
        float y = H * 0.1f + (1 - in) * -20;
        Compat.push(g, W / 2f, y, s);
        for (int i = 3; i >= 1; i--) Draw.textCentered(g, txt, 0, i, Draw.alpha(Theme.accent(), 0.12f * (4 - i)), false);
        Draw.textCentered(g, txt, 0, 0, 0xFFFFFFFF, true);
        Compat.pop(g);
        Compat.push(g, W / 2f, y + s * 10, 1f);
        Draw.textCentered(g, "C L I E N T", 0, 0, Draw.lerp(Theme.accent(), Theme.accent2(), 0.5f + 0.5f * (float) Math.sin(t)), true);
        Compat.pop(g);
        Draw.textCentered(g, "Minecraft " + Compat.VERSION_LABEL, W / 2, (int) (y + s * 10 + 12), Theme.DIM, false);
    }

    private void drawButtons(GuiGraphics g, int W, int H, int mx, int my) {
        int n = ids.length;
        int bwid = Math.max(70, Math.min(104, (W - 40) / n - 6)), bhei = 20, gap = 6;
        int total = n * bwid + (n - 1) * gap;
        int x0 = W / 2 - total / 2, y = H - bhei - 12;
        this.bx = x0;
        this.by = y;
        this.bw = bwid;
        this.bh = bhei;
        boolean locked = state != State.IDLE;
        for (int i = 0; i < n; i++) {
            int x = x0 + i * (bwid + gap);
            boolean hov = !locked && Draw.inside(mx, my, x, y, bwid, bhei);
            hover[i].set(hov ? 1 : 0);
            float p = hover[i].get();
            Draw.panel(g, x, y - (int) (2 * p), bwid, bhei, Math.min(bhei / 2, Theme.radius() + 3), 1f);
            if (p > 0.01f) Draw.rrect(g, x, y - (int) (2 * p), bwid, bhei, Math.min(bhei / 2, Theme.radius() + 3), Draw.withAlpha(Theme.accent(), (int) (90 * p)));
            Draw.textCentered(g, I18n.tr("title." + ids[i]), x + bwid / 2, y - (int) (2 * p) + 6, Draw.lerp(Theme.DIM, 0xFFFFFFFF, 0.4f + 0.6f * p), false);
        }
        // male przyciski w rogu: menu i AI
        String m = I18n.tr("title.menu");
        int mw = Draw.width(m) + 16;
        boolean mh = Draw.inside(mx, my, W - mw - 10, 10, mw, 16);
        Draw.panel(g, W - mw - 10, 10, mw, 16, 8, mh ? 1f : 0.9f);
        Draw.textCentered(g, m, W - mw / 2 - 10, 14, Theme.TEXT, false);
        boolean ah = Draw.inside(mx, my, W - mw - 10 - 34, 10, 28, 16);
        Draw.rrectGrad(g, W - mw - 10 - 34, 10, 28, 16, 8, Draw.withAlpha(Theme.accent(), ah ? 255 : 190), Draw.withAlpha(Theme.accent2(), ah ? 255 : 190));
        Draw.textCentered(g, "AI", W - mw - 10 - 20, 14, 0xFFFFFFFF, false);
    }

    // ================================================================== wejscie

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (button != 0) return false;
        int W = width;
        String m = I18n.tr("title.menu");
        int mw = Draw.width(m) + 16;
        if (Draw.inside(mx, my, W - mw - 10, 10, mw, 16)) {
            ClientModule.click(1.3f);
            mc.setScreen(new ClickGui(this));
            return true;
        }
        if (Draw.inside(mx, my, W - mw - 10 - 34, 10, 28, 16)) {
            ClientModule.click(1.3f);
            mc.setScreen(new AiScreen(this));
            return true;
        }
        if (state != State.IDLE) return true;
        for (int i = 0; i < ids.length; i++) {
            int x = bx + i * (bw + 6);
            if (!Draw.inside(mx, my, x, by, bw, bh)) continue;
            ClientModule.click(1.4f);
            switch (ids[i]) {
                case "single" -> {
                    state = State.PEARL;
                    pearl.start();
                    Compat.playUi("entity.ender_pearl.throw", 1.0f, 0.6f);
                    pending = () -> mc.setScreen(new SelectWorldScreen(this));
                }
                case "multi" -> {
                    state = State.JUMP;
                    jump.start();
                    Compat.playUi("entity.player.attack.knockback", 1.3f, 0.5f);
                    pending = () -> mc.setScreen(new JoinMultiplayerScreen(this));
                }
                case "options" -> mc.setScreen(new OptionsScreen(this, mc.options));
                default -> mc.stop();
            }
            return true;
        }
        return false;
    }

    @Override
    protected boolean onKey(int key, int scancode, int modifiers) {
        if (key == ModuleManager.client.menuKeyCode()) {
            mc.setScreen(new ClickGui(this));
            return true;
        }
        // Esc nie zamyka ekranu glownego
        return key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }
}
