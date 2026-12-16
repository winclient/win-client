package pl.win.client.render;

import pl.win.client.core.Anim;
import pl.win.client.core.ModuleManager;

/** Aktualny motyw: Normal / Glass, tryb Christmas, kolory akcentu. */
public final class Theme {
    public static final int TEXT = 0xFFF2F2F7;
    public static final int DIM = 0xFF9A9AB4;
    public static final int RED = 0xFFE5484D;
    public static final int GREEN = 0xFF3FB950;

    private Theme() {}

    public static boolean glass() {
        return ModuleManager.client != null && ModuleManager.client.glassMode();
    }

    public static boolean christmas() {
        return ModuleManager.christmas != null && ModuleManager.christmas.enabled;
    }

    public static int radius() {
        return ModuleManager.client != null ? ModuleManager.client.radius.i() : 8;
    }

    public static int accent() {
        if (christmas()) {
            float t = 0.5f + 0.5f * (float) Math.sin(Anim.time() * 0.7f);
            return Draw.lerp(RED, GREEN, t);
        }
        return ModuleManager.client != null ? ModuleManager.client.accent.argb | 0xFF000000 : 0xFFB06BFF;
    }

    public static int accent2() {
        if (christmas()) {
            float t = 0.5f + 0.5f * (float) Math.sin(Anim.time() * 0.7f + Math.PI);
            return Draw.lerp(RED, GREEN, t);
        }
        int a = accent();
        return Draw.lerp(a, 0xFF5CC8FF, 0.45f);
    }
}
