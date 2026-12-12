package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shared glass-style visual language for all Nexium workspaces and tools. */
final class UiTheme {
    private static final int CYAN = 0xFF55DDEB;

    private UiTheme() {}

    static boolean light() {
        return RulesScreen.lightTheme;
    }

    static int blend(int from, int to, float amount) {
        float t = Math.max(0.0f, Math.min(1.0f, amount));
        int a = (int) (((from >>> 24) & 0xFF) * (1 - t) + ((to >>> 24) & 0xFF) * t);
        int r = (int) (((from >>> 16) & 0xFF) * (1 - t) + ((to >>> 16) & 0xFF) * t);
        int g = (int) (((from >>> 8) & 0xFF) * (1 - t) + ((to >>> 8) & 0xFF) * t);
        int b = (int) ((from & 0xFF) * (1 - t) + (to & 0xFF) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int text() {
        return light() ? 0xFF202938 : 0xFFF0F5F8;
    }

    static int muted() {
        return light() ? 0xFF687386 : 0xFFB0BEC9;
    }

    static int sep() {
        return light() ? 0xFFD9DEE7 : 0x765B7884;
    }

    static int accent() {
        return light() ? blend(CYAN, 0xFF18202C, 0.22f) : CYAN;
    }

    static int surface() {
        return light() ? 0xFFF7F8FB : 0xC91A2832;
    }

    static int surfaceRaised() {
        return light() ? 0xFFEEF1F6 : 0xB8324652;
    }

    static int surfaceCard() {
        return light() ? 0xFFFFFFFF : 0xA82B3E49;
    }

    /** Floating translucent workspace frame with a cyan glass edge. */
    static void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (w < 1 || h < 1) return;

        int right = x + w;
        int bottom = y + h;
        boolean isLight = light();
        int outline = isLight ? 0xFFD9E0EA : 0xB85B8792;
        int panel = isLight ? 0xFFF8FAFD : 0xC91A2832;
        int header = isLight ? 0xFFFFFFFF : 0xB52A3C47;

        g.fill(x - 5, y - 5, right + 5, bottom + 5, isLight ? 0x16000000 : 0x42000000);
        // A faint outer cyan trace creates the illuminated glass-frame effect.
        if (!isLight) {
            g.fill(x - 1, y - 1, right + 1, y, 0x3855DDEB);
            g.fill(x - 1, bottom, right + 1, bottom + 1, 0x2855DDEB);
        }
        g.fill(x, y, right, bottom, panel);
        g.fill(x, y, right, Math.min(bottom, y + 42), header);
        g.fill(x, y + 41, right, y + 42, outline);
        g.fill(x, y, x + 3, Math.min(bottom, y + 42), accent());
        g.fill(x, y, right, y + 1, outline);
        g.fill(x, bottom - 1, right, bottom, outline);
        g.fill(x, y, x + 1, bottom, outline);
        g.fill(right - 1, y, right, bottom, outline);
    }

    /** Raised translucent content card. */
    static void drawCard(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean highlighted) {
        if (w < 1 || h < 1) return;
        int fill = surfaceCard();
        int edge = light() ? 0xFFE1E6EE : 0x765B7884;
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w, y + 1, edge);
        g.fill(x, y + h - 1, x + w, y + h, edge);
        g.fill(x, y, x + 1, y + h, edge);
        g.fill(x + w - 1, y, x + w, y + h, edge);
        if (highlighted) g.fill(x, y, x + 3, y + h, accent());
    }

    static void drawDivider(GuiGraphicsExtractor g, int x, int y, int width) {
        if (width > 0) g.fill(x, y, x + width, y + 1, sep());
    }
}