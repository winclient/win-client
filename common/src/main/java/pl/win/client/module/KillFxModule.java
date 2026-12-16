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

public class KillFxModule extends Module {
    final Setting.Mode effect = add(new Setting.Mode("effect", 0, "random", "angel", "blackhole", "meteor", "runes", "lightning"));
    final Setting.Mode targets = add(new Setting.Mode("targets", 1, "players", "everything"));
    final Setting.Color color = add(new Setting.Color("color", 0xFF4DB8FF));
    final Setting.Num size = add(new Setting.Num("size", 1.0, 0.5, 2.0, 0.1));
    final Setting.Bool sound = add(new Setting.Bool("sound", true));
    final Setting.Num volume = add(new Setting.Num("volume", 0.7, 0.0, 1.0, 0.05));
    final Setting.Bool flash = add(new Setting.Bool("screen_flash", true));
    final Setting.Bool confirm = add(new Setting.Bool("hit_confirm", true));

    private static final String[] KINDS = {"angel", "blackhole", "meteor", "runes", "lightning"};
    private final Random rnd = new Random();
    private LivingEntity last;
    private int lastHitTick;
    private double lx, ly, lz;
    private final List<Fx> active = new ArrayList<>();
    private final Anim.Timeline flashTl = new Anim.Timeline(0.45f);
    private final Anim.Timeline confirmTl = new Anim.Timeline(0.3f);

    private static final class Fx {
        String kind;
        double x, y, z;
        int age;
        int life;
    }

    public KillFxModule() {
        super("killfx", Category.ENTITIES);
    }

