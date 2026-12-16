package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;
import pl.win.client.compat.Compat;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.I18n;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.gui.ClickGui;
import pl.win.client.gui.WinTitleScreen;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;
import java.util.Random;

public class TitleModule extends Module {
    public final Setting.Mode planet = add(new Setting.Mode("planet", 0, "aurora", "moon", "mars", "neon"));
    public final Setting.Num planetSpeed = add(new Setting.Num("planet_speed", 1.0, 0.0, 4.0, 0.1));
    public final Setting.Bool crown = add(new Setting.Bool("crown", true));
    public final Setting.Bool knife = add(new Setting.Bool("knife", true));
    public final Setting.Mode knifeStyle = add(new Setting.Mode("knife_style", 0, "karambit", "butterfly"));
    public final Setting.Bool stars = add(new Setting.Bool("stars", true));

    public TitleModule() {
        super("title", Category.CLIENT);
        notify = false;
    }

    @Override
    public void onAlwaysTick() {
        if (enabled && mc.screen != null && mc.screen.getClass() == TitleScreen.class) {
            mc.setScreen(new WinTitleScreen());
        }
    }

    @Override
    public void onEnable() {
        if (mc.level == null && mc.screen != null && mc.screen.getClass() == TitleScreen.class) {
            mc.setScreen(new WinTitleScreen());
        }
    }

    @Override
    public boolean hasPreview() {
        return false;
    }
}
