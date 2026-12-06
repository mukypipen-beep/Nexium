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
        int b = (int) ((from & 0xFF) * (1 - amount) + (to & 0xFF) * amount);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    static int text() {
        return light() ? 0xFF2D3748 : 0xFFE5DDF5;
    }

    static int muted() {
        return light() ? 0xFF5A6478 : 0xFFB6A8CF;
    }

    static int sep() {
        return light() ? 0xFFB8C0D0 : 0xFF49365F;
    }

    static int accent() {
        return light() ? blend(ModSettings.accentA(), 0xFF000000, 0.5f) : ModSettings.accentA();
    }

    static void drawPanel(GuiGraphicsExtractor g, int px, int py, int w, int h) {
        int pr = px + w;
        int pb = py + h;
        boolean light = light();

        if (!light) {
            for (int i = 7; i >= 1; i--) {
                int alpha = 0x04 * (8 - i);
                g.fill(px - i, py - i, pr + i, pb + i,
                        (alpha << 24) | (ModSettings.accentA() & 0x00FFFFFF));
            }
        } else {
            for (int i = 5; i >= 1; i--) {
                g.fill(px - i, py - i, pr + i, pb + i, (0x08 * (6 - i)) << 24);
            }
        }

        g.fill(px - 1, py - 1, pr + 1, pb + 1, light
                ? blend(ModSettings.accentB(), 0xFFFFFFFF, 0.4f)
                : blend(ModSettings.accentB(), 0xFF090611, 0.35f));

        for (int row = 0; row < h; row += 2) {
            float t = (float) row / h;
            g.fill(px, py + row, pr, Math.min(pb, py + row + 2),
                    light ? blend(0xFFF6F8FC, 0xFFDDE3F0, t)
                            : blend(0xF0201730, 0xF0100D1C, t));
        }

        for (int x = px; x < pr; x += 2) {
            float t = (float) (x - px) / w;
            g.fill(x, py, Math.min(pr, x + 2), py + 3,
                    blend(ModSettings.accentA(), ModSettings.accentB(), t));
        }

        if (!light) {
            g.fill(px, py + 4, px + 2, pb - 4, 0x887C4DB8);
            g.fill(pr - 2, py + 4, pr, pb - 4, 0x444B2C70);
        }
    }
}