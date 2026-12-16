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

public class PotionsModule extends Module {
    final Setting.Bool compact = add(new Setting.Bool("compact", false));
    final Setting.Num x = add(new Setting.Num("pos_x", 110, 0, 500, 1));

    public PotionsModule() {
        super("potions", Category.HUD);
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (mc.player == null) return;
        List<MobEffectInstance> list = new ArrayList<>(mc.player.getActiveEffects());
        if (list.isEmpty()) return;
        list.sort(Comparator.comparingInt(MobEffectInstance::getDuration).reversed());
        int px = x.i();
        int py = 6;
        for (MobEffectInstance e : list) {
            String name = e.getEffect().value().getDisplayName().getString();
            if (e.getAmplifier() > 0) name += " " + (e.getAmplifier() + 1);
            int secs = e.getDuration() / 20;
            String time = e.isInfiniteDuration() ? "inf" : String.format("%d:%02d", secs / 60, secs % 60);
            int w = Draw.width(name) + Draw.width(time) + 26;
            int h = compact.value ? 14 : 18;
            Draw.panel(g, px, py, w, h, Math.min(h / 2, Theme.radius()), 1f);
            Draw.text(g, name, px + 8, py + (h - 8) / 2, Theme.TEXT, false);
            Draw.textRight(g, time, px + w - 8, py + (h - 8) / 2, e.getDuration() < 200 ? Theme.RED : Theme.DIM, false);
            py += h + 3;
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        String[] n = {"Speed II", "Strength", "Regeneration"};
        for (int i = 0; i < 3; i++) {
            int bw = 100, bx = px + w / 2 - bw / 2, by = py + h / 2 - 28 + i * 20;
            Draw.panel(g, bx, by, bw, 16, 8, 1f);
            Draw.text(g, n[i], bx + 8, by + 4, Theme.TEXT, false);
            Draw.textRight(g, (3 - i) + ":" + String.format("%02d", (int) (59 - (t * 3) % 59)), bx + bw - 8, by + 4, Theme.DIM, false);
        }
    }
}
