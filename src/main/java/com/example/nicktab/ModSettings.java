package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ModSettings {
    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("nicktab-settings.properties");

    private static final int[][] ACCENTS = {
        {0xFFB98AFF, 0xFF7042D2}, // Фиолетовый
        {0xFF55D7FF, 0xFF4B7BFF}, // Голубой
        {0xFF76D7A7, 0xFF2FA67A}, // Зелёный
        {0xFFFF7A7A, 0xFFFF9F43}, // Красно-оранжевый
        {0xFFFF8AD8, 0xFF9B6BFF}, // Розовый
        {0xFFFFD166, 0xFFE09B24}, // Золотой
        {0xFFFF914D, 0xFFD94B32}, // Оранжевый
        {0xFF5EEAD4, 0xFF0F9D91}, // Бирюзовый
        {0xFFA3E635, 0xFF4D9B35}, // Лаймовый
        {0xFF60A5FA, 0xFF3157C8}, // Синий
        {0xFFE879F9, 0xFF9333EA}, // Магента
        {0xFFE5E7EB, 0xFF8993A4}, // Серебряный
        {0xFFFF6B9A, 0xFFB8325D}, // Коралловый
        {0xFF9CA3AF, 0xFF4B5563}  // Серый
    };
    private static final int[] FRAME_COLORS = {
        0xFFB98AFF, // Purple
        0xFF55D7FF, // Cyan
        0xFF76D7A7, // Green
        0xFFFF9F43, // Orange
        0xFFFF8AD8, // Pink
        0xFFE6EAF2, // White
        0xFFFF7777  // Red
    };
    private static final String[] FRAME_COLOR_NAMES = {
        "Фиолетовый", "Голубой", "Зелёный", "Оранжевый", "Розовый", "Белый", "Красный"
    };
    private static final int[] PANEL_BACKGROUNDS = {
        0xD91A2832, 0xD91B2230, 0xD91B302D, 0xD9322028,
        0xD9262035, 0xE8F2F4F8, 0xE810141B,
        0xD9232D46, 0xD92F243B, 0xD921343A, 0xD93A2920,
        0xD92B3038, 0xD9222635, 0xD93A2430,
        0xD91D352B, 0xD9363020, 0xD9203044,
        0xD936263F, 0xD92D343D
    };
    private static final String[] PANEL_BACKGROUND_NAMES = {
        "Графит", "Ночной синий", "Изумруд", "Бордовый",
        "Фиолетовый", "Светлый", "Чёрный",
        "Сланец", "Сливовый", "Бирюзовый", "Бронзовый",
        "Стальной", "Индиго", "Вишнёвый",
        "Лесной", "Оливковый", "Морской", "Аметист", "Тёмный металл"
    };
    private static final String[] ACCENT_NAMES = {
        "Фиолетовый", "Голубой", "Зелёный", "Красно-оранжевый",
        "Розовый", "Золотой", "Оранжевый", "Бирюзовый",
        "Лаймовый", "Синий", "Магента", "Серебряный",
        "Коралловый", "Серый"
    };
    private static final int[] WINDOW_WIDTHS = {620, 700, 800};
    private static final int[] WINDOW_HEIGHTS = {380, 420, 480};

    private static volatile boolean enabled = true;
    private static volatile boolean englishOnChat = true;
    private static volatile boolean evidenceServerEnabled = true;
    private static volatile boolean evidenceSingleplayerEnabled = true;
    private static volatile boolean playerInfoAboveNameEnabled = true;
    private static volatile boolean punishmentHoverEnabled = true;
    private static volatile boolean chatRuleTooltipEnabled = true;
    private static volatile boolean droppedItemsFlatEnabled = true;
    private static volatile float droppedItemsHeightOffset = 0.0F;
    private static volatile int droppedItemsRarityMode = 2;
    private static volatile boolean recorderSystemAudio = true;
    private static volatile boolean recorderMicrophone = false;
    private static volatile boolean lightTheme = false;
    private static volatile int windowSize = 1;
    private static volatile int accent = 0;
    private static volatile int frameColorIndex = 0;
    private static volatile int panelBackgroundIndex = 0;
    private static volatile int lastSection = 0;
    private static volatile int lastTab = 0;
    private static volatile int screenshotColumns = 3;
    private static volatile int evidenceMaxAgeMinutes = 10;
    // Default VexWorld wipe start: 04.12.2026 16:30 Moscow time.
    private static volatile long wipeStartTimestamp = 1796391000000L;
    private static volatile String moderNick = "Nethrly_Hil";
    private static volatile String discordWebhookUrl = "";
    private static final String DEFAULT_EVIDENCE_TEMPLATE = "{ник}\\n{ранг}\\n{нарушитель} + {причина}\\nприкрепил";
    private static volatile String evidenceTemplate = DEFAULT_EVIDENCE_TEMPLATE;
    private static final Map<String, String> ruleNotes = new LinkedHashMap<>();

    static {
        load();
    }

    private ModSettings() {
    }

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean value) { enabled = value; save(); }

    public static boolean isEnglishOnChat() { return englishOnChat; }
    public static void setEnglishOnChat(boolean value) { englishOnChat = value; save(); }

    public static boolean isEvidenceServerEnabled() { return evidenceServerEnabled; }
    public static void setEvidenceServerEnabled(boolean value) { evidenceServerEnabled = value; save(); }

    public static boolean isEvidenceSingleplayerEnabled() { return evidenceSingleplayerEnabled; }
    public static void setEvidenceSingleplayerEnabled(boolean value) { evidenceSingleplayerEnabled = value; save(); }

    public static boolean isPlayerInfoAboveNameEnabled() { return playerInfoAboveNameEnabled; }
    public static void setPlayerInfoAboveNameEnabled(boolean value) { playerInfoAboveNameEnabled = value; save(); }

    public static boolean isRecorderSystemAudio() { return recorderSystemAudio; }
    public static void setRecorderSystemAudio(boolean value) { recorderSystemAudio = value; save(); }
    public static boolean isRecorderMicrophone() { return recorderMicrophone; }
    public static void setRecorderMicrophone(boolean value) { recorderMicrophone = value; save(); }

    public static boolean isDroppedItemsFlatEnabled() { return droppedItemsFlatEnabled; }
    public static void setDroppedItemsFlatEnabled(boolean value) { droppedItemsFlatEnabled = value; save(); }
    public static float getDroppedItemsHeightOffset() { return droppedItemsHeightOffset; }
    public static int getDroppedItemsRarityMode() { return droppedItemsRarityMode; }
    public static void cycleDroppedItemsRarityMode() { droppedItemsRarityMode = (droppedItemsRarityMode + 1) % 3; save(); }
    public static String getDroppedItemsRarityModeName() {
        return switch (droppedItemsRarityMode) {
            case 0 -> "ВЫКЛ";
            case 1 -> "КОНТУР";
            default -> "ЛУЧ";
        };
    }
    public static void setDroppedItemsHeightOffset(float value) {
        droppedItemsHeightOffset = Math.max(-0.03F, Math.min(0.03F,
                Math.round(value * 100.0F) / 100.0F));
        save();
    }

    public static boolean isPunishmentHoverEnabled() { return punishmentHoverEnabled; }
    public static void setPunishmentHoverEnabled(boolean value) { punishmentHoverEnabled = value; save(); }

    public static boolean isChatRuleTooltipEnabled() { return chatRuleTooltipEnabled; }
    public static void setChatRuleTooltipEnabled(boolean value) {
        chatRuleTooltipEnabled = value;
        save();
        // Update hover components already attached to visible chat messages immediately.
        ChatPunishmentTooltip.refreshTooltips();
    }

    public static boolean isEvidenceEnabled() { return evidenceServerEnabled || evidenceSingleplayerEnabled; }
    public static void setEvidenceEnabled(boolean value) {
        evidenceServerEnabled = value;
        evidenceSingleplayerEnabled = value;
        save();
    }

    public static boolean isLightTheme() { return lightTheme; }
    public static void setLightTheme(boolean value) { lightTheme = value; save(); }

    public static int getWindowSize() { return windowSize; }
    public static void setWindowSize(int value) { windowSize = Math.floorMod(value, WINDOW_WIDTHS.length); save(); }
    public static int windowWidth() { return WINDOW_WIDTHS[windowSize]; }
    public static int windowHeight() { return WINDOW_HEIGHTS[windowSize]; }

    private static final double[] SIZE_FRACTIONS = {0.70, 0.85, 0.96};

    public static int panelWidth(int screenWidth) {
        int available = Math.max(200, screenWidth - 24);
        int wanted = (int) (available * SIZE_FRACTIONS[windowSize]);
        return Math.min(available, Math.min(900, Math.max(480, wanted)));
    }

    public static int panelHeight(int screenHeight) {
        int available = Math.max(160, screenHeight - 16);
        int wanted = (int) (available * SIZE_FRACTIONS[windowSize]);
        return Math.min(available, Math.min(560, Math.max(230, wanted)));
    }

    public static int getAccent() { return accent; }
    public static void setAccent(int value) { accent = Math.floorMod(value, ACCENTS.length); save(); }
    public static int accentCount() { return ACCENTS.length; }
    public static String accentName() { return ACCENT_NAMES[accent]; }
    public static int accentA() { return ACCENTS[accent][0]; }
    public static int accentB() { return ACCENTS[accent][1]; }

    public static int getFrameColorIndex() { return frameColorIndex; }
    public static int getFrameColor() { return FRAME_COLORS[frameColorIndex]; }
    public static String getFrameColorName() { return FRAME_COLOR_NAMES[frameColorIndex]; }
    public static void setFrameColor(int value) {
        frameColorIndex = Math.floorMod(value, FRAME_COLORS.length);
        save();
    }

    public static int panelBackground() { return PANEL_BACKGROUNDS[panelBackgroundIndex]; }
    public static int panelBackgroundIndex() { return panelBackgroundIndex; }
    public static String panelBackgroundName() { return PANEL_BACKGROUND_NAMES[panelBackgroundIndex]; }
    public static void setPanelBackground(int value) {
        panelBackgroundIndex = Math.floorMod(value, PANEL_BACKGROUNDS.length);
        save();
    }

    public static int getLastTab() { return lastTab; }
    public static void setLastTab(int value) {
        int next = Math.max(0, Math.min(6, value));
        if (lastTab != next) { lastTab = next; save(); }
    }

    public static int getLastSection() { return lastSection; }
    public static void setLastSection(int value) {
        if (value == lastSection) {
            return;
        }
        lastSection = Math.max(0, value);
        save();
    }

    public static int getScreenshotColumns() { return screenshotColumns; }
    public static void setScreenshotColumns(int value) { screenshotColumns = Math.max(3, Math.min(8, value)); save(); }

    public static int getEvidenceMaxAgeMinutes() { return evidenceMaxAgeMinutes; }

    public static String getDiscordWebhookUrl() { return discordWebhookUrl; }
    public static void setDiscordWebhookUrl(String value) {
        discordWebhookUrl = value == null ? "" : value.trim();
        save();
    }
    public static boolean isValidDiscordWebhookUrl(String value) {
        if (value == null || value.isBlank()) return true;
        try {
            java.net.URI uri = java.net.URI.create(value.trim());
            String host = uri.getHost();
            String path = uri.getPath();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && (host.equalsIgnoreCase("discord.com") || host.equalsIgnoreCase("discordapp.com"))
                    && path != null && path.startsWith("/api/webhooks/")
                    && uri.getUserInfo() == null;
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    public static long getWipeStartTimestamp() { return wipeStartTimestamp; }
    public static void setWipeStartTimestamp(long value) {
        if (value > 0L) {
            wipeStartTimestamp = value;
            save();
        }
    }

    public static String getRuleNote(String key) {
        synchronized (ruleNotes) { return ruleNotes.getOrDefault(key, ""); }
    }

    public static void setRuleNote(String key, String value) {
        if (key == null || key.isBlank()) return;
        String note = value == null ? "" : value;
        if (note.length() > 512) note = note.substring(0, 512);
        synchronized (ruleNotes) {
            if (note.isBlank()) ruleNotes.remove(key);
            else ruleNotes.put(key, note);
        }
        save();
    }

    public static String getModerNick() { return moderNick; }
    public static String getEvidenceTemplate() { return evidenceTemplate.replace("\\n", "\n"); }
    public static String getDefaultEvidenceTemplate() { return DEFAULT_EVIDENCE_TEMPLATE.replace("\\n", "\n"); }
    public static void setEvidenceTemplate(String value) {
        if (value != null && value.length() <= 1024 && value.split("\n", -1).length == 4) {
            evidenceTemplate = value.replace("\n", "\\n");
            save();
        }
    }

    private static int readInt(Properties props, String key, int fallback, int min, int max) {
        try {
            int value = Integer.parseInt(props.getProperty(key, Integer.toString(fallback)).trim());
            return Math.max(min, Math.min(max, value));
        } catch (NumberFormatException error) {
            return fallback;
        }
    }

    private static long readLong(Properties props, String key, long fallback, long min) {
        try {
            long value = Long.parseLong(props.getProperty(key, Long.toString(fallback)).trim());
            return Math.max(min, value);
        } catch (NumberFormatException error) {
            return fallback;
        }
    }

    private static boolean readBool(Properties props, String key, boolean fallback) {
        String value = props.getProperty(key);
        if (value == null) {
            return fallback;
        }
        return !"false".equalsIgnoreCase(value.trim());
    }

    private static synchronized void load() {
        if (!Files.exists(FILE)) {
            return;
        }
        try (var reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            Properties props = new Properties();
            props.load(reader);
            enabled = readBool(props, "enabled", true);
            englishOnChat = readBool(props, "english_on_chat", true);
            boolean legacyEvidenceEnabled = readBool(props, "evidence_enabled", true);
            evidenceServerEnabled = readBool(props, "evidence_server_enabled", legacyEvidenceEnabled);
            evidenceSingleplayerEnabled = readBool(props, "evidence_singleplayer_enabled", legacyEvidenceEnabled);
            playerInfoAboveNameEnabled = readBool(props, "player_info_above_name_enabled", true);
            punishmentHoverEnabled = readBool(props, "punishment_hover_enabled", true);
            chatRuleTooltipEnabled = readBool(props, "chat_rule_tooltip_enabled", true);
            droppedItemsFlatEnabled = readBool(props, "dropped_items_flat_enabled", true);
            droppedItemsRarityMode = readInt(props, "dropped_items_rarity_mode", 2, 0, 2);
            try { droppedItemsHeightOffset = Math.max(-0.30F, Math.min(0.30F, Float.parseFloat(props.getProperty("dropped_items_height_offset", "0.0").trim()))); } catch (NumberFormatException ignored) { droppedItemsHeightOffset = 0.0F; }
            recorderSystemAudio = readBool(props, "recorder_system_audio", true);
            recorderMicrophone = readBool(props, "recorder_microphone", false);
            lightTheme = "true".equalsIgnoreCase(props.getProperty("light_theme", "false").trim());
            windowSize = readInt(props, "window_size", 1, 0, WINDOW_WIDTHS.length - 1);
            accent = readInt(props, "accent", 0, 0, ACCENTS.length - 1);
            frameColorIndex = readInt(props, "frame_color", 0, 0, FRAME_COLORS.length - 1);
            panelBackgroundIndex = readInt(props, "panel_background", 0, 0, PANEL_BACKGROUNDS.length - 1);
            lastSection = readInt(props, "last_section", 0, 0, 50);
            lastTab = readInt(props, "last_tab", 5, 0, 6);
            screenshotColumns = readInt(props, "screenshot_columns", 3, 3, 8);
            evidenceMaxAgeMinutes = 10;
            wipeStartTimestamp = readLong(props, "wipe_start_timestamp", 1796391000000L, 1L);
            moderNick = props.getProperty("moder_nick", "Nethrly_Hil").trim();
            String webhook = props.getProperty("discord_webhook_url", "").trim();
            discordWebhookUrl = isValidDiscordWebhookUrl(webhook) ? webhook : "";
            evidenceTemplate = props.getProperty("evidence_template", DEFAULT_EVIDENCE_TEMPLATE);
            synchronized (ruleNotes) {
                ruleNotes.clear();
                for (String key : props.stringPropertyNames()) {
                    if (key.startsWith("rule_note.")) {
                        String value = props.getProperty(key, "");
                        if (!value.isBlank()) ruleNotes.put(key.substring("rule_note.".length()), value);
                    }
                }
            }
        } catch (IOException error) {
            System.err.println("[NickTab] Could not load settings: " + error.getMessage());
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Properties props = new Properties();
            props.setProperty("enabled", Boolean.toString(enabled));
            props.setProperty("english_on_chat", Boolean.toString(englishOnChat));
            props.setProperty("evidence_server_enabled", Boolean.toString(evidenceServerEnabled));
            props.setProperty("evidence_singleplayer_enabled", Boolean.toString(evidenceSingleplayerEnabled));
            props.setProperty("player_info_above_name_enabled", Boolean.toString(playerInfoAboveNameEnabled));
            props.setProperty("punishment_hover_enabled", Boolean.toString(punishmentHoverEnabled));
            props.setProperty("chat_rule_tooltip_enabled", Boolean.toString(chatRuleTooltipEnabled));
            props.setProperty("dropped_items_flat_enabled", Boolean.toString(droppedItemsFlatEnabled));
            props.setProperty("dropped_items_rarity_mode", Integer.toString(droppedItemsRarityMode));
            props.setProperty("dropped_items_height_offset", Float.toString(droppedItemsHeightOffset));
            props.setProperty("recorder_system_audio", Boolean.toString(recorderSystemAudio));
            props.setProperty("recorder_microphone", Boolean.toString(recorderMicrophone));
            props.setProperty("light_theme", Boolean.toString(lightTheme));
            props.setProperty("window_size", Integer.toString(windowSize));
            props.setProperty("accent", Integer.toString(accent));
            props.setProperty("frame_color", Integer.toString(frameColorIndex));
            props.setProperty("panel_background", Integer.toString(panelBackgroundIndex));
            props.setProperty("last_section", Integer.toString(lastSection));
            props.setProperty("last_tab", Integer.toString(lastTab));
            props.setProperty("screenshot_columns", Integer.toString(screenshotColumns));
            props.setProperty("evidence_max_age_minutes", Integer.toString(evidenceMaxAgeMinutes));
            props.setProperty("wipe_start_timestamp", Long.toString(wipeStartTimestamp));
            props.setProperty("moder_nick", moderNick);
            props.setProperty("discord_webhook_url", discordWebhookUrl);
            props.setProperty("evidence_template", evidenceTemplate);
            synchronized (ruleNotes) {
                for (Map.Entry<String, String> entry : ruleNotes.entrySet()) {
                    props.setProperty("rule_note." + entry.getKey(), entry.getValue());
                }
            }
            try (var writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                props.store(writer, "Nexium settings");
            }
        } catch (IOException error) {
            System.err.println("[NickTab] Could not save settings: " + error.getMessage());
        }
    }
}