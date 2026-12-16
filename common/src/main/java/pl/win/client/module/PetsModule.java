package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import pl.win.client.compat.Compat;
import pl.win.client.core.Category;
import pl.win.client.core.FakeStand;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;

/** Pet z wlasnym modelem 3D (fox, dragon, slime, spirit, bunny) krazacy wokol gracza. */
public class PetsModule extends Module {
    static final String[] NAMES = {"fox", "dragon", "slime", "spirit", "bunny"};
    final Setting.Mode pet = add(new Setting.Mode("pet", 0, NAMES));
    final Setting.Num distance = add(new Setting.Num("distance", 1.6, 0.8, 4.0, 0.1).suffix(" m"));
    final Setting.Num height = add(new Setting.Num("height", 1.3, 0.0, 3.0, 0.1).suffix(" m"));
    final Setting.Num speed = add(new Setting.Num("orbit_speed", 1.0, 0.0, 3.0, 0.1));
    final Setting.Num size = add(new Setting.Num("size", 1.0, 0.4, 2.5, 0.1));
    private FakeStand stand;
    private int builtFor = -1;
    private int ticks;

    public PetsModule() {
        super("pets", Category.ENTITIES);
    }

    private void remove() {
        if (stand != null && mc.level != null) stand.removeFrom(mc.level);
        stand = null;
    }

    @Override
    public void onDisable() {
        remove();
    }

    @Override
    public void onTick() {
        if (mc.player == null || mc.level == null) {
            stand = null;
            return;
        }
        if (stand != null && (stand.isRemoved() || stand.level() != mc.level)) remove();
        if (stand == null) {
            stand = new FakeStand(mc.level, Compat.modelStack("pet_" + NAMES[pet.index] + "_f0", 0, false));
            stand.place(mc.player.getX(), mc.player.getY() + 1, mc.player.getZ(), 0);
            stand.addTo(mc.level);
            builtFor = pet.index;
        }
        ticks++;
        Compat.setModel(stand.head, "pet_" + NAMES[pet.index] + "_f" + ((ticks / 3) % 4));
        double sc = size.value;
        stand.setScaleValue(sc);
        double a = mc.player.tickCount * 0.06 * speed.value;
        double tx = mc.player.getX() + Math.cos(a) * distance.value;
        double tz = mc.player.getZ() + Math.sin(a) * distance.value;
        double ty = mc.player.getY() + height.value + Math.sin(mc.player.tickCount * 0.1) * 0.12;
        double nx = stand.getX() + (tx - stand.getX()) * 0.25;
        double nz = stand.getZ() + (tz - stand.getZ()) * 0.25;
        // srodek modelu = glowa stojaka, ktora jest 1.6875 * skala nad jego stopami
        double ny = stand.getY() + ((ty - 1.6875 * sc) - stand.getY()) * 0.25;
        float yaw = (float) Math.toDegrees(Math.atan2(nz - stand.getZ(), nx - stand.getX())) - 90f;
        if (Math.abs(nx - stand.getX()) + Math.abs(nz - stand.getZ()) < 0.002) yaw = stand.getYRot();
        stand.place(nx, ny, nz, yaw);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0F1626, 0xFF1D2A45);
        int cx = px + w / 2, cy = py + h / 2 + 6;
        Draw.rrect(g, cx - 5, cy - 6, 10, 22, 3, 0xFF3F7CD9);
        Draw.rrect(g, cx - 5, cy - 16, 10, 10, 2, 0xFFE0B48C);
        float a = t * speed.f() * 1.6f;
        int ex = (int) (cx + Math.cos(a) * 34), ey = (int) (cy - 14 + Math.sin(a) * 9 + Math.sin(t * 3) * 3);
        int[] cols = {0xFFEC7A2C, 0xFF7850FF, 0xFF6EE66E, 0xFFBEDCFF, 0xFFF8F4F4};
        int c = cols[pet.index];
        Draw.rrect(g, ex - 5, ey - 4, 10, 8, 3, c);
        Draw.rrect(g, ex - 3, ey - 9, 7, 6, 2, c);
        if (pet.index == 1) {
            float wing = (float) Math.sin(t * 14) * 3;
            Draw.rrect(g, ex - 9, (int) (ey - 6 + wing), 5, 3, 1, 0xFFB06EFA);
            Draw.rrect(g, ex + 5, (int) (ey - 6 - wing), 5, 3, 1, 0xFFB06EFA);
        } else if (pet.index == 4) {
            Draw.rrect(g, ex - 3, ey - 17, 2, 8, 1, c);
            Draw.rrect(g, ex + 1, ey - 17, 2, 8, 1, c);
        } else if (pet.index == 0) {
            Draw.rrect(g, ex + 4, ey - 2, 7, 4, 2, 0xFFFAF4EB);
        }
    }
}
