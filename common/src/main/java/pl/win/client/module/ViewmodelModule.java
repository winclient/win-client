package pl.win.client.module;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.InteractionHand;
import pl.win.client.core.Category;
import pl.win.client.core.Module;
import pl.win.client.core.ModuleManager;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;

/** Viewmodel: pozycja, rozmiar i obrot reki z przedmiotem (uzywany przez mixin ItemInHandRenderer). */
public class ViewmodelModule extends Module {
    final Setting.Mode hands = add(new Setting.Mode("hands", 0, "both", "main", "off"));
    final Setting.Num x = add(new Setting.Num("pos_x", 0, -1.0, 1.0, 0.02));
    final Setting.Num y = add(new Setting.Num("pos_y", 0, -1.0, 1.0, 0.02));
    final Setting.Num z = add(new Setting.Num("pos_z", 0, -1.0, 1.0, 0.02));
    final Setting.Num size = add(new Setting.Num("size", 1.0, 0.3, 1.6, 0.02));
    final Setting.Num rx = add(new Setting.Num("rot_x", 0, -90, 90, 1));
    final Setting.Num ry = add(new Setting.Num("rot_y", 0, -90, 90, 1));
    final Setting.Num rz = add(new Setting.Num("rot_z", 0, -90, 90, 1));

    public ViewmodelModule() {
        super("viewmodel", Category.CAMERA);
    }

    /** Wywolywane z mixina na poczatku renderArmWithItem. */
    public static void apply(PoseStack ps, InteractionHand hand) {
        ViewmodelModule m = ModuleManager.viewmodel;
        if (m == null || !m.enabled) return;
        boolean off = hand == InteractionHand.OFF_HAND;
        if (m.hands.index == 2 || (m.hands.index == 1 && off)) return;
        float side = off ? -1f : 1f;       // lustrzane odbicie dla lewej reki
        ps.translate(m.x.value * side, m.y.value, m.z.value);
        float s = m.size.f();
        ps.scale(s, s, s);
        ps.mulPose(Axis.XP.rotationDegrees(m.rx.f()));
        ps.mulPose(Axis.YP.rotationDegrees(m.ry.f() * side));
        ps.mulPose(Axis.ZP.rotationDegrees(m.rz.f() * side));
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF2A3A5C, 0xFF14203A);
        float s = size.f();
        int cx = (int) (px + w * 0.72f + x.f() * 40), cy = (int) (py + h * 0.78f - y.f() * 40);
        Draw.rrect(g, cx - (int) (14 * s), cy - (int) (6 * s), (int) (28 * s), (int) (40 * s), 6, 0xFFE0B48C);
        Draw.rrect(g, cx - (int) (6 * s), cy - (int) (30 * s), (int) (12 * s), (int) (28 * s), 3, 0xFFB7C4D9);
    }
}
