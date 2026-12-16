package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;
import pl.win.client.compat.Compat;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;
import pl.win.client.render.Shapes;
import pl.win.client.render.Theme;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class HitFxModule extends Module {
    final Setting.Mode style = add(new Setting.Mode("style", 0, "stars", "hearts", "crit", "colored"));
    final Setting.Color color = add(new Setting.Color("color", 0xFFFF5C8A));
    final Setting.Num amount = add(new Setting.Num("amount", 10, 2, 40, 1));
    final Setting.Bool marker = add(new Setting.Bool("marker", true));
    final Setting.Bool sound = add(new Setting.Bool("sound", true));
    private final Random rnd = new Random();
    private final Anim.Timeline mk = new Anim.Timeline(0.25f);

    public HitFxModule() {
        super("hitfx", Category.ENTITIES);
    }

    @Override
    public void onAttack(Entity target) {
        if (mc.level == null) return;
        double x = target.getX(), y = target.getY() + target.getBbHeight() * 0.6, z = target.getZ();
        for (int i = 0; i < amount.i(); i++) {
            double vx = (rnd.nextDouble() - 0.5) * 0.4, vy = rnd.nextDouble() * 0.3, vz = (rnd.nextDouble() - 0.5) * 0.4;
            switch (style.index) {
                case 0 -> mc.level.addParticle(ParticleTypes.END_ROD, x, y, z, vx, vy, vz);
                case 1 -> mc.level.addParticle(ParticleTypes.HEART, x + vx, y + 0.2, z + vz, 0, 0.05, 0);
                case 2 -> mc.level.addParticle(ParticleTypes.CRIT, x, y, z, vx * 2, vy * 2, vz * 2);
                default -> mc.level.addParticle(Compat.dust(color.argb & 0xFFFFFF, 1.2f), x + vx, y + vy, z + vz, 0, 0, 0);
            }
        }
        if (marker.value) mk.start();
        if (sound.value) Compat.playUi("block.amethyst_block.hit", 1.4f + rnd.nextFloat() * 0.3f, 0.5f);
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (!mk.running()) return;
        float p = mk.progress();
        int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
        int a = (int) (255 * (1 - p));
        int col = Draw.argb(a, 255, 255, 255);
        int in = 3 + (int) (2 * p), out = 8 + (int) (3 * p);
        for (int i = in; i < out; i++) {
            Draw.fill(g, cx - i, cy - i, cx - i + 1, cy - i + 1, col);
            Draw.fill(g, cx + i - 1, cy - i, cx + i, cy - i + 1, col);
            Draw.fill(g, cx - i, cy + i - 1, cx - i + 1, cy + i, col);
            Draw.fill(g, cx + i - 1, cy + i - 1, cx + i, cy + i, col);
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0C1020, 0xFF1B2540);
        int cx = px + w / 2, cy = py + h / 2;
        float cycle = (t % 1.4f) / 1.4f;
        for (int i = 0; i < amount.i(); i++) {
            float a = i * 6.2832f / amount.i() + 0.3f, r = 6 + cycle * 34;
            int col = switch (style.index) { case 0 -> 0xFFFFFFFF; case 1 -> 0xFFFF5C8A; case 2 -> 0xFFFFC53D; default -> color.argb | 0xFF000000; };
            Draw.disc(g, (int) (cx + Math.cos(a) * r), (int) (cy + Math.sin(a) * r * 0.7f), 2, Draw.alpha(col, 1 - cycle));
        }
        Draw.rrect(g, cx - 6, cy - 10, 12, 24, 3, 0xFF3F7CD9);
    }
}
