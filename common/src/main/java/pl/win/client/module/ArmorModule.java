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

public class ArmorModule extends Module {
    final Setting.Bool showHand = add(new Setting.Bool("show_hand", true));
    final Setting.Bool vertical = add(new Setting.Bool("vertical", false));
    final Setting.Num y = add(new Setting.Num("pos_y", 44, 0, 300, 1));

    public ArmorModule() {
        super("armor", Category.HUD);
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (mc.player == null) return;
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
        List<ItemStack> items = new ArrayList<>();
        for (int i = 0; i < slots.length; i++) {
            if (i >= 4 && !showHand.value) break;
            ItemStack st = mc.player.getItemBySlot(slots[i]);
            if (!st.isEmpty()) items.add(st);
        }
        if (items.isEmpty()) return;
        int n = items.size();
        int slot = 20;
        int w = vertical.value ? slot + 6 : n * slot + 6;
        int h = vertical.value ? n * slot + 6 : slot + 6;
        int px = g.guiWidth() / 2 - w / 2;
        int py = vertical.value ? y.i() : g.guiHeight() - 82;
        if (vertical.value) px = g.guiWidth() - w - 6;
        Draw.panel(g, px, py, w, h, Math.min(Theme.radius(), 8), 1f);
        for (int i = 0; i < n; i++) {
            int ix = px + 3 + (vertical.value ? 0 : i * slot) + 2;
            int iy = py + 3 + (vertical.value ? i * slot : 0) + 2;
            g.renderItem(items.get(i), ix, iy);
            g.renderItemDecorations(Draw.font(), items.get(i), ix, iy);
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        int bw = 4 * 20 + 6;
        Draw.panel(g, px + w / 2 - bw / 2, py + h / 2 - 13, bw, 26, 8, 1f);
        for (int i = 0; i < 4; i++) {
            int cx = px + w / 2 - bw / 2 + 12 + i * 20;
            float p = 0.5f + 0.5f * (float) Math.sin(t * 2 + i);
            Draw.rrect(g, cx - 5, py + h / 2 - 5, 10, 10, 3, Draw.lerp(0xFF5C5C7A, Theme.accent(), p));
        }
    }
}
