package com.example.nicktab;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.Minecraft;

/** Remembers the last chat authors so a player who already left can still be punished by nick. */
public final class ChatNickTracker {
    private ChatNickTracker() {
    }

    public static void register() {
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (ModSettings.isEnabled() && !overlay) {
                Evidence.onServerMessage(message.getString());
            }

            if (ModSettings.isEnabled() && !overlay
                    && FlappyAcGrouper.accept(message)) {
                NickRegistry.recordFromChatText(message.getString());
                return false;
            }

            return true;
        });
        ClientReceiveMessageEvents.CHAT.register((message, signedMessage, sender, params, receptionTimestamp) -> {
            if (ModSettings.isEnabled()) {
                // Punishment confirmations may arrive as player-chat messages,
                // not only as system/game messages.
                Evidence.onServerMessage(message.getString());
                if (sender != null) {
                    NickRegistry.recordChatNick(sender.name());
                }
            }
        });
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (ModSettings.isEnabled() && !overlay) {
                NickRegistry.recordFromChatText(message.getString());
                PunishLog.recordFromServerMessage(message.getString());

                if (Minecraft.getInstance().player != null) {
                    PunishmentStats.accept(
                            message.getString(),
                            Minecraft.getInstance().player.getName().getString()
                    );
                }
            }
        });
    }
}