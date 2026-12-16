package pl.win.client.core;

/** Animacje: czas, easing i wygladzane wartosci. */
public final class Anim {
    private static final long START = System.nanoTime();

    private Anim() {}

    /** Czas w sekundach od startu moda. */
    public static float time() {
        return (System.nanoTime() - START) / 1_000_000_000f;
    }

    public static float clamp01(float t) {
        return t < 0 ? 0 : Math.min(t, 1);
    }

    public static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    public static float outCubic(float t) {
        t = clamp01(t);
        float u = 1 - t;
        return 1 - u * u * u;
    }

    public static float inCubic(float t) {
        t = clamp01(t);
        return t * t * t;
    }

    public static float inOutCubic(float t) {
        t = clamp01(t);
        return t < 0.5f ? 4 * t * t * t : 1 - (float) Math.pow(-2 * t + 2, 3) / 2;
    }

    public static float outBack(float t) {
        t = clamp01(t);
        float c1 = 1.70158f, c3 = c1 + 1;
        float u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    }

    public static float outBounce(float t) {
        t = clamp01(t);
        float n1 = 7.5625f, d1 = 2.75f;
        if (t < 1 / d1) return n1 * t * t;
        if (t < 2 / d1) { t -= 1.5f / d1; return n1 * t * t + 0.75f; }
        if (t < 2.5 / d1) { t -= 2.25f / d1; return n1 * t * t + 0.9375f; }
        t -= 2.625f / d1;
        return n1 * t * t + 0.984375f;
    }

    public static float outElastic(float t) {
        t = clamp01(t);
        if (t == 0 || t == 1) return t;
        return (float) (Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)) + 1);
    }

    /** Wartosc plynnie zmierzajaca do celu (wykladnicze wygaszanie, niezalezne od FPS). */
    public static final class Smooth {
        private float value;
        private float target;
        private long last = System.nanoTime();
        public float speed;

        public Smooth(float start, float speed) {
            this.value = start;
            this.target = start;
            this.speed = speed;
        }

        public void set(float target) {
            this.target = target;
        }

        public void snap(float v) {
            this.value = v;
            this.target = v;
        }

        public float target() {
            return target;
        }

        public float get() {
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - last) / 1_000_000_000f);
            last = now;
            value += (target - value) * (1f - (float) Math.exp(-speed * dt));
            if (Math.abs(target - value) < 0.0005f) value = target;
            return value;
        }
    }

    /** Animacja czasowa 0..1 uruchamiana recznie (wejscia, skoki, rzut perla). */
    public static final class Timeline {
        private long startNanos = -1;
        public final float duration;

        public Timeline(float duration) {
            this.duration = duration;
        }

        public void start() {
            startNanos = System.nanoTime();
        }

        public void reset() {
            startNanos = -1;
        }

        public boolean running() {
            return startNanos >= 0 && progress() < 1f;
        }

        public boolean started() {
            return startNanos >= 0;
        }

        public float progress() {
            if (startNanos < 0) return 0f;
            return clamp01((System.nanoTime() - startNanos) / 1_000_000_000f / duration);
        }

        public float seconds() {
            if (startNanos < 0) return 0f;
            return (System.nanoTime() - startNanos) / 1_000_000_000f;
        }
    }
}
