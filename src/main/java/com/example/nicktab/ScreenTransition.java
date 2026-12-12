package com.example.nicktab;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Briefly dims internal Nexium screen transitions; the main menu is always exempt. */
public final class ScreenTransition {

    private ScreenTransition() {}

    public static void start(Screen to) {
        // Screen changes are immediate; no dimming overlay is used.
    }

    public static void draw(GuiGraphicsExtractor graphics, int width, int height) {
        // Intentionally empty: Nexium does not dim the game or screen transitions.
    }
}
