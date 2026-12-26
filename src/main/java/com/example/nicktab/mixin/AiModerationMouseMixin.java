package com.example.nicktab.mixin;

import com.example.nicktab.AiModerationHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import com.mojang.blaze3d.platform.Window;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Routes pointer movement and left clicks to the non-pausing moderation HUD. */
@Mixin(MouseHandler.class)
public abstract class AiModerationMouseMixin {
    @Inject(method = "onMove", at = @At("TAIL"))
    private void nexium$updateAiModerationMouse(long window, double x, double y, CallbackInfo ci) {
        Window gameWindow = Minecraft.getInstance().getWindow();
        double scaledX = x * gameWindow.getGuiScaledWidth() / Math.max(1, gameWindow.getWidth());
        double scaledY = y * gameWindow.getGuiScaledHeight() / Math.max(1, gameWindow.getHeight());
        AiModerationHud.updateMousePosition(scaledX, scaledY);
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void nexium$handleAiModerationClick(
            long window, MouseButtonInfo buttonInfo, int action, CallbackInfo ci) {
        if (buttonInfo.button() == GLFW.GLFW_MOUSE_BUTTON_1 && action == GLFW.GLFW_PRESS) {
            if (AiModerationHud.handleClick(-1, -1)) ci.cancel();
        }
    }
}
