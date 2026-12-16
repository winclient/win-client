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

public class SoundFxModule extends Module {
    final Setting.Bool walking = add(new Setting.Bool("walking", true));
    final Setting.Mode walkStyle = add(new Setting.Mode("walk_style", 0, "crystal", "soft", "snow", "bell"));
    final Setting.Bool hits = add(new Setting.Bool("hits", true));
    final Setting.Mode hitStyle = add(new Setting.Mode("hit_style", 0, "chime", "pling", "bell", "bit"));
    final Setting.Bool jumping = add(new Setting.Bool("jumping", true));
    final Setting.Num volume = add(new Setting.Num("volume", 0.5, 0.0, 1.0, 0.05));
    private double acc, lastX, lastZ;
    private boolean wasGround = true;
    private final Random rnd = new Random();

    public SoundFxModule() {
        super("soundfx", Category.CLIENT);
    }

    @Override
    public void onTick() {
        Player p = mc.player;
        if (p == null) return;
        double dx = p.getX() - lastX, dz = p.getZ() - lastZ;
        lastX = p.getX();
        lastZ = p.getZ();
        if (p.onGround() && !p.isInWater()) {
            acc += Math.sqrt(dx * dx + dz * dz);
            double stride = p.isSprinting() ? 1.1 : 0.8;
            if (walking.value && acc >= stride) {
                acc = 0;
                String s = switch (walkStyle.index) {
                    case 1 -> "block.amethyst_block.step";
                    case 2 -> "block.snow.step";
                    case 3 -> "block.note_block.bell";
                    default -> "block.amethyst_block.chime";
                };
                Compat.playUi(s, 1.5f + rnd.nextFloat() * 0.4f, volume.f() * 0.35f);
            }
        }
        if (jumping.value && wasGround && !p.onGround() && p.getDeltaMovement().y > 0.2) {
            Compat.playUi("block.amethyst_block.resonate", 1.6f, volume.f() * 0.4f);
        }
        wasGround = p.onGround();
    }

    @Override
    public void onAttack(net.minecraft.world.entity.Entity target) {
        if (!hits.value) return;
        String s = switch (hitStyle.index) {
            case 1 -> "block.note_block.pling";
            case 2 -> "block.note_block.bell";
            case 3 -> "block.note_block.bit";
            default -> "block.amethyst_block.chime";
        };
        Compat.playUi(s, 1.2f + rnd.nextFloat() * 0.5f, volume.f() * 0.6f);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0C1020, 0xFF1B2540);
        int cy = py + h / 2;
        for (int i = 0; i < 18; i++) {
            float amp = (float) Math.abs(Math.sin(t * 5 + i * 0.6f)) * (0.4f + 0.6f * (float) Math.abs(Math.sin(t * 1.3f + i)));
            int bh = (int) (4 + amp * 28);
            int x = px + 12 + i * ((w - 24) / 18);
            Draw.rrect(g, x, cy - bh / 2, 3, bh, 1, Draw.lerp(Theme.accent(), Theme.accent2(), i / 18f));
        }
    }
}
