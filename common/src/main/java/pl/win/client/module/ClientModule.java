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

public class ClientModule extends Module {
    public final Setting.Mode uiMode = add(new Setting.Mode("ui_mode", 0, "glass", "normal"));
    public final Setting.Num radius = add(new Setting.Num("radius", 8, 2, 14, 1).suffix(" px"));
    public final Setting.Color accent = add(new Setting.Color("accent", 0xFFB06BFF));
    public final Setting.Mode language = add(new Setting.Mode("language", 0, "pl", "en"));
    public final Setting.Mode menuKey = add(new Setting.Mode("menu_key", 0, "RSHIFT", "INSERT", "RCTRL", "GRAVE", "HOME"));
    public final Setting.Bool uiSounds = add(new Setting.Bool("ui_sounds", true));
    public final Setting.Num uiVolume = add(new Setting.Num("ui_volume", 0.6, 0.0, 1.0, 0.05));
    public final Setting.Bool openAnim = add(new Setting.Bool("open_anim", true));
    private boolean wasKey;
    private String appliedLang = "";

    public ClientModule() {
        super("client", Category.CLIENT);
        notify = false;
    }

    @Override
    public boolean alwaysOn() {
        return true;
    }

    @Override
    public boolean hasPreview() {
        return false;
    }

    public boolean glassMode() {
        return uiMode.index == 0;
    }

    public void setLanguage(String l) {
        for (int i = 0; i < language.modes.length; i++) if (language.modes[i].equals(l)) language.index = i;
        I18n.setLang(l);
        appliedLang = l;
        pl.win.client.core.Config.markDirty();
    }

    public void cycleLanguage() {
        language.next();
        setLanguage(language.get());
    }

    public int menuKeyCode() {
        return switch (menuKey.index) {
            case 1 -> GLFW.GLFW_KEY_INSERT;
            case 2 -> GLFW.GLFW_KEY_RIGHT_CONTROL;
            case 3 -> GLFW.GLFW_KEY_GRAVE_ACCENT;
            case 4 -> GLFW.GLFW_KEY_HOME;
            default -> GLFW.GLFW_KEY_RIGHT_SHIFT;
        };
    }

    @Override
    public void onAlwaysTick() {
        if (!language.get().equals(appliedLang)) {
            I18n.setLang(language.get());
            appliedLang = language.get();
        }
        boolean down = Compat.keyDown(menuKeyCode());
        if (down && !wasKey && mc.screen == null && mc.player != null) {
            click(1.2f);
            mc.setScreen(new ClickGui());
        }
        wasKey = down;
    }

    /** Dzwiek klikniecia w menu. */
    public static void click(float pitch) {
        ClientModule c = pl.win.client.core.ModuleManager.client;
        if (c != null && c.uiSounds.value && c.uiVolume.value > 0) {
            Compat.playUi("ui.button.click", pitch, c.uiVolume.f());
        }
    }

    public static void tick(float pitch, float vol) {
        ClientModule c = pl.win.client.core.ModuleManager.client;
        if (c != null && c.uiSounds.value && c.uiVolume.value > 0) {
            Compat.playUi("block.note_block.hat", pitch, vol * c.uiVolume.f());
        }
    }
}
