package pl.win.client.ai;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import pl.win.client.core.Category;
import pl.win.client.core.Config;
import pl.win.client.core.I18n;
import pl.win.client.core.Module;
import pl.win.client.core.ModuleManager;
import pl.win.client.core.Setting;
import pl.win.client.module.AiModule;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Wbudowane AI: lokalne polecenia (wlacz/wylacz modul, kolor, tryb, jezyk, muzyka) dzialaja bez internetu,
 * pozostale pytania ida do modelu przez API (Anthropic albo kompatybilne z OpenAI).
 */
public final class Ai {
    public record Msg(boolean user, String text) {}

    public static final List<Msg> HISTORY = new CopyOnWriteArrayList<>();
    public static volatile boolean busy;

    private Ai() {}

    private static String norm(String s) {
        String n = Normalizer.normalize(s.toLowerCase(Locale.ROOT), Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.replace('ł', 'l');
    }

    // ------------------------------------------------------------------ polecenia lokalne

    private static Module findModule(String q) {
        Module best = null;
        int bestLen = 0;
        for (Module m : ModuleManager.ALL) {
            if (m.alwaysOn()) continue;
            String[] names = {m.id, norm(I18n.trIn("pl", "module." + m.id)), norm(I18n.trIn("en", "module." + m.id))};
            for (String nm : names) {
                if (nm.length() >= 3 && q.contains(nm) && nm.length() > bestLen) {
                    best = m;
                    bestLen = nm.length();
                }
            }
        }
        return best;
    }

    private static Integer parseColor(String q) {
        java.util.regex.Matcher hex = java.util.regex.Pattern.compile("#([0-9a-f]{6})").matcher(q);
        if (hex.find()) return 0xFF000000 | Integer.parseInt(hex.group(1), 16);
        String[][] c = {
                {"fiolet|purpl|violet|lila", "B06BFF"}, {"niebiesk|blue", "4DA3FF"}, {"zielon|green", "3FD97F"},
                {"czerwon|red", "FF4D5E"}, {"rozow|pink", "FF6FB5"}, {"pomaran|orange", "FF9A3C"},
                {"zolt|yellow", "FFD24D"}, {"turkus|cyan|aqua", "3FE0E0"}, {"biał|bial|white", "F2F2F7"}};
        for (String[] e : c) {
            for (String k : e[0].split("\\|")) if (q.contains(norm(k))) return 0xFF000000 | Integer.parseInt(e[1], 16);
        }
        return null;
    }

    /** Zwraca odpowiedz na polecenie lokalne albo null, jesli to zwykle pytanie. */
    public static String local(String raw) {
        String q = norm(raw).trim();
        if (q.isEmpty()) return "";
        if (q.equals("pomoc") || q.equals("help") || q.equals("?")) return I18n.tr("ai.help");

        if (q.contains("jezyk") || q.contains("language")) {
            if (q.contains("ang") || q.contains("english") || q.endsWith(" en")) { ModuleManager.client.setLanguage("en"); return I18n.tr("ai.lang"); }
            if (q.contains("pol") || q.endsWith(" pl")) { ModuleManager.client.setLanguage("pl"); return I18n.tr("ai.lang"); }
        }
        boolean on = q.contains("wlacz") || q.contains("wlaczy") || q.contains("wlacz") || q.contains("enable") || q.contains("turn on") || q.startsWith("on ");
        boolean off = q.contains("wylacz") || q.contains("disable") || q.contains("turn off") || q.startsWith("off ");

        if (q.contains("tryb") || q.contains("mode")) {
            if (q.contains("glass") || q.contains("szkl")) { ModuleManager.client.uiMode.set(0); Config.markDirty(); return I18n.tr("ai.mode", "Glass"); }
            if (q.contains("normal")) { ModuleManager.client.uiMode.set(1); Config.markDirty(); return I18n.tr("ai.mode", "Normal"); }
            if (q.contains("christmas") || q.contains("swiat") || q.contains("bozonarodz")) {
                ModuleManager.christmas.setEnabled(!off);
                return I18n.tr("ai.mode", "Christmas " + (off ? "OFF" : "ON"));
            }
        }
        if (q.contains("kolor") || q.contains("color") || q.contains("colour")) {
            Integer col = parseColor(q);
            if (col != null) {
                ModuleManager.client.accent.argb = col;
                Config.markDirty();
                return I18n.tr("ai.color");
            }
        }
        if (q.startsWith("zagraj") || q.startsWith("play ") || q.startsWith("odtworz")) {
            String name = raw.trim().replaceFirst("(?i)^(zagraj|play|odtworz)\\s*", "");
            ModuleManager.music.track.value = name;
            if (!ModuleManager.music.enabled) ModuleManager.music.setEnabled(true);
            else ModuleManager.music.actions.stream().filter(a -> a.id().equals("play_link")).findFirst().ifPresent(a -> a.run().run());
            Config.markDirty();
            return I18n.tr("ai.music", name);
        }
        if (on || off) {
            // mozna wiele modulow naraz: "wylacz hud i wlacz aurora"
            List<String> done = new ArrayList<>();
            for (Module m : ModuleManager.ALL) {
                if (m.alwaysOn()) continue;
                String[] names = {m.id, norm(I18n.trIn("pl", "module." + m.id)), norm(I18n.trIn("en", "module." + m.id))};
                for (String nm : names) {
                    int at = nm.length() >= 3 ? q.indexOf(nm) : -1;
                    if (at < 0) continue;
                    String before = q.substring(0, at);
                    int lastOff = Math.max(Math.max(before.lastIndexOf("wylacz"), before.lastIndexOf("disable")), Math.max(before.lastIndexOf("turn off"), before.lastIndexOf("off ")));
                    int lastOn = Math.max(Math.max(before.lastIndexOf("wlacz"), before.lastIndexOf("enable")), Math.max(before.lastIndexOf("turn on"), before.lastIndexOf("on ")));
                    boolean want = lastOn >= lastOff ? (lastOn >= 0 || !off) : false;
                    if (lastOn < 0 && lastOff < 0) want = on && !off;
                    m.setEnabled(want);
                    done.add(m.name() + (want ? " ON" : " OFF"));
                    break;
                }
            }
            if (!done.isEmpty()) return String.join(", ", done);
        }
        Module m = findModule(q);
        if (m != null && (q.contains("co robi") || q.contains("what does") || q.contains("opis"))) return m.name() + ": " + m.description();
        return null;
    }

    // ------------------------------------------------------------------ model

    private static String systemPrompt() {
        StringBuilder sb = new StringBuilder();
        sb.append("You are the built-in assistant of WIN Client, a visual-only Minecraft Fabric mod. ")
                .append("Answer briefly (max 4 sentences) in the user's language. ")
                .append("The mod has modules: ");
        for (Module m : ModuleManager.ALL) sb.append(m.id).append(", ");
        sb.append("music (mp3 + lrc lyrics from .minecraft/win_client/music), Glass/Normal UI modes and Christmas mode. ")
                .append("Menu opens with Right Shift. The user can type commands such as 'wlacz aurora', 'tryb glass', 'kolor fiolet', 'zagraj <nazwa>'.");
        return sb.toString();
    }

    public static void ask(String text, Consumer<String> done) {
        AiModule cfg = ModuleManager.ai;
        String key = cfg.apiKey.value.trim();
        if (key.isEmpty()) {
            done.accept(I18n.tr("ai.nokey"));
            return;
        }
        busy = true;
        List<Msg> snapshot = new ArrayList<>(HISTORY);
        Thread t = new Thread(() -> {
            String out;
            try {
                out = cfg.provider.index == 0 ? anthropic(cfg, key, snapshot) : openai(cfg, key, snapshot);
            } catch (Exception e) {
                out = I18n.tr("ai.error", String.valueOf(e.getMessage()));
            }
            busy = false;
            done.accept(out);
        }, "WIN-AI");
        t.setDaemon(true);
        t.start();
    }

    private static JsonArray messages(List<Msg> hist, boolean skipSystem) {
        JsonArray arr = new JsonArray();
        int from = Math.max(0, hist.size() - 12);
        for (int i = from; i < hist.size(); i++) {
            JsonObject o = new JsonObject();
            o.addProperty("role", hist.get(i).user() ? "user" : "assistant");
            o.addProperty("content", hist.get(i).text());
            arr.add(o);
        }
        return arr;
    }

    private static String anthropic(AiModule cfg, String key, List<Msg> hist) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", cfg.model.value.trim());
        body.addProperty("max_tokens", 500);
        body.addProperty("system", systemPrompt());
        body.add("messages", messages(hist, true));
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages"))
                .timeout(Duration.ofSeconds(60))
                .header("content-type", "application/json")
                .header("x-api-key", key)
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(new Gson().toJson(body))).build();
        HttpResponse<String> r = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString());
        JsonObject j = JsonParser.parseString(r.body()).getAsJsonObject();
        if (r.statusCode() / 100 != 2) {
            String m = j.has("error") && j.get("error").isJsonObject() ? j.getAsJsonObject("error").get("message").getAsString() : r.body();
            throw new RuntimeException("HTTP " + r.statusCode() + ": " + m);
        }
        StringBuilder sb = new StringBuilder();
        for (var e : j.getAsJsonArray("content")) {
            JsonObject b = e.getAsJsonObject();
            if (b.has("text")) sb.append(b.get("text").getAsString());
        }
        return sb.toString().trim();
    }

    private static String openai(AiModule cfg, String key, List<Msg> hist) throws Exception {
        String base = cfg.endpoint.value.trim().replaceAll("/+$", "");
        JsonObject body = new JsonObject();
        body.addProperty("model", cfg.model.value.trim());
        JsonArray msgs = new JsonArray();
        JsonObject sys = new JsonObject();
        sys.addProperty("role", "system");
        sys.addProperty("content", systemPrompt());
        msgs.add(sys);
        msgs.addAll(messages(hist, true));
        body.add("messages", msgs);
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/chat/completions"))
                .timeout(Duration.ofSeconds(60))
                .header("content-type", "application/json")
                .header("Authorization", "Bearer " + key)
                .POST(HttpRequest.BodyPublishers.ofString(new Gson().toJson(body))).build();
        HttpResponse<String> r = HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString());
        JsonObject j = JsonParser.parseString(r.body()).getAsJsonObject();
        if (r.statusCode() / 100 != 2) throw new RuntimeException("HTTP " + r.statusCode() + ": " + r.body());
        return j.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString().trim();
    }
}
