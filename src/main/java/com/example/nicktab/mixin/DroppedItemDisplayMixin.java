package com.example.nicktab.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.ItemEntityRenderer;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.item.ItemEntity;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.objectweb.asm.Opcodes;

@Mixin(ItemEntityRenderer.class)
public abstract class DroppedItemDisplayMixin {
    private static final Quaternionf NEXIUM_FLAT_ITEM_ROTATION =
        new Quaternionf().rotationX((float) (Math.PI / 2.0));

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void nexium$flattenDroppedItem(ItemEntity entity, ItemEntityRenderState state,
                                           float partialTicks, CallbackInfo ci) {
        // Freeze vanilla bobbing and spin while preserving normal server-side item movement.
        state.ageInTicks = 0.0F;
        state.bobOffset = 0.0F;
    }

    @Redirect(
        method = "submit",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/renderer/state/level/CameraRenderState;orientation:Lorg/joml/Quaternionf;",
            opcode = Opcodes.GETFIELD
        )
    )
    private Quaternionf nexium$useGroundFacingOrientation(CameraRenderState camera) {
        // Keep dropped item models horizontal with their texture facing upward.
        return NEXIUM_FLAT_ITEM_ROTATION;
    }
}
