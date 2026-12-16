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

public class WatermarkModule extends Module {
    final Setting.Bool showFps = add(new Setting.Bool("show_fps", true));
    final Setting.Bool showTime = add(new Setting.Bool("show_time", true));
    final Setting.Num x = add(new Setting.Num("pos_x", 6, 0, 400, 1));
    final Setting.Num y = add(new Setting.Num("pos_y", 6, 0, 300, 1));
    private int frames, fps;
    private long sec = System.currentTimeMillis();

    public WatermarkModule() {
        super("watermark", Category.HUD);
    }

    int fps() {
        return fps;
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        frames++;
        if (System.currentTimeMillis() - sec >= 1000) {
            fps = frames;
            frames = 0;
            sec = System.currentTimeMillis();
        }
        StringBuilder sb = new StringBuilder();
        if (showFps.value) sb.append("  ").append(fps).append(" fps");
        if (showTime.value) sb.append("  ").append(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")));
        String tail = sb.toString();
        int w = 24 + Draw.width("WIN") + Draw.width(tail) + 10;
        int h = 18;
        int px = x.i(), py = y.i();
        Draw.panel(g, px, py, w, h, Math.min(Theme.radius() + 2, h / 2), 1f);
        Draw.disc(g, px + 10, py + h / 2, 3, Theme.accent());
        Draw.text(g, "WIN", px + 18, py + 5, Theme.accent2(), true);
        Draw.text(g, tail, px + 18 + Draw.width("WIN"), py + 5, Theme.DIM, false);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.panel(g, px + w / 2 - 50, py + h / 2 - 9, 100, 18, 9, 1f);
        Draw.disc(g, px + w / 2 - 40, py + h / 2, 3, Theme.accent());
        Draw.text(g, "WIN  144 fps  21:37", px + w / 2 - 32, py + h / 2 - 4, Theme.TEXT, false);
    }
}
