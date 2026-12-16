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

public class CinematicModule extends Module {
    final Setting.Num bars = add(new Setting.Num("bar_height", 9, 3, 20, 1).suffix(" %"));
    final Setting.Bool animate = add(new Setting.Bool("animate", true));
    private final Anim.Smooth open = new Anim.Smooth(0, 6);

    public CinematicModule() {
        super("cinematic", Category.CAMERA);
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        open.set(1);
        float p = animate.value ? open.get() : 1f;
        int h = (int) (g.guiHeight() * bars.f() / 100f * p);
        Draw.fill(g, 0, 0, g.guiWidth(), h, 0xFF000000);
        Draw.fill(g, 0, g.guiHeight() - h, g.guiWidth(), g.guiHeight(), 0xFF000000);
    }

    @Override
    public void onDisable() {
        open.snap(0);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF3A2A5C, 0xFFB5637A);
        float p = 0.5f + 0.5f * (float) Math.sin(t * 1.4f);
        int bh = (int) (h * 0.12f + h * 0.08f * p);
        Draw.fill(g, px, py, px + w, py + bh, 0xFF000000);
        Draw.fill(g, px, py + h - bh, px + w, py + h, 0xFF000000);
        Draw.disc(g, px + w / 2, py + h / 2, 12, 0xFFFFD27A);
    }
}
