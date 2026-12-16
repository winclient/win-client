package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.I18n;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class InfoModule extends Module {
    final Setting.Bool coords = add(new Setting.Bool("show_coords", true));
    final Setting.Bool speed = add(new Setting.Bool("show_speed", true));
    final Setting.Bool ping = add(new Setting.Bool("show_ping", true));
    final Setting.Bool biome = add(new Setting.Bool("show_biome", false));
    final Setting.Num x = add(new Setting.Num("pos_x", 6, 0, 400, 1));
    final Setting.Bool bottom = add(new Setting.Bool("bottom_left", true));
    private double lastX, lastZ;
    private float bps;

    public InfoModule() {
        super("info", Category.HUD);
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;
        double dx = mc.player.getX() - lastX, dz = mc.player.getZ() - lastZ;
        bps += ((float) (Math.sqrt(dx * dx + dz * dz) * 20) - bps) * 0.25f;
        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (mc.player == null) return;
        List<String[]> rows = new ArrayList<>();
        if (speed.value) rows.add(new String[]{"bps", String.format(java.util.Locale.ROOT, "%.1f", bps)});
        if (ping.value && mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            rows.add(new String[]{"ping", info != null ? info.getLatency() + " ms" : "-"});
        }
        if (coords.value) {
            rows.add(new String[]{"xyz", (int) mc.player.getX() + ", " + (int) mc.player.getY() + ", " + (int) mc.player.getZ()});
        }
        if (biome.value && mc.level != null) {
            var b = mc.level.getBiome(BlockPos.containing(mc.player.position()));
            String bn = b.unwrapKey().map(Object::toString).orElse("?");
            int sl = bn.lastIndexOf("/ ");
            if (sl >= 0) bn = bn.substring(sl + 2).replace("]", "").replace("minecraft:", "");
            rows.add(new String[]{"biome", bn});
        }
        if (rows.isEmpty()) return;
        int h = rows.size() * 11 + 8;
        int w = 0;
        for (String[] r : rows) w = Math.max(w, Draw.width(r[0]) + Draw.width(r[1]) + 22);
        int px = x.i();
        int py = bottom.value ? g.guiHeight() - h - 6 : 30;
        Draw.panel(g, px, py, w, h, Math.min(Theme.radius(), 8), 1f);
        int yy = py + 5;
        for (String[] r : rows) {
            Draw.text(g, r[0] + ":", px + 6, yy, Theme.DIM, false);
            Draw.textRight(g, r[1], px + w - 6, yy, Theme.TEXT, false);
            yy += 11;
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        int bw = 110, bh = 40;
        int bx = px + w / 2 - bw / 2, by = py + h / 2 - bh / 2;
        Draw.panel(g, bx, by, bw, bh, 8, 1f);
        Draw.text(g, "bps:", bx + 6, by + 6, Theme.DIM, false);
        Draw.textRight(g, String.format(java.util.Locale.ROOT, "%.1f", 4.3f + 1.2f * (float) Math.sin(t * 2)), bx + bw - 6, by + 6, Theme.TEXT, false);
        Draw.text(g, "ping:", bx + 6, by + 17, Theme.DIM, false);
        Draw.textRight(g, "23 ms", bx + bw - 6, by + 17, Theme.GREEN, false);
        Draw.text(g, "xyz:", bx + 6, by + 28, Theme.DIM, false);
        Draw.textRight(g, "2014, 71, 260", bx + bw - 6, by + 28, Theme.TEXT, false);
    }
}
