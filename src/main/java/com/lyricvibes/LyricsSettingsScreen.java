package com.lyricvibes;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.DoubleConsumer;

/** The in-game settings screen. A live preview of your lyrics is drawn while it is open. */
public class LyricsSettingsScreen extends Screen {
    private EditBox songBox;
    private int statusY = 200;

    public LyricsSettingsScreen() {
        super(Component.literal("LyricVibes"));
    }

    @Override
    protected void init() {
        LyricsConfig cfg = LyricsConfig.get();
        int w = 150;
        int gap = 5;
        int x1 = 10;
        int x2 = x1 + w + gap;
        int rowH = 22;
        int y = 28;

        // --- song search ---
        songBox = new EditBox(this.font, x1, y, w * 2 + gap - 65, 20, Component.literal("Song"));
        songBox.setMaxLength(120);
        songBox.setHint(Component.literal("artist - song name"));
        addRenderableWidget(songBox);
        addRenderableWidget(Button.builder(Component.literal("Search"), b -> {
            String q = songBox.getValue().trim();
            if (!q.isEmpty()) LyricVibesClient.search(q);
        }).bounds(x1 + w * 2 + gap - 60, y, 60, 20).build());
        y += rowH + 6;

        // --- left column ---
        addRenderableWidget(Button.builder(Component.literal("Position: " + cfg.anchor.label), b -> {
            cfg.anchor = cfg.anchor.next();
            b.setMessage(Component.literal("Position: " + cfg.anchor.label));
        }).bounds(x1, y, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Font: " + cfg.font.label), b -> {
            cfg.font = cfg.font.next();
            b.setMessage(Component.literal("Font: " + cfg.font.label));
        }).bounds(x1, y + rowH, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Color: " + LyricsConfig.COLOR_NAMES[cfg.colorIndex]), b -> {
            cfg.colorIndex = (cfg.colorIndex + 1) % LyricsConfig.COLOR_RGB.length;
            b.setMessage(Component.literal("Color: " + LyricsConfig.COLOR_NAMES[cfg.colorIndex]));
        }).bounds(x1, y + rowH * 2, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Shadow: " + onOff(cfg.shadow)), b -> {
            cfg.shadow = !cfg.shadow;
            b.setMessage(Component.literal("Shadow: " + onOff(cfg.shadow)));
        }).bounds(x1, y + rowH * 3, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Outline: " + onOff(cfg.outline)), b -> {
            cfg.outline = !cfg.outline;
            b.setMessage(Component.literal("Outline: " + onOff(cfg.outline)));
        }).bounds(x1, y + rowH * 4, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Background: " + onOff(cfg.background)), b -> {
            cfg.background = !cfg.background;
            b.setMessage(Component.literal("Background: " + onOff(cfg.background)));
        }).bounds(x1, y + rowH * 5, w, 20).build());

        // --- right column ---
        addRenderableWidget(new ValueSlider(x2, y, w, 20, "Size", 0.5, 4.0, cfg.scale, "%.2f",
                v -> cfg.scale = (float) v));
        addRenderableWidget(new ValueSlider(x2, y + rowH, w, 20, "Left/Right", -400, 400, cfg.offsetX, "%.0f",
                v -> cfg.offsetX = (int) Math.round(v)));
        addRenderableWidget(new ValueSlider(x2, y + rowH * 2, w, 20, "Up/Down", -400, 400, cfg.offsetY, "%.0f",
                v -> cfg.offsetY = (int) Math.round(v)));
        addRenderableWidget(new ValueSlider(x2, y + rowH * 3, w, 20, "Opacity", 0.2, 1.0, cfg.opacity, "%.2f",
                v -> cfg.opacity = (float) v));

        addRenderableWidget(Button.builder(Component.literal("Lines before: " + cfg.linesBefore), b -> {
            cfg.linesBefore = (cfg.linesBefore + 1) % 4;
            b.setMessage(Component.literal("Lines before: " + cfg.linesBefore));
        }).bounds(x2, y + rowH * 4, w, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Lines after: " + cfg.linesAfter), b -> {
            cfg.linesAfter = (cfg.linesAfter + 1) % 4;
            b.setMessage(Component.literal("Lines after: " + cfg.linesAfter));
        }).bounds(x2, y + rowH * 5, w, 20).build());

        // --- done ---
        int doneY = y + rowH * 6 + 4;
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
                .bounds(x1, doneY, w * 2 + gap, 20).build());
        statusY = doneY + 26;
    }

    private static String onOff(boolean v) {
        return v ? "ON" : "OFF";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(this.font, "LyricVibes settings", 10, 12, 0xFFFFFFFF, true);
        g.drawString(this.font, LyricVibesClient.status, 10, statusY, 0xFFBBBBBB, false);
        LyricsHud.draw(g, true);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        LyricsConfig.save();
        super.onClose();
    }

    /** A slider that shows "Label: value" and reports changes. */
    private static final class ValueSlider extends AbstractSliderButton {
        private final String label;
        private final double min;
        private final double max;
        private final String format;
        private final DoubleConsumer setter;

        ValueSlider(int x, int y, int width, int height, String label, double min, double max,
                    double current, String format, DoubleConsumer setter) {
            super(x, y, width, height, Component.empty(), (current - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.format = format;
            this.setter = setter;
            updateMessage();
        }

        private double actual() {
            return min + (max - min) * this.value;
        }

        @Override
        protected void updateMessage() {
            if (label == null) return;
            setMessage(Component.literal(label + ": " + String.format(Locale.ROOT, format, actual())));
        }

        @Override
        protected void applyValue() {
            setter.accept(actual());
        }
    }
}
