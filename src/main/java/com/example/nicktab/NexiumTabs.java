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
    static final int RECORDINGS = 6;
    static final int AI_MODERATION = 7;

    static Screen root;

    private NexiumTabs() {
    }

    static Screen restore(Screen parent) {
        root = parent;
        ModSettings.setLastTab(HOME);
        return new HomeScreen(root);
    }

    static void open(Screen from, int tab) {
        int selected = Math.max(RULES, Math.min(AI_MODERATION, tab));
        if (from instanceof ScreenshotsScreen shots) {
            shots.shutdown();
        }
        if (from instanceof RecorderScreen recorder) {
            recorder.shutdown();
        }

        ModSettings.setLastTab(selected);
        Screen home = new HomeScreen(root);
        Screen next = switch (selected) {
            case HOME -> home;
            case SETTINGS -> new SettingsScreen(home);
            case MODS -> new ModCheckScreen(home);
            case RULES -> new RulesScreen(home, true);
            case JOURNAL -> new JournalScreen(home);
            case SCREENSHOTS -> new ScreenshotsScreen(home);
            case RECORDINGS -> new RecorderScreen(home);
            case AI_MODERATION -> new AiModerationScreen(home);
            default -> home;
        };
        Minecraft.getInstance().gui.setScreen(next);
    }
}
