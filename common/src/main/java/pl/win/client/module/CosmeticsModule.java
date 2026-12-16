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

public class CosmeticsModule extends Module {
    final Setting.Bool halo = add(new Setting.Bool("halo", true));
    final Setting.Bool crown = add(new Setting.Bool("crown", false));
    final Setting.Bool wings = add(new Setting.Bool("wings", false));
    final Setting.Mode wingStyle = add(new Setting.Mode("wing_style", 0, "angel", "demon", "fairy"));
    final Setting.Bool orbit = add(new Setting.Bool("orbit", false));
    final Setting.Bool trail = add(new Setting.Bool("trail", false));
    final Setting.Color color = add(new Setting.Color("color", 0xFFFFD24D));
    private final Random rnd = new Random();

    public CosmeticsModule() {
        super("cosmetics", Category.ENTITIES);
    }

    private ParticleOptions dust(float s) {
        return Compat.dust(Theme.christmas() ? 0xE5484D : color.argb & 0xFFFFFF, s);
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        Player p = mc.player;
        boolean third = !mc.options.getCameraType().isFirstPerson();
        double top = p.getY() + p.getBbHeight();
        int tk = p.tickCount;
        if (third && halo.value) {
            for (int i = 0; i < 3; i++) {
                double a = tk * 0.2 + i * Math.PI * 2 / 3;
                mc.level.addParticle(dust(0.7f), p.getX() + Math.cos(a) * 0.32, top + 0.35, p.getZ() + Math.sin(a) * 0.32, 0, 0, 0);
            }
        }
        if (third && crown.value) {
            for (int i = 0; i < 5; i++) {
                double a = i * Math.PI * 2 / 5 + tk * 0.03;
                double r = 0.26;
                mc.level.addParticle(dust(0.8f), p.getX() + Math.cos(a) * r, top + 0.12 + (i % 2) * 0.14, p.getZ() + Math.sin(a) * r, 0, 0, 0);
            }
        }
        if (third && wings.value) {
            double yaw = Math.toRadians(p.yBodyRot);
            double bx = -Math.sin(yaw), bz = Math.cos(yaw);
            double rx = Math.cos(yaw), rz = Math.sin(yaw);
            double flap = Math.sin(tk * 0.25) * 0.12;
            int col = wingStyle.index == 1 ? 0xB0202A : wingStyle.index == 2 ? 0xFF8AD6 : 0xFFFFFF;
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 1; i <= 5; i++) {
                    double u = i / 5.0;
                    double out = 0.2 + u * 0.9 * (1 + flap);
                    double up = 1.35 + Math.sin(u * 2.4) * 0.5 - (wingStyle.index == 1 ? u * 0.3 : 0);
                    mc.level.addParticle(wingStyle.index == 0 ? ParticleTypes.END_ROD : Compat.dust(col, 0.8f),
                            p.getX() - bx * (0.25 + u * 0.1) + rx * out * side, p.getY() + up, p.getZ() - bz * (0.25 + u * 0.1) + rz * out * side, 0, 0, 0);
                }
            }
        }
        if (orbit.value) {
            for (int i = 0; i < 3; i++) {
                double a = tk * 0.12 + i * Math.PI * 2 / 3;
                mc.level.addParticle(ParticleTypes.END_ROD, p.getX() + Math.cos(a) * 0.9, p.getY() + 0.9 + Math.sin(a * 2) * 0.4, p.getZ() + Math.sin(a) * 0.9, 0, 0, 0);
            }
        }
        if (trail.value && (p.getDeltaMovement().horizontalDistanceSqr() > 0.004)) {
            mc.level.addParticle(dust(1.0f), p.getX() + (rnd.nextDouble() - 0.5) * 0.4, p.getY() + 0.1, p.getZ() + (rnd.nextDouble() - 0.5) * 0.4, 0, 0.02, 0);
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0F1626, 0xFF1D2A45);
        int cx = px + w / 2, by = py + h - 14;
        int c = color.argb | 0xFF000000;
        Draw.rrect(g, cx - 6, by - 30, 12, 30, 3, 0xFF3F7CD9);
        Draw.rrect(g, cx - 6, by - 42, 12, 12, 2, 0xFFE0B48C);
        if (halo.value) Draw.ring(g, cx, by - 52, 9, 1, c);
        if (crown.value) {
            for (int i = 0; i < 5; i++) Draw.fill(g, cx - 7 + i * 3, by - 48 - (i % 2) * 3, cx - 5 + i * 3, by - 44, c);
        }
        if (wings.value) {
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 1; i <= 6; i++) {
                    float u = i / 6f;
                    float flap = (float) Math.sin(t * 4) * 3;
                    Draw.disc(g, (int) (cx + side * (8 + u * 28 + flap)), (int) (by - 34 - Math.sin(u * 2.4) * 16), 2, Draw.alpha(0xFFFFFFFF, 0.9f));
                }
            }
        }
        if (orbit.value) {
            for (int i = 0; i < 3; i++) {
                float a = t * 3 + i * 2.09f;
                Draw.disc(g, (int) (cx + Math.cos(a) * 24), (int) (by - 20 + Math.sin(a) * 6), 2, 0xFFFFFFFF);
            }
        }
    }
}
