package pl.win.client.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Cienka podstawa ekranow moda. Tlumaczy wejscie z API 1.21.4 na proste metody,
 * tak aby caly wspolny kod nie zalezal od wersji gry.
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
    public boolean mouseClicked(double x, double y, int button) {
        return onClick(x, y, button) || super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return onRelease(x, y, button) || super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return onDrag(x, y, button, dx, dy) || super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        return onScroll(x, y, sy) || super.mouseScrolled(x, y, sx, sy);
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        return onKey(key, scancode, modifiers) || super.keyPressed(key, scancode, modifiers);
    }

    @Override
    public boolean charTyped(char c, int modifiers) {
        return onChar(c) || super.charTyped(c, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
