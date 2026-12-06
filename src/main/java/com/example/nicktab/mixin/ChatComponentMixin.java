package com.example.nicktab.mixin;

import com.example.nicktab.ChatPunishmentTooltip;
import com.example.nicktab.Evidence;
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
        if (message != null) {
            Evidence.onServerMessage(message.getString());
        }
        return ChatPunishmentTooltip.decorate(message);
    }

    // Player chat messages may use a separate insertion path.
    @ModifyVariable(
            method = "addPlayerMessage",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private Component nicktab$decoratePlayerMessage(Component message) {
        return ChatPunishmentTooltip.decorate(message);
    }
}
