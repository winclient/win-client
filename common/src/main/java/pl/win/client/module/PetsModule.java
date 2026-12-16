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

public class PetsModule extends Module {
    final Setting.Mode pet = add(new Setting.Mode("pet", 0, "allay", "fox", "cat", "parrot", "bee", "axolotl", "bat"));
    final Setting.Num distance = add(new Setting.Num("distance", 1.6, 0.8, 4.0, 0.1).suffix(" m"));
    final Setting.Num height = add(new Setting.Num("height", 1.3, 0.0, 3.0, 0.1).suffix(" m"));
    final Setting.Num speed = add(new Setting.Num("orbit_speed", 1.0, 0.0, 3.0, 0.1));
    private Entity entity;
    private static int counter;
    private int builtFor = -1;

    public PetsModule() {
        super("pets", Category.ENTITIES);
    }

    private EntityType<?> type() {
        return switch (pet.index) {
            case 1 -> EntityType.FOX;
            case 2 -> EntityType.CAT;
            case 3 -> EntityType.PARROT;
            case 4 -> EntityType.BEE;
            case 5 -> EntityType.AXOLOTL;
            case 6 -> EntityType.BAT;
            default -> EntityType.ALLAY;
        };
    }

    private void remove() {
        if (entity != null && mc.level != null) {
            try { Compat.removeEntity(mc.level, entity); } catch (Throwable ignored) {}
        }
        entity = null;
    }

    @Override
    public void onDisable() {
        remove();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.level == null) {
            entity = null;
            return;
        }
        if (entity != null && (entity.isRemoved() || entity.level() != mc.level || builtFor != pet.index)) {
            remove();
        }
        if (entity == null) {
            Entity e = type().create(mc.level, EntitySpawnReason.LOAD);
            if (e == null) return;
            e.setId(Integer.MIN_VALUE / 2 + (counter++ % 100000));
            e.setNoGravity(true);
            e.noPhysics = true;
            e.setSilent(true);
            e.setPos(mc.player.getX(), mc.player.getY() + 1, mc.player.getZ());
            Compat.addEntity(mc.level, e);
            entity = e;
            builtFor = pet.index;
        }
        double a = mc.player.tickCount * 0.06 * speed.value;
        double tx = mc.player.getX() + Math.cos(a) * distance.value;
        double tz = mc.player.getZ() + Math.sin(a) * distance.value;
        double ty = mc.player.getY() + height.value + Math.sin(mc.player.tickCount * 0.1) * 0.12;
        double nx = entity.getX() + (tx - entity.getX()) * 0.25;
        double ny = entity.getY() + (ty - entity.getY()) * 0.25;
        double nz = entity.getZ() + (tz - entity.getZ()) * 0.25;
        entity.xo = entity.xOld = entity.getX();
        entity.yo = entity.yOld = entity.getY();
        entity.zo = entity.zOld = entity.getZ();
        float yaw = (float) Math.toDegrees(Math.atan2(nz - entity.getZ(), nx - entity.getX())) - 90f;
        entity.setPos(nx, ny, nz);
        entity.yRotO = entity.getYRot();
        entity.setYRot(yaw);
        entity.setYHeadRot(yaw);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0F1626, 0xFF1D2A45);
        int cx = px + w / 2, cy = py + h / 2 + 6;
        Draw.rrect(g, cx - 5, cy - 6, 10, 22, 3, 0xFF3F7CD9);
        Draw.rrect(g, cx - 5, cy - 16, 10, 10, 2, 0xFFE0B48C);
        float a = t * speed.f() * 1.6f;
        int ex = (int) (cx + Math.cos(a) * 34), ey = (int) (cy - 14 + Math.sin(a) * 9 + Math.sin(t * 3) * 3);
        int[] cols = {0xFF7FD6FF, 0xFFFF9A3C, 0xFFB5B5C8, 0xFFE5484D, 0xFFFFC53D, 0xFFFF9EC7, 0xFF5A4A6E};
        Draw.rrect(g, ex - 5, ey - 4, 10, 8, 3, cols[pet.index]);
        Draw.rrect(g, ex - 3, ey - 9, 7, 6, 2, cols[pet.index]);
        float wing = (float) Math.sin(t * 14) * 3;
        Draw.rrect(g, ex - 9, (int) (ey - 6 + wing), 5, 3, 1, Draw.alpha(0xFFFFFFFF, 0.7f));
        Draw.rrect(g, ex + 5, (int) (ey - 6 - wing), 5, 3, 1, Draw.alpha(0xFFFFFFFF, 0.7f));
    }
}
