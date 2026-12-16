package pl.win.client.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Zapis i odczyt konfiguracji (config/win_client.json). */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static boolean dirty;
    private static long lastSave;

    private Config() {}

    public static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("win_client.json");
    }

    public static void markDirty() {
        dirty = true;
    }

    public static void load() {
        for (Module m : ModuleManager.ALL) {
            if (m.alwaysOn()) m.restore(true);
        }
        Path p = file();
        if (!Files.exists(p)) return;
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(r).getAsJsonObject();
            if (root.has("lang")) I18n.setLang(root.get("lang").getAsString());
            JsonObject mods = root.has("modules") ? root.getAsJsonObject("modules") : new JsonObject();
            for (Module m : ModuleManager.ALL) {
                if (!mods.has(m.id)) continue;
                JsonObject mo = mods.getAsJsonObject(m.id);
                if (mo.has("settings")) {
                    JsonObject so = mo.getAsJsonObject("settings");
                    for (Setting s : m.settings) {
                        try { s.load(so); } catch (Exception ignored) {}
                    }
                }
                if (!m.alwaysOn() && mo.has("enabled")) m.restore(mo.get("enabled").getAsBoolean());
            }
        } catch (Exception e) {
            System.err.println("[WIN Client] Nie mozna wczytac configu: " + e);
        }
    }

    public static void save() {
        dirty = false;
        lastSave = System.currentTimeMillis();
        try {
            JsonObject root = new JsonObject();
            root.addProperty("lang", I18n.lang());
            JsonObject mods = new JsonObject();
            for (Module m : ModuleManager.ALL) {
                JsonObject mo = new JsonObject();
                mo.addProperty("enabled", m.enabled);
                JsonObject so = new JsonObject();
                for (Setting s : m.settings) s.save(so);
                mo.add("settings", so);
                mods.add(m.id, mo);
            }
            root.add("modules", mods);
            Files.createDirectories(file().getParent());
            try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
                GSON.toJson(root, w);
            }
        } catch (Exception e) {
            System.err.println("[WIN Client] Nie mozna zapisac configu: " + e);
        }
    }

    public static void tick() {
        if (dirty && System.currentTimeMillis() - lastSave > 3000) save();
    }
}
