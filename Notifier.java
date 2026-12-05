package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Shows a short action-bar message; silently does nothing if the game API differs. */
public final class Notifier {
    private Notifier() {
    }

    public static void show(String text) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            Object player = mc.player;
            if (player == null) {
                return;
            }
            try {
                player.getClass()
                        .getMethod("displayClientMessage", Component.class, boolean.class)
                        .invoke(player, Component.literal(text), true);
            } catch (Throwable ignored) {
                // no notification available on this game version
            }
        });
    }
}