package pl.win.client.gui;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;
import pl.win.client.ai.Ai;
import pl.win.client.compat.InputScreen;
import pl.win.client.core.Anim;
import pl.win.client.core.I18n;
import pl.win.client.core.ModuleManager;
import pl.win.client.module.ClientModule;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;

import java.util.ArrayList;
import java.util.List;

/** Okno czatu z wbudowanym asystentem AI (polecenia lokalne + zapytania do modelu). */
public class AiScreen extends InputScreen {
    private final Screen parent;
    private String input = "";
    private double scroll;
    private int lastCount = -1;
    private final Anim.Timeline open = new Anim.Timeline(0.3f);

    public AiScreen(Screen parent) {
        super("WIN AI");
        this.parent = parent;
        open.start();
        if (Ai.HISTORY.isEmpty()) Ai.HISTORY.add(new Ai.Msg(false, I18n.tr("ai.welcome")));
    }

    @Override
    public void onClose() {
        mc.setScreen(parent);
    }

    private void send() {
        String text = input.trim();
        if (text.isEmpty() || Ai.busy) return;
        input = "";
        Ai.HISTORY.add(new Ai.Msg(true, text));
        ClientModule.click(1.5f);
        String local = Ai.local(text);
        if (local != null) {
            Ai.HISTORY.add(new Ai.Msg(false, local));
        } else {
            Ai.ask(text, reply -> Ai.HISTORY.add(new Ai.Msg(false, reply)));
        }
    }

