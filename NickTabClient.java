package com.example.nicktab;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public final class NickTabClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
        Identifier.fromNamespaceAndPath("nicktab", "main")
    );

    private static final KeyMapping OPEN_RULES = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.nicktab.open_rules", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, CATEGORY)
    );

    private static final KeyMapping TOGGLE_MOD = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.nicktab.toggle_mod", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY)
    );

    @Override
    public void onInitializeClient() {
        ChatNickTracker.register();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            FlappyAcGrouper.tick();

            while (TOGGLE_MOD.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    boolean enabled = !ModSettings.isEnabled();
                    ModSettings.setEnabled(enabled);
                }
            }

            while (OPEN_RULES.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    client.gui.setScreen(NexiumTabs.restore(minecraft.gui.getCurrentScreen()));
                }
            }
        });
    }
}