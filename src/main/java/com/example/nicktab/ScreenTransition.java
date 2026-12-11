package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Short, shared fade-in for Nexium screens. */
public final class ScreenTransition {
    private static long startedAt;

    private ScreenTransition() {}

    public static void start() {
        startedAt = System.currentTimeMillis();
    }

    public static void draw(GuiGraphicsExtractor graphics, int width, int height) {
        long elapsed = System.currentTimeMillis() - startedAt;
        if (elapsed < 0L || elapsed >= 260L) return;
        float t = Math.max(0.0f, Math.min(1.0f, elapsed / 260.0f));
        t = t * t * (3.0f - 2.0f * t);
        int alpha = Math.round(112.0f * (1.0f - t));
        if (alpha > 0) graphics.fill(0, 0, width, height, alpha << 24);
    }
}
