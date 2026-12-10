package com.example.nicktab.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntityRenderer.class)
public abstract class DroppedItemDisplayMixin {
    @Unique
    private static final Quaternionf NEXIUM_GROUND_TILT =
        new Quaternionf().rotationX((float) (Math.PI / 2.0));

    @Unique
    private final Quaternionf nexium$originalCameraOrientation = new Quaternionf();

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void nexium$flattenDroppedItem(ItemEntity entity, ItemEntityRenderState state,
                                           float partialTicks, CallbackInfo ci) {
        // Keep the dropped item still instead of applying the vanilla spin.
        state.ageInTicks = 0.0F;
        state.bobOffset = 0.0F;
    }

    @Inject(method = "submit", at = @At("HEAD"))
    private void nexium$setGroundFacingOrientation(ItemEntityRenderState state,
                                                    PoseStack poseStack,
                                                    SubmitNodeCollector submitNodeCollector,
                                                    CameraRenderState camera,
                                                    CallbackInfo ci) {
        // Preserve the camera-facing orientation, then tilt the item plane onto the ground.
        nexium$originalCameraOrientation.set(camera.orientation);
        camera.orientation.set(nexium$originalCameraOrientation).mul(NEXIUM_GROUND_TILT);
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
