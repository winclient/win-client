package pl.win.client.core;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Wlasne tlumaczenia moda (PL / EN) ladowane z JSON w zasobach. */
public final class I18n {
    public static final String[] LANGS = {"pl", "en"};
    private static final Map<String, Map<String, String>> TABLES = new HashMap<>();
    private static String lang = "pl";

    private I18n() {}

    public static void init() {
        for (String l : LANGS) TABLES.put(l, read(l));
    }

    private static Map<String, String> read(String l) {
        try (InputStream in = I18n.class.getResourceAsStream("/assets/win_client/ui/" + l + ".json")) {
            if (in == null) return new HashMap<>();
            Map<String, String> m = new Gson().fromJson(new InputStreamReader(in, StandardCharsets.UTF_8),
                    new TypeToken<Map<String, String>>() {}.getType());
            return m != null ? m : new HashMap<>();
        } catch (Exception e) {
            return new HashMap<>();
        }
    }

    public static String lang() {
        return lang;
    }

    public static void setLang(String l) {
        if (TABLES.containsKey(l)) lang = l;
    }

    public static void nextLang() {
        for (int i = 0; i < LANGS.length; i++) {
            if (LANGS[i].equals(lang)) {
                lang = LANGS[(i + 1) % LANGS.length];
                return;
            }
        }
    }

    public static String tr(String key) {
        String v = TABLES.getOrDefault(lang, Map.of()).get(key);
        if (v == null) v = TABLES.getOrDefault("en", Map.of()).get(key);
        return v != null ? v : key;
    }

    /** Tlumaczenie w konkretnym jezyku (do rozpoznawania polecen AI). */
    public static String trIn(String l, String key) {
        String v = TABLES.getOrDefault(l, Map.of()).get(key);
        return v != null ? v : key;
    }

    public static String tr(String key, Object... args) {
        try {
            return String.format(tr(key), args);
        } catch (Exception e) {
            return tr(key);
        }
    }

    /** Tlumaczenie z uprzejmym zapasowym tekstem, gdy klucza brak. */
    public static String trOr(String key, String fallback) {
        String t = tr(key);
        return t.equals(key) ? fallback : t;
    }
}
