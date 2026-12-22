package pl.win.client.module;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.gui.GuiGraphics;
import pl.win.client.core.Category;
import pl.win.client.core.I18n;
import pl.win.client.core.Module;
import pl.win.client.core.ModuleManager;
import pl.win.client.core.Setting;
import pl.win.client.music.Analyzer;
import pl.win.client.music.AutoLyrics;
import pl.win.client.music.Lrc;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Teksty ze Spotify: muzyka gra w aplikacji Spotify, mod rozpoznaje utwor (tytul okna / playerctl / osascript),
 * pobiera tekst z czasami z lrclib.net i wyswietla go w grze (pasek + tekst z animacja z modulu Muzyka).
 */
public class SpotifyModule extends Module {
    final Setting.Num offset = add(new Setting.Num("sync_offset", 0, -6, 6, 0.1).suffix(" s"));
    final Setting.Bool useBpm = add(new Setting.Bool("spotify_plain_fallback", true));

    private volatile Thread poller;
    private volatile boolean running;
    private volatile String shown = "";
    private volatile String lastName = "";
    private volatile boolean playing;
    private volatile long songStartMs, pausedAtMs;
    private volatile boolean exact;           // pozycja z playerctl / osascript
    private volatile double exactPos;
    private volatile long exactAtMs;
    private volatile String status = "";
    private volatile int fetchId;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.ALWAYS).build();

    public SpotifyModule() {
        super("spotify", Category.HUD);
        action("sync_earlier", () -> { offset.value = Math.max(-6, offset.value - 0.5); pl.win.client.core.Config.markDirty(); });
        action("sync_later", () -> { offset.value = Math.min(6, offset.value + 0.5); pl.win.client.core.Config.markDirty(); });
    }

    @Override
    public String status() {
        return status.isEmpty() ? I18n.tr("spotify.waiting") : status;
    }

    @Override
    public void onEnable() {
        running = true;
        status = I18n.tr("spotify.waiting");
        poller = new Thread(this::loop, "WIN-Spotify");
        poller.setDaemon(true);
        poller.start();
    }

    @Override
    public void onDisable() {
        running = false;
        lastName = "";
        fetchId++;
        mc.execute(() -> {
            if (ModuleManager.music != null) ModuleManager.music.externalOff();
        });
    }

    // ------------------------------------------------------------------ odczyt Spotify

    private record Now(String name, boolean playing, double pos) {}

    private static String run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
        }
        p.waitFor(5, TimeUnit.SECONDS);
        return sb.toString();
    }

    private static Now read() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        try {
            if (os.contains("win")) {
                String out = run("tasklist", "/v", "/fo", "csv", "/nh", "/fi", "imagename eq Spotify.exe");
                String best = null;
                for (String line : out.split("\\r?\\n")) {
                    int i = line.lastIndexOf("\",\"");
                    if (i < 0) continue;
                    String t = line.substring(i + 3).replace("\"", "").trim();
                    if (t.isEmpty() || t.equals("N/A") || t.equals("Spotify") || t.equals("Default IME") || t.startsWith("GDI+") || t.equals("MSCTFIME UI")) continue;
                    best = t;
                    if (t.contains(" - ")) break;
                }
                if (best == null) return new Now("", false, -1);
                boolean track = best.contains(" - ") && !best.startsWith("Spotify ");
                return new Now(track ? best : "", track, -1);
            }
            if (os.contains("linux")) {
                String out = run("playerctl", "-p", "spotify", "metadata", "--format", "{{artist}} - {{title}}|{{status}}|{{position}}").trim();
                String[] p = out.split("\\|");
                if (p.length < 3) return new Now("", false, -1);
                double pos = Double.parseDouble(p[2].trim()) / 1_000_000.0;
                return new Now(p[0], "Playing".equals(p[1]), pos);
            }
            if (os.contains("mac")) {
                String out = run("osascript", "-e",
                        "tell application \"Spotify\" to if player state is playing then (artist of current track) & \" - \" & (name of current track) & \"|Playing|\" & player position").trim();
                String[] p = out.split("\\|");
                if (p.length < 3) return new Now("", false, -1);
                return new Now(p[0], true, Double.parseDouble(p[2].trim().replace(',', '.')));
            }
        } catch (Exception ignored) {}
        return new Now("", false, -1);
    }

    private void loop() {
        while (running) {
            try {
                Now n = read();
                long now = System.currentTimeMillis();
                if (n.pos() >= 0) { exact = true; exactPos = n.pos(); exactAtMs = now; } else exact = false;
                if (n.name().isEmpty()) {
                    if (playing && lastName.length() > 0 && !exact) { pausedAtMs = now; }
                    playing = false;
                    if (exact) pausedAtMs = now;
                } else if (!n.name().equals(lastName)) {
                    lastName = n.name();
                    playing = n.playing();
                    pausedAtMs = 0;
                    songStartMs = now - (exact ? (long) (n.pos() * 1000) : 800);   // 800 ms: srednie opoznienie odpytywania
                    newTrack(n.name());
                } else {
                    if (!playing && n.playing() && !exact) songStartMs += now - pausedAtMs;
                    if (!n.playing() && playing) pausedAtMs = now;
                    if (n.playing()) pausedAtMs = 0;
                    playing = n.playing();
                }
                // utwor "zniknal" (pauza w Windows): zachowaj lastName, wznowienie przesunie start
                if (n.name().isEmpty() && !exact && lastName.length() > 0 && pausedAtMs == 0) pausedAtMs = now;
                if (!n.name().isEmpty() && !exact && pausedAtMs > 0 && n.name().equals(lastName)) {
                    songStartMs += now - pausedAtMs;
                    pausedAtMs = 0;
                    playing = true;
                }
            } catch (Throwable ignored) {}
            try { Thread.sleep(1200); } catch (InterruptedException e) { return; }
        }
    }

    private float position() {
        long now = System.currentTimeMillis();
        double p;
        if (exact) p = exactPos + (playing ? (now - exactAtMs) / 1000.0 : 0);
        else p = ((pausedAtMs > 0 ? pausedAtMs : now) - songStartMs) / 1000.0;
        return (float) (p + offset.value);
    }

    // ------------------------------------------------------------------ teksty

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String clean(String t) {
        return t.replaceAll("(?i)\\s*[(\\[].*?(feat|ft\\.|remaster|live|version|edit).*?[)\\]]", "")
                .replaceAll("(?i)\\s*-\\s*(\\d{4}\\s*)?(remaster|live|single|radio|version).*$", "").trim();
    }

    private static JsonObject get(String url) {
        try {
            HttpResponse<String> r = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "WIN-Client (Minecraft mod)").build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (r.statusCode() / 100 != 2) return null;
            JsonElement e = JsonParser.parseString(r.body());
            if (e.isJsonObject()) return e.getAsJsonObject();
            if (e.isJsonArray()) {
                JsonArray a = e.getAsJsonArray();
                JsonObject plain = null;
                for (JsonElement x : a) {
                    JsonObject o = x.getAsJsonObject();
                    if (o.has("syncedLyrics") && !o.get("syncedLyrics").isJsonNull()) return o;
                    if (plain == null && o.has("plainLyrics") && !o.get("plainLyrics").isJsonNull()) plain = o;
                }
                return plain;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void newTrack(String name) {
        final int id = ++fetchId;
        int d = name.indexOf(" - ");
        final String artist = d > 0 ? name.substring(0, d).trim() : "";
        final String title = d > 0 ? name.substring(d + 3).trim() : name;
        status = name;
        mc.execute(() -> {
            if (id != fetchId || ModuleManager.music == null) return;
            ModuleManager.music.holdExternal = true;
            if (!ModuleManager.music.enabled) ModuleManager.music.setEnabled(true);
            ModuleManager.music.external(artist, title, new Lrc(), 0, this::position);
        });
        Thread t = new Thread(() -> {
            JsonObject o = get("https://lrclib.net/api/get?artist_name=" + enc(artist) + "&track_name=" + enc(title));
            if (o == null) o = get("https://lrclib.net/api/get?artist_name=" + enc(clean(artist)) + "&track_name=" + enc(clean(title)));
            if (o == null) o = get("https://lrclib.net/api/search?q=" + enc(artist + " " + clean(title)));
            Lrc lrc = new Lrc();
            float dur = 0;
            String how = I18n.tr("spotify.nolyrics");
            if (o != null) {
                if (o.has("duration") && !o.get("duration").isJsonNull()) dur = o.get("duration").getAsFloat();
                if (o.has("syncedLyrics") && !o.get("syncedLyrics").isJsonNull() && !o.get("syncedLyrics").getAsString().isBlank()) {
                    lrc = Lrc.parse(o.get("syncedLyrics").getAsString());
                    how = I18n.tr("spotify.synced");
                } else if (useBpm.value && o.has("plainLyrics") && !o.get("plainLyrics").isJsonNull()) {
                    List<String> lines = AutoLyrics.split(o.get("plainLyrics").getAsString());
                    Analyzer.Result r = new Analyzer.Result();
                    r.duration = dur > 0 ? dur : 200f;
                    r.firstVoice = Math.min(14f, r.duration * 0.08f);
                    r.lastVoice = r.duration - Math.min(12f, r.duration * 0.06f);
                    r.beat = 0.6f;
                    lrc = AutoLyrics.layout(lines, r, 0);
                    how = I18n.tr("spotify.plain");
                }
            }
            final Lrc fl = lrc;
            final float fd = dur;
            final String fh = how;
            mc.execute(() -> {
                if (id != fetchId || ModuleManager.music == null) return;
                ModuleManager.music.external(artist, title, fl, fd, this::position);
                status = name + "  [" + fh + "]";
            });
        }, "WIN-Lyrics");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF0E2A1C, 0xFF1B5E3A);
        int cx = px + w / 2, cy = py + h / 2 - 8;
        Draw.disc(g, cx - 54, cy, 12, 0xFF1ED760);
        Draw.text(g, "Spotify  ->  WIN", cx - 36, cy - 4, 0xFFFFFFFF, false);
        String line = "Na stol wjezdza kawior";
        int n = (int) Math.min(line.length(), (t % 3f) / 2f * line.length());
        Draw.textCentered(g, line.substring(0, Math.max(0, n)), cx, py + h - 26, Theme.TEXT, true);
    }
}
