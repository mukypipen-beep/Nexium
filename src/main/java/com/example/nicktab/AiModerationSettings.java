package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

/** Settings for the isolated AI chat-moderation subsystem. */
public final class AiModerationSettings {
    public enum Confidence {
        LOW, MEDIUM, HIGH;

        public static Confidence from(String value, Confidence fallback) {
            if (value == null) return fallback;
            try {
                return Confidence.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                return fallback;
            }
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("nicktab").resolve("ai-moderation.properties");

    private static volatile boolean enabled = false;
    private static volatile boolean autoMuteEnabled = true;
    private static volatile Confidence minimumConfidence = Confidence.MEDIUM;
    private static volatile int contextMinutes = 5;
    private static volatile int notificationSeconds = 15;
    private static volatile int mergeWindowSeconds = 120;
    private static volatile String apiKey = "";
    private static volatile String primaryModel = "google/gemma-4-26b-a4b-it:free";
    private static volatile String fallbackModel = "nvidia/nemotron-3.5-lightning:free";
    private static volatile String muteCommandTemplate = "/tempmute {player} {time} {reason}";

    static {
        load();
    }

    private AiModerationSettings() {
    }

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean value) { enabled = value; save(); }

    public static boolean isAutoMuteEnabled() { return autoMuteEnabled; }
    public static void setAutoMuteEnabled(boolean value) { autoMuteEnabled = value; save(); }

    public static Confidence getMinimumConfidence() { return minimumConfidence; }
    public static void setMinimumConfidence(Confidence value) {
        minimumConfidence = value == null ? Confidence.MEDIUM : value;
        save();
    }

    public static int getContextMinutes() { return contextMinutes; }
    public static void setContextMinutes(int value) {
        contextMinutes = clamp(value, 1, 15);
        save();
    }

    public static int getNotificationSeconds() { return notificationSeconds; }
    public static void setNotificationSeconds(int value) {
        notificationSeconds = clamp(value, 5, 60);
        save();
    }

    public static int getMergeWindowSeconds() { return mergeWindowSeconds; }
    public static void setMergeWindowSeconds(int value) {
        mergeWindowSeconds = clamp(value, 30, 600);
        save();
    }

    public static String getApiKey() { return apiKey; }
    public static void setApiKey(String value) {
        apiKey = value == null ? "" : value.trim();
        save();
    }

    public static boolean hasApiKey() { return !apiKey.isBlank(); }

    public static String getPrimaryModel() { return primaryModel; }
    public static void setPrimaryModel(String value) {
        if (value != null && !value.isBlank() && value.length() <= 180) {
            primaryModel = value.trim();
            save();
        }
    }

    public static String getFallbackModel() { return fallbackModel; }
    public static void setFallbackModel(String value) {
        if (value != null && !value.isBlank() && value.length() <= 180) {
            fallbackModel = value.trim();
            save();
        }
    }

    public static String getMuteCommandTemplate() { return muteCommandTemplate; }
    public static void setMuteCommandTemplate(String value) {
        if (value == null || value.length() > 256) return;
        String candidate = value.trim();
        if (!candidate.startsWith("/") || !candidate.toLowerCase(Locale.ROOT).startsWith("/tempmute ")
                || !candidate.contains("{player}") || !candidate.contains("{time}")
                || !candidate.contains("{reason}")) {
            return;
        }
        muteCommandTemplate = candidate;
        save();
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static synchronized void load() {
        if (!Files.isRegularFile(FILE)) return;
        Properties props = new Properties();
        try (var reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            props.load(reader);
            enabled = Boolean.parseBoolean(props.getProperty("enabled", "false"));
            autoMuteEnabled = Boolean.parseBoolean(props.getProperty("auto_mute_enabled", "true"));
            minimumConfidence = Confidence.from(props.getProperty("minimum_confidence"), Confidence.MEDIUM);
            contextMinutes = clamp(readInt(props, "context_minutes", 5), 1, 15);
            notificationSeconds = clamp(readInt(props, "notification_seconds", 15), 5, 60);
            mergeWindowSeconds = clamp(readInt(props, "merge_window_seconds", 120), 30, 600);
            apiKey = props.getProperty("openrouter_api_key", "").trim();
            primaryModel = safeModel(props.getProperty("primary_model"), "google/gemma-4-26b-a4b-it:free");
            fallbackModel = safeModel(props.getProperty("fallback_model"), "nvidia/nemotron-3.5-lightning:free");
            // Upgrade only the previous built-in defaults; preserve models explicitly chosen by the user.
            if (primaryModel.equals("google/gemma-4-31b-it:free")
                    || primaryModel.equals("openrouter/free")
                    || primaryModel.equals("nvidia/nemotron-3.5-lightning:free")) {
                primaryModel = "google/gemma-4-26b-a4b-it:free";
            }
            if (fallbackModel.equals("openrouter/free")) {
                fallbackModel = "nvidia/nemotron-3.5-lightning:free";
            }
            String template = props.getProperty("mute_command_template",
                    "/tempmute {player} {time} {reason}");
            if (template.startsWith("/") && template.toLowerCase(Locale.ROOT).startsWith("/tempmute ")
                    && template.contains("{player}") && template.contains("{time}")
                    && template.contains("{reason}")) {
                muteCommandTemplate = template;
            }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not load AI moderation settings: " + error.getMessage());
        }
    }

    private static String safeModel(String value, String fallback) {
        return value == null || value.isBlank() || value.length() > 180 ? fallback : value.trim();
    }

    private static int readInt(Properties props, String key, int fallback) {
        try {
            return Integer.parseInt(props.getProperty(key, Integer.toString(fallback)).trim());
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Properties props = new Properties();
            props.setProperty("enabled", Boolean.toString(enabled));
            props.setProperty("auto_mute_enabled", Boolean.toString(autoMuteEnabled));
            props.setProperty("minimum_confidence", minimumConfidence.name());
            props.setProperty("context_minutes", Integer.toString(contextMinutes));
            props.setProperty("notification_seconds", Integer.toString(notificationSeconds));
            props.setProperty("merge_window_seconds", Integer.toString(mergeWindowSeconds));
            props.setProperty("openrouter_api_key", apiKey);
            props.setProperty("primary_model", primaryModel);
            props.setProperty("fallback_model", fallbackModel);
            props.setProperty("mute_command_template", muteCommandTemplate);
            try (var writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                props.store(writer, "Nexium AI chat moderation settings - stored locally");
            }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not save AI moderation settings: " + error.getMessage());
        }
    }
}
