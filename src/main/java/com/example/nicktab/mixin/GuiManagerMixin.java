package com.example.nicktab.mixin;

import com.example.nicktab.KeyboardLayoutSwitcher;
import com.example.nicktab.ModSettings;
import com.example.nicktab.ScreenTransition;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
public abstract class GuiManagerMixin {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void nicktab$activateEnglishWhenChatOpens(Screen screen, CallbackInfo ci) {
        ScreenTransition.start(Minecraft.getInstance().screen, screen);
        if (screen instanceof ChatScreen && ModSettings.isEnabled() && ModSettings.isEnglishOnChat()) {
            KeyboardLayoutSwitcher.activateEnglish();
        }
    }
}
