package com.example.nicktab;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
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

    private static final KeyMapping RECORD_SCREEN = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.nicktab.record_screen", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F9, CATEGORY)
    );

    private static final KeyMapping PAUSE_RECORDING = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.nicktab.pause_recording", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F10, CATEGORY)
    );

    private static final KeyMapping TOGGLE_MOD = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.nicktab.toggle_mod", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_O, CATEGORY)
    );

    @Override
    public void onInitializeClient() {
        PunishLog.removeOwnNickFromJournal();
        ChatNickTracker.register();
        ServerRules.ensureLoaded(RecorderHud::showStartupComplete);

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            RecorderService.warmupOnWorldJoin();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            RecorderService.cancelQueuedStart();
        });

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.BOSS_BAR,
                Identifier.fromNamespaceAndPath("nicktab", "evidence_notification"),
                Notifier::render
        );

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.BOSS_BAR,
                Identifier.fromNamespaceAndPath("nicktab", "ai_moderation_notification"),
                AiModerationHud::render
        );

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.BOSS_BAR,
                Identifier.fromNamespaceAndPath("nicktab", "player_punishment_hover"),
                NameTagHoverOverlay::render
        );

        HudElementRegistry.attachElementAfter(
                VanillaHudElements.BOSS_BAR,
                Identifier.fromNamespaceAndPath("nicktab", "recorder_status"),
                RecorderHud::render
        );

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            AiModerationService.tick();
            RecorderService.clientTick();
            FlappyAcGrouper.tick();

            while (RECORD_SCREEN.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    if (RecorderService.recording()) RecorderService.stop();
                    else RecorderService.start();
                }
            }

            while (PAUSE_RECORDING.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    RecorderService.pauseOrResume();
                }
            }

            while (TOGGLE_MOD.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    boolean enabled = !ModSettings.isEnabled();
                    ModSettings.setEnabled(enabled);
                }
            }

            while (OPEN_RULES.consumeClick()) {
                if (client.player != null && client.gui.screen() == null) {
                    client.gui.setScreen(NexiumTabs.restore(client.gui.screen()));
                }
            }
        });
    }
}
