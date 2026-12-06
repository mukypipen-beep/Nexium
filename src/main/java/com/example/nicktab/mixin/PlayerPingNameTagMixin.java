package com.example.nicktab.mixin;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class PlayerPingNameTagMixin {
    @Inject(
        method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void nexium$addPingAbovePlayerName(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        if (!(entity instanceof Player player) || state.nameTag == null) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() == null) {
            return;
        }

        PlayerInfo playerInfo = minecraft.getConnection().getPlayerInfo(player.getUUID());
        if (playerInfo == null) {
            return;
        }

        // The nameTag is rendered above scoreText. Put the ping in nameTag
        // and move the original nickname below it, preserving any scoreboard text.
        Component originalName = state.nameTag;
        MutableComponent lowerLine = Component.empty().append(originalName);
        if (state.scoreText != null) {
            lowerLine.append(Component.literal(" ")).append(state.scoreText);
        }

        int ping = Math.max(0, playerInfo.getLatency());
        MutableComponent pingLabel = Component.literal(ping + " ")
            .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x8BCB72)));
        pingLabel.append(Component.literal("ms").withStyle(ChatFormatting.BLUE));
        state.nameTag = pingLabel;
        state.scoreText = lowerLine;
    }
}
