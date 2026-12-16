package pl.win.client.core;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import pl.win.client.render.Toasts;

import java.util.ArrayList;
import java.util.List;

/** Bazowa klasa modulu wizualnego. */
public abstract class Module {
    protected final Minecraft mc = Minecraft.getInstance();

    public final String id;
    public final Category category;
    public boolean enabled;
    public final List<Setting> settings = new ArrayList<>();
    public final Anim.Smooth toggleAnim = new Anim.Smooth(0, 16);
    /** Przyciski akcji w panelu ustawien (np. poprzedni / nastepny utwor). */
    public final List<Action> actions = new ArrayList<>();

    public record Action(String id, Runnable run) {
        public String label() {
            return I18n.tr("action." + id);
        }
    }

    protected void action(String id, Runnable r) {
        actions.add(new Action(id, r));
    }

    /** Pokaz powiadomienie po przelaczeniu. */
    public boolean notify = true;

    /** Klawisz przelaczajacy modul (ustawiany w menu). */
    public final Setting.Key bind = new Setting.Key("bind", 0);
    private boolean bindWas;

    protected Module(String id, Category category) {
        this.id = id;
        this.category = category;
        bind.owner = id;
        bind.visible = () -> !alwaysOn();
    }

    /** Sprawdza klawisz modulu (tylko gdy zaden ekran nie jest otwarty). */
    public final void pollBind() {
        if (bind.value <= 0 || mc.screen != null || alwaysOn()) { bindWas = false; return; }
        boolean d = pl.win.client.compat.Compat.keyDown(bind.value);
        if (d && !bindWas) toggle();
        bindWas = d;
    }

    protected <T extends Setting> T add(T s) {
        s.owner = id;
        settings.add(s);
        return s;
    }

    /** Klawisz zawsze na koncu listy ustawien. */
    public final void finishSettings() {
        settings.remove(bind);
        settings.add(bind);
    }

    public String name() {
        return I18n.tr("module." + id);
    }

    public String description() {
        return I18n.tr("module." + id + ".desc");
    }

    public void toggle() {
        setEnabled(!enabled);
    }

    public void setEnabled(boolean e) {
        if (e == enabled) return;
        enabled = e;
        toggleAnim.set(e ? 1 : 0);
        try {
            if (e) onEnable(); else onDisable();
        } catch (Throwable t) {
            t.printStackTrace();
        }
        if (notify) Toasts.push(name(), e);
        Config.markDirty();
    }

    /** Wywolywane po wczytaniu configu - ustawia stan bez powiadomien. */
    public void restore(boolean e) {
        enabled = e;
        toggleAnim.snap(e ? 1 : 0);
        if (e) {
            try { onEnable(); } catch (Throwable t) { t.printStackTrace(); }
        }
    }

    public void onEnable() {}

    public void onDisable() {}

    /** Tick klienta - tylko gdy modul wlaczony. */
    public void onTick() {}

    /** Rysowanie w HUD - tylko gdy modul wlaczony i gra bez ekranu. */
    public void onHud(GuiGraphics g, float partial) {}

    /** Wywolywane niezaleznie od stanu modulu (np. nasluch klawiszy). */
    public void onAlwaysTick() {}

    /** Linia stanu pokazywana w panelu ustawien (np. aktualny utwor). */
    public String status() {
        return null;
    }

    /** Modul stale wlaczony (np. ustawienia klienta) - bez przelacznika w menu. */
    public boolean alwaysOn() {
        return false;
    }

    /** Gracz uderzyl encje (zdarzenie klienckie). */
    public void onAttack(net.minecraft.world.entity.Entity target) {}

    public boolean hasPreview() {
        return true;
    }

    /** Animowany podglad efektu w menu. */
    public void drawPreview(GuiGraphics g, int x, int y, int w, int h, float t) {
        pl.win.client.render.Draw.textCentered(g, name(), x + w / 2, y + h / 2 - 4, 0xFFFFFFFF, true);
    }
}
