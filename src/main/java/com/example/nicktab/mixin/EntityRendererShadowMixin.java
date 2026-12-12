package com.example.nicktab.mixin;

import com.example.nicktab.ModSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.ItemEntityRenderState;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererShadowMixin {
    @Inject(method = "extractShadow", at = @At("HEAD"), cancellable = true)
    private void nexium$disableDroppedItemShadow(EntityRenderState state, Minecraft minecraft,
                                                  Level level, CallbackInfo ci) {
        if (ModSettings.isDroppedItemsFlatEnabled() && state instanceof ItemEntityRenderState) {
            ci.cancel();
        }
    }
}
