package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Keeps screen transitions free of full-screen dimming overlays. */
public final class ScreenTransition {
    private ScreenTransition() {}

    public static void start() {
        // Screen-specific motion is handled by the screen itself.
    }

    public static void draw(GuiGraphicsExtractor graphics, int width, int height) {
        // Deliberately do not draw a black fade over the game or screen contents.
    }
}
