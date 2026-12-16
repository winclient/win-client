package pl.win.client.core;

import com.google.gson.JsonObject;

import java.util.function.Supplier;

/** Ustawienia modulow (przelacznik, suwak, tryb, kolor, tekst) z zapisem do JSON. */
public abstract class Setting {
    public final String id;
    public String owner = "";
    public Supplier<Boolean> visible = () -> true;

    protected Setting(String id) {
        this.id = id;
    }

    public Setting visibleIf(Supplier<Boolean> v) {
        this.visible = v;
        return this;
    }

    public String label() {
        String key = "set." + owner + "." + id;
        String t = I18n.tr(key);
        return t.equals(key) ? I18n.tr("set." + id) : t;
    }

    public abstract void save(JsonObject o);

    public abstract void load(JsonObject o);

    public static class Bool extends Setting {
        public boolean value;

        public Bool(String id, boolean def) {
            super(id);
            this.value = def;
        }

        public void save(JsonObject o) { o.addProperty(id, value); }

        public void load(JsonObject o) {
            if (o.has(id)) value = o.get(id).getAsBoolean();
        }
    }

    public static class Num extends Setting {
        public double value;
        public final double min, max, step;
        public String suffix = "";

        public Num(String id, double def, double min, double max, double step) {
            super(id);
            this.value = def;
            this.min = min;
            this.max = max;
            this.step = step;
        }

        public Num suffix(String s) {
            this.suffix = s;
            return this;
        }

        public float f() { return (float) value; }

        public int i() { return (int) Math.round(value); }

        public void setClamped(double v) {
            if (step > 0) v = Math.round(v / step) * step;
            value = Math.max(min, Math.min(max, v));
        }

        public float norm() { return (float) ((value - min) / (max - min)); }

        public String display() {
            if (step >= 1 || Math.abs(value - Math.round(value)) < 1e-9) return Math.round(value) + suffix;
            return String.format(java.util.Locale.ROOT, "%.2f", value) + suffix;
        }

        public void save(JsonObject o) { o.addProperty(id, value); }

        public void load(JsonObject o) {
            if (o.has(id)) setClamped(o.get(id).getAsDouble());
        }
    }

    public static class Mode extends Setting {
        public final String[] modes;
        public int index;

        public Mode(String id, int def, String... modes) {
            super(id);
            this.modes = modes;
            this.index = def;
        }

        public String get() { return modes[index]; }

        public boolean is(String m) { return modes[index].equals(m); }

        public void next() { index = (index + 1) % modes.length; }

        public void set(int i) { index = Math.floorMod(i, modes.length); }

        public void save(JsonObject o) { o.addProperty(id, modes[index]); }

        public void load(JsonObject o) {
            if (!o.has(id)) return;
            String v = o.get(id).getAsString();
            for (int i = 0; i < modes.length; i++) if (modes[i].equals(v)) index = i;
        }
    }

    public static class Color extends Setting {
        public int argb;

        public Color(String id, int argb) {
            super(id);
            this.argb = argb;
        }

        public void save(JsonObject o) { o.addProperty(id, argb); }

        public void load(JsonObject o) {
            if (o.has(id)) argb = o.get(id).getAsInt();
        }
    }

    public static class Text extends Setting {
        public String value;
        public final String hint;

        public Text(String id, String def, String hint) {
            super(id);
            this.value = def;
            this.hint = hint;
        }

        public void save(JsonObject o) { o.addProperty(id, value); }

        public void load(JsonObject o) {
            if (o.has(id)) value = o.get(id).getAsString();
        }
    }

    /** Klawisz (kod GLFW, 0 = brak) - przypisanie do przelaczenia modulu. */
    public static class Key extends Setting {
        public int value;

        public Key(String id, int def) {
            super(id);
            this.value = def;
        }

        public void save(JsonObject o) { o.addProperty(id, value); }

        public void load(JsonObject o) {
            if (o.has(id)) value = o.get(id).getAsInt();
        }

        public String keyName() {
            if (value <= 0) return I18n.tr("ui.unbound");
            String n = org.lwjgl.glfw.GLFW.glfwGetKeyName(value, 0);
            if (n != null && !n.isEmpty()) return n.toUpperCase();
            return switch (value) {
                case org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE -> "SPACE";
                case org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_SHIFT -> "L-SHIFT";
                case org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_SHIFT -> "R-SHIFT";
                case org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_CONTROL -> "L-CTRL";
                case org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_CONTROL -> "R-CTRL";
                case org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT_ALT -> "L-ALT";
                case org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT_ALT -> "R-ALT";
                case org.lwjgl.glfw.GLFW.GLFW_KEY_TAB -> "TAB";
                default -> value >= org.lwjgl.glfw.GLFW.GLFW_KEY_F1 && value <= org.lwjgl.glfw.GLFW.GLFW_KEY_F12
                        ? "F" + (value - org.lwjgl.glfw.GLFW.GLFW_KEY_F1 + 1) : "KEY " + value;
            };
        }
    }
}
