package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemClusterRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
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
        int rarityColor = switch (entity.getItem().getRarity()) {
            case COMMON -> 0;
            case UNCOMMON -> 0xFFFF55;
            case RARE -> 0x55FFFF;
            case EPIC -> 0xFF55FF;
        };
        state.outlineColor = rarityColor != 0 && nexium$isVisible(entity) ? rarityColor : 0;

        if (!ModSettings.isDroppedItemsFlatEnabled()) {
            return;
        }

        state.ageInTicks = 0.0F;
        state.bobOffset = 0.0F;
        state.shadowRadius = 0.0F;
        state.shadowPieces.clear();
    }

    private static boolean nexium$isVisible(ItemEntity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return false;
        }

        Camera camera = minecraft.gameRenderer.mainCamera();
        if (camera == null || !camera.isInitialized()) {
            return false;
        }

        AABB bounds = entity.getBoundingBox();
        if (!camera.getCullFrustum().isVisible(bounds)) {
            return false;
        }

        Vec3 cameraPosition = camera.position();
        Vec3 itemCenter = bounds.getCenter();
        return entity.level().clip(new ClipContext(
                cameraPosition,
                itemCenter,
                ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE,
                entity
        )).getType() == HitResult.Type.MISS;
    }

    @Inject(
        method = "submitMultipleFromCount(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/ItemClusterRenderState;Lnet/minecraft/util/RandomSource;)V",
        at = @At("HEAD")
    )
    private static void nexium$layDroppedItemFlatDefault(PoseStack poseStack,
                                                          SubmitNodeCollector submitNodeCollector,
                                                          int lightCoords,
                                                          ItemClusterRenderState state,
                                                          RandomSource random,
                                                          CallbackInfo ci) {
        if (!ModSettings.isDroppedItemsFlatEnabled()) {
            return;
        }

        // The overload without a model AABB uses vanilla's centered item bounds.
        nexium$applyFlatTransform(poseStack, 0.5F, 0.5625F, nexium$getAntiZFightOffset(state));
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

        // After the 90-degree X rotation, model Z becomes the vertical axis.
        // Use the model's actual Z extent so slabs and custom-shaped items are
        // lifted to the surface instead of being positioned using their old Y extent.
        float targetGroundOffsetY = (float) boundingBox.maxZ;

        float antiZFightOffset = nexium$getAntiZFightOffset(state);

        nexium$applyFlatTransform(poseStack, targetGroundOffsetY, -((float) boundingBox.minY) + 0.0625F, antiZFightOffset);
    }

    private static float nexium$getAntiZFightOffset(ItemClusterRenderState state) {
        // Model bounds are shared by items of the same shape. Use each entity's
        // world position instead, so touching dropped entities receive different layers.
        long xBits = Double.doubleToLongBits(state.x);
        long yBits = Double.doubleToLongBits(state.y);
        long zBits = Double.doubleToLongBits(state.z);
        long positionHash = xBits * 31L + yBits * 17L + zBits * 13L;
        int layer = Math.floorMod(positionHash ^ (positionHash >>> 32), 12);
        return layer * 0.0015F;
    }

    private static void nexium$applyFlatTransform(PoseStack poseStack,
                                                   float targetGroundOffsetY,
                                                   float vanillaMinOffsetY,
                                                   float antiZFightOffset) {
        float vanillaBob = 0.1F;
        poseStack.translate(0.0F,
                targetGroundOffsetY - (vanillaMinOffsetY + vanillaBob) - 0.02F
                        + ModSettings.getDroppedItemsHeightOffset() + antiZFightOffset,
                0.0F);
        poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
    }
}
