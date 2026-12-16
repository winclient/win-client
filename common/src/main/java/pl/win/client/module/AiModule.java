package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.gui.AiScreen;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;

/** Ustawienia wbudowanego asystenta AI (okno czatu otwierasz z menu albo klawiszem K). */
public class AiModule extends Module {
    public final Setting.Mode provider = add(new Setting.Mode("provider", 0, "anthropic", "openai"));
    public final Setting.Text apiKey = add(new Setting.Text("api_key", "", "sk-..."));
    public final Setting.Text model = add(new Setting.Text("model", "claude-sonnet-5-5", "claude-sonnet-5-5 / gpt-4o-mini"));
    public final Setting.Text endpoint = add(new Setting.Text("endpoint", "https://api.openai.com/v1", "https://api.openai.com/v1"));
    private boolean wasK;

    public AiModule() {
        super("ai", Category.CLIENT);
        notify = false;
        action("open_chat", () -> mc.setScreen(new AiScreen(mc.screen)));
    }

    @Override
    public void onTick() {
        if (mc.screen == null && mc.player != null) {
            boolean k = pl.win.client.compat.Compat.keyDown(org.lwjgl.glfw.GLFW.GLFW_KEY_K);
            if (k && !wasK) mc.setScreen(new AiScreen(null));
            wasK = k;
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0C1020, 0xFF1B2540);
        int bx = px + 14, bw = w - 28;
        Draw.rrect(g, bx, py + 14, bw * 3 / 4, 22, 8, Draw.withAlpha(Theme.accent(), 90));
        Draw.text(g, "wlacz aurora", bx + 8, py + 21, Theme.TEXT, false);
        float p = Anim.clamp01((t % 4f) / 1.2f);
        Draw.rrect(g, px + w - 14 - bw * 3 / 4, py + 44, bw * 3 / 4, 22, 8, Draw.alpha(0x66FFFFFF, p));
        Draw.text(g, "Aurora ON", px + w - 6 - bw * 3 / 4, py + 51, Draw.alpha(Theme.TEXT, p), false);
    }
}
