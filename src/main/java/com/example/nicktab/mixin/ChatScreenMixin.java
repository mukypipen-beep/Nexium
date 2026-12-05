package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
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
        if (!ModSettings.isEnabled()) {
            return;
        }
        NickHistory.recordFromCommand(message);
        PunishLog.recordFromCommand(message);
        Evidence.onCommand(message);
    }
}