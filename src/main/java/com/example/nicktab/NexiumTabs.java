package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class NexiumTabs {
    static final int RULES = 0;
    static final int JOURNAL = 1;
    static final int SCREENSHOTS = 2;
    static final int MODS = 3;
    static final int SETTINGS = 4;
    static final int HOME = 5;
    static Screen root;

    private NexiumTabs() { }

    static Screen restore(Screen parent) {
        root = parent;
        ModSettings.setLastTab(HOME);
        return new HomeScreen(root);
    }

    static void open(Screen from, int tab) {
        int selected = Math.max(RULES, Math.min(HOME, tab));
        if (from instanceof ScreenshotsScreen shots) shots.shutdown();
        ModSettings.setLastTab(selected);
        Screen next = switch (selected) {
            case HOME -> new HomeScreen(root);
            case SETTINGS -> new SettingsScreen(from);
            case MODS -> new ModCheckScreen(from);
            case RULES -> new RulesScreen(root, true);
            case JOURNAL -> new JournalScreen(root);
            case SCREENSHOTS -> new ScreenshotsScreen(root);
            default -> new HomeScreen(root);
        };
        Minecraft.getInstance().gui.setScreen(next);
    }
}
