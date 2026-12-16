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

public class ParticlesModule extends Module {
    final Setting.Mode style = add(new Setting.Mode("style", 0, "fireflies", "sakura", "snow", "stars", "magic", "embers"));
    final Setting.Num density = add(new Setting.Num("density", 4, 1, 20, 1));
    final Setting.Num radius = add(new Setting.Num("radius", 14, 4, 30, 1).suffix(" m"));
    private final Random rnd = new Random();

    public ParticlesModule() {
        super("particles", Category.WORLD);
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        Player p = mc.player;
        for (int i = 0; i < density.i(); i++) {
            double r = radius.value;
            double x = p.getX() + (rnd.nextDouble() - 0.5) * 2 * r;
            double y = p.getY() + rnd.nextDouble() * 7 - 1;
            double z = p.getZ() + (rnd.nextDouble() - 0.5) * 2 * r;
            switch (style.index) {
                case 0 -> mc.level.addParticle(ParticleTypes.GLOW, x, y, z, (rnd.nextDouble() - 0.5) * 0.02, 0.01, (rnd.nextDouble() - 0.5) * 0.02);
                case 1 -> mc.level.addParticle(ParticleTypes.CHERRY_LEAVES, x, p.getY() + 4 + rnd.nextDouble() * 4, z, 0, -0.02, 0);
                case 2 -> mc.level.addParticle(ParticleTypes.SNOWFLAKE, x, p.getY() + 4 + rnd.nextDouble() * 5, z, 0, -0.04, 0);
                case 3 -> mc.level.addParticle(ParticleTypes.END_ROD, x, y, z, 0, 0.005, 0);
                case 4 -> mc.level.addParticle(ParticleTypes.ENCHANT, x, y + 1, z, (rnd.nextDouble() - 0.5) * 0.3, 0.2, (rnd.nextDouble() - 0.5) * 0.3);
                default -> mc.level.addParticle(ParticleTypes.SMALL_FLAME, x, y, z, 0, 0.03, 0);
            }
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0B0E1A, 0xFF1A2038);
        int[] cols = {0xFFFFF27A, 0xFFFFB7D5, 0xFFFFFFFF, 0xFFD7E8FF, 0xFFB98CFF, 0xFFFF9A3C};
        int col = cols[style.index];
        for (int i = 0; i < 26; i++) {
            float sp = 0.3f + (i % 5) * 0.08f;
            float fx = px + ((i * 37) % w) + 6 * (float) Math.sin(t * 1.3f + i);
            float fy = style.index == 0 || style.index == 3 || style.index == 4 || style.index == 5
                    ? py + h - ((t * 14 * sp + i * 23) % h)
                    : py + ((t * 20 * sp + i * 23) % h);
            float tw = 0.4f + 0.6f * (float) Math.abs(Math.sin(t * 2 + i));
            Draw.disc(g, (int) fx, (int) fy, 2, Draw.alpha(col, tw));
        }
    }
}
