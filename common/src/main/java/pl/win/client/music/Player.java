package pl.win.client.music;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Odtwarzacz MP3 w osobnym watku (javazoom JLayer + javax.sound).
 * Pozycje liczy z liczby wyslanych probek, wiec teksty LRC sa zsynchronizowane z dzwiekiem.
 */
public final class Player {
    private volatile Thread thread;
    private volatile boolean stop;
    private volatile boolean paused;
    private volatile long playedFrames;
    private volatile int sampleRate = 44100;
    private volatile float gainDb;
    private volatile boolean finished;
    public volatile String error = "";
    private volatile SourceDataLine line;
    private volatile float seekTo = -1f;
    private Path file;

    public boolean playing() {
        return thread != null && thread.isAlive() && !finished;
    }

    public boolean finished() {
        return finished;
    }

    public boolean paused() {
        return paused;
    }

    public void pause(boolean p) {
        paused = p;
    }

    /** Pozycja odtwarzania w sekundach. */
    public float position() {
        return playedFrames / (float) sampleRate;
    }

    public void setVolume(float v01) {
        // 0..1 -> -40 dB .. 0 dB
        gainDb = v01 <= 0.001f ? -80f : (float) (20 * Math.log10(v01));
        SourceDataLine l = line;
        if (l != null) apply(l);
    }

    private void apply(SourceDataLine l) {
        try {
            if (l.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl c = (FloatControl) l.getControl(FloatControl.Type.MASTER_GAIN);
                c.setValue(Math.max(c.getMinimum(), Math.min(c.getMaximum(), gainDb)));
            }
        } catch (Exception ignored) {}
    }

    public void play(Path mp3, float startSec) {
        stop();
        file = mp3;
        stop = false;
        paused = false;
        finished = false;
        error = "";
        playedFrames = 0;
        seekTo = startSec;
        Thread t = new Thread(this::run, "WIN-Music");
        t.setDaemon(true);
        thread = t;
        t.start();
    }

    public void seek(float sec) {
        if (file == null) return;
        play(file, Math.max(0, sec));
    }

    public void stop() {
        stop = true;
        Thread t = thread;
        if (t != null) {
            try { t.join(400); } catch (InterruptedException ignored) {}
        }
        thread = null;
        SourceDataLine l = line;
        if (l != null) {
            try { l.stop(); l.close(); } catch (Exception ignored) {}
        }
        line = null;
    }

    private void run() {
        try (InputStream in = new BufferedInputStream(Files.newInputStream(file), 1 << 16)) {
            Bitstream bs = new Bitstream(in);
            Decoder dec = new Decoder();
            SourceDataLine sdl = null;
            float skip = Math.max(0, seekTo);
            long count = 0;
            while (!stop) {
                Header h = bs.readFrame();
                if (h == null) break;
                SampleBuffer buf = (SampleBuffer) dec.decodeFrame(h, bs);
                bs.closeFrame();
                int ch = buf.getChannelCount();
                int sr = buf.getSampleFrequency();
                sampleRate = sr;
                int frames = buf.getBufferLength() / ch;
                if (count < skip * sr) {
                    count += frames;
                    playedFrames = count;
                    continue;
                }
                if (sdl == null) {
                    AudioFormat fmt = new AudioFormat(sr, 16, ch, true, false);
                    sdl = AudioSystem.getSourceDataLine(fmt);
                    sdl.open(fmt, sr * ch * 2 / 5);
                    apply(sdl);
                    sdl.start();
                    line = sdl;
                }
                while (paused && !stop) {
                    Thread.sleep(40);
                }
                short[] pcm = buf.getBuffer();
                int len = buf.getBufferLength();
                byte[] out = new byte[len * 2];
                for (int i = 0; i < len; i++) {
                    out[i * 2] = (byte) (pcm[i] & 0xFF);
                    out[i * 2 + 1] = (byte) ((pcm[i] >> 8) & 0xFF);
                }
                sdl.write(out, 0, out.length);
                count += frames;
                playedFrames = count;
            }
            if (sdl != null && !stop) sdl.drain();
        } catch (Throwable t) {
            error = t.getClass().getSimpleName() + ": " + t.getMessage();
        } finally {
            SourceDataLine l = line;
            if (l != null) {
                try { l.stop(); l.close(); } catch (Exception ignored) {}
            }
            finished = !stop;
        }
    }
}
