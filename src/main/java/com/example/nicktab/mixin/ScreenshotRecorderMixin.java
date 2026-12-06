package com.example.nicktab.mixin;

import com.example.nicktab.ClipboardUtil;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.client.texture.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;

@Mixin(ScreenshotRecorder.class)
public abstract class ScreenshotRecorderMixin {
    @Inject(method = "lambda$grab$3", at = @At("TAIL"))
    private static void nicktab$copyScreenshot(NativeImage image, File file,
                                                Consumer<Component> callback, CallbackInfo ci) {
        if (file == null) {
            return;
        }

        Thread worker = new Thread(() -> {
            if (!ClipboardUtil.copyImage(file.toPath())) {
                System.err.println("[Nexium] Could not copy screenshot to clipboard: " + file);
            }
        }, "nicktab-screenshot-clipboard");
        worker.setDaemon(true);
        worker.start();
    }
}
