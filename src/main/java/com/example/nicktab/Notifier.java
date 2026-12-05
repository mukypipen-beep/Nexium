package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Notifier {
    private static volatile String message = "";
    private static volatile long visibleUntil;

    private Notifier() {
    }

    /** Called from any thread after a clipboard operation completes. */
    public static void show(String text) {
        message = text == null ? "" : text;
        visibleUntil = System.currentTimeMillis() + 2_200L;
    }

    /** Draws a temporary notification directly above the hotbar. */
    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        String current = message;
        if (current.isEmpty() || System.currentTimeMillis() > visibleUntil) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        int x = (graphics.guiWidth() - mc.font.width(current)) / 2;
        int y = graphics.guiHeight() - 52;
        graphics.text(mc.font, current, x, y, 0xFFFFFFFF, true);
    }
}
