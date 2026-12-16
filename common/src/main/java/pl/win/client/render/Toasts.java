package pl.win.client.render;

import net.minecraft.client.gui.GuiGraphics;
import pl.win.client.core.Anim;
import pl.win.client.core.I18n;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Male powiadomienia (pigulki) u gory ekranu po wlaczeniu/wylaczeniu modulu. */
public final class Toasts {
    private static final float LIFE = 2.2f;

    private record Toast(String text, boolean on, float born) {}

    private static final List<Toast> LIST = new ArrayList<>();

    private Toasts() {}

    public static void push(String name, boolean on) {
        LIST.add(new Toast(name + " - " + I18n.tr(on ? "toast.on" : "toast.off"), on, Anim.time()));
        while (LIST.size() > 4) LIST.remove(0);
    }

    public static void info(String text) {
        LIST.add(new Toast(text, true, Anim.time()));
        while (LIST.size() > 4) LIST.remove(0);
    }

    public static void render(GuiGraphics g, int screenW) {
        float now = Anim.time();
        int y = 34;
        Iterator<Toast> it = LIST.iterator();
        while (it.hasNext()) {
            Toast t = it.next();
            float age = now - t.born;
            if (age > LIFE) {
                it.remove();
                continue;
            }
            float in = Anim.outBack(Math.min(1f, age / 0.35f));
            float out = age > LIFE - 0.3f ? (LIFE - age) / 0.3f : 1f;
            float a = Math.max(0, Math.min(1, out));
            int w = Draw.width(t.text) + 30;
            int h = 18;
            int x = screenW / 2 - w / 2;
            int yy = (int) (y - (1 - in) * 14);
            Draw.panel(g, x, yy, w, h, Math.min(h / 2, Theme.radius() + 2), a);
            int dot = t.on ? 0xFF3FD97F : 0xFFE5484D;
            Draw.disc(g, x + 10, yy + h / 2, 3, Draw.alpha(dot, a));
            Draw.text(g, t.text, x + 19, yy + 5, Draw.alpha(Theme.TEXT, a), false);
            y += h + 4;
        }
    }
}
