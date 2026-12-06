package com.example.nicktab.mixin;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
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

        int ping = Math.max(0, playerInfo.getLatency());
        MutableComponent pingText = Component.literal(ping + " ms").withStyle(ChatFormatting.GRAY);

        // Keep any existing below-name scoreboard text visible alongside the ping.
        if (state.scoreText != null) {
            pingText.append(Component.literal(" ")).append(state.scoreText);
        }
        state.scoreText = pingText;
    }
}
