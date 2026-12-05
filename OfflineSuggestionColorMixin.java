package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
import com.example.nicktab.NickRegistry;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.brigadier.suggestion.Suggestion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.gui.components.CommandSuggestions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

@Mixin(targets = "net.minecraft.client.gui.components.CommandSuggestions$SuggestionsList")
public abstract class OfflineSuggestionColorMixin {

    private static final int OFFLINE_COLOR = 0xFFCC7777;
    private static final int SELECTED_COLOR = -256;

    @ModifyArg(
            method = "extractRenderState",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"
            ),
            index = 4
    )
    private int nicktab$colorOfflineNick(
            int originalColor,
            @Local(ordinal = 0) Suggestion suggestion
    ) {
        if (!ModSettings.isEnabled() || originalColor == SELECTED_COLOR) {
            return originalColor;
        }

        String nick = suggestion.getText();

        if (nick == null || nick.isBlank()) {
            return originalColor;
        }

        String key = nick.toLowerCase(Locale.ROOT);

        boolean known = NickRegistry.allKnown().stream()
                .anyMatch(name -> name.equalsIgnoreCase(nick));

        if (!known) {
            return originalColor;
        }

        ClientPacketListener connection = Minecraft.getInstance().getConnection();

        if (connection == null) {
            return originalColor;
        }

        for (PlayerInfo info : connection.getOnlinePlayers()) {
            String onlineName = info.getProfile().name();

            if (onlineName != null &&
                    onlineName.toLowerCase(Locale.ROOT).equals(key)) {
                return originalColor;
            }
        }

        return OFFLINE_COLOR;
    }
}