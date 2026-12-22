package pl.win.client.module;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import pl.win.client.core.Category;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Wlasny panel debug w stylu F3: pozycja, kierunek, biom, swiatlo, FPS z wykresem, pamiec, ping. */
public class DebugModule extends Module {
    final Setting.Bool graph = add(new Setting.Bool("fps_graph", true));
    final Setting.Bool lookingAt = add(new Setting.Bool("looking_at", true));
    final Setting.Num scale = add(new Setting.Num("scale", 1.0, 0.7, 1.6, 0.1));
    private final float[] fpsHist = new float[60];
    private int hp;
    private long lastNs = System.nanoTime();
    private long secStart = System.nanoTime();
    private int frames, fps;
    private double lastX, lastZ;
    private float bps;

    public DebugModule() {
        super("debug", Category.HUD);
    }

    @Override
    public void onTick() {
        if (mc.player == null) return;
        double dx = mc.player.getX() - lastX, dz = mc.player.getZ() - lastZ;
        bps += ((float) (Math.sqrt(dx * dx + dz * dz) * 20) - bps) * 0.25f;
        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
    }

    private static String keyName(Object key) {
        String s = String.valueOf(key);
        int i = s.lastIndexOf("/ ");
        if (i >= 0) s = s.substring(i + 2);
        return s.replace("]", "").replace("minecraft:", "");
    }

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (mc.player == null || mc.level == null) return;
        long now = System.nanoTime();
        frames++;
        if (now - secStart >= 1_000_000_000L) {
            fps = frames;
            frames = 0;
            secStart = now;
            fpsHist[hp++ % fpsHist.length] = fps;
        }
        lastNs = now;
        BlockPos bp = mc.player.blockPosition();
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[]{"FPS", fps + ""});
        rows.add(new String[]{"XYZ", String.format(Locale.ROOT, "%.2f / %.2f / %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ())});
        rows.add(new String[]{"Block", bp.getX() + " " + bp.getY() + " " + bp.getZ()});
        rows.add(new String[]{"Chunk", (bp.getX() >> 4) + " " + (bp.getY() >> 4) + " " + (bp.getZ() >> 4)});
        rows.add(new String[]{"Facing", mc.player.getDirection().getName() + String.format(Locale.ROOT, "  (%.1f / %.1f)", Mth.wrapDegrees(mc.player.getYRot()), mc.player.getXRot())});
        rows.add(new String[]{"Biome", keyName(mc.level.getBiome(bp).unwrapKey().map(Object::toString).orElse("?"))});
        rows.add(new String[]{"World", keyName(mc.level.dimension())});
        rows.add(new String[]{"Light", "sky " + mc.level.getBrightness(LightLayer.SKY, bp) + "  block " + mc.level.getBrightness(LightLayer.BLOCK, bp)});
        rows.add(new String[]{"Speed", String.format(Locale.ROOT, "%.2f b/s", bps)});
        rows.add(new String[]{"Time", String.valueOf(mc.level.getDayTime() % 24000L)});
        if (mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) rows.add(new String[]{"Ping", info.getLatency() + " ms"});
        }
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) >> 20, max = rt.maxMemory() >> 20;
        rows.add(new String[]{"Memory", used + " / " + max + " MB"});
        if (lookingAt.value && mc.hitResult instanceof BlockHitResult bh && mc.hitResult.getType() == HitResult.Type.BLOCK) {
            BlockPos t = bh.getBlockPos();
            rows.add(new String[]{"Target", mc.level.getBlockState(t).getBlock().getName().getString() + " @ " + t.getX() + " " + t.getY() + " " + t.getZ()});
        }
        float sc = scale.f();
        int w = 0;
        for (String[] r : rows) w = Math.max(w, Draw.width(r[0]) + Draw.width(r[1]) + 26);
        w = Math.max(w, 150);
        int h = rows.size() * 11 + 10 + (graph.value ? 28 : 0);
        pl.win.client.compat.Compat.push(g, 6, 6, sc);
        Draw.panel(g, 0, 0, w, h, Math.min(Theme.radius(), 8), 1f);
        int yy = 5;
        for (String[] r : rows) {
            Draw.text(g, r[0], 7, yy, Theme.DIM, false);
            Draw.textRight(g, r[1], w - 7, yy, Theme.TEXT, false);
            yy += 11;
        }
        if (graph.value) {
            int gy = yy + 2, gh = 20, gw = w - 14;
            Draw.rrect(g, 7, gy, gw, gh, 3, 0x22FFFFFF);
            int n = fpsHist.length;
            for (int i = 0; i < n; i++) {
                float v = fpsHist[(hp + i) % n];
                int bh = (int) (Math.min(1f, v / 240f) * (gh - 2));
                int x0 = 7 + 1 + i * (gw - 2) / n;
                int col = v >= 60 ? Theme.GREEN : v >= 30 ? 0xFFE3B341 : 0xFFE5484D;
                Draw.fill(g, x0, gy + gh - 1 - bh, x0 + Math.max(1, (gw - 2) / n - 1), gy + gh - 1, col);
            }
        }
        pl.win.client.compat.Compat.pop(g);
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        int bw = 130, bh = 62;
        int bx = px + w / 2 - bw / 2, by = py + h / 2 - bh / 2;
        Draw.panel(g, bx, by, bw, bh, 8, 1f);
        String[][] rows = {{"FPS", String.valueOf(140 + (int) (20 * Math.sin(t * 3)))}, {"XYZ", "2014 / 71 / 260"}, {"Biome", "plains"}, {"Light", "sky 15  block 0"}};
        int yy = by + 5;
        for (String[] r : rows) {
            Draw.text(g, r[0], bx + 7, yy, Theme.DIM, false);
            Draw.textRight(g, r[1], bx + bw - 7, yy, Theme.TEXT, false);
            yy += 11;
        }
        for (int i = 0; i < 24; i++) {
            int bh2 = 3 + (int) (7 * (0.5 + 0.5 * Math.sin(t * 2 + i * 0.5)));
            Draw.fill(g, bx + 8 + i * 5, by + bh - 6 - bh2, bx + 11 + i * 5, by + bh - 6, Theme.GREEN);
        }
    }
}
