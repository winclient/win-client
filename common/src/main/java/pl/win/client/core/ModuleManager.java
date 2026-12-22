package pl.win.client.core;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import pl.win.client.module.*;

import java.util.ArrayList;
import java.util.List;

/** Rejestr wszystkich modulow moda. */
public final class ModuleManager {
    public static final List<Module> ALL = new ArrayList<>();

    public static ClientModule client;
    public static ChristmasModule christmas;
    public static MusicModule music;
    public static AiModule ai;
    public static KnivesModule knives;
    public static ViewmodelModule viewmodel;
    public static TitleModule title;

    private ModuleManager() {}

    private static <T extends Module> T reg(T m) {
        m.finishSettings();
        ALL.add(m);
        return m;
    }

    public static void init() {
        // AMBIENCE
        reg(new SkyModule());
        reg(new AuroraModule());
        reg(new MoodModule());
        reg(new StormModule());
        // WORLD
        reg(new ParticlesModule());
        christmas = reg(new ChristmasModule());
        // ENTITIES
        reg(new KillFxModule());
        reg(new HitFxModule());
        reg(new EspModule());
        reg(new PetsModule());
        reg(new CosmeticsModule());
        knives = reg(new KnivesModule());
        // HUD
        reg(new WatermarkModule());
        reg(new InfoModule());
        reg(new DebugModule());
        reg(new KeystrokesModule());
        reg(new ArmorModule());
        reg(new PotionsModule());
        music = reg(new MusicModule());
        reg(new SpotifyModule());
        // CAMERA
        reg(new CinematicModule());
        reg(new ShadersModule());
        viewmodel = reg(new ViewmodelModule());
        reg(new ZoomModule());
        // CLIENT
        client = reg(new ClientModule());
        reg(new SoundFxModule());
        title = reg(new TitleModule());
        ai = reg(new AiModule());
    }

    public static List<Module> in(Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : ALL) if (m.category == c) out.add(m);
        return out;
    }

    public static Module byId(String id) {
        for (Module m : ALL) if (m.id.equalsIgnoreCase(id)) return m;
        return null;
    }

    public static void tick() {
        for (Module m : ALL) {
            try {
                m.pollBind();
                m.onAlwaysTick();
                if (m.enabled) m.onTick();
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
    }

    public static void hud(GuiGraphics g, float partial) {
        for (Module m : ALL) {
            if (!m.enabled) continue;
            try {
                m.onHud(g, partial);
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
    }

    public static void attack(Entity target) {
        for (Module m : ALL) {
            if (!m.enabled) continue;
            try {
                m.onAttack(target);
            } catch (Throwable t) {
                t.printStackTrace();
            }
        }
    }
}
