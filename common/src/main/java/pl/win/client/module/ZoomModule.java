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

public class ZoomModule extends Module {
    final Setting.Num fov = add(new Setting.Num("zoom_fov", 30, 10, 60, 1));
    final Setting.Num smooth = add(new Setting.Num("smooth", 12, 2, 30, 1));
    final Setting.Bool scroll = add(new Setting.Bool("scroll", true));
    private final Anim.Smooth cur = new Anim.Smooth(0, 12);
    private int original = -1;
    private boolean zooming;

    public ZoomModule() {
        super("zoom", Category.CAMERA);
    }

    @Override
    public void onDisable() {
        restore();
    }

    private void restore() {
        if (original > 0) {
            mc.options.fov().set(original);
            original = -1;
        }
        cur.snap(0);
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;
        boolean down = mc.screen == null && Compat.keyDown(GLFW.GLFW_KEY_C);
        if (down && original < 0) original = mc.options.fov().get();
        cur.speed = smooth.f();
        cur.set(down ? 1f : 0f);
        float v = cur.get();
        if (original > 0) {
            int target = (int) Anim.lerp(original, fov.f(), v);
            if (mc.options.fov().get() != target) mc.options.fov().set(Math.max(30, Math.min(110, target)));
            if (!down && v < 0.01f) restore();
        }
        zooming = down;
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF5C8BD6, 0xFF9CC2F0);
        float z = 0.5f + 0.5f * (float) Math.sin(t * 1.5f);
        int r = (int) (14 + z * 20);
        for (int i = 0; i < 5; i++) Draw.disc(g, px + 20 + i * (w - 40) / 4, py + h - 20, 3 + (int) (z * 4), 0xFF2F8F3E);
        Draw.ring(g, px + w / 2, py + h / 2, r + 10, 2, 0xFFFFFFFF);
        Draw.fill(g, px + w / 2 - r - 14, py + h / 2, px + w / 2 + r + 14, py + h / 2 + 1, 0xCCFFFFFF);
        Draw.fill(g, px + w / 2, py + h / 2 - r - 14, px + w / 2 + 1, py + h / 2 + r + 14, 0xCCFFFFFF);
    }
}
