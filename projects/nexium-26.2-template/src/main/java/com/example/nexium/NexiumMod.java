package com.example.nexium;

import net.fabricmc.api.ModInitializer;

public final class NexiumMod implements ModInitializer {
    public static final String MOD_ID = "nexium_template";

    @Override
    public void onInitialize() {
        ModComponents.initialize();
        ModItems.initialize();
        ModRecipes.initialize();
        NotebookNetworking.initialize();
    }
}
