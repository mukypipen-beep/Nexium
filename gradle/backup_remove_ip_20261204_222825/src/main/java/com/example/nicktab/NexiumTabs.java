package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class NexiumTabs {
    static final int RULES = 0;
    static final int JOURNAL = 1;
    static final int SCREENSHOTS = 2;
    static final int MODS = 3;
    static final int SETTINGS = 4;
    static final int IP = 5;

    static Screen root;

    private NexiumTabs() {
    }

    static Screen restore(Screen parent) {
        root = parent;
        return create(ModSettings.getLastTab());
    }

    static void open(Screen from, int tab) {
        int selected = Math.max(RULES, Math.min(IP, tab));

        if (from instanceof ScreenshotsScreen shots) {
            shots.shutdown();
        }

        ModSettings.setLastTab(selected);
        Minecraft.getInstance().gui.setScreen(create(selected));
    }

    private static Screen create(int tab) {
        return switch (Math.max(RULES, Math.min(IP, tab))) {
            case RULES -> new RulesScreen(root, true);
            case JOURNAL -> new JournalScreen(root);
            case SCREENSHOTS -> new ScreenshotsScreen(root);
            case MODS -> new ModCheckScreen(root);
            case SETTINGS -> new SettingsScreen(root);
            case IP -> new IpLookupScreen(root);
            default -> new SettingsScreen(root);
        };
    }
}