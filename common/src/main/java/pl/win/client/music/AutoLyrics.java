package pl.win.client.music;

import java.util.ArrayList;
import java.util.List;

/** Zwykly tekst (linie) -> czasy: linie rozkladane po dlugosci utworu i przyciagane do rytmu. */
public final class AutoLyrics {
    private AutoLyrics() {}

    /** Dzieli tekst na linie: nowe linie albo znaki / i | */
    public static List<String> split(String raw) {
        List<String> out = new ArrayList<>();
        for (String s : raw.split("\\r?\\n|\\s*[/|]\\s*")) {
            String t = s.trim();
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }

    /** a == null: tryb zegara (bez pliku audio) - 4 uderzenia na linie przy zadanym BPM. */
    public static Lrc layout(List<String> lines, Analyzer.Result a, float bpm) {
        Lrc l = new Lrc();
        if (lines.isEmpty()) return l;
        float beat, phase, t0, t1;
        if (a != null) {
            beat = a.beat;
            if (bpm > 0) beat = 60f / bpm;
            phase = a.phase;
            t0 = a.firstVoice;
            t1 = a.lastVoice;
        } else {
            beat = 60f / (bpm > 0 ? bpm : 100f);
            phase = 0;
            t0 = beat * 2;
            t1 = t0 + lines.size() * beat * 4;
        }
        double total = 0;
        double[] wt = new double[lines.size()];
        for (int i = 0; i < wt.length; i++) {
            wt[i] = Math.max(10, lines.get(i).length());
            total += wt[i];
        }
        float prev = -1e9f;
        double cum = 0;
        for (int i = 0; i < lines.size(); i++) {
            float raw = (float) (t0 + (t1 - t0) * cum / total);
            cum += wt[i];
            float k = Math.round((raw - phase) / beat);
            float t = phase + k * beat;
            if (t < prev + beat * 0.99f) t = prev + beat;
            l.lines.add(new Lrc.Line(t, lines.get(i)));
            prev = t;
        }
        // koniec ostatniej linii
        l.lines.add(new Lrc.Line(prev + beat * 4, ""));
        return l;
    }
}
