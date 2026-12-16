package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;
import pl.win.client.compat.Compat;
import pl.win.client.core.Category;
import pl.win.client.core.FakeStand;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Dekoracje z wlasnymi modelami 3D: aureola, korona, czapka Mikolaja, skrzydla (3 style) + orbita i slad. */
public class CosmeticsModule extends Module {
    static final String[] WINGS = {"angel", "demon", "fairy"};
    final Setting.Bool halo = add(new Setting.Bool("halo", true));
    final Setting.Bool crown = add(new Setting.Bool("crown", false));
    final Setting.Bool santa = add(new Setting.Bool("santa_hat", false));
    final Setting.Bool wings = add(new Setting.Bool("wings", false));
    final Setting.Mode wingStyle = add(new Setting.Mode("wing_style", 0, WINGS));
    final Setting.Bool orbit = add(new Setting.Bool("orbit", false));
    final Setting.Bool trail = add(new Setting.Bool("trail", false));
    final Setting.Color color = add(new Setting.Color("color", 0xFFFFD24D));
    final Setting.Num yOffset = add(new Setting.Num("y_offset", 0.0, -0.5, 0.5, 0.01));
    private final Map<String, FakeStand> stands = new HashMap<>();
    private final Random rnd = new Random();

    public CosmeticsModule() {
        super("cosmetics", Category.ENTITIES);
    }

    private ParticleOptions dust(float s) {
        return Compat.dust(Theme.christmas() ? 0xE5484D : color.argb & 0xFFFFFF, s);
    }

    private void removeAll() {
        if (mc.level != null) for (FakeStand s : stands.values()) s.removeFrom(mc.level);
        stands.clear();
    }

    @Override
    public void onDisable() {
        removeAll();
    }

    private void sync(String key, boolean want, String model, boolean tinted, Player p, double y, float yaw) {
        FakeStand s = stands.get(key);
        if (!want) {
            if (s != null) { s.removeFrom(mc.level); stands.remove(key); }
            return;
        }
        if (s != null && (s.isRemoved() || s.level() != mc.level)) { stands.remove(key); s = null; }
        if (s == null) {
            s = new FakeStand(mc.level, Compat.modelStack(model, color.argb, tinted));
            s.place(p.getX(), y, p.getZ(), yaw);
            s.addTo(mc.level);
            stands.put(key, s);
        }
        Compat.setModel(s.head, model);
        if (tinted) Compat.setTint(s.head, Theme.christmas() ? 0xE5484D : color.argb);
        s.place(p.getX(), y, p.getZ(), yaw);
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.level == null) { stands.clear(); return; }
        Player p = mc.player;
        boolean third = !mc.options.getCameraType().isFirstPerson();
        double y = p.getY() + 0.0625 + yOffset.value - (p.isCrouching() ? 0.2 : 0.0);
        float yaw = p.yBodyRot;
        int fr = (p.tickCount / 3) % 4;
        sync("halo", third && halo.value, "halo", true, p, y, yaw);
        sync("crown", third && crown.value, "crown", true, p, y, yaw);
        sync("santa", third && (santa.value || Theme.christmas()), "santa_hat", false, p, y, yaw);
        sync("wings", third && wings.value, "wings_" + WINGS[wingStyle.index] + "_f" + fr, false, p, y, yaw);
        int tk = p.tickCount;
        if (mc.isPaused()) return;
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
            int[] wc = {0xFFFFFFFF, 0xFF961426, 0xFFFFAFE8};
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 1; i <= 6; i++) {
                    float u = i / 6f;
                    float flap = (float) Math.sin(t * 4) * 3;
                    Draw.disc(g, (int) (cx + side * (8 + u * 28 + flap)), (int) (by - 34 - Math.sin(u * 2.4) * 16), 2, wc[wingStyle.index]);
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
