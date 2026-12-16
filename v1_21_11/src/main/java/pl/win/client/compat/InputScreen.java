package pl.win.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Cienka podstawa ekranow moda. Tlumaczy wejscie z API 1.21.11 (zdarzenia MouseButtonEvent,
 * KeyEvent, CharacterEvent) na proste metody, wspolne z wersja 1.21.4.
 */
public abstract class InputScreen extends Screen {
    protected final Minecraft mc = Minecraft.getInstance();

    protected InputScreen(String title) {
        super(Component.literal(title));
    }

    protected abstract void draw(GuiGraphics g, int mouseX, int mouseY, float partial);
    protected boolean onClick(double x, double y, int button) { return false; }
    protected boolean onRelease(double x, double y, int button) { return false; }
    protected boolean onDrag(double x, double y, int button, double dx, double dy) { return false; }
    protected boolean onScroll(double x, double y, double amount) { return false; }
    protected boolean onKey(int key, int scancode, int modifiers) { return false; }
    protected boolean onChar(int codepoint) { return false; }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        draw(g, mouseX, mouseY, partial);
    }

    // Wlasne tlo (bez rozmycia vanilla), rysujemy je sami w draw().
    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {}

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return onClick(event.x(), event.y(), event.button()) || super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return onRelease(event.x(), event.y(), event.button()) || super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        return onDrag(event.x(), event.y(), event.button(), dx, dy) || super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        return onScroll(x, y, sy) || super.mouseScrolled(x, y, sx, sy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return onKey(event.key(), event.scancode(), event.modifiers()) || super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return onChar(event.codepoint()) || super.charTyped(event);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
