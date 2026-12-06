package com.example.nicktab.mixin;

import com.example.nicktab.PunishLog;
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

        Component originalName = state.nameTag;
        MutableComponent lowerLine = Component.empty().append(originalName);
        if (state.scoreText != null) {
            lowerLine.append(Component.literal(" ")).append(state.scoreText);
        }

        int bans = PunishLog.countBans(player.getGameProfile().name());
        int mutes = PunishLog.countMutes(player.getGameProfile().name());
        int ping = Math.max(0, playerInfo.getLatency());

        MutableComponent label = Component.literal("b-")
            .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xD98282)));
        label.append(Component.literal(String.valueOf(bans))
            .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xB58AE8))));
        label.append(Component.literal("|").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xB8B8B8))));
        label.append(Component.literal("m-")
            .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xD98282))));
        label.append(Component.literal(String.valueOf(mutes))
            .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xB58AE8))));
        label.append(Component.literal("|").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xB8B8B8))));
        label.append(Component.literal(ping + " ")
            .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x8BCB72))));
        label.append(Component.literal("ms").withStyle(ChatFormatting.BLUE));

        state.nameTag = label;
        state.scoreText = lowerLine;
    }
}
