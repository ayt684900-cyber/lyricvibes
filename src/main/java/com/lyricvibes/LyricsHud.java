package com.lyricvibes;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;

/** Draws the lyrics on the 2D HUD (this is drawn after shaders, so shader packs cannot cover it). */
public final class LyricsHud {
    private LyricsHud() {}

    /** @param preview true when the settings screen is open (shows sample text if nothing is loaded) */
    public static void draw(GuiGraphics g, boolean preview) {
        LyricsConfig cfg = LyricsConfig.get();
        if (!cfg.enabled && !preview) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        LyricsPlayer player = LyricVibesClient.PLAYER;

        List<String> texts = new ArrayList<>();
        int currentSlot = cfg.linesBefore;

        if (player.hasLyrics()) {
            int idx = player.currentIndex(cfg.syncOffsetMs);
            for (int i = -cfg.linesBefore; i <= cfg.linesAfter; i++) {
                String t = player.textAt(idx + i);
                if (i == 0 && t.isEmpty() && idx >= 0) t = "\u266A";
                texts.add(t);
            }
        } else if (preview) {
            for (int i = -cfg.linesBefore; i <= cfg.linesAfter; i++) {
                texts.add(i == 0 ? "Your lyrics will show up here" : (i < 0 ? "the line before" : "the line after"));
            }
        } else {
            return;
        }

        boolean any = false;
        for (String t : texts) {
            if (!t.isEmpty()) {
                any = true;
                break;
            }
        }
        if (!any) return;

        Style style = cfg.font.style();
        List<Component> comps = new ArrayList<>();
        int maxW = 1;
        for (String t : texts) {
            Component c = Component.literal(t).withStyle(style);
            comps.add(c);
            maxW = Math.max(maxW, font.width(c));
        }

        int step = font.lineHeight + cfg.lineSpacing;
        int totalH = texts.size() * step - cfg.lineSpacing;

        float s = cfg.scale;
        float blockW = maxW * s;
        float blockH = totalH * s;
        int screenW = g.guiWidth();
        int screenH = g.guiHeight();
        int margin = 8;

        float x = switch (cfg.anchor.horizontal()) {
            case 0 -> margin;
            case 1 -> (screenW - blockW) / 2f;
            default -> screenW - blockW - margin;
        };
        float y = switch (cfg.anchor.vertical()) {
            case 0 -> margin;
            case 1 -> (screenH - blockH) / 2f;
            default -> screenH - blockH - margin;
        };
        x += cfg.offsetX;
        y += cfg.offsetY;

        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(s, s);

        if (cfg.background) {
            int bgAlpha = Math.max(10, (int) (0x70 * cfg.opacity));
            g.fill(-5, -4, maxW + 5, totalH + 4, bgAlpha << 24);
        }

        int rgb = cfg.colorRgb();
        for (int i = 0; i < comps.size(); i++) {
            if (texts.get(i).isEmpty()) continue;
            Component c = comps.get(i);
            int w = font.width(c);
            int lx = switch (cfg.anchor.horizontal()) {
                case 0 -> 0;
                case 1 -> (maxW - w) / 2;
                default -> maxW - w;
            };
            int ly = i * step;

            float a = (i == currentSlot) ? cfg.opacity : cfg.opacity * 0.5f;
            int alpha = Math.max(10, Math.min(255, (int) (a * 255f)));
            int argb = (alpha << 24) | rgb;

            if (cfg.outline) {
                int black = alpha << 24;
                g.drawString(font, c, lx - 1, ly, black, false);
                g.drawString(font, c, lx + 1, ly, black, false);
                g.drawString(font, c, lx, ly - 1, black, false);
                g.drawString(font, c, lx, ly + 1, black, false);
                g.drawString(font, c, lx, ly, argb, false);
            } else {
                g.drawString(font, c, lx, ly, argb, cfg.shadow);
            }
        }

        g.pose().popMatrix();
    }
}
