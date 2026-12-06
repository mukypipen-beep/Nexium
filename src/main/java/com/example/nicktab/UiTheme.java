package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shared Neon Purple palette and panel rendering for Nexium screens. */
final class UiTheme {
    private static final int DEEP = 0xFF0B0714;
    private static final int SURFACE_TOP = 0xF5221734;
    private static final int SURFACE_BOTTOM = 0xF50D0A18;
    private static final int PURPLE_GLOW = 0xFF9B63FF;
    private static final int VIOLET = 0xFF7042D2;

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
        return light() ? 0xFF2D3748 : 0xFFF2ECFF;
    }

    static int muted() {
        return light() ? 0xFF5A6478 : 0xFFC1B2DC;
    }

    static int sep() {
        return light() ? 0xFFB8C0D0 : 0xFF594276;
    }

    static int accent() {
        return light() ? blend(ModSettings.accentA(), 0xFF000000, 0.5f) : ModSettings.accentA();
    }

    static int surface() {
        return light() ? 0xFFF0F2F8 : 0xF51A1228;
    }

    static int surfaceRaised() {
        return light() ? 0xFFE5E8F2 : 0xF52A1D3D;
    }

    static void drawPanel(GuiGraphicsExtractor g, int px, int py, int w, int h) {
        if (w <= 0 || h <= 0) return;

        int right = px + w;
        int bottom = py + h;
        boolean light = light();

        // Soft outer glow: several low-alpha layers avoid a harsh neon outline.
        if (!light) {
            for (int i = 9; i >= 1; i--) {
                int alpha = Math.max(1, 11 - i);
                int color = (alpha << 24) | (PURPLE_GLOW & 0x00FFFFFF);
                g.fill(px - i, py - i, right + i, bottom + i, color);
            }
        } else {
            g.fill(px - 2, py - 2, right + 2, bottom + 2, 0x18000000);
        }

        // Thin gradient frame.
        int frameLeft = light ? blend(ModSettings.accentA(), 0xFFFFFFFF, 0.35f) : VIOLET;
        int frameRight = light ? blend(ModSettings.accentB(), 0xFFFFFFFF, 0.35f) : PURPLE_GLOW;
        g.fill(px - 1, py - 1, right + 1, bottom + 1, frameLeft);

        // Main vertical surface gradient.
        for (int row = 0; row < h; row += 2) {
            float t = (float) row / Math.max(1, h - 1);
            int color = light
                    ? blend(0xFFF9FAFD, 0xFFE5E8F2, t)
                    : blend(SURFACE_TOP, SURFACE_BOTTOM, t);
            g.fill(px, py + row, right, Math.min(bottom, py + row + 2), color);
        }

        // Accent strip across the top.
        for (int x = 0; x < w; x += 2) {
            float t = (float) x / Math.max(1, w - 1);
            int color = blend(frameLeft, frameRight, t);
            g.fill(px + x, py, Math.min(right, px + x + 2), py + 3, color);
        }

        if (!light) {
            // Subtle inner highlights give the panel depth without reducing text contrast.
            g.fill(px + 1, py + 4, right - 1, py + 5, 0x22FFFFFF);
            g.fill(px + 1, bottom - 2, right - 1, bottom - 1, 0x553A2855);
            g.fill(px + 1, py + 5, px + 2, bottom - 2, 0x887E55B9);
            g.fill(right - 2, py + 5, right - 1, bottom - 2, 0x443B2856);
        }
    }
}
