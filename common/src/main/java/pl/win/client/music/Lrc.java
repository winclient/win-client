package pl.win.client.music;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parser tekstow w formacie LRC ([mm:ss.xx] linia) z metadanymi [ar:] [ti:]. */
public final class Lrc {
    public record Line(float time, String text) {}

    public final List<Line> lines = new ArrayList<>();
    public String artist = "";
    public String title = "";

    private static final Pattern TIME = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern TAG = Pattern.compile("^\\[(ar|ti|al|by|offset):(.*)]$");

    public static Lrc parse(String text) {
        Lrc l = new Lrc();
        float offset = 0;
        for (String raw : text.split("\\r?\\n")) {
            String s = raw.trim();
            if (s.isEmpty()) continue;
            Matcher tag = TAG.matcher(s);
            if (tag.matches()) {
                String k = tag.group(1), v = tag.group(2).trim();
                switch (k) {
                    case "ar" -> l.artist = v;
                    case "ti" -> l.title = v;
                    case "offset" -> {
                        try { offset = Float.parseFloat(v) / 1000f; } catch (NumberFormatException ignored) {}
                    }
                    default -> {}
                }
                continue;
            }
            Matcher m = TIME.matcher(s);
            List<Float> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                float t = Integer.parseInt(m.group(1)) * 60f + Integer.parseInt(m.group(2));
                if (m.group(3) != null) {
                    String f = m.group(3);
                    t += Integer.parseInt(f) / (float) Math.pow(10, f.length());
                }
                times.add(t);
                end = m.end();
            }
            if (times.isEmpty()) continue;
            String body = s.substring(end).trim();
            for (float t : times) l.lines.add(new Line(t + offset, body));
        }
        l.lines.sort((a, b) -> Float.compare(a.time, b.time));
        return l;
    }

    public static Lrc load(Path file) {
        try {
            return parse(Files.readString(file, StandardCharsets.UTF_8));
        } catch (Exception e) {
            return new Lrc();
        }
    }

    /** Indeks linii aktywnej w danym czasie (-1 przed pierwsza). */
    public int indexAt(float t) {
        int idx = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).time <= t) idx = i;
            else break;
        }
        return idx;
    }

    public float endOf(int i) {
        return i + 1 < lines.size() ? lines.get(i + 1).time : lines.get(i).time + 4f;
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }
}
