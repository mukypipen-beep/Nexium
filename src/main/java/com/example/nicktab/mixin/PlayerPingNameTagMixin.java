package com.example.nicktab.mixin;

import com.example.nicktab.PunishLog;
import com.example.nicktab.ModSettings;
import com.example.nicktab.NameTagHoverOverlay;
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
    private static final int GRADIENT_RED = 0xFF7777;
    private static final int GRADIENT_PURPLE = 0xC58CFF;

    @Inject(
        method = "extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V",
        at = @At("TAIL")
    )
    private void nexium$addPingAbovePlayerName(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
        if (!ModSettings.isEnabled() || !ModSettings.isPlayerInfoAboveNameEnabled()) {
            return;
        }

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

        NameTagHoverOverlay.track(player, state.x, state.y, state.z,
            state.nameTagAttachment, state.boundingBoxHeight, bans, mutes, ping);

        MutableComponent label = Component.empty();
        appendGradient(label, "b-" + bans, GRADIENT_RED, GRADIENT_PURPLE);
        label.append(Component.literal("|").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xB8B8B8))));
        appendGradient(label, "m-" + mutes, GRADIENT_RED, GRADIENT_PURPLE);
        label.append(Component.literal("|").withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xB8B8B8))));
        label.append(Component.literal(ping + " ")
            .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xC5FF9B))));
        label.append(Component.literal("ms").withStyle(ChatFormatting.BLUE));

        state.nameTag = label;
        state.scoreText = lowerLine;
    }

    private static void appendGradient(MutableComponent target, String text, int startRgb, int endRgb) {
        int length = text.length();
        for (int i = 0; i < length; i++) {
            float progress = length <= 1 ? 0.0F : (float) i / (length - 1);
            int red = Math.round(((startRgb >> 16) & 0xFF) * (1.0F - progress)
                + ((endRgb >> 16) & 0xFF) * progress);
            int green = Math.round(((startRgb >> 8) & 0xFF) * (1.0F - progress)
                + ((endRgb >> 8) & 0xFF) * progress);
            int blue = Math.round((startRgb & 0xFF) * (1.0F - progress)
                + (endRgb & 0xFF) * progress);
            int color = (red << 16) | (green << 8) | blue;
            target.append(Component.literal(String.valueOf(text.charAt(i)))
                .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(color))));
        }
    }
}
