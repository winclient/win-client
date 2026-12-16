package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.I18n;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class KeystrokesModule extends Module {
    final Setting.Num scale = add(new Setting.Num("scale", 1.0, 0.6, 1.6, 0.1));
    final Setting.Bool cps = add(new Setting.Bool("show_cps", true));
    final Setting.Num x = add(new Setting.Num("pos_x", 8, 0, 600, 1));
    private final Anim.Smooth[] press = new Anim.Smooth[7];
    private final List<Long> lmb = new ArrayList<>(), rmb = new ArrayList<>();
    private boolean lastL, lastR;

    public KeystrokesModule() {
        super("keystrokes", Category.HUD);
        for (int i = 0; i < press.length; i++) press[i] = new Anim.Smooth(0, 28);
    }

    @Override
    public void onTick() {
        boolean l = mc.options.keyAttack.isDown(), r = mc.options.keyUse.isDown();
        long now = System.currentTimeMillis();
        if (l && !lastL) lmb.add(now);
        if (r && !lastR) rmb.add(now);
        lastL = l;
        lastR = r;
        lmb.removeIf(t -> now - t > 1000);
        rmb.removeIf(t -> now - t > 1000);
    }

    private void key(GuiGraphics g, int i, boolean down, String label, int x, int y, int w, int h, String sub) {
        press[i].set(down ? 1 : 0);
        float p = press[i].get();
        int r = Math.min(Theme.radius(), 7);
        int accent = Theme.accent();
        Draw.panel(g, x, y, w, h, r, 1f);
        if (p > 0.01f) Draw.rrect(g, x, y, w, h, r, Draw.alpha(Draw.withAlpha(accent, 150), p));
        int c = Draw.lerp(Theme.TEXT, 0xFFFFFFFF, p);
        Draw.textCentered(g, label, x + w / 2, y + (sub == null ? h / 2 - 4 : h / 2 - 9), c, false);
        if (sub != null) Draw.textCentered(g, sub, x + w / 2, y + h / 2 + 1, Theme.DIM, false);
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        float s = scale.f();
        int k = 22, gap = 3;
        int baseX = x.i();
        int baseY = g.guiHeight() - (int) ((k * 3 + gap * 2 + 30) * s) - 40;
        pl.win.client.compat.Compat.push(g, baseX, baseY, s);
        key(g, 0, mc.options.keyUp.isDown(), "W", k + gap, 0, k, k, null);
        key(g, 1, mc.options.keyLeft.isDown(), "A", 0, k + gap, k, k, null);
        key(g, 2, mc.options.keyDown.isDown(), "S", k + gap, k + gap, k, k, null);
        key(g, 3, mc.options.keyRight.isDown(), "D", (k + gap) * 2, k + gap, k, k, null);
        int bw = (k * 3 + gap * 2 - gap) / 2;
        key(g, 4, mc.options.keyAttack.isDown(), "LMB", 0, (k + gap) * 2, bw, k, cps.value ? lmb.size() + " cps" : null);
        key(g, 5, mc.options.keyUse.isDown(), "RMB", bw + gap, (k + gap) * 2, bw, k, cps.value ? rmb.size() + " cps" : null);
        key(g, 6, mc.options.keyJump.isDown(), "SPACE", 0, (k + gap) * 3, k * 3 + gap * 2, 14, null);
        pl.win.client.compat.Compat.pop(g);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        int k = 20, gap = 3;
        int bx = px + w / 2 - (k * 3 + gap * 2) / 2, by = py + h / 2 - 24;
        int active = (int) (t * 1.6f) % 4;
        String[] l = {"W", "A", "S", "D"};
        int[][] pos = {{1, 0}, {0, 1}, {1, 1}, {2, 1}};
        for (int i = 0; i < 4; i++) {
            int kx = bx + pos[i][0] * (k + gap), ky = by + pos[i][1] * (k + gap);
            Draw.panel(g, kx, ky, k, k, 6, 1f);
            if (i == active) Draw.rrect(g, kx, ky, k, k, 6, Draw.withAlpha(Theme.accent(), 150));
            Draw.textCentered(g, l[i], kx + k / 2, ky + 6, Theme.TEXT, false);
        }
    }
}
