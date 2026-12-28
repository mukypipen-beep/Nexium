package com.example.nicktab.mixin;

import com.example.nicktab.ChatPunishmentTooltip;
import com.example.nicktab.AiModerationService;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
    // Server/system messages are inserted through addMessage.
    @ModifyVariable(
            method = "addMessage",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Component nicktab$decorateSystemMessage(Component message) {
        return ChatPunishmentTooltip.decorate(message);
    }

    // Signed player chat packets use the player-message path.
    @ModifyVariable(
            method = "addPlayerMessage",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Component nicktab$decoratePlayerMessage(Component message) {
        AiModerationService.onPlayerMessage(message, "player-chat");
        return ChatPunishmentTooltip.decorate(message);
    }

    // Some server chat plugins send formatted player chat as a server system message.
    // Minecraft 26.2 has a distinct addServerSystemMessage path for those messages.
    @ModifyVariable(
            method = "addServerSystemMessage",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Component nicktab$decorateServerSystemMessage(Component message) {
        AiModerationService.onPlayerMessage(message, "server-system");
        return ChatPunishmentTooltip.decorate(message);
    }
}
