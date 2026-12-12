package com.lyricvibes;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** All the settings, saved to config/lyricvibes.json */
public final class LyricsConfig {
    public enum Anchor {
        TOP_LEFT("Top Left"), TOP_CENTER("Top Center"), TOP_RIGHT("Top Right"),
        MIDDLE_LEFT("Middle Left"), CENTER("Center"), MIDDLE_RIGHT("Middle Right"),
        BOTTOM_LEFT("Bottom Left"), BOTTOM_CENTER("Bottom Center"), BOTTOM_RIGHT("Bottom Right");

        public final String label;

        Anchor(String label) {
            this.label = label;
        }

        /** 0 = left, 1 = center, 2 = right */
        public int horizontal() {
            return switch (this) {
                case TOP_LEFT, MIDDLE_LEFT, BOTTOM_LEFT -> 0;
                case TOP_CENTER, CENTER, BOTTOM_CENTER -> 1;
                default -> 2;
            };
        }

        /** 0 = top, 1 = middle, 2 = bottom */
        public int vertical() {
            return switch (this) {
                case TOP_LEFT, TOP_CENTER, TOP_RIGHT -> 0;
                case MIDDLE_LEFT, CENTER, MIDDLE_RIGHT -> 1;
                default -> 2;
            };
        }

        public Anchor next() {
            Anchor[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    public enum LyricFont {
        DEFAULT("Minecraft", null, null),
        UNIFORM("Minecraft Uniform", "minecraft", "uniform"),
        ENCHANTING("Enchanting Table", "minecraft", "alt"),
        PIXEL("Pixel", "lyricvibes", "pixel"),
        SCRIPT("Script", "lyricvibes", "script"),
        BOLD("Bold Caps", "lyricvibes", "bold"),
        DISPLAY("Display", "lyricvibes", "display");

        public final String label;
        private final String namespace;
        private final String path;

        LyricFont(String label, String namespace, String path) {
            this.label = label;
            this.namespace = namespace;
            this.path = path;
        }

        public Style style() {
            if (namespace == null) return Style.EMPTY;
            return Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath(namespace, path)));
        }

        public LyricFont next() {
            LyricFont[] all = values();
            return all[(ordinal() + 1) % all.length];
        }
    }

    public static final String[] COLOR_NAMES = {"White", "Pink", "Cyan", "Yellow", "Green", "Red", "Purple", "Orange"};
    public static final int[] COLOR_RGB = {0xFFFFFF, 0xFF8AD8, 0x7DF9FF, 0xFFEE58, 0x7CFC8A, 0xFF5C5C, 0xB388FF, 0xFFA94D};

    // ---- settings (public so Gson can save them) ----
    public boolean enabled = true;
    public Anchor anchor = Anchor.BOTTOM_CENTER;
    public int offsetX = 0;
    public int offsetY = -60;
    public float scale = 1.5f;
    public float opacity = 1.0f;
    public int colorIndex = 0;
    public LyricFont font = LyricFont.DEFAULT;
    public boolean shadow = true;
    public boolean outline = false;
    public boolean background = false;
    public int linesBefore = 1;
    public int linesAfter = 1;
    public int lineSpacing = 4;
    public long syncOffsetMs = 0L;

    // ---- load / save ----
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static LyricsConfig instance = new LyricsConfig();

    public static LyricsConfig get() {
        return instance;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("lyricvibes.json");
    }

    public static void load() {
        Path file = file();
        if (Files.exists(file)) {
            try {
                LyricsConfig loaded = GSON.fromJson(Files.readString(file), LyricsConfig.class);
                if (loaded != null) {
                    instance = loaded;
                    instance.sanitize();
                }
            } catch (Exception e) {
                System.err.println("[LyricVibes] Could not read config, using defaults: " + e);
            }
        }
        save();
    }

    public static void save() {
        try {
            Files.writeString(file(), GSON.toJson(instance));
        } catch (IOException e) {
            System.err.println("[LyricVibes] Could not save config: " + e);
        }
    }

    private void sanitize() {
        if (anchor == null) anchor = Anchor.BOTTOM_CENTER;
        if (font == null) font = LyricFont.DEFAULT;
        if (scale < 0.3f || scale > 8f) scale = 1.5f;
        if (opacity < 0.1f || opacity > 1f) opacity = 1f;
        if (colorIndex < 0 || colorIndex >= COLOR_RGB.length) colorIndex = 0;
        if (linesBefore < 0 || linesBefore > 5) linesBefore = 1;
        if (linesAfter < 0 || linesAfter > 5) linesAfter = 1;
    }

    public int colorRgb() {
        return COLOR_RGB[colorIndex];
    }
}
