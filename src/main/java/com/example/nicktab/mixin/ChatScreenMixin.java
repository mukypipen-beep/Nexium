package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
import com.example.nicktab.Evidence;
import com.example.nicktab.NickHistory;
import com.example.nicktab.PunishLog;
import net.minecraft.client.gui.screens.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Inject(method = "handleChatInput", at = @At("HEAD"))
    private void nicktab$recordUsedNickname(String message, boolean addToRecent, CallbackInfo ci) {
        if (!ModSettings.isEnabled()) {
            return;
        }
        NickHistory.recordFromCommand(message);
        PunishLog.recordFromCommand(message);

        String trimmed = message == null ? "" : message.trim();
        if (trimmed.startsWith("/")) {
            String[] args = trimmed.substring(1).split("\\s+");
            if (args.length >= 2 && args[0].equalsIgnoreCase("history")) {
                PunishLog.beginServerHistory(args[1]);
            }
        }

        Evidence.onCommand(message);
    }
}
