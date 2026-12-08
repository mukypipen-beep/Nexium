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

    /** Draws the shared Nexium surface used by every menu screen. */
    static void drawPanel(GuiGraphicsExtractor g, int px, int py, int w, int h) {
        if (w <= 0 || h <= 0) return;

        int right = px + w;
        int bottom = py + h;
        boolean light = light();
        int accentA = ModSettings.accentA();
        int accentB = ModSettings.accentB();

        // Restrained shadow and a crisp one-pixel frame.
        g.fill(px - 3, py - 3, right + 3, bottom + 3,
                light ? 0x18000000 : 0x30000000);
        // Two-pixel frame follows the same accent gradient as the header rail.
        // Horizontal edges run left-to-right; side edges connect the same colors vertically.
        for (int x = 0; x < w + 4; x += 2) {
            float t = (float) x / Math.max(1, w + 3);
            int color = blend(accentA, accentB, t);
            int x1 = px - 2 + x;
            int x2 = Math.min(right + 2, x1 + 2);
            g.fill(x1, py - 2, x2, py, color);
            g.fill(x1, bottom, x2, bottom + 2, color);
        }
        for (int y = 0; y < h; y += 2) {
            float t = (float) y / Math.max(1, h - 1);
            int color = blend(accentA, accentB, t);
            int y1 = py + y;
            int y2 = Math.min(bottom, y1 + 2);
            g.fill(px - 2, y1, px, y2, color);
            g.fill(right, y1, right + 2, y2, color);
        }

        // Clean surface gradient; avoid the heavy neon halo of the previous panel.
        int top = light ? 0xFFF9FAFD : 0xF51A1426;
        int lower = light ? 0xFFE9ECF4 : 0xF50D0A17;
        for (int row = 0; row < h; row += 2) {
            float t = (float) row / Math.max(1, h - 1);
            g.fill(px, py + row, right, Math.min(bottom, py + row + 2),
                    blend(top, lower, t));
        }

        // Accent header rail and subtle left-side identity marker.
        for (int x = 0; x < w; x += 2) {
            float t = (float) x / Math.max(1, w - 1);
            g.fill(px + x, py, Math.min(right, px + x + 2), py + 3,
                    blend(accentA, accentB, t));
        }
        g.fill(px + 8, py + 4, right - 8, py + 5,
                light ? 0x66FFFFFF : 0x22FFFFFF);
    }

    /** Draws a reusable inset card for grouped settings and content sections. */
    static void drawCard(GuiGraphicsExtractor g, int x, int y, int w, int h, boolean highlighted) {
        if (w <= 0 || h <= 0) return;
        int fill = light() ? 0xFFE9ECF4 : 0xB51E172C;
        int edge = light() ? 0xFFCCD2E0 : 0x664F3B70;
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w, y + 1, edge);
        g.fill(x, y + h - 1, x + w, y + h, edge);
        g.fill(x, y, x + 1, y + h, edge);
        g.fill(x + w - 1, y, x + w, y + h, edge);
        if (highlighted) {
            g.fill(x, y, x + 3, y + h, ModSettings.accentA());
        }
    }

}
