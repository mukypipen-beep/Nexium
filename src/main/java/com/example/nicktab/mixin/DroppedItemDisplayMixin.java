package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public abstract class DroppedItemDisplayMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void nexium$adjustDroppedItemRenderState(ItemEntity entity, ItemEntityRenderState state,
                                                      float partialTicks, CallbackInfo ci) {
        state.outlineColor = switch (entity.getItem().getRarity()) {
            case COMMON -> 0xFFFFFF;
            case UNCOMMON -> 0xFFFF55;
            case RARE -> 0x55FFFF;
            case EPIC -> 0xFF55FF;
        };

        if (!ModSettings.isDroppedItemsFlatEnabled()) {
            return;
        }

        // Stop vertical animation, but preserve the per-entity offset that separates nearby items.
        state.ageInTicks = 0.0F;
        state.shadowRadius = 0.0F;
        state.shadowPieces.clear();
    }

    @Inject(
        method = "submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;Lnet/minecraft/world/phys/AABB;)V",
        at = @At("HEAD")
    )
    private static void nexium$layDroppedItemFlat(PoseStack poseStack,
                                                   SubmitNodeCollector submitNodeCollector,
                                                   int lightCoords,
                                                   ItemClusterRenderState state,
                                                   RandomSource random,
                                                   AABB boundingBox,
                                                   CallbackInfo ci) {
        if (!ModSettings.isDroppedItemsFlatEnabled()) {
            return;
        }

        float vanillaMinOffsetY = -((float) boundingBox.minY) + 0.0625F;
        float vanillaBob = 0.1F;
        float targetGroundOffsetY = -((float) boundingBox.minZ);
        poseStack.translate(0.0F, targetGroundOffsetY - (vanillaMinOffsetY + vanillaBob), 0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
    }
}
