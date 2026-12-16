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

public class MoodModule extends Module {
    final Setting.Color tint = add(new Setting.Color("tint", 0xFFB06BFF));
    final Setting.Num amount = add(new Setting.Num("amount", 0.18, 0.0, 0.5, 0.01));
    final Setting.Num vignette = add(new Setting.Num("vignette", 0.5, 0.0, 1.0, 0.05));
    final Setting.Bool pulse = add(new Setting.Bool("pulse", true));

    public MoodModule() {
        super("mood", Category.AMBIENCE);
    }

    void paint(GuiGraphics g, int x, int y, int w, int h, float t) {
        float pulseMul = pulse.value ? 0.85f + 0.15f * (float) Math.sin(t * 0.8f) : 1f;
        int col = Theme.christmas() ? Draw.lerp(0xFFE5484D, 0xFF3FB950, 0.5f + 0.5f * (float) Math.sin(t * 0.4f)) : tint.argb;
        Draw.fill(g, x, y, x + w, y + h, Draw.argb(amount.f() * pulseMul, col));
        int e = Math.max(10, h / 4);
        int a = (int) (170 * vignette.f());
        int c0 = Draw.argb(a, 0, 0, 0), c1 = Draw.argb(0, 0, 0, 0);
        Draw.gradV(g, x, y, x + w, y + e, c0, c1);
        Draw.gradV(g, x, y + h - e, x + w, y + h, c1, c0);
        Draw.gradH(g, x, y + e, x + e, y + h - e, c0, c1);
        Draw.gradH(g, x + w - e, y + e, x + w, y + h - e, c1, c0);
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        paint(g, 0, 0, g.guiWidth(), g.guiHeight(), Anim.time());
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF3A3F5C, 0xFF20243A);
        paint(g, px, py, w, h, t);
    }
}
