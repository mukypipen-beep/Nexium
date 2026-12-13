package dev.contourium;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public final class ContouriumClient implements ClientModInitializer {
    private static KeyMapping openSettingsKey;

    @Override
    public void onInitializeClient() {
        ContouriumConfig.load();
        ContouriumRenderer.register();

        // Registered through Fabric so it appears in Minecraft:
        // Options -> Controls -> Key Binds -> Miscellaneous.
        openSettingsKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.contourium.open_settings",
                77,
                KeyMapping.Category.MISC
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openSettingsKey.consumeClick()) {
                if (client.player != null && client.screen == null) {
                    client.setScreenAndShow(new ContouriumScreen());
                }
            }
        });
    }
}
