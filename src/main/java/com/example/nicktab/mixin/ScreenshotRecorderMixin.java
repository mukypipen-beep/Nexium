package com.example.nicktab.mixin;

import com.example.nicktab.ClipboardUtil;
import com.example.nicktab.Evidence;
import net.minecraft.client.Screenshot;
import com.mojang.blaze3d.platform.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;

@Mixin(Screenshot.class)
public abstract class ScreenshotRecorderMixin {
    @Inject(method = "lambda$grab$3", at = @At("TAIL"))
    private static void nicktab$copyScreenshot(NativeImage image, File file,
                                                Consumer<Component> callback, CallbackInfo ci) {
        if (file == null) {
            return;
        }
        // AI proof captures live in a provisional directory and must not touch the existing manual flow.
        if (com.example.nicktab.AiModerationService.onScreenshotSaved(file)) return;
        Evidence.recordScreenshot(file.toPath());

        Thread worker = new Thread(() -> {
            if (!ClipboardUtil.copyImageWithRetry(file.toPath(), 30, 100L)) {
                System.err.println("[Nexium] Could not copy screenshot to clipboard: " + file);
            }
        }, "nicktab-screenshot-clipboard");
        worker.setDaemon(true);
        worker.start();
    }
}
