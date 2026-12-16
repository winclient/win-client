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

public class EspModule extends Module {
    final Setting.Mode targets = add(new Setting.Mode("targets", 0, "players", "mobs", "all"));
    final Setting.Num range = add(new Setting.Num("range", 40, 8, 100, 1).suffix(" m"));
    private final List<Entity> glowing = new ArrayList<>();

    public EspModule() {
        super("esp", Category.ENTITIES);
    }

    @Override
    public void onDisable() {
        clear();
    }

    private void clear() {
        for (Entity e : glowing) e.setGlowingTag(false);
        glowing.clear();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.level == null) {
            glowing.clear();
            return;
        }
        // Obrys tylko dla encji widocznych w linii wzroku (bez podgladu przez sciany).
        glowing.removeIf(e -> {
            boolean drop = e.isRemoved() || e.distanceTo(mc.player) > range.value || !mc.player.hasLineOfSight(e);
            if (drop) e.setGlowingTag(false);
            return drop;
        });
        for (Entity e : mc.level.entitiesForRendering()) {
            if (e == mc.player || !(e instanceof LivingEntity) || glowing.contains(e)) continue;
            boolean ok = switch (targets.index) {
                case 0 -> e instanceof Player;
                case 1 -> !(e instanceof Player);
                default -> true;
            };
            if (!ok || e.distanceTo(mc.player) > range.value || !mc.player.hasLineOfSight(e)) continue;
            e.setGlowingTag(true);
            glowing.add(e);
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF10141F, 0xFF1E2434);
        for (int i = 0; i < 2; i++) {
            int cx = px + w / 2 + (i == 0 ? -26 : 26);
            int by = py + h - 18;
            float pulse = 0.6f + 0.4f * (float) Math.sin(t * 3 + i);
            int col = Draw.alpha(i == 0 ? 0xFFFFFFFF : Theme.accent(), pulse);
            Draw.rrectOutline(g, cx - 8, by - 38, 16, 38, 3, 2, col);
            Draw.rrectOutline(g, cx - 7, by - 52, 14, 14, 3, 2, col);
            Draw.rrect(g, cx - 8, by - 38, 16, 38, 3, Draw.alpha(col, 0.12f));
        }
        Draw.rrect(g, px + w / 2 - 6, py, 12, h, 0, 0xFF2A2F40);
    }
}
