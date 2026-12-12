package com.lyricvibes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses the common ".lrc" synced-lyrics format: [mm:ss.xx] text */
public final class LrcParser {
    public record Line(long timeMs, String text) {}

    private static final Pattern TIMESTAMP = Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern WORD_TAG = Pattern.compile("<\\d+:\\d+(?:[.:]\\d+)?>");

    private LrcParser() {}

    public static List<Line> parse(String content) {
        List<Line> out = new ArrayList<>();
        if (content == null) return out;

        for (String raw : content.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;

            Matcher m = TIMESTAMP.matcher(line);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find() && m.start() == end) {
                long minutes = Long.parseLong(m.group(1));
                long seconds = Long.parseLong(m.group(2));
                long millis = 0;
                String frac = m.group(3);
                if (frac != null) {
                    millis = Long.parseLong(frac);
                    if (frac.length() == 1) millis *= 100;
                    else if (frac.length() == 2) millis *= 10;
                }
                times.add(minutes * 60_000L + seconds * 1000L + millis);
                end = m.end();
            }
            if (times.isEmpty()) continue;

            String text = WORD_TAG.matcher(line.substring(end)).replaceAll("").trim();
            for (long t : times) out.add(new Line(t, text));
        }

        out.sort(Comparator.comparingLong(Line::timeMs));
        return out;
    }
}
