package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class KnivesModule extends Module {
    public final Setting.Mode style = add(new Setting.Mode("style", 0, "karambit", "butterfly"));
    public final Setting.Mode material = add(new Setting.Mode("material", 0, "glass", "steel", "outline"));
    public final Setting.Color color = add(new Setting.Color("color", 0xFFB06BFF));
    final Setting.Num size = add(new Setting.Num("size", 1.6, 0.8, 3.0, 0.1));
    final Setting.Bool onlySwords = add(new Setting.Bool("only_swords", true));
    final Setting.Bool idle = add(new Setting.Bool("idle_anim", true));
    final Setting.Bool model3d = add(new Setting.Bool("model3d", true));
    final Setting.Bool hudOverlay = add(new Setting.Bool("hud_overlay", false));
    private final Set<ItemStack> tracked = Collections.newSetFromMap(new IdentityHashMap<>());
    private static final String[] STYLE_IDS = {"karambit", "butterfly"};
    private static final String[] MAT_IDS = {"glass", "steel", "outline"};
    private final Anim.Timeline swing = new Anim.Timeline(0.55f);
    private final Anim.Timeline inspect = new Anim.Timeline(1.8f);
    private boolean wasSwinging, wasKey;

    public KnivesModule() {
        super("knives", Category.ENTITIES);
    }

    @Override
    public void onAttack(Entity target) {
        swing.start();
    }

    @Override
    public void onDisable() {
        restoreAll();
    }

    private void restoreAll() {
        for (ItemStack st : tracked) {
            Compat.resetModel(st);
            Compat.clearTint(st);
        }
        tracked.clear();
    }

    private int frame() {
        if (inspect.running()) return ((int) (inspect.progress() * 32)) % 16;
        if (swing.running()) return ((int) (swing.progress() * 16)) % 16;
        return 0;
    }

    private void apply3d() {
        if (!model3d.value || mc.player == null || mc.screen instanceof AbstractContainerScreen<?>) {
            restoreAll();
            return;
        }
        String name = "knife_" + STYLE_IDS[style.index] + "_" + MAT_IDS[material.index] + "_f" + String.format("%02d", frame());
        ItemStack main = mc.player.getMainHandItem();
        java.util.List<ItemStack> all = new ArrayList<>();
        for (int i = 0; i < 9; i++) all.add(mc.player.getInventory().getItem(i));
        all.add(mc.player.getOffhandItem());
        Set<ItemStack> want = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ItemStack st : all) {
            if (st.isEmpty()) continue;
            boolean w = onlySwords.value ? st.is(ItemTags.SWORDS) : st == main;
            if (!w) continue;
            if (!tracked.contains(st) && (Compat.hasTint(st) || !Compat.hasDefaultModel(st))) continue; // nie psujemy cudzych modeli
            want.add(st);
            Compat.setModel(st, name);
            Compat.setTint(st, color.argb);
            tracked.add(st);
        }
        java.util.Iterator<ItemStack> it = tracked.iterator();
        while (it.hasNext()) {
            ItemStack st = it.next();
            if (!want.contains(st)) {
                Compat.resetModel(st);
                Compat.clearTint(st);
                it.remove();
            }
        }
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;
        boolean s = mc.player.swinging;
        if (s && !wasSwinging) swing.start();
        wasSwinging = s;
        if (mc.screen == null) {
            boolean k = Compat.keyDown(GLFW.GLFW_KEY_V);
            if (k && !wasKey) inspect.start();
            wasKey = k;
        }
        apply3d();
    }

    private boolean holding() {
        if (mc.player == null) return false;
        ItemStack st = mc.player.getMainHandItem();
        return !onlySwords.value || st.is(ItemTags.SWORDS);
    }

    /** Rysuje noz (karambit albo motylek) wycentrowany w (cx, cy). open: 0..1 otwarcie rekojesci motylka. */
    public static void drawKnife(GuiGraphics g, int styleIdx, int mat, int color, float cx, float cy, float rot, float scale, float open) {
        int accent = color | 0xFF000000;
        Shapes.Poly[] polys;
        int[] kinds; // 0 = ostrze, 1 = rekojesc
        if (styleIdx == 0) {
            polys = new Shapes.Poly[]{
                    Shapes.karambitHandle().transform(-18, 24, rot, scale, cx, cy),
                    Shapes.karambitBlade().transform(-18, 24, rot, scale, cx, cy)};
            kinds = new int[]{1, 0};
        } else {
            float ang = (float) (Math.PI * 0.85 * open);
            polys = new Shapes.Poly[]{
                    Shapes.butterflyHandle(true).transform(0, 0, -ang, 1, 0, 0).transform(0, 20, rot, scale, cx, cy),
                    Shapes.butterflyHandle(false).transform(0, 0, ang, 1, 0, 0).transform(0, 20, rot, scale, cx, cy),
                    Shapes.butterflyBlade().transform(0, 20, rot, scale, cx, cy)};
            kinds = new int[]{1, 1, 0};
        }
        for (int i = 0; i < polys.length; i++) {
            Shapes.Poly p = polys[i];
            boolean blade = kinds[i] == 0;
            switch (mat) {
                case 0 -> { // szklo
                    int top = blade ? Draw.argb(150, 240, 245, 255) : Draw.withAlpha(Draw.lerp(accent, 0xFFFFFFFF, 0.25f), 120);
                    int bot = blade ? Draw.withAlpha(Draw.lerp(accent, 0xFFFFFFFF, 0.35f), 70) : Draw.withAlpha(accent, 150);
                    Shapes.fill(g, p, top, bot);
                    Shapes.outline(g, p, Draw.argb(blade ? 235 : 200, 255, 255, 255), 1);
                }
                case 1 -> { // stal
                    Shapes.fill(g, p, blade ? 0xFFF1F4FA : 0xFF2A2833, blade ? 0xFF6D7589 : 0xFF14131A);
                    Shapes.outline(g, p, blade ? 0xFFFFFFFF : accent, 1);
                }
                default -> Shapes.outline(g, p, accent, 2);
            }
        }
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (!hudOverlay.value || !holding()) return;
        float t = Anim.time();
        float s = size.f();
        float cx = g.guiWidth() - 90 * s * 0.8f - 24;
        float cy = g.guiHeight() - 80 * s * 0.8f + 10;
        float rot = -0.55f + (idle.value ? 0.06f * (float) Math.sin(t * 1.6f) : 0f);
        float open = style.index == 1 ? 0.55f + (idle.value ? 0.05f * (float) Math.sin(t * 1.6f) : 0f) : 0f;
        float dy = 0;
        if (swing.running()) {
            float p = Anim.outCubic(swing.progress());
            rot += (float) (Math.PI * 2 * p);
            dy -= 14 * (float) Math.sin(swing.progress() * Math.PI);
            if (style.index == 1) open = 0.55f + 0.45f * (float) Math.sin(swing.progress() * Math.PI);
        }
        if (inspect.running()) {
            float p = Anim.inOutCubic(inspect.progress());
            rot += (float) (Math.PI * 4 * p);
            cy -= 40 * (float) Math.sin(inspect.progress() * Math.PI);
            cx -= 60 * (float) Math.sin(inspect.progress() * Math.PI);
            if (style.index == 1) open = Anim.clamp01(0.55f + 0.45f * (float) Math.sin(inspect.progress() * Math.PI * 4));
        }
        drawKnife(g, style.index, material.index, color.argb, cx, cy + dy, rot, 1.6f * s / 1.6f * 1.2f, open);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0B0E1A, 0xFF1B1F38);
        float cycle = (t % 4f) / 4f;
        float rot = -0.55f + 0.1f * (float) Math.sin(t * 1.6f);
        float open = style.index == 1 ? 0.55f : 0f;
        if (cycle > 0.55f) {
            float p = (cycle - 0.55f) / 0.45f;
            rot += (float) (Math.PI * 2 * Anim.inOutCubic(p));
            if (style.index == 1) open = 0.3f + 0.7f * (float) Math.sin(p * Math.PI);
        }
        drawKnife(g, style.index, material.index, color.argb, px + w / 2f, py + h / 2f + 4, rot, Math.min(1.1f, h / 110f), open);
    }
}