    private List<String> wrap(String text, int maxW) {
        List<String> out = new ArrayList<>();
        for (String para : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ")) {
                String test = line.length() == 0 ? word : line + " " + word;
                if (Draw.width(test) > maxW && line.length() > 0) {
                    out.add(line.toString());
                    line = new StringBuilder(word);
                } else {
                    line = new StringBuilder(test);
                }
            }
            out.add(line.toString());
        }
        return out;
    }

    @Override
    protected void draw(GuiGraphics g, int mx, int my, float partial) {
        float t = Anim.time();
        float e = Anim.outCubic(open.progress());
        Draw.fill(g, 0, 0, width, height, Draw.argb(0.5f * e, 0x05050A));
        int pw = Math.min(width - 20, 380), ph = Math.min(height - 20, 250);
        int px = (width - pw) / 2, py = (height - ph) / 2 + (int) ((1 - e) * 16);
        Draw.panel(g, px, py, pw, ph, Theme.radius() + 4, 1f);

        // naglowek
        Draw.disc(g, px + 16, py + 17, 4, Theme.accent());
        Draw.text(g, "WIN AI", px + 26, py + 13, Theme.TEXT, true);
        String sub = ModuleManager.ai.apiKey.value.trim().isEmpty() ? I18n.tr("ai.offline") : ModuleManager.ai.model.value;
        Draw.textRight(g, Draw.ellipsize(sub, pw / 2), px + pw - 14, py + 13, Theme.DIM, false);
        Draw.fill(g, px + 12, py + 30, px + pw - 12, py + 31, Draw.argb(26, 255, 255, 255));

        // wiadomosci
        int areaX = px + 12, areaY = py + 36, areaW = pw - 24, areaH = ph - 36 - 40;
        int bubbleMax = areaW * 3 / 4 - 16;
        int total = 0;
        List<Object[]> rows = new ArrayList<>();
        for (Ai.Msg m : Ai.HISTORY) {
            List<String> lines = wrap(m.text(), bubbleMax);
            int h = lines.size() * 11 + 10;
            rows.add(new Object[]{m, lines, h});
            total += h + 6;
        }
        if (Ai.busy) total += 22;
        int maxScroll = Math.max(0, total - areaH);
        if (Ai.HISTORY.size() != lastCount) {
            lastCount = Ai.HISTORY.size();
            scroll = maxScroll;
        }
        scroll = Math.max(0, Math.min(maxScroll, scroll));
        Draw.scissor(g, areaX, areaY, areaW, areaH);
        int y = areaY - (int) scroll;
        for (Object[] r : rows) {
            Ai.Msg m = (Ai.Msg) r[0];
            @SuppressWarnings("unchecked") List<String> lines = (List<String>) r[1];
            int h = (Integer) r[2];
            int w = 0;
            for (String l : lines) w = Math.max(w, Draw.width(l));
            w += 16;
            int bx = m.user() ? areaX + areaW - w : areaX;
            if (m.user()) Draw.rrectGrad(g, bx, y, w, h, 9, Draw.withAlpha(Theme.accent(), 210), Draw.withAlpha(Theme.accent2(), 170));
            else Draw.rrect(g, bx, y, w, h, 9, Draw.argb(40, 255, 255, 255));
            int ty = y + 5;
            for (String l : lines) {
                Draw.text(g, l, bx + 8, ty, Theme.TEXT, false);
                ty += 11;
            }
            y += h + 6;
        }
        if (Ai.busy) {
            Draw.rrect(g, areaX, y, 40, 16, 8, Draw.argb(40, 255, 255, 255));
            for (int i = 0; i < 3; i++) {
                float a = 0.4f + 0.6f * (float) Math.abs(Math.sin(t * 4 - i * 0.6f));
                Draw.disc(g, areaX + 11 + i * 9, y + 8, 2, Draw.alpha(0xFFFFFFFF, a));
            }
        }
        Draw.endScissor(g);

        // pole tekstowe
        int iy = py + ph - 32, ih = 22;
        int sw = 50;
        Draw.rrect(g, px + 12, iy, pw - 24 - sw - 6, ih, ih / 2, Draw.argb(36, 255, 255, 255));
        Draw.rrectOutline(g, px + 12, iy, pw - 24 - sw - 6, ih, ih / 2, 1, Draw.withAlpha(Theme.accent(), 140));
        String shown = input.isEmpty() ? I18n.tr("ai.placeholder") : input + ((int) (t * 2) % 2 == 0 ? "_" : "");
        String tail = shown;
        while (Draw.width(tail) > pw - 24 - sw - 30 && tail.length() > 1) tail = tail.substring(1);
        Draw.text(g, tail, px + 22, iy + 7, input.isEmpty() ? Theme.DIM : Theme.TEXT, false);
        boolean hov = Draw.inside(mx, my, px + pw - 12 - sw, iy, sw, ih);
        Draw.rrectGrad(g, px + pw - 12 - sw, iy, sw, ih, ih / 2, Draw.withAlpha(Theme.accent(), hov ? 255 : 200), Draw.withAlpha(Theme.accent2(), hov ? 255 : 200));
        Draw.textCentered(g, I18n.tr("ai.send"), px + pw - 12 - sw / 2, iy + 7, 0xFFFFFFFF, false);
        sendX = px + pw - 12 - sw;
        sendY = iy;
        sendW = sw;
        sendH = ih;
    }

    private int sendX, sendY, sendW, sendH;

    @Override
    protected boolean onClick(double mx, double my, int button) {
        if (Draw.inside(mx, my, sendX, sendY, sendW, sendH)) {
            send();
            return true;
        }
        return false;
    }

    @Override
    protected boolean onScroll(double mx, double my, double amount) {
        scroll -= amount * 18;
        return true;
    }

    @Override
    protected boolean onKey(int key, int scancode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            send();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (!input.isEmpty()) input = input.substring(0, input.length() - 1);
            return true;
        }
        if ((modifiers & GLFW.GLFW_MOD_CONTROL) != 0 && key == GLFW.GLFW_KEY_V) {
            String clip = mc.keyboardHandler.getClipboard();
            if (clip != null) input += clip.replace("\n", " ").replace("\r", "");
            return true;
        }
        return key != GLFW.GLFW_KEY_ESCAPE;
    }

    @Override
    protected boolean onChar(int codepoint) {
        if (codepoint < 32 || codepoint == 127) return false;
        if (input.length() < 300) input += new String(Character.toChars(codepoint));
        return true;
    }
}
