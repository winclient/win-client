package pl.win.client.music;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Analiza MP3: dlugosc, poczatek/koniec wokalu (glosnosc), tempo i siatka uderzen (rytm). */
public final class Analyzer {
    public static final class Result {
        public float duration;
        public float firstVoice;
        public float lastVoice;
        public float beat = 0.5f;      // okres uderzenia w sekundach
        public float phase;            // czas pierwszego uderzenia
        public float bpm() { return 60f / beat; }

        /** Najblizszy punkt siatki rytmu do czasu t. */
        public float snap(float t) {
            float k = Math.round((t - phase) / beat);
            return phase + k * beat;
        }
    }

    private Analyzer() {}

    public static Result analyze(Path mp3) throws Exception {
        List<Float> rms = new ArrayList<>();
        float frameSec = 0.026f;
        try (InputStream in = new BufferedInputStream(Files.newInputStream(mp3), 1 << 16)) {
            Bitstream bs = new Bitstream(in);
            Decoder dec = new Decoder();
            Header h;
            while ((h = bs.readFrame()) != null) {
                frameSec = h.ms_per_frame() / 1000f;
                SampleBuffer out = (SampleBuffer) dec.decodeFrame(h, bs);
                short[] b = out.getBuffer();
                int n = out.getBufferLength();
                double sum = 0;
                for (int i = 0; i < n; i++) sum += (double) b[i] * b[i];
                rms.add((float) Math.sqrt(sum / Math.max(1, n)) / 32768f);
                bs.closeFrame();
            }
        }
        int N = rms.size();
        Result r = new Result();
        r.duration = N * frameSec;
        if (N < 50) {
            r.firstVoice = 0;
            r.lastVoice = r.duration;
            return r;
        }
        float[] e = new float[N];
        double mean = 0;
        for (int i = 0; i < N; i++) { e[i] = rms.get(i); mean += e[i]; }
        mean /= N;
        // poczatek / koniec: wygladzona glosnosc przekracza 55% sredniej (min. 2 s)
        int w = Math.max(1, (int) (1.0f / frameSec));
        float[] sm = new float[N];
        double acc = 0;
        for (int i = 0; i < N; i++) {
            acc += e[i];
            if (i >= w) acc -= e[i - w];
            sm[i] = (float) (acc / Math.min(i + 1, w));
        }
        int a = 0, z = N - 1;
        while (a < N - 1 && sm[a] < mean * 0.55) a++;
        while (z > a && sm[z] < mean * 0.4) z--;
        r.firstVoice = a * frameSec;
        r.lastVoice = Math.max(r.firstVoice + 5f, z * frameSec);
        // przeplyw energii (onsety)
        float[] flux = new float[N];
        for (int i = 1; i < N; i++) {
            double loc = 0;
            int c = 0;
            for (int k = Math.max(0, i - 8); k < i; k++) { loc += e[k]; c++; }
            flux[i] = (float) Math.max(0, e[i] - loc / Math.max(1, c));
        }
        // tempo: autokorelacja strumienia onsetow w zakresie 75-175 BPM
        int lmin = Math.max(2, (int) (60f / 175f / frameSec)), lmax = (int) (60f / 75f / frameSec);
        double best = -1;
        int bl = (lmin + lmax) / 2;
        for (int lag = lmin; lag <= lmax; lag++) {
            double s = 0;
            for (int i = lag; i < N; i++) s += flux[i] * flux[i - lag];
            s /= (N - lag);
            // lekka preferencja srodka zakresu (unika polowienia/podwajania tempa)
            double bias = 1.0 - 0.15 * Math.abs(lag - (lmin + lmax) / 2.0) / ((lmax - lmin) / 2.0 + 1);
            if (s * bias > best) { best = s * bias; bl = lag; }
        }
        r.beat = bl * frameSec;
        // faza: przesuniecie siatki o najwiekszej sumie onsetow
        double bestPhase = -1;
        int bp = 0;
        for (int p = 0; p < bl; p++) {
            double s = 0;
            for (int i = p; i < N; i += bl) s += flux[i];
            if (s > bestPhase) { bestPhase = s; bp = p; }
        }
        r.phase = bp * frameSec;
        return r;
    }
}
