package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shared minimal visual system for every Nexium menu. */
final class UiTheme {
    private UiTheme() {
    }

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
        return light() ? 0xFF202938 : 0xFFE8ECF3;
    }

    static int muted() {
        return light() ? 0xFF687386 : 0xFF929EAF;
    }

    static int sep() {
        return light() ? 0xFFD9DEE7 : 0xFF303A49;
    }

    static int accent() {
        return light() ? blend(ModSettings.accentA(), 0xFF18202C, 0.38f) : ModSettings.accentA();
    }

    static int surface() {
        return light() ? 0xFFF7F8FB : 0xFF171D27;
    }

    static int surfaceRaised() {
        return light() ? 0xFFEEF1F6 : 0xFF1D2531;
    }

    /** Flat panel, one-pixel outline and a short accent rail. */
    static void drawPanel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        if (w < 1 || h < 1) return;

        int right = x + w;
        int bottom = y + h;
        boolean isLight = light();
        int outline = blend(ModSettings.getFrameColor(), isLight ? 0xFFD5DBE5 : 0xFF303A49, 0.68f);
        int panel = isLight ? 0xFFF7F8FB : 0xFF171D27;
        int header = isLight ? 0xFFF1F3F7 : 0xFF1B222D;

        g.fill(x - 4, y - 4, right + 4, bottom + 4, isLight ? 0x16000000 : 0x42000000);
        g.fill(x - 1, y - 1, right + 1, bottom + 1, outline);
        g.fill(x, y, right, bottom, panel);
        g.fill(x + 1, y + 1, right - 1, Math.min(bottom - 1, y + 43), header);
        g.fill(x + 1, y + 42, right - 1, y + 43, outline);
        g.fill(x + 1, y + 1, Math.min(right - 1, x + 34), y + 3, accent());
    }

    /** Quiet inset surface used for cards and grouped settings. */
    static void drawCard(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean highlighted) {
        if (w < 1 || h < 1) return;
        int fill = light() ? 0xFFF0F2F6 : 0xFF1D2531;
        int edge = light() ? 0xFFDCE1E9 : 0xFF303A49;
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w, y + 1, edge);
        g.fill(x, y + h - 1, x + w, y + h, edge);
        g.fill(x, y, x + 1, y + h, edge);
        g.fill(x + w - 1, y, x + w, y + h, edge);
        if (highlighted) g.fill(x, y, x + 2, y + h, accent());
    }

    static void drawDivider(GuiGraphicsExtractor g, int x, int y, int width) {
        if (width > 0) g.fill(x, y, x + width, y + 1, sep());
    }
}
