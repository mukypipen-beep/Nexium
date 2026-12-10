package com.example.nicktab.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public abstract class DroppedItemDisplayMixin {
    @Unique
    private static final Quaternionf NEXIUM_FLAT_ITEM_ROTATION =
        new Quaternionf().rotationX((float) (Math.PI / 2.0));

    @Unique
    private final Quaternionf nexium$originalCameraOrientation = new Quaternionf();

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void nexium$flattenDroppedItem(ItemEntity entity, ItemEntityRenderState state,
                                           float partialTicks, CallbackInfo ci) {
        // Remove the vanilla floating bob while keeping normal entity physics.
        state.ageInTicks = 0.0F;
        state.bobOffset = 0.0F;
    }

    @Inject(method = "submit", at = @At("HEAD"))
    private void nexium$setGroundFacingOrientation(ItemEntityRenderState state,
                                                    PoseStack poseStack,
                                                    SubmitNodeCollector submitNodeCollector,
                                                    CameraRenderState camera,
                                                    CallbackInfo ci) {
        // Apply the flat orientation only while this dropped item is submitted.
        // The original camera orientation is restored immediately after vanilla rendering.
        nexium$originalCameraOrientation.set(camera.orientation);
        camera.orientation.set(NEXIUM_FLAT_ITEM_ROTATION);
    }

    @Inject(method = "submit", at = @At("TAIL"))
    private void nexium$restoreCameraOrientation(ItemEntityRenderState state,
                                                  PoseStack poseStack,
                                                  SubmitNodeCollector submitNodeCollector,
                                                  CameraRenderState camera,
                                                  CallbackInfo ci) {
        camera.orientation.set(nexium$originalCameraOrientation);
    }
}
