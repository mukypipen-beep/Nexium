package com.example.nicktab.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.Mth;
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
    private void nexium$stopDroppedItemMotion(ItemEntity entity, ItemEntityRenderState state,
                                               float partialTicks, CallbackInfo ci) {
        // Keep the dropped item still: the vanilla spin and bob both use these values.
        state.ageInTicks = 0.0F;
        state.bobOffset = 0.0F;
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
        // ItemEntityRenderer has already applied its vanilla vertical offset here.
        // Replace that offset with the one required after rotating the item plane onto the ground.
        float vanillaMinOffsetY = -((float) boundingBox.minY) + 0.0625F;
        float vanillaBob = Mth.sin((double) (state.ageInTicks / 10.0F + state.bobOffset)) * 0.1F + 0.1F;
        float targetGroundOffsetY = -((float) boundingBox.minZ);
        poseStack.translate(0.0F, targetGroundOffsetY - (vanillaMinOffsetY + vanillaBob), 0.0F);

        // Rotate the item model itself, not the camera.
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
    }
}
