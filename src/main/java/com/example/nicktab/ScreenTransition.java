package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Briefly dims internal Nexium screen transitions; the main menu is always exempt. */
public final class ScreenTransition {
    private static final long DURATION_NANOS = 360_000_000L;
    private static final int MAX_ALPHA = 104;
    private static long startedAt;
    private static boolean active;
    private static Screen currentScreen;

    private ScreenTransition() {}

    public static void start(Screen to) {
        Screen from = currentScreen;
        currentScreen = to;
        active = !(from instanceof HomeScreen) && !(to instanceof HomeScreen);
        startedAt = System.nanoTime();
    }

    public static void draw(GuiGraphicsExtractor graphics, int width, int height) {
        if (!active) return;

        long elapsed = Math.max(0L, System.nanoTime() - startedAt);
        float progress = elapsed / (float) DURATION_NANOS;
        if (progress >= 1.0f) {
            active = false;
            return;
        }

        // A short dim pulse: fade in, reach a soft peak, then fade out.
        float envelope = progress < 0.42f
                ? progress / 0.42f
                : (1.0f - progress) / 0.58f;
        envelope = Math.max(0.0f, Math.min(1.0f, envelope));
        envelope = envelope * envelope * (3.0f - 2.0f * envelope);
        int alpha = Math.round(MAX_ALPHA * envelope);
        if (alpha > 0) {
            graphics.fill(0, 0, width, height, (alpha << 24));
        }
    }
}
