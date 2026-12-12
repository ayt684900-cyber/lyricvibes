package com.lyricvibes;

import java.util.List;

/** A simple timer that tracks where we are in the song. */
public final class LyricsPlayer {
    private List<LrcParser.Line> lines = List.of();
    private String title = "";
    private boolean playing = false;
    private long baseNanos = 0L;
    private long baseMs = 0L;

    public void load(List<LrcParser.Line> newLines, String newTitle) {
        this.lines = newLines;
        this.title = newTitle;
        this.playing = false;
        this.baseMs = 0L;
    }

    public boolean hasLyrics() {
        return !lines.isEmpty();
    }

    public String title() {
        return title;
    }

    public boolean isPlaying() {
        return playing;
    }

    public long positionMs() {
        if (playing) {
            return baseMs + (System.nanoTime() - baseNanos) / 1_000_000L;
        }
        return baseMs;
    }

    public void play() {
        if (!playing) {
            baseNanos = System.nanoTime();
            playing = true;
        }
    }

    public void pause() {
        if (playing) {
            baseMs = positionMs();
            playing = false;
        }
    }

    public void toggle() {
        if (playing) pause();
        else play();
    }

    public void restart() {
        baseMs = 0L;
        baseNanos = System.nanoTime();
    }

    /** Index of the line that should be showing now (-1 if the song has not reached the first line). */
    public int currentIndex(long offsetMs) {
        long pos = positionMs() + offsetMs;
        int lo = 0;
        int hi = lines.size() - 1;
        int result = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (lines.get(mid).timeMs() <= pos) {
                result = mid;
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return result;
    }

    public String textAt(int index) {
        if (index < 0 || index >= lines.size()) return "";
        return lines.get(index).text();
    }
}
