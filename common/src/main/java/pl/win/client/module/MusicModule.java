package pl.win.client.module;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;
import pl.win.client.compat.Compat;
import pl.win.client.core.Anim;
import pl.win.client.core.Category;
import pl.win.client.core.I18n;
import pl.win.client.core.Module;
import pl.win.client.core.Setting;
import pl.win.client.music.Analyzer;
import pl.win.client.music.AutoLyrics;
import pl.win.client.music.Lrc;
import pl.win.client.music.Player;
import pl.win.client.render.Draw;
import pl.win.client.render.Theme;
import pl.win.client.render.Toasts;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Muzyka + teksty: odtwarza MP3 z folderu win_client/music albo z linku, a teksty (LRC) pokazuje
 * na ekranie z animacja pojawiania sie. Bez pliku MP3 dziala tryb "tylko tekst" (zegar).
 */
public class MusicModule extends Module {
    public final Setting.Text track = add(new Setting.Text("track", "", "nazwa pliku albo https://.../piosenka.mp3"));
    public final Setting.Text lyricsUrl = add(new Setting.Text("lyrics_url", "", "https://.../tekst.lrc (opcjonalnie)"));
    public final Setting.Text lyricsText = add(new Setting.Text("lyrics_text", "", "zwykly tekst, linie oddziel znakiem /"));
    public final Setting.Num bpm = add(new Setting.Num("bpm", 0, 0, 220, 1));
    public final Setting.Num volume = add(new Setting.Num("volume", 0.6, 0.0, 1.0, 0.05));
    public final Setting.Bool autoNext = add(new Setting.Bool("auto_next", true));
    public final Setting.Bool lyricsOnly = add(new Setting.Bool("lyrics_only", false));
    public final Setting.Bool showLyrics = add(new Setting.Bool("show_lyrics", true));
    public final Setting.Mode lyricStyle = add(new Setting.Mode("lyric_style", 0, "pop", "fade", "slide", "typewriter", "wave", "zoom"));
    public final Setting.Num lyricSize = add(new Setting.Num("lyric_size", 1.6, 0.8, 3.5, 0.1));
    public final Setting.Num lyricY = add(new Setting.Num("lyric_y", 42, 15, 85, 1).suffix(" %"));
    public final Setting.Bool karaoke = add(new Setting.Bool("karaoke", true));
    public final Setting.Bool nextLine = add(new Setting.Bool("show_next", true));
    public final Setting.Bool showPlayer = add(new Setting.Bool("show_player", true));

    public boolean holdExternal;
    private java.util.function.Supplier<Float> extPos;
    private final Player player = new Player();
    private Lrc lrc = new Lrc();
    private final List<Path> playlist = new ArrayList<>();
    private int index = -1;
    private Path current;
    private String title = "", artist = "";
    private float clockStart;     // dla trybu tylko-tekst
    private float clockPause;
    private boolean clockMode;
    private boolean paused;
    public volatile String status = "";
    private boolean wasM, wasN;
    private int lastLine = -2;
    private float lineStart;
    private final Anim.Smooth progressSmooth = new Anim.Smooth(0, 18);
    private float duration;

    public MusicModule() {
        super("music", Category.HUD);
        action("prev", () -> step(-1));
        action("playpause", this::togglePause);
        action("next", () -> step(1));
        action("reload", this::reload);
        action("play_link", this::playFromSetting);
    }

    @Override
    public String status() {
        return status;
    }

    public static Path dir() {
        Path d = FabricLoader.getInstance().getGameDir().resolve("win_client").resolve("music");
        try { Files.createDirectories(d); } catch (Exception ignored) {}
        return d;
    }

    // ------------------------------------------------------------------ biblioteka

