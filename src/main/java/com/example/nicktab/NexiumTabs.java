package com.example.nicktab;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

final class NexiumTabs {
    static final int RULES = 0;
    static final int JOURNAL = 1;
    static final int SCREENSHOTS = 2;
    static final int MODS = 3;
    static final int SETTINGS = 4;

    static Screen root;

    private NexiumTabs() {
    }

    static Screen restore(Screen parent) {
        root = parent;

        // Settings and mod check are child pages, not valid entry points.
        int lastTab = ModSettings.getLastTab();
        if (lastTab == MODS || lastTab == SETTINGS) {
            lastTab = RULES;
            ModSettings.setLastTab(RULES);
        }

        return create(lastTab);
    }

    static void open(Screen from, int tab) {
        int selected = Math.max(RULES, Math.min(SETTINGS, tab));

        if (from instanceof ScreenshotsScreen shots) {
            shots.shutdown();
        }

        ModSettings.setLastTab(selected);
        Screen next = switch (selected) {
            case SETTINGS -> new SettingsScreen(from);
            case MODS -> new ModCheckScreen(from);
            case RULES -> new RulesScreen(root, true);
            case JOURNAL -> new JournalScreen(root);
            case SCREENSHOTS -> new ScreenshotsScreen(root);
            default -> new SettingsScreen(from);
        };
        Minecraft.getInstance().gui.setScreen(next);
    }

    private static Screen create(int tab) {
        return switch (Math.max(RULES, Math.min(SETTINGS, tab))) {
            case RULES -> new RulesScreen(root, true);
            case JOURNAL -> new JournalScreen(root);
            case SCREENSHOTS -> new ScreenshotsScreen(root);
            case MODS -> new ModCheckScreen(root);
            case SETTINGS -> new SettingsScreen(root);
            default -> new SettingsScreen(root);
        };
    }
}