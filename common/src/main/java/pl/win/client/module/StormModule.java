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

public class StormModule extends Module {
    final Setting.Num frequency = add(new Setting.Num("frequency", 8, 2, 30, 1).suffix(" s"));
    final Setting.Num brightness = add(new Setting.Num("brightness", 0.5, 0.1, 1.0, 0.05));
    final Setting.Bool bolts = add(new Setting.Bool("bolts", true));
    final Setting.Bool thunder = add(new Setting.Bool("thunder", true));
    private final Random rnd = new Random();
    private float nextAt = Anim.time() + 3;
    private float flashAt = -10;
    private float boltX;
    private long thunderAt;
    private final Anim.Smooth flash = new Anim.Smooth(0, 9);

    public StormModule() {
        super("storm", Category.AMBIENCE);
    }

    private void strike(float t) {
        flashAt = t;
        boltX = 0.15f + rnd.nextFloat() * 0.7f;
        nextAt = t + frequency.f() * (0.5f + rnd.nextFloat());
        if (thunder.value) thunderAt = System.currentTimeMillis() + 350 + rnd.nextInt(700);
    }

    @Override
    public void onTick() {
        if (thunderAt != 0 && System.currentTimeMillis() >= thunderAt) {
            thunderAt = 0;
            Compat.playUi("entity.lightning_bolt.thunder", 0.8f + rnd.nextFloat() * 0.3f, 0.35f);
        }
    }

    private void paint(GuiGraphics g, int x, int y, int w, int h, float t, boolean preview) {
        if (preview && (t % 3f) < 0.05f && t - flashAt > 1f) strike(t);
        if (!preview && t >= nextAt) strike(t);
        float age = t - flashAt;
        float a = age < 0.5f ? (float) Math.max(0, Math.sin(Math.min(1, age / 0.5f) * Math.PI * 3) * (1 - age / 0.5f)) : 0;
        if (age < 0.5f) {
            Draw.fill(g, x, y, x + w, y + h, Draw.argb(a * brightness.f() * 0.6f, 0xDDE6FF));
            if (bolts.value) {
                float cx = x + boltX * w;
                float cy = y;
                Random r = new Random((long) (flashAt * 1000));
                int segs = 12;
                for (int i = 0; i < segs; i++) {
                    float nx = cx + (r.nextFloat() - 0.5f) * (w * 0.12f);
                    float ny = y + (i + 1) * (h * 0.55f / segs);
                    int core = Draw.argb(Math.min(1f, a + 0.2f), 255, 255, 255);
                    Draw.line(g, cx - 1, cy, nx - 1, ny, Draw.alpha(0xFF9FB8FF, a * 0.6f));
                    Draw.line(g, cx + 1, cy, nx + 1, ny, Draw.alpha(0xFF9FB8FF, a * 0.6f));
                    Draw.line(g, cx, cy, nx, ny, core);
                    cx = nx;
                    cy = ny;
                }
            }
        }
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        paint(g, 0, 0, g.guiWidth(), g.guiHeight(), Anim.time(), false);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF14161F, 0xFF2A2F40);
        for (int i = 0; i < 6; i++) {
            float cx = px + ((i * 53 + t * 8) % (w + 60)) - 30;
            Draw.rrect(g, (int) cx, py + 8 + (i % 3) * 14, 60, 12, 6, 0x55808AA0);
        }
        paint(g, px, py, w, h, t, true);
    }
}