    public void reload() {
        playlist.clear();
        try (Stream<Path> s = Files.list(dir())) {
            s.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".mp3"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString().toLowerCase()))
                    .forEach(playlist::add);
            if (playlist.isEmpty()) {
                // tylko teksty
                try (Stream<Path> s2 = Files.list(dir())) {
                    s2.filter(p -> p.getFileName().toString().toLowerCase().endsWith(".lrc"))
                            .sorted().forEach(playlist::add);
                }
            }
        } catch (Exception e) {
            status = e.getMessage();
        }
        status = I18n.tr("music.found", playlist.size());
        Toasts.info(status);
    }

    private static String baseName(Path p) {
        String n = p.getFileName().toString();
        int i = n.lastIndexOf('.');
        return i > 0 ? n.substring(0, i) : n;
    }

    @Override
    public void onEnable() {
        if (holdExternal) return;
        reload();
        playFromSetting();
    }

    @Override
    public void onDisable() {
        player.stop();
        clockMode = false;
        current = null;
        lastLine = -2;
    }

    private void playFromSetting() {
        String t = track.value.trim();
        if (t.startsWith("http://") || t.startsWith("https://")) {
            downloadAndPlay(t);
            return;
        }
        if (!t.isEmpty()) {
            for (int i = 0; i < playlist.size(); i++) {
                if (baseName(playlist.get(i)).toLowerCase().contains(t.toLowerCase())) {
                    index = i;
                    start(playlist.get(i));
                    return;
                }
            }
            status = I18n.tr("music.notfound", t);
            Toasts.info(status);
            return;
        }
        if (!playlist.isEmpty()) {
            index = Math.max(0, index);
            start(playlist.get(index));
        } else if (!AutoLyrics.split(lyricsText.value).isEmpty()) {
            current = null;
            start(dir().resolve("tekst.txt"));
        } else {
            status = I18n.tr("music.empty", dir().toString());
        }
    }

    private void step(int d) {
        if (playlist.isEmpty()) reload();
        if (playlist.isEmpty()) return;
        index = Math.floorMod(index + d, playlist.size());
        start(playlist.get(index));
    }

    private void togglePause() {
        paused = !paused;
        if (clockMode) {
            if (paused) clockPause = Anim.time(); else clockStart += Anim.time() - clockPause;
        } else {
            player.pause(paused);
        }
    }

    private void downloadAndPlay(String url) {
        status = I18n.tr("music.downloading");
        Thread th = new Thread(() -> {
            try {
                HttpClient c = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS).connectTimeout(Duration.ofSeconds(10)).build();
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60)).header("User-Agent", "WIN-Client").build();
                HttpResponse<InputStream> r = c.send(req, HttpResponse.BodyHandlers.ofInputStream());
                if (r.statusCode() / 100 != 2) throw new RuntimeException("HTTP " + r.statusCode());
                String name = "dl_" + Integer.toHexString(url.hashCode()) + ".mp3";
                Path out = dir().resolve(name);
                try (InputStream in = r.body()) {
                    Files.copy(in, out, StandardCopyOption.REPLACE_EXISTING);
                }
                String lu = lyricsUrl.value.trim();
                if (lu.startsWith("http")) {
                    HttpResponse<String> lr = c.send(HttpRequest.newBuilder(URI.create(lu)).header("User-Agent", "WIN-Client").build(),
                            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                    if (lr.statusCode() / 100 == 2) Files.writeString(dir().resolve(baseName(out) + ".lrc"), lr.body(), StandardCharsets.UTF_8);
                }
                mc.execute(() -> {
                    reload();
                    for (int i = 0; i < playlist.size(); i++) if (playlist.get(i).equals(out)) index = i;
                    start(out);
                });
            } catch (Exception e) {
                status = I18n.tr("music.error", String.valueOf(e.getMessage()));
                mc.execute(() -> Toasts.info(status));
            }
        }, "WIN-Download");
        th.setDaemon(true);
        th.start();
    }

    private void start(Path file) {
        extPos = null;
        holdExternal = false;
        current = file;
        player.stop();
        String base = baseName(file);
        Path lrcFile = dir().resolve(base + ".lrc");
        lrc = Files.exists(lrcFile) ? Lrc.load(lrcFile) : new Lrc();
        // metadane z nazwy "Artysta - Tytul"
        artist = lrc.artist;
        title = lrc.title;
        if (title.isEmpty()) {
            int dash = base.indexOf(" - ");
            if (dash > 0) {
                if (artist.isEmpty()) artist = base.substring(0, dash).trim();
                title = base.substring(dash + 3).trim();
            } else {
                title = base.replaceFirst("^dl_[0-9a-f]+$", "?");
            }
        }
        paused = false;
        lastLine = -2;
        boolean isMp3 = file.getFileName().toString().toLowerCase().endsWith(".mp3");
        clockMode = lyricsOnly.value || !isMp3;
        duration = lrc.isEmpty() ? 0 : lrc.lines.get(lrc.lines.size() - 1).time() + 6f;
        List<String> plain = new ArrayList<>();
        if (lrc.isEmpty()) {
            Path txt = dir().resolve(base + ".txt");
            try {
                if (Files.exists(txt)) plain = AutoLyrics.split(Files.readString(txt, StandardCharsets.UTF_8));
            } catch (Exception ignored) {}
            if (plain.isEmpty()) plain = AutoLyrics.split(lyricsText.value);
        }
        if (!plain.isEmpty() && clockMode) {
            lrc = AutoLyrics.layout(plain, null, bpm.f());
            duration = lrc.lines.get(lrc.lines.size() - 1).time();
        }
        if (isMp3 && !clockMode) analyzeAsync(file, plain);
        if (clockMode) {
            clockStart = Anim.time();
        } else {
            player.setVolume(volume.f());
            player.play(file, 0);
        }
        status = I18n.tr("music.playing", artist.isEmpty() ? title : artist + " - " + title);
    }

    private void analyzeAsync(Path file, List<String> plain) {
        if (!plain.isEmpty()) status = I18n.tr("music.analyzing");
        Thread th = new Thread(() -> {
            try {
                Analyzer.Result r = Analyzer.analyze(file);
                mc.execute(() -> {
                    if (current != file) return;
                    if (r.duration > 0) duration = r.duration;
                    if (!plain.isEmpty()) {
                        lrc = AutoLyrics.layout(plain, r, bpm.f());
                        lastLine = -2;
                        status = I18n.tr("music.synced", Math.round(r.bpm()));
                    }
                });
            } catch (Exception e) {
                mc.execute(() -> status = I18n.tr("music.error", String.valueOf(e.getMessage())));
            }
        }, "WIN-Analyze");
        th.setDaemon(true);
        th.start();
    }

    /** Zrodlo zewnetrzne (Spotify): tekst + czas dostarcza inny modul, MusicModule tylko rysuje. */
    public void external(String art, String ttl, Lrc l, float dur, java.util.function.Supplier<Float> pos) {
        player.stop();
        extPos = pos;
        current = dir().resolve("spotify");
        clockMode = true;
        paused = false;
        artist = art;
        title = ttl;
        lrc = l;
        duration = dur > 0 ? dur : (l.isEmpty() ? 0 : l.lines.get(l.lines.size() - 1).time() + 6f);
        lastLine = -2;
    }

    public void externalOff() {
        if (extPos == null) return;
        extPos = null;
        holdExternal = false;
        current = null;
        lrc = new Lrc();
        lastLine = -2;
    }

    private float position() {
        if (extPos != null) return extPos.get();
        if (clockMode) return paused ? clockPause - clockStart : Anim.time() - clockStart;
        return player.position();
    }

    @Override
    public void onTick() {
        player.setVolume(volume.f());
        if (mc.screen == null && current != null && extPos == null) {
            boolean m = Compat.keyDown(GLFW.GLFW_KEY_M);
            boolean n = Compat.keyDown(GLFW.GLFW_KEY_N);
            if (m && !wasM) togglePause();
            if (n && !wasN) step(1);
            wasM = m;
            wasN = n;
        }
        boolean ended = extPos != null ? false : clockMode ? (duration > 0 && position() > duration) : player.finished();
        if (current != null && ended && autoNext.value) step(1);
    }

    // ------------------------------------------------------------------ rysowanie

    @Override
    public void onHud(GuiGraphics g, float partial) {
        if (current == null) return;
        int W = g.guiWidth(), H = g.guiHeight();
        float pos = position();
        if (showPlayer.value) drawPlayer(g, W, pos);
        if (showLyrics.value && !lrc.isEmpty()) drawLyrics(g, W, H, pos);
    }

    private void drawPlayer(GuiGraphics g, int W, float pos) {
        int w = 230, h = 24;
        int x = W / 2 - w / 2, y = 4;
        Draw.panel(g, x, y, w, h, Math.min(h / 2, Theme.radius() + 4), 1f);
        int ar = h - 8;
        Draw.rrectGrad(g, x + 4, y + 4, ar, ar, Math.min(6, ar / 2), Theme.accent(), Theme.accent2());
        Draw.textCentered(g, "♪", x + 4 + ar / 2, y + 8, 0xFFFFFFFF, false);
        String label = (artist.isEmpty() ? "" : artist + "  |  ") + title;
        Draw.text(g, Draw.ellipsize(label, w - 90), x + ar + 10, y + 5, Theme.TEXT, false);
        // pasek postepu
        int bx = x + ar + 10, bw = w - ar - 64, by = y + 16;
        Draw.rrect(g, bx, by, bw, 2, 1, 0x44FFFFFF);
        float frac = duration > 0 ? Anim.clamp01(pos / duration) : 0f;
        progressSmooth.set(frac);
        int fw = Math.max(2, (int) (bw * progressSmooth.get()));
        Draw.rrect(g, bx, by, fw, 2, 1, Theme.accent());
        Draw.disc(g, bx + fw, by + 1, 2, 0xFFFFFFFF);
        int sec = (int) pos;
        Draw.text(g, String.format("%d:%02d", sec / 60, sec % 60), bx + bw + 6, by - 3, Theme.DIM, false);
        // equalizer
        float t = Anim.time();
        for (int i = 0; i < 4; i++) {
            float amp = paused ? 0.15f : 0.35f + 0.65f * Math.abs((float) Math.sin(t * (3 + i * 1.3f) + i));
            int bh = (int) (12 * amp);
            Draw.fill(g, x + w - 18 + i * 3, y + 18 - bh, x + w - 16 + i * 3, y + 18, Draw.alpha(Theme.accent2(), 0.9f));
        }
    }

    private void drawLyrics(GuiGraphics g, int W, int H, float pos) {
        int idx = lrc.indexAt(pos);
        if (idx != lastLine) {
            lastLine = idx;
            lineStart = pos;
        }
        if (idx < 0) return;
        Lrc.Line line = lrc.lines.get(idx);
        if (line.text().isEmpty()) return;
        float age = pos - line.time();
        float total = Math.max(0.6f, lrc.endOf(idx) - line.time());
        float fadeOut = Anim.clamp01((total - age) / 0.35f);
        float prog = Anim.clamp01(age / Math.max(0.5f, total * 0.9f));
        float scale = lyricSize.f();
        int cy = (int) (H * lyricY.f() / 100f);
        String text = line.text();
        int w = Draw.width(text);
        int style = lyricStyle.index;
        float in = Anim.clamp01(age / 0.4f);

        float sc = scale;
        float dy = 0;
        float alphaAll = fadeOut;
        if (style == 2) { dy = (1 - Anim.outCubic(in)) * 14; alphaAll *= in; }
        else if (style == 1) alphaAll *= in;
        else if (style == 5) { sc = scale * (1.5f - 0.5f * Anim.outBack(in)); alphaAll *= Anim.clamp01(age / 0.25f); }

        Compat.push(g, W / 2f, cy + dy, sc);
        int n = text.length();
        int x = -w / 2;
        int accent = Theme.accent2();
        int shown = style == 3 ? (int) Math.ceil(n * Anim.clamp01(age / Math.min(1.2f, total * 0.7f))) : n;
        for (int i = 0; i < shown; i++) {
            String ch = String.valueOf(text.charAt(i));
            int cw = Draw.width(ch);
            float a = alphaAll;
            float oy = 0;
            if (style == 0) { // pop: kazda litera wyskakuje z opoznieniem
                float lp = Anim.clamp01((age - i * 0.025f) / 0.3f);
                a *= lp;
                oy = (1 - Anim.outBack(lp)) * 10;
            } else if (style == 4) {
                oy = (float) Math.sin(Anim.time() * 4 + i * 0.5f) * 2.2f;
                a *= in;
            }
            boolean sung = karaoke.value && i < n * prog;
            int col = Draw.alpha(sung ? Draw.lerp(accent, 0xFFFFFFFF, 0.2f) : 0xFFFFFFFF, a);
            Draw.text(g, ch, x, (int) oy - 4, col, true);
            x += cw;
        }
        Compat.pop(g);
        if (nextLine.value && idx + 1 < lrc.lines.size()) {
            String nt = lrc.lines.get(idx + 1).text();
            if (!nt.isEmpty()) {
                float na = Anim.clamp01((age - total * 0.35f) / 0.5f) * 0.45f * fadeOut;
                Compat.push(g, W / 2f, cy + 16 * scale, Math.max(0.8f, scale * 0.6f));
                Draw.textCentered(g, nt, 0, -4, Draw.alpha(0xFFFFFFFF, na), true);
                Compat.pop(g);
            }
        }
    }

    @Override
    public void drawPreview(GuiGraphics g, int px, int py, int w, int h, float t) {
        Draw.gradV(g, px, py, px + w, py + h, 0xFF1A1030, 0xFF3A1F5C);
        String text = "Na stol wjezdza kawior";
        float cycle = (t % 3f);
        int style = lyricStyle.index;
        float in = Anim.clamp01(cycle / 0.4f);
        float prog = Anim.clamp01(cycle / 2.4f);
        int tw = Draw.width(text);
        int x0 = px + w / 2 - tw / 2;
        int cy = py + h / 2;
        float dy = style == 2 ? (1 - Anim.outCubic(in)) * 10 : 0;
        int shown = style == 3 ? (int) Math.ceil(text.length() * Anim.clamp01(cycle / 1.8f)) : text.length();
        int x = x0;
        for (int i = 0; i < shown; i++) {
            String ch = String.valueOf(text.charAt(i));
            float a = Anim.clamp01((3f - cycle) / 0.3f);
            float oy = 0;
            if (style == 0) { float lp = Anim.clamp01((cycle - i * 0.03f) / 0.3f); a *= lp; oy = (1 - Anim.outBack(lp)) * 8; }
            else if (style == 4) { oy = (float) Math.sin(t * 4 + i * 0.5f) * 2f; a *= in; }
            else a *= in;
            boolean sung = karaoke.value && i < text.length() * prog;
            Draw.text(g, ch, x, (int) (cy + dy + oy) - 4, Draw.alpha(sung ? Theme.accent2() : 0xFFFFFFFF, a), true);
            x += Draw.width(ch);
        }
        Draw.rrect(g, px + 10, py + h - 14, w - 20, 3, 1, 0x44FFFFFF);
        Draw.rrect(g, px + 10, py + h - 14, (int) ((w - 20) * (t % 12f) / 12f), 3, 1, Theme.accent());
    }
}
