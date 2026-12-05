package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ModSettings {
    private static final Path FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("nicktab-settings.properties");

    private static final int[][] ACCENTS = {
        {0xFFFFC857, 0xFF9B6BFF},
        {0xFF55D7FF, 0xFF4B7BFF},
        {0xFF76D7A7, 0xFF2FA67A},
        {0xFFFF7A7A, 0xFFFF9F43},
        {0xFFFF8AD8, 0xFF9B6BFF}
    };
    private static final int[] WINDOW_WIDTHS = {620, 700, 800};
    private static final int[] WINDOW_HEIGHTS = {380, 420, 480};

    private static volatile boolean enabled = true;
    private static volatile boolean englishOnChat = true;
    private static volatile boolean evidenceEnabled = true;
    private static volatile boolean lightTheme = false;
    private static volatile int windowSize = 1;
    private static volatile int accent = 0;
    private static volatile int lastSection = 0;
    private static volatile int lastTab = 0;
    private static volatile int screenshotColumns = 3;
    private static volatile int evidenceMaxAgeMinutes = 5;
    // Default VexWorld wipe start: 04.12.2026 16:30 Moscow time.\n    private static volatile long wipeStartTimestamp = 1796391000000L;\n    private static volatile String moderNick = "Nethrly_Hil";
    private static volatile String discordWebhookUrl = "";
    private static final String DEFAULT_EVIDENCE_TEMPLATE =
            "{ник}\n" +
            "{ранг}\n" +
            "{нарушитель} + {причина}\n" +
            "прикрепил";
    private static volatile String evidenceTemplate = DEFAULT_EVIDENCE_TEMPLATE;

    static {
        load();
    }

    private ModSettings() {
    }

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean value) { enabled = value; save(); }

    public static boolean isEnglishOnChat() { return englishOnChat; }
    public static void setEnglishOnChat(boolean value) { englishOnChat = value; save(); }

    public static boolean isEvidenceEnabled() { return evidenceEnabled; }
    public static void setEvidenceEnabled(boolean value) { evidenceEnabled = value; save(); }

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
    public static int accentA() { return ACCENTS[accent][0]; }
    public static int accentB() { return ACCENTS[accent][1]; }

    public static int getLastTab() { return lastTab; }
    public static void setLastTab(int value) {
        int next = Math.max(0, Math.min(4, value));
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
    public static void setScreenshotColumns(int value) { screenshotColumns = value == 4 ? 4 : 3; save(); }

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

    public static String getModerNick() { return moderNick; }

    public static String getEvidenceTemplate() { return evidenceTemplate; }

    public static String getDefaultEvidenceTemplate() { return DEFAULT_EVIDENCE_TEMPLATE; }

    public static void setEvidenceTemplate(String value) {
        evidenceTemplate = value;
        save();
    }

    public static String validateEvidenceTemplate(String value) {
        if (value == null || value.length() > 1024) {
            return "Шаблон слишком длинный.";
        }

        if (value.split("\\n", -1).length != 4) {
            return "Шаблон должен содержать ровно четыре строки.";
        }

        java.util.regex.Matcher matcher =
                java.util.regex.Pattern.compile("\\{([^{}]*)\\}").matcher(value);

        StringBuffer remaining = new StringBuffer();
        while (matcher.find()) {
            String variable = matcher.group(1);
            if (!java.util.Set.of("ник", "ранг", "нарушитель", "причина").contains(variable)) {
                return "Недопустимая переменная: {" + variable + "}";
            }
            matcher.appendReplacement(remaining, "");
        }
        matcher.appendTail(remaining);

        if (remaining.indexOf("{") >= 0 || remaining.indexOf("}") >= 0) {
            return "Найдены незакрытые фигурные скобки.";
        }

        return null;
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
            evidenceEnabled = readBool(props, "evidence_enabled", true);
            lightTheme = "true".equalsIgnoreCase(props.getProperty("light_theme", "false").trim());
            windowSize = readInt(props, "window_size", 1, 0, WINDOW_WIDTHS.length - 1);
            accent = readInt(props, "accent", 0, 0, ACCENTS.length - 1);
            lastSection = readInt(props, "last_section", 0, 0, 50);
            lastTab = readInt(props, "last_tab", 0, 0, 4);
            screenshotColumns = readInt(props, "screenshot_columns", 3, 3, 4);
            evidenceMaxAgeMinutes = readInt(props, "evidence_max_age_minutes", 5, 1, 1440);
            wipeStartTimestamp = readLong(props, "wipe_start_timestamp", 1796391000000L, 1L);\n            moderNick = props.getProperty("moder_nick", "Nethrly_Hil").trim();
            String webhook = props.getProperty("discord_webhook_url", "").trim();
            discordWebhookUrl = isValidDiscordWebhookUrl(webhook) ? webhook : "";
            evidenceTemplate = props.getProperty(
                    "evidence_template", DEFAULT_EVIDENCE_TEMPLATE
            ).replace("\\n", "\n");
            String legacyDefault = "{ник}\n{ранг}\n{нарушитель} + {причина}\nприкрепил";
            String previousDurationDefault =
                    "{ник}\n{ранг}\n{нарушитель} + {срок} + {причина}\nприкрепил";
            if (evidenceTemplate.equals(legacyDefault)
                    || evidenceTemplate.equals(previousDurationDefault)) {
                evidenceTemplate = DEFAULT_EVIDENCE_TEMPLATE;
            } else {
                evidenceTemplate = evidenceTemplate
                        .replace("{нарушитель} + {срок} + {причина}",
                                "{нарушитель} + {причина}")
                        .replace("{срок} + ", "")
                        .replace(" + {срок}", "")
                        .replace("{срок}", "");
            }
            if (validateEvidenceTemplate(evidenceTemplate) != null) {
                evidenceTemplate = DEFAULT_EVIDENCE_TEMPLATE;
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
            props.setProperty("evidence_enabled", Boolean.toString(evidenceEnabled));
            props.setProperty("light_theme", Boolean.toString(lightTheme));
            props.setProperty("window_size", Integer.toString(windowSize));
            props.setProperty("accent", Integer.toString(accent));
            props.setProperty("last_section", Integer.toString(lastSection));
            props.setProperty("last_tab", Integer.toString(lastTab));
            props.setProperty("screenshot_columns", Integer.toString(screenshotColumns));
            props.setProperty("evidence_max_age_minutes", Integer.toString(evidenceMaxAgeMinutes));
            props.setProperty("wipe_start_timestamp", Long.toString(wipeStartTimestamp));\n            props.setProperty("moder_nick", moderNick);
            props.setProperty("discord_webhook_url", discordWebhookUrl);
            props.setProperty("evidence_template", evidenceTemplate.replace("\n", "\\n"));
            try (var writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                props.store(writer, "Nexium settings");
            }
        } catch (IOException error) {
            System.err.println("[NickTab] Could not save settings: " + error.getMessage());
        }
    }
}