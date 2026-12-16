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

public class ChristmasModule extends Module {
    final Setting.Num hudSnow = add(new Setting.Num("hud_snow", 70, 0, 200, 5));
    final Setting.Num worldSnow = add(new Setting.Num("world_snow", 4, 0, 20, 1));
    final Setting.Bool garland = add(new Setting.Bool("garland", true));
    final Setting.Bool hat = add(new Setting.Bool("santa_hat", true));
    final Setting.Bool jingle = add(new Setting.Bool("jingle", true));
    private final Random rnd = new Random();
    private int jingleStep = -1;
    private int jingleTick;

    public ChristmasModule() {
        super("christmas", Category.WORLD);
    }

    @Override
    public void onEnable() {
        if (jingle.value) {
            jingleStep = 0;
            jingleTick = 0;
        }
    }

    // We Wish You a Merry Christmas (fragment): pitch w note blocku
    private static final float[] MELODY = {0.75f, 1.0f, 1.0f, 1.12f, 1.0f, 0.89f, 0.79f, 0.79f, 0.79f, 1.12f, 1.12f, 1.26f, 1.12f, 1.0f, 0.89f, 0.75f};

    @Override
    public void onTick() {
        if (jingleStep >= 0 && ++jingleTick % 4 == 0) {
            if (jingleStep < MELODY.length) {
                Compat.playUi("block.note_block.bell", MELODY[jingleStep], 0.5f);
                jingleStep++;
            } else {
                jingleStep = -1;
            }
        }
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        Player p = mc.player;
        for (int i = 0; i < worldSnow.i(); i++) {
            mc.level.addParticle(ParticleTypes.SNOWFLAKE, p.getX() + (rnd.nextDouble() - 0.5) * 24, p.getY() + 3 + rnd.nextDouble() * 6,
                    p.getZ() + (rnd.nextDouble() - 0.5) * 24, 0, -0.05, 0);
        }
        if (hat.value && !mc.options.getCameraType().isFirstPerson()) {
            double hy = p.getY() + p.getBbHeight() + 0.12;
            double a = (mc.player.tickCount * 0.35);
            for (int k = 0; k < 2; k++) {
                double ang = a + k * Math.PI;
                mc.level.addParticle(Compat.dust(0xE5484D, 0.9f), p.getX() + Math.cos(ang) * 0.26, hy, p.getZ() + Math.sin(ang) * 0.26, 0, 0, 0);
            }
            mc.level.addParticle(Compat.dust(0xFFFFFF, 0.9f), p.getX(), hy + 0.34, p.getZ(), 0, 0, 0);
        }
    }

    private static final int[] BULB = {0xFFE5484D, 0xFFFFC53D, 0xFF3FB950, 0xFF5CC8FF};

    void paint(GuiGraphics g, int x, int y, int w, int h, float t, int flakes) {
        if (garland.value) {
            int prev = -1;
            int n = Math.max(6, w / 22);
            for (int i = 0; i <= n; i++) {
                float fx = x + i * (w / (float) n);
                float sag = 8 + 7 * (float) Math.sin(i * Math.PI / n);
                float fy = y + sag * (i % 2 == 0 ? 1.0f : 0.75f) * 0.9f;
                if (prev >= 0) {
                    float lx = x + (i - 1) * (w / (float) n);
                    Draw.line(g, lx, y + 4 + 6 * (float) Math.sin((i - 1) * Math.PI / n), fx, y + 4 + 6 * (float) Math.sin(i * Math.PI / n), 0xFF2B6B3A);
                }
                int c = BULB[i % BULB.length];
                float blink = 0.55f + 0.45f * (float) Math.sin(t * 3 + i * 1.7f);
                int bx = (int) fx, by = (int) (y + 4 + 6 * (float) Math.sin(i * Math.PI / n));
                Draw.disc(g, bx, by + 3, 4, Draw.alpha(c, 0.25f * blink));
                Draw.disc(g, bx, by + 3, 2, Draw.alpha(c, 0.4f + 0.6f * blink));
                prev = i;
            }
        }
        for (int i = 0; i < flakes; i++) {
            float sp = 18 + (i % 7) * 6;
            float fx = x + ((i * 97) % Math.max(1, w)) + 9 * (float) Math.sin(t * 0.9f + i);
            float fy = y + ((t * sp + i * 41) % (h + 10)) - 5;
            int s = 1 + (i % 3 == 0 ? 1 : 0);
            Draw.fill(g, (int) fx, (int) fy, (int) fx + s, (int) fy + s, Draw.argb(0.5f + 0.4f * ((i % 4) / 3f), 0xFFFFFF));
        }
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        paint(g, 0, 0, g.guiWidth(), g.guiHeight(), Anim.time(), hudSnow.i());
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0B1A33, 0xFF16304F);
        paint(g, px, py, w, h, t, 40);
        Draw.rrect(g, px, py + h - 12, w, 12, 0, 0xFFE9F2FF);
    }
}