    @Override
    public void onAttack(Entity target) {
        if (!(target instanceof LivingEntity le)) return;
        if (targets.index == 0 && !(le instanceof Player)) return;
        last = le;
        lastHitTick = mc.player != null ? mc.player.tickCount : 0;
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.level == null) return;
        if (last != null) {
            if (last.isAlive() && !last.isRemoved()) {
                lx = last.getX();
                ly = last.getY();
                lz = last.getZ();
            } else if (mc.player.tickCount - lastHitTick < 60) {
                trigger(lx, ly, lz);
                last = null;
            } else {
                last = null;
            }
            if (last != null && mc.player.tickCount - lastHitTick > 100) last = null;
        }
        Iterator<Fx> it = active.iterator();
        while (it.hasNext()) {
            Fx f = it.next();
            step(f);
            if (++f.age > f.life) it.remove();
        }
    }

    private void trigger(double x, double y, double z) {
        Fx f = new Fx();
        f.kind = effect.index == 0 ? KINDS[rnd.nextInt(KINDS.length)] : effect.get();
        f.x = x;
        f.y = y;
        f.z = z;
        f.life = switch (f.kind) {
            case "meteor" -> 26;
            case "lightning" -> 10;
            default -> 40;
        };
        active.add(f);
        if (flash.value) flashTl.start();
        if (confirm.value) confirmTl.start();
        if (sound.value && volume.value > 0) {
            String s = switch (f.kind) {
                case "angel" -> "block.amethyst_block.chime";
                case "blackhole" -> "entity.enderman.teleport";
                case "meteor" -> "entity.generic.explode";
                case "runes" -> "block.enchantment_table.use";
                default -> "entity.lightning_bolt.impact";
            };
            Compat.playWorld(s, x, y, z, volume.f(), f.kind.equals("angel") ? 1.4f : 0.9f);
        }
    }

    private void p(ParticleOptions o, double x, double y, double z, double vx, double vy, double vz) {
        mc.level.addParticle(o, x, y, z, vx, vy, vz);
    }

    private void step(Fx f) {
        double s = size.value;
        double t = f.age;
        switch (f.kind) {
            case "angel" -> {
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 6; i++) {
                        double u = i / 5.0;
                        double wing = Math.min(1, t / 8.0);
                        double px = f.x + side * (0.2 + u * 1.3 * s * wing);
                        double py = f.y + 1.0 + (Math.sin(u * Math.PI) * 0.9 + u * 0.3) * s * wing + t * 0.03;
                        p(ParticleTypes.END_ROD, px, py, f.z, 0, 0.01, 0);
                    }
                }
                for (int i = 0; i < 6; i++) {
                    double a = t * 0.4 + i * Math.PI / 3;
                    p(ParticleTypes.END_ROD, f.x + Math.cos(a) * 0.3 * s, f.y + 2.3 * s + t * 0.04, f.z + Math.sin(a) * 0.3 * s, 0, 0, 0);
                }
            }
            case "blackhole" -> {
                for (int i = 0; i < 6; i++) {
                    double a = t * 0.5 + i * Math.PI / 3;
                    double r = (2.2 - Math.min(2.0, t * 0.05)) * s;
                    p(ParticleTypes.PORTAL, f.x + Math.cos(a) * r, f.y + 1.0, f.z + Math.sin(a) * r, -Math.cos(a), 0, -Math.sin(a));
                    p(ParticleTypes.SMOKE, f.x + Math.cos(a + 1) * r * 0.5, f.y + 1.0, f.z + Math.sin(a + 1) * r * 0.5, 0, 0, 0);
                }
                if (f.age > 34) {
                    for (int i = 0; i < 14; i++) p(ParticleTypes.PORTAL, f.x, f.y + 1, f.z, (rnd.nextDouble() - 0.5) * 2, rnd.nextDouble(), (rnd.nextDouble() - 0.5) * 2);
                }
            }
            case "meteor" -> {
                double h = Math.max(0, 14 - t * 0.55) * s;
                for (int i = 0; i < 5; i++) {
                    p(ParticleTypes.FLAME, f.x + 0.4 * (i % 2), f.y + h + i * 0.35, f.z + 0.4 * (i % 3) * 0.3, 0, 0.1, 0);
                    p(ParticleTypes.LARGE_SMOKE, f.x, f.y + h + i * 0.4, f.z, 0, 0.05, 0);
                }
                if (f.age >= 24) {
                    for (int i = 0; i < 12; i++) p(ParticleTypes.EXPLOSION, f.x + (rnd.nextDouble() - 0.5) * 2, f.y + rnd.nextDouble(), f.z + (rnd.nextDouble() - 0.5) * 2, 0, 0, 0);
                }
            }
            case "runes" -> {
                int c = color.argb & 0xFFFFFF;
                for (int ring = 0; ring < 2; ring++) {
                    double r = (ring == 0 ? 1.4 : 0.8) * s;
                    for (int i = 0; i < 10; i++) {
                        double a = (ring == 0 ? t : -t) * 0.12 + i * Math.PI / 5;
                        p(Compat.dust(c, 1.0f), f.x + Math.cos(a) * r, f.y + 0.1 + t * 0.02, f.z + Math.sin(a) * r, 0, 0, 0);
                    }
                }
                for (int i = 0; i < 4; i++) p(ParticleTypes.ENCHANT, f.x + (rnd.nextDouble() - 0.5) * 2, f.y + 0.4, f.z + (rnd.nextDouble() - 0.5) * 2, 0, 0.5, 0);
            }
            default -> {
                for (int i = 0; i < 24; i++) {
                    p(ParticleTypes.ELECTRIC_SPARK, f.x + (rnd.nextDouble() - 0.5) * 0.3, f.y + i * 0.5 * s, f.z + (rnd.nextDouble() - 0.5) * 0.3, 0, 0, 0);
                }
                if (f.age == 0) for (int i = 0; i < 16; i++) p(ParticleTypes.END_ROD, f.x, f.y + 0.2, f.z, (rnd.nextDouble() - 0.5), 0.2, (rnd.nextDouble() - 0.5));
            }
        }
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (flashTl.running()) {
            float p = flashTl.progress();
            Draw.fill(g, 0, 0, g.guiWidth(), g.guiHeight(), Draw.argb((1 - p) * 0.28f, color.argb));
        }
        if (confirmTl.running()) {
            float p = confirmTl.progress();
            int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
            int d = (int) (4 + 8 * Anim.outCubic(p));
            int col = Draw.argb((1 - p), 0xFFFFFF);
            for (int i = 3; i < d; i++) {
                Draw.fill(g, cx - i, cy - i, cx - i + 1, cy - i + 1, col);
                Draw.fill(g, cx + i, cy - i, cx + i + 1, cy - i + 1, col);
                Draw.fill(g, cx - i, cy + i, cx - i + 1, cy + i + 1, col);
                Draw.fill(g, cx + i, cy + i, cx + i + 1, cy + i + 1, col);
            }
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0C1020, 0xFF1B2540);
        Draw.rrect(g, px, py + h - 14, w, 14, 0, 0xFF1F3A22);
        int cx = px + w / 2, base = py + h - 16;
        float cycle = (t % 3f) / 3f;
        String kind = effect.index == 0 ? KINDS[(int) (t / 3f) % KINDS.length] : effect.get();
        Draw.rrect(g, cx - 4, base - 20, 8, 20, 2, 0xFF3F7CD9);
        int c = color.argb | 0xFF000000;
        switch (kind) {
            case "angel" -> {
                for (int side = -1; side <= 1; side += 2) {
                    for (int i = 0; i < 8; i++) {
                        float u = i / 7f;
                        Draw.disc(g, (int) (cx + side * (6 + u * 30 * Math.min(1, cycle * 3))), (int) (base - 24 - Math.sin(u * Math.PI) * 18 * Math.min(1, cycle * 3)), 2, Draw.alpha(0xFFFFFFFF, 1 - cycle * 0.6f));
                    }
                }
                Draw.ring(g, cx, (int) (base - 46 - cycle * 6), 8, 1, 0xFFFFE9A0);
            }
            case "blackhole" -> {
                for (int i = 0; i < 14; i++) {
                    float a = t * 3 + i * 0.45f, r = (38 - cycle * 30) * (0.4f + 0.6f * (i / 14f));
                    Draw.disc(g, (int) (cx + Math.cos(a) * r), (int) (base - 14 + Math.sin(a) * r * 0.45f), 2, Draw.alpha(0xFFB06BFF, 0.9f));
                }
                Draw.disc(g, cx, base - 14, 5, 0xFF000000);
            }
            case "meteor" -> {
                float y = base - 80 + cycle * 70;
                for (int i = 0; i < 10; i++) Draw.disc(g, (int) (cx + 20 - cycle * 20 + i * 2), (int) (y - i * 4), 4 - i / 3, Draw.alpha(0xFFFF8A3C, 1 - i / 10f));
                if (cycle > 0.85f) Draw.ring(g, cx, base, (int) ((cycle - 0.85f) * 200), 2, 0xFFFFC53D);
            }
            case "runes" -> {
                for (int r = 0; r < 2; r++) {
                    for (int i = 0; i < 12; i++) {
                        float a = (r == 0 ? t : -t) * 2 + i * 0.52f, rad = r == 0 ? 36 : 20;
                        Draw.disc(g, (int) (cx + Math.cos(a) * rad), (int) (base - 2 + Math.sin(a) * rad * 0.28f), 2, c);
                    }
                }
            }
            default -> {
                if (cycle < 0.35f) {
                    int bx = cx;
                    int by = py;
                    for (int i = 0; i < 9; i++) {
                        int nx = bx + (int) (Math.sin(i * 12.9f + t * 30) * 9);
                        int ny = py + (base - py) * (i + 1) / 9;
                        Draw.line(g, bx, by, nx, ny, 0xFFFFFFFF);
                        Draw.line(g, bx + 1, by, nx + 1, ny, Draw.alpha(0xFF9FB8FF, 0.6f));
                        bx = nx;
                        by = ny;
                    }
                }
            }
        }
        if (cycle < 0.08f) Draw.fill(g, px, py, px + w, py + h, Draw.argb(0.25f * (1 - cycle / 0.08f), c));
    }
}
