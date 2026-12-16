package pl.win.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;
import pl.win.client.compat.Compat;
import pl.win.client.compat.InputScreen;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.Config;
import pl.win.client.core.I18n;
import pl.win.client.core.Module;
import pl.win.client.core.ModuleManager;
import pl.win.client.core.Setting;
import pl.win.client.module.ClientModule;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Glowne menu WIN Client: zakladki, lista modulow, animowany podglad efektu i ustawienia.
 * Wszystkie krawedzie sa zaokraglone, a wyglad zalezy od trybu Glass / Normal / Christmas.
 */
public class ClickGui extends InputScreen {
    private record Hit(int x, int y, int w, int h, String kind, Object a, int b) {
        boolean in(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static final int[] SWATCHES = {0xFFB06BFF, 0xFF4DA3FF, 0xFF3FE0E0, 0xFF3FD97F, 0xFFFFD24D, 0xFFFF9A3C, 0xFFFF4D5E, 0xFFFF6FB5, 0xFFF2F2F7};

    private Category cat = Category.AMBIENCE;
    private Module sel;
    private String search = "";
    private Setting.Key listenKey;
    private Object focus;               // "search" albo Setting.Text
    private double scrollL, scrollR, maxL, maxR;
    private Setting.Num dragNum;
    private int dragX, dragW;
    private Setting.Color dragHue;
    private final List<Hit> hits = new ArrayList<>();
    private final Anim.Timeline open = new Anim.Timeline(0.35f);
    private final Map<Object, Anim.Smooth> anims = new IdentityHashMap<>();
    private int px, py, pw, ph;
    private int leftX, leftW, rightX, rightW, bodyY, bodyH;

    private final net.minecraft.client.gui.screens.Screen parent;

    public ClickGui() {
        this(null);
    }

    public ClickGui(net.minecraft.client.gui.screens.Screen parent) {
        super("WIN Client");
        this.parent = parent;
        open.start();
        sel = ModuleManager.in(cat).isEmpty() ? null : ModuleManager.in(cat).get(0);
    }

    private Anim.Smooth anim(Object key, float speed) {
        return anims.computeIfAbsent(key, k -> new Anim.Smooth(0, speed));
    }

    private int clipT, clipB;   // aktywny obszar przewijania (dla hit-ow)

    private void hit(int x, int y, int w, int h, String kind, Object a, int b) {
        if (clipB > clipT && (y + h <= clipT || y >= clipB)) return;
        hits.add(new Hit(x, y, w, h, kind, a, b));
    }

    private boolean hovered(int mx, int my, int x, int y, int w, int h) {
        return Draw.inside(mx, my, x, y, w, h);
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public void onClose() {
        mc.setScreen(parent);
    }

    // ================================================================== rysowanie

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float partial) {
        hits.clear();
        float t = Anim.time();
        float e = Anim.outCubic(open.progress());
        Draw.fill(g, 0, 0, width, height, Draw.argb(0.5f * e, 0x05050A));
        if (Theme.christmas()) ModuleManager.christmas.onHud(g, partial);

        pw = Math.min(width - 16, 540);
        ph = Math.min(height - 16, 310);
        px = (width - pw) / 2;
        py = (height - ph) / 2 + (int) ((1 - e) * 18);
        int R = Theme.radius() + 4;
        Draw.panel(g, px, py, pw, ph, R, 1f);

        drawHeader(g, mx, my, t);
        drawFooter(g, mx, my, t);

        bodyY = py + 36;
        bodyH = ph - 36 - 22;
        leftX = px + 8;
        leftW = Math.min(124, pw / 4);
        rightX = leftX + leftW + 8;
        rightW = pw - 16 - leftW - 8;
        drawList(g, mx, my, t);
        drawDetail(g, mx, my, t);
    }

    private void drawHeader(GuiGraphics g, int mx, int my, float t) {
        int r = Math.min(Theme.radius(), 8);
        // wyszukiwarka
        int sx = px + 10, sy = py + 9, sw = 98, sh = 18;
        boolean sf = "search".equals(focus);
        Draw.rrect(g, sx, sy, sw, sh, sh / 2, Draw.argb(sf ? 60 : 30, 255, 255, 255));
        if (sf) Draw.rrectOutline(g, sx, sy, sw, sh, sh / 2, 1, Draw.withAlpha(Theme.accent(), 200));
        String shown = search.isEmpty() && !sf ? I18n.tr("ui.search") : search + (sf && (int) (t * 2) % 2 == 0 ? "_" : "");
        Draw.text(g, Draw.ellipsize(shown, sw - 14), sx + 8, sy + 5, search.isEmpty() && !sf ? Theme.DIM : Theme.TEXT, false);
        hit(sx, sy, sw, sh, "search", null, 0);

        // zakladki
        Category[] cats = Category.values();
        int tx = sx + sw + 12;
        int avail = px + pw - 10 - tx;
        int total = 0;
        int[] widths = new int[cats.length];
        for (int i = 0; i < cats.length; i++) {
            widths[i] = Draw.width(cats[i].title()) + 14;
            total += widths[i];
        }
        int gap = Math.max(0, Math.min(6, (avail - total) / Math.max(1, cats.length - 1)));
        int cx = tx;
        for (int i = 0; i < cats.length; i++) {
            Category c = cats[i];
            boolean active = search.isEmpty() && c == cat;
            Anim.Smooth a = anim(c, 14);
            a.set(active ? 1 : 0);
            float p = a.get();
            boolean hov = hovered(mx, my, cx, sy, widths[i], sh);
            Draw.rrect(g, cx, sy, widths[i], sh, sh / 2, Draw.argb((int) (28 * p + (hov ? 14 : 0)), 255, 255, 255));
            if (p > 0.01f) {
                Draw.rrect(g, cx + widths[i] / 2 - (int) (8 * p), sy + sh - 3, (int) (16 * p), 2, 1, Theme.accent());
            }
            Draw.textCentered(g, c.title(), cx + widths[i] / 2, sy + 5, Draw.lerp(Theme.DIM, Theme.TEXT, Math.max(p, hov ? 0.7f : 0f)), false);
            hit(cx, sy, widths[i], sh, "cat", c, 0);
            cx += widths[i] + gap;
        }
    }

    private void drawFooter(GuiGraphics g, int mx, int my, float t) {
        int fy = py + ph - 20;
        Draw.fill(g, px + 12, fy - 2, px + pw - 12, fy - 1, Draw.argb(26, 255, 255, 255));
        Draw.text(g, "WIN Client " + Compat.VERSION_LABEL, px + 12, fy + 4, Theme.DIM, false);
        int x = px + pw - 12;
        int h = 14;

        // jezyk
        String lang = I18n.lang().toUpperCase();
        int lw = Draw.width(lang) + 14;
        x -= lw;
        boolean hov = hovered(mx, my, x, fy, lw, h);
        Draw.rrect(g, x, fy, lw, h, h / 2, Draw.argb(hov ? 56 : 32, 255, 255, 255));
        Draw.textCentered(g, lang, x + lw / 2, fy + 3, Theme.TEXT, false);
        hit(x, fy, lw, h, "lang", null, 0);
        x -= 6;

        // Glass / Normal
        String[] labels = {I18n.tr("mode.glass"), I18n.tr("mode.normal")};
        int w0 = Draw.width(labels[0]) + 14, w1 = Draw.width(labels[1]) + 14;
        x -= w0 + w1;
        Draw.rrect(g, x, fy, w0 + w1, h, h / 2, Draw.argb(28, 255, 255, 255));
        Anim.Smooth seg = anim("seg", 14);
        seg.set(Theme.glass() ? 0 : 1);
        int sx = (int) (x + seg.get() * w0);
        int sw = (int) (w0 + (w1 - w0) * seg.get());
        Draw.rrect(g, sx, fy, sw, h, h / 2, Draw.withAlpha(Theme.accent(), 160));
        Draw.textCentered(g, labels[0], x + w0 / 2, fy + 3, Theme.TEXT, false);
        Draw.textCentered(g, labels[1], x + w0 + w1 / 2, fy + 3, Theme.TEXT, false);
        hit(x, fy, w0, h, "glass", null, 0);
        hit(x + w0, fy, w1, h, "normal", null, 0);
        x -= 6;

        // Christmas
        String cx = I18n.tr("mode.christmas");
        int cw = Draw.width(cx) + 22;
        x -= cw;
        boolean xm = Theme.christmas();
        Anim.Smooth xa = anim("xmas", 12);
        xa.set(xm ? 1 : 0);
        boolean xh = hovered(mx, my, x, fy, cw, h);
        Draw.rrect(g, x, fy, cw, h, h / 2, Draw.lerp(Draw.argb(xh ? 56 : 32, 255, 255, 255), Draw.withAlpha(Theme.accent(), 190), xa.get()));
        Draw.text(g, "❄", x + 6, fy + 3, xm ? 0xFFFFFFFF : Theme.DIM, false);
        Draw.text(g, cx, x + 16, fy + 3, Theme.TEXT, false);
        hit(x, fy, cw, h, "xmas", null, 0);
        x -= 6;

        // AI
        String ai = "AI";
        int aw = Draw.width(ai) + 14;
        x -= aw;
        boolean ah = hovered(mx, my, x, fy, aw, h);
        Draw.rrectGrad(g, x, fy, aw, h, h / 2, Draw.withAlpha(Theme.accent(), ah ? 230 : 170), Draw.withAlpha(Theme.accent2(), ah ? 230 : 170));
        Draw.textCentered(g, ai, x + aw / 2, fy + 3, 0xFFFFFFFF, false);
        hit(x, fy, aw, h, "ai", null, 0);
    }

    private List<Module> visibleModules() {
        List<Module> list = new ArrayList<>();
        if (!search.isEmpty()) {
            String q = search.toLowerCase();
            for (Module m : ModuleManager.ALL) {
                if (m.name().toLowerCase().contains(q) || m.id.contains(q)) list.add(m);
            }
        } else {
            list.addAll(ModuleManager.in(cat));
        }
        return list;
    }

    private void drawList(GuiGraphics g, int mx, int my, float t) {
        List<Module> list = visibleModules();
        if (sel == null || (!list.contains(sel) && !list.isEmpty() && search.isEmpty())) {
            if (!list.isEmpty()) sel = list.get(0);
        }
        int rowH = 20;
        maxL = Math.max(0, list.size() * rowH - bodyH);
        scrollL = Math.max(0, Math.min(maxL, scrollL));
        Draw.scissor(g, leftX, bodyY, leftW, bodyH);
        clipT = bodyY;
        clipB = bodyY + bodyH;
        int y = bodyY - (int) scrollL;
        for (Module m : list) {
            boolean isSel = m == sel;
            boolean hov = hovered(mx, my, leftX, y, leftW, rowH - 2) && my >= bodyY && my < bodyY + bodyH;
            Anim.Smooth sa = anim(m.id + "#sel", 14);
            sa.set(isSel ? 1 : 0);
            Anim.Smooth ha = anim(m.id + "#hov", 18);
            ha.set(hov ? 1 : 0);
            int r = Math.min(Theme.radius(), 8);
            float s = sa.get(), hv = ha.get();
            Draw.rrect(g, leftX, y, leftW, rowH - 2, r, Draw.argb((int) (22 * hv + 36 * s), 255, 255, 255));
            if (s > 0.01f) Draw.rrect(g, leftX, y + 4, 2, rowH - 10, 1, Draw.alpha(Theme.accent(), s));
            Draw.text(g, Draw.ellipsize(m.name(), leftW - 40), leftX + 8, y + 5, Draw.lerp(Theme.DIM, Theme.TEXT, Math.max(s, hv)), false);
            if (!m.alwaysOn()) {
                drawSwitch(g, leftX + leftW - 26, y + 4, 20, 10, m.toggleAnim.get(), m);
                hit(leftX + leftW - 28, y, 28, rowH - 2, "toggle", m, 0);
            }
            hit(leftX, y, leftW - 28, rowH - 2, "select", m, 0);
            y += rowH;
        }
        Draw.endScissor(g);
        clipT = clipB = 0;
        if (list.isEmpty()) Draw.text(g, I18n.tr("ui.nothing"), leftX + 8, bodyY + 6, Theme.DIM, false);
        // wyrownanie hit-ow do przewijania: hit-y sa zapisane juz z przesunieciem
    }

    private void drawSwitch(GuiGraphics g, int x, int y, int w, int h, float p, Object key) {
        int off = Draw.argb(70, 255, 255, 255);
        int on = Theme.accent();
        Draw.rrect(g, x, y, w, h, h / 2, Draw.lerp(off, on, p));
        int kx = x + 1 + (int) ((w - h) * p);
        Draw.disc(g, kx + h / 2 - 1, y + h / 2, h / 2 - 1, 0xFFFFFFFF);
    }

    // ------------------------------------------------------------------ szczegoly

    private void drawDetail(GuiGraphics g, int mx, int my, float t) {
        if (sel == null) return;
        Module m = sel;
        int x = rightX, y = bodyY;
        // naglowek
        Compat.push(g, x, y, 1.35f);
        Draw.text(g, m.name(), 0, 0, Theme.TEXT, true);
        Compat.pop(g);
        if (!m.alwaysOn()) {
            String st = I18n.tr(m.enabled ? "ui.on" : "ui.off");
            int bw = Draw.width(st) + 22;
            int bx = x + rightW - bw;
            Anim.Smooth a = anim(m.id + "#big", 14);
            a.set(m.enabled ? 1 : 0);
            Draw.rrect(g, bx, y, bw, 16, 8, Draw.lerp(Draw.argb(40, 255, 255, 255), Draw.withAlpha(Theme.accent(), 200), a.get()));
            Draw.textCentered(g, st, bx + bw / 2, y + 4, 0xFFFFFFFF, false);
            hit(bx, y, bw, 16, "toggle", m, 0);
        }
        Draw.text(g, Draw.ellipsize(m.description(), rightW), x, y + 17, Theme.DIM, false);
        y += 30;

        int footerLimit = bodyY + bodyH;
        // podglad
        if (m.hasPreview()) {
            int prevH = Math.max(60, Math.min(96, bodyH - 80));
            int well = 3;
            Draw.rrect(g, x, y, rightW, prevH + well * 2, 8, 0xFF0A0A12);
            Draw.scissor(g, x + well, y + well, rightW - well * 2, prevH);
            m.drawPreview(g, x + well, y + well, rightW - well * 2, prevH, t);
            Draw.endScissor(g);
            // zaokraglone rogi podgladu (maski w kolorze tla)
            int rr = 5;
            maskCorners(g, x + well, y + well, rightW - well * 2, prevH, rr, 0xFF0A0A12);
            Draw.rrectOutline(g, x, y, rightW, prevH + well * 2, 8, 1, Draw.argb(60, 255, 255, 255));
            y += prevH + well * 2 + 8;
        }

        // ustawienia (przewijane)
        int top = y;
        int viewH = footerLimit - top;
        Draw.scissor(g, x - 2, top, rightW + 4, viewH);
        clipT = top;
        clipB = top + viewH;
        int yy = top - (int) scrollR;
        int startY = yy;

        if (!m.actions.isEmpty()) {
            int ax = x;
            for (int i = 0; i < m.actions.size(); i++) {
                Module.Action act = m.actions.get(i);
                String label = act.label();
                int w = Draw.width(label) + 16;
                boolean hov = hovered(mx, my, ax, yy, w, 16) && my >= top && my < top + viewH;
                Draw.rrect(g, ax, yy, w, 16, 8, Draw.argb(hov ? 64 : 36, 255, 255, 255));
                Draw.textCentered(g, label, ax + w / 2, yy + 4, Theme.TEXT, false);
                hit(ax, yy, w, 16, "action", act, 0);
                ax += w + 4;
                if (ax > x + rightW - 40 && i + 1 < m.actions.size()) {
                    ax = x;
                    yy += 20;
                }
            }
            yy += 22;
        }
        String status = m.status();
        if (status != null && !status.isEmpty()) {
            Draw.text(g, Draw.ellipsize(status, rightW), x, yy, Theme.accent2(), false);
            yy += 14;
        }

        for (Setting s : m.settings) {
            if (!s.visible.get()) continue;
            yy = drawSetting(g, s, x, yy, rightW, mx, my, top, viewH);
        }
        maxR = Math.max(0, (yy - startY) - viewH + 4);
        scrollR = Math.max(0, Math.min(maxR, scrollR));
        Draw.endScissor(g);
        clipT = clipB = 0;
        if (maxR > 0) {
            int trackH = viewH - 4;
            int thumb = Math.max(14, (int) (trackH * viewH / (float) (viewH + maxR)));
            int ty = top + 2 + (int) ((trackH - thumb) * (scrollR / maxR));
            Draw.rrect(g, x + rightW + 1, ty, 2, thumb, 1, Draw.argb(90, 255, 255, 255));
        }
    }

    private void maskCorners(GuiGraphics g, int x, int y, int w, int h, int r, int color) {
        for (int k = 0; k < r; k++) {
            double dy = r - (k + 0.5);
            int cut = (int) Math.ceil(r - Math.sqrt(Math.max(0, (double) r * r - dy * dy)) - 0.5);
            if (cut <= 0) continue;
            Draw.fill(g, x, y + k, x + cut, y + k + 1, color);
            Draw.fill(g, x + w - cut, y + k, x + w, y + k + 1, color);
            Draw.fill(g, x, y + h - 1 - k, x + cut, y + h - k, color);
            Draw.fill(g, x + w - cut, y + h - 1 - k, x + w, y + h - k, color);
        }
    }

    private int drawSetting(GuiGraphics g, Setting s, int x, int y, int w, int mx, int my, int top, int viewH) {
        boolean visibleRow = my >= top && my < top + viewH;
        int ctlX = x + w - 150;
        if (s instanceof Setting.Bool b) {
            Draw.text(g, Draw.ellipsize(b.label(), w - 40), x, y + 4, Theme.TEXT, false);
            Anim.Smooth a = anim(b, 16);
            a.set(b.value ? 1 : 0);
            drawSwitch(g, x + w - 26, y + 3, 24, 12, a.get(), b);
            hit(x, y, w, 18, "bool", b, 0);
            return y + 20;
        }
        if (s instanceof Setting.Num n) {
            Draw.text(g, Draw.ellipsize(n.label(), ctlX - x - 6), x, y + 4, Theme.TEXT, false);
            int sx = ctlX, sw = 112, sy = y + 7;
            Draw.rrect(g, sx, sy, sw, 4, 2, Draw.argb(60, 255, 255, 255));
            Anim.Smooth a = anim(n, 22);
            a.set(n.norm());
            int fw = Math.max(3, (int) (sw * a.get()));
            Draw.rrect(g, sx, sy, fw, 4, 2, Theme.accent());
            Draw.disc(g, sx + fw, sy + 2, 4, 0xFFFFFFFF);
            Draw.textRight(g, n.display(), x + w, y + 4, Theme.DIM, false);
            hit(sx - 4, y, sw + 8, 18, "num", n, sw);
            return y + 20;
        }
        if (s instanceof Setting.Mode mo) {
            Draw.text(g, Draw.ellipsize(mo.label(), 90), x, y + 4, Theme.TEXT, false);
            int total = 0;
            for (String id : mo.modes) total += Draw.width(modeName(id)) + 12;
            int avail = w - 96;
            if (total <= avail) {
                int cx = x + w - total;
                Draw.rrect(g, cx, y, total, 16, 8, Draw.argb(28, 255, 255, 255));
                Anim.Smooth a = anim(mo, 16);
                a.set(mo.index);
                // animowany "suwak" wybranej opcji
                float pos = a.get();
                int accum = 0;
                int selX = cx, selW = 0;
                int lo = (int) Math.floor(pos), hi = Math.min(mo.modes.length - 1, lo + 1);
                float fr = pos - lo;
                int loX = cx, hiX = cx, loW = 0, hiW = 0;
                for (int i = 0; i < mo.modes.length; i++) {
                    int ow = Draw.width(modeName(mo.modes[i])) + 12;
                    if (i == lo) { loX = cx + accum; loW = ow; }
                    if (i == hi) { hiX = cx + accum; hiW = ow; }
                    accum += ow;
                }
                selX = (int) Anim.lerp(loX, hiX, fr);
                selW = (int) Anim.lerp(loW, hiW, fr);
                Draw.rrect(g, selX, y, selW, 16, 8, Draw.withAlpha(Theme.accent(), 190));
                accum = 0;
                for (int i = 0; i < mo.modes.length; i++) {
                    String nm = modeName(mo.modes[i]);
                    int ow = Draw.width(nm) + 12;
                    Draw.textCentered(g, nm, cx + accum + ow / 2, y + 4, i == mo.index ? 0xFFFFFFFF : Theme.DIM, false);
                    hit(cx + accum, y, ow, 16, "mode", mo, i);
                    accum += ow;
                }
            } else {
                int cw = 116;
                int cx = x + w - cw;
                boolean hov = hovered(mx, my, cx, y, cw, 16) && visibleRow;
                Draw.rrect(g, cx, y, cw, 16, 8, Draw.argb(hov ? 56 : 34, 255, 255, 255));
                Draw.text(g, "<", cx + 6, y + 4, Theme.DIM, false);
                Draw.text(g, ">", cx + cw - 12, y + 4, Theme.DIM, false);
                Draw.textCentered(g, modeName(mo.get()), cx + cw / 2, y + 4, Theme.TEXT, false);
                hit(cx, y, cw / 2, 16, "modeprev", mo, 0);
                hit(cx + cw / 2, y, cw / 2, 16, "modenext", mo, 0);
            }
            return y + 20;
        }
        if (s instanceof Setting.Color c) {
            Draw.text(g, Draw.ellipsize(c.label(), 90), x, y + 4, Theme.TEXT, false);
            int sx = x + w - (SWATCHES.length * 13);
            for (int i = 0; i < SWATCHES.length; i++) {
                int cxs = sx + i * 13;
                boolean cur = (c.argb & 0xFFFFFF) == (SWATCHES[i] & 0xFFFFFF);
                Draw.disc(g, cxs + 5, y + 7, 5, SWATCHES[i]);
                if (cur) Draw.ring(g, cxs + 5, y + 7, 7, 1, 0xFFFFFFFF);
                hit(cxs, y, 12, 14, "swatch", c, SWATCHES[i]);
            }
            // pasek odcieni
            int hx = x + w - 112, hy = y + 20, hw = 112;
            for (int i = 0; i < hw; i += 2) {
                Draw.fill(g, hx + i, hy, hx + Math.min(hw, i + 2), hy + 5, Draw.hsv(i / (float) hw, 0.8f, 1f, 1f));
            }
            Draw.rrectOutline(g, hx - 1, hy - 1, hw + 2, 7, 2, 1, Draw.argb(70, 255, 255, 255));
            hit(hx - 3, hy - 3, hw + 6, 12, "hue", c, hw);
            return y + 34;
        }
        if (s instanceof Setting.Key kb) {
            Draw.text(g, Draw.ellipsize(kb.label(), 80), x, y + 5, Theme.TEXT, false);
            int fw = 90, fx = x + w - fw;
            boolean f = kb == listenKey;
            Draw.rrect(g, fx, y, fw, 16, 8, Draw.argb(f ? 70 : 30, 255, 255, 255));
            if (f) Draw.rrectOutline(g, fx, y, fw, 16, 8, 1, Draw.withAlpha(Theme.accent(), 220));
            Draw.textCentered(g, f ? I18n.tr("ui.press_key") : kb.keyName(), fx + fw / 2, y + 4, f ? Theme.accent2() : Theme.TEXT, false);
            hit(fx, y, fw, 16, "key", kb, 0);
            return y + 22;
        }
        if (s instanceof Setting.Text tx) {
            Draw.text(g, Draw.ellipsize(tx.label(), 80), x, y + 5, Theme.TEXT, false);
            int fw = w - 86, fx = x + w - fw;
            boolean f = tx == focus;
            Draw.rrect(g, fx, y, fw, 16, 8, Draw.argb(f ? 60 : 30, 255, 255, 255));
            if (f) Draw.rrectOutline(g, fx, y, fw, 16, 8, 1, Draw.withAlpha(Theme.accent(), 200));
            String v = tx.id.equals("api_key") ? "•".repeat(Math.min(tx.value.length(), 24)) : tx.value;
            String shown = v.isEmpty() && !f ? tx.hint : v + (f && (int) (Anim.time() * 2) % 2 == 0 ? "_" : "");
            Draw.text(g, Draw.ellipsize(shown, fw - 14), fx + 7, y + 4, v.isEmpty() && !f ? Theme.DIM : Theme.TEXT, false);
            hit(fx, y, fw, 16, "text", tx, 0);
            return y + 22;
        }
        return y;
    }

    private static String modeName(String id) {
        return I18n.trOr("mode." + id, id);
    }

    // ================================================================== wejscie

    private void setNumFromMouse(Setting.Num n, double mx, int sx, int sw) {
        double p = Math.max(0, Math.min(1, (mx - sx) / sw));
        n.setClamped(n.min + p * (n.max - n.min));
        Config.markDirty();
    }

    private void setHue(Setting.Color c, double mx, int sx, int sw) {
        float h = (float) Math.max(0, Math.min(0.999, (mx - sx) / sw));
        c.argb = Draw.hsv(h, 0.8f, 1f, 1f);
        Config.markDirty();
    }

    @Override
    protected boolean onClick(double mx, double my, int button) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!h.in(mx, my)) continue;
            switch (h.kind) {
                case "search" -> { focus = "search"; ClientModule.click(1.4f); return true; }
                case "cat" -> {
                    cat = (Category) h.a;
                    search = "";
                    scrollL = scrollR = 0;
                    List<Module> l = ModuleManager.in(cat);
                    sel = l.isEmpty() ? null : l.get(0);
                    focus = null;
                    ClientModule.click(1.3f);
                    return true;
                }
                case "select" -> {
                    sel = (Module) h.a;
                    scrollR = 0;
                    focus = null;
                    ClientModule.click(1.5f);
                    return true;
                }
                case "toggle" -> {
                    Module m = (Module) h.a;
                    m.toggle();
                    ClientModule.click(m.enabled ? 1.6f : 1.0f);
                    return true;
                }
                case "bool" -> {
                    Setting.Bool b = (Setting.Bool) h.a;
                    b.value = !b.value;
                    Config.markDirty();
                    ClientModule.click(b.value ? 1.6f : 1.0f);
                    return true;
                }
                case "num" -> {
                    dragNum = (Setting.Num) h.a;
                    dragX = h.x + 4;
                    dragW = h.b;
                    setNumFromMouse(dragNum, mx, dragX, dragW);
                    return true;
                }
                case "mode" -> {
                    ((Setting.Mode) h.a).set(h.b);
                    Config.markDirty();
                    ClientModule.click(1.4f);
                    return true;
                }
                case "modeprev", "modenext" -> {
                    Setting.Mode m = (Setting.Mode) h.a;
                    m.set(m.index + (h.kind.equals("modenext") ? 1 : -1));
                    Config.markDirty();
                    ClientModule.click(1.4f);
                    return true;
                }
                case "swatch" -> {
                    ((Setting.Color) h.a).argb = h.b;
                    Config.markDirty();
                    ClientModule.click(1.5f);
                    return true;
                }
                case "hue" -> {
                    dragHue = (Setting.Color) h.a;
                    dragX = h.x + 3;
                    dragW = h.b;
                    setHue(dragHue, mx, dragX, dragW);
                    return true;
                }
                case "text" -> { focus = h.a; listenKey = null; ClientModule.click(1.4f); return true; }
                case "key" -> { listenKey = (Setting.Key) h.a; focus = null; ClientModule.click(1.4f); return true; }
                case "action" -> {
                    ((Module.Action) h.a).run().run();
                    ClientModule.click(1.3f);
                    return true;
                }
                case "lang" -> { ModuleManager.client.cycleLanguage(); ClientModule.click(1.3f); return true; }
                case "glass" -> { ModuleManager.client.uiMode.set(0); Config.markDirty(); ClientModule.click(1.5f); return true; }
                case "normal" -> { ModuleManager.client.uiMode.set(1); Config.markDirty(); ClientModule.click(1.0f); return true; }
                case "xmas" -> { ModuleManager.christmas.toggle(); ClientModule.click(1.4f); return true; }
                case "ai" -> { ClientModule.click(1.3f); mc.setScreen(new AiScreen(this)); return true; }
                default -> { }
            }
        }
        focus = null;
        return false;
    }

    @Override
    protected boolean onRelease(double mx, double my, int button) {
        boolean was = dragNum != null || dragHue != null;
        dragNum = null;
        dragHue = null;
        return was;
    }

    @Override
    protected boolean onDrag(double mx, double my, int button, double dx, double dy) {
        if (dragNum != null) { setNumFromMouse(dragNum, mx, dragX, dragW); return true; }
        if (dragHue != null) { setHue(dragHue, mx, dragX, dragW); return true; }
        return false;
    }

    @Override
    protected boolean onScroll(double mx, double my, double amount) {
        if (mx < rightX - 4) scrollL -= amount * 22;
        else scrollR -= amount * 22;
        return true;
    }

    private String focusText() {
        if ("search".equals(focus)) return search;
        if (focus instanceof Setting.Text t) return t.value;
        return null;
    }

    private void setFocusText(String v) {
        if ("search".equals(focus)) {
            search = v;
            scrollL = 0;
        } else if (focus instanceof Setting.Text t) {
            t.value = v;
            Config.markDirty();
        }
    }

    @Override
    protected boolean onKey(int key, int scancode, int modifiers) {
        if (listenKey != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE) listenKey.value = 0;
            else if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) listenKey.value = 0;
            else listenKey.value = key;
            listenKey = null;
            Config.markDirty();
            ClientModule.click(1.6f);
            return true;
        }
        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        if (ctrl && key == GLFW.GLFW_KEY_F) {
            focus = "search";
            return true;
        }
        if (focus == null) {
            if (key == ModuleManager.client.menuKeyCode()) {
                onClose();
                return true;
            }
            return false;
        }
        String cur = focusText();
        if (cur == null) return false;
        if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            focus = null;
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!cur.isEmpty()) setFocusText(cur.substring(0, cur.length() - 1));
            return true;
        }
        if (ctrl && key == GLFW.GLFW_KEY_V) {
            String clip = mc.keyboardHandler.getClipboard();
            if (clip != null) setFocusText(cur + clip.trim().replaceAll("\\s*\\r?\\n+\\s*", " / "));
            return true;
        }
        return true;
    }

    @Override
    protected boolean onChar(int codepoint) {
        String cur = focusText();
        if (cur == null || codepoint < 32 || codepoint == 127) return false;
        if (cur.length() < 200) setFocusText(cur + new String(Character.toChars(codepoint)));
        return true;
    }
}
