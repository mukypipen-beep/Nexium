package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Shared colors and panel drawing for the extra Nexium screens. */
final class UiTheme {
    private UiTheme() {
    }

    static boolean light() {
        return RulesScreen.lightTheme;
    }

    static int blend(int from, int to, float amount) {
        int a = (int) (((from >>> 24) & 0xFF) * (1 - amount) + ((to >>> 24) & 0xFF) * amount);
        int r = (int) (((from >>> 16) & 0xFF) * (1 - amount) + ((to >>> 16) & 0xFF) * amount);
        int g = (int) (((from >>> 8) & 0xFF) * (1 - amount) + ((to >>> 8) & 0xFF) * amount);
        int b = (int) ((from & 0xFF) * (1 - amount) + ((to & 0xFF) * amount));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int text() {
        return light() ? 0xFF2D3748 : 0xFFC4CBD6;
    }

    static int muted() {
        return light() ? 0xFF5A6478 : 0xFF9AA6BA;
    }

    static int sep() {
        return light() ? 0xFFB8C0D0 : 0xFF2E3748;
    }

    static int accent() {
        return light() ? blend(ModSettings.accentA(), 0xFF000000, 0.5f) : ModSettings.accentA();
    }

    static void drawPanel(GuiGraphicsExtractor g, int px, int py, int w, int h) {
        int pr = px + w;
        int pb = py + h;
        boolean light = light();
        for (int i = 6; i >= 1; i--) {
            g.fill(px - i, py - i, pr + i, pb + i, (0x0C * (7 - i)) << 24);
        }
        g.fill(px - 1, py - 1, pr + 1, pb + 1, light
                ? blend(ModSettings.accentB(), 0xFFFFFFFF, 0.4f)
                : blend(ModSettings.accentB(), 0xFF000000, 0.55f));
        for (int row = 0; row < h; row += 2) {
            float t = (float) row / h;
            g.fill(px, py + row, pr, Math.min(pb, py + row + 2),
                    light ? blend(0xFFF6F8FC, 0xFFDDE3F0, t) : blend(0xF01C2433, 0xF010131D, t));
        }
        for (int x = px; x < pr; x += 2) {
            float t = (float) (x - px) / w;
            g.fill(x, py, Math.min(pr, x + 2), py + 3, blend(ModSettings.accentA(), ModSettings.accentB(), t));
        }
    }
}