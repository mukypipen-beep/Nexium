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
            try { return Confidence.valueOf(value.trim().toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ignored) { return fallback; }
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("nicktab").resolve("ai-moderation.properties");
    private static volatile boolean enabled = false;
    private static volatile boolean autoMuteEnabled = false;
    private static volatile boolean autoMuteExplicitlyConfigured = false;
    private static volatile Confidence minimumConfidence = Confidence.MEDIUM;
    private static volatile int contextMinutes = 5;
    private static volatile int notificationSeconds = 15;
    private static volatile int mergeWindowSeconds = 120;
    private static volatile String groqApiKey = "";
    private static volatile String geminiApiKey = "";
    private static volatile String cloudflareApiToken = "";
    private static volatile String cloudflareAccountId = "";
    private static volatile boolean ollamaEnabled = true;
    private static volatile String ollamaBaseUrl = "http://localhost:11434";
    private static volatile String ollamaModel = "qwen3:4b";
    private static volatile String cloudProviderOrder = "Gemini,Groq,Cloudflare";
    private static volatile String primaryModel = "google/gemma-4-26b-a4b-it:free";
    private static volatile String fallbackModel = "nvidia/nemotron-3.5-lightning:free";
    private static volatile String muteCommandTemplate = "/tempmute {player} {time} {reason}";

    static { load(); }
    private AiModerationSettings() {}

    public static boolean isEnabled() { return enabled; }
    public static void setEnabled(boolean value) { enabled = value; save(); }
    public static boolean isAutoMuteEnabled() { return autoMuteEnabled; }
    public static void setAutoMuteEnabled(boolean value) {
        autoMuteEnabled = value;
        autoMuteExplicitlyConfigured = true;
        save();
    }
    public static Confidence getMinimumConfidence() { return minimumConfidence; }
    public static void setMinimumConfidence(Confidence value) {
        minimumConfidence = value == null ? Confidence.MEDIUM : value; save();
    }
    public static int getContextMinutes() { return contextMinutes; }
    public static void setContextMinutes(int value) { contextMinutes = clamp(value, 1, 15); save(); }
    public static int getNotificationSeconds() { return notificationSeconds; }
    public static void setNotificationSeconds(int value) { notificationSeconds = clamp(value, 5, 60); save(); }
    public static int getMergeWindowSeconds() { return mergeWindowSeconds; }
    public static void setMergeWindowSeconds(int value) { mergeWindowSeconds = clamp(value, 30, 600); save(); }

    public static String getGroqApiKey() { return groqApiKey; }
    public static String getGeminiApiKey() { return geminiApiKey; }
    public static String getCloudflareApiToken() { return cloudflareApiToken; }
    public static String getCloudflareAccountId() { return cloudflareAccountId; }
    public static boolean isOllamaEnabled() { return ollamaEnabled; }
    public static String getOllamaBaseUrl() { return ollamaBaseUrl; }
    public static String getOllamaEndpoint() { return ollamaBaseUrl; }
    public static String getOllamaModel() { return ollamaModel; }
    public static String getCloudProviderOrder() { return cloudProviderOrder; }

    public static void setOllama(boolean enabled, String endpoint, String model) {
        String url = endpoint == null ? "" : endpoint.trim().replaceAll("/+$", "");
        String modelName = model == null ? "" : model.trim();
        if (!url.startsWith("http://") && !url.startsWith("https://")) return;
        if (url.length() > 256 || modelName.isBlank() || modelName.length() > 120) return;
        ollamaEnabled = enabled;
        ollamaBaseUrl = url;
        ollamaModel = modelName;
        save();
    }

    public static void rotateCloudProviderOrder() {
        String[] providers = cloudProviderOrder.split(",");
        if (providers.length > 1) {
            String first = providers[0];
            System.arraycopy(providers, 1, providers, 0, providers.length - 1);
            providers[providers.length - 1] = first;
            cloudProviderOrder = String.join(",", providers);
            save();
        }
    }

    public static void setOllama(String baseUrl, String model) {
        String url = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        if (!url.startsWith("http://") && !url.startsWith("https://")) return;
        if (url.length() > 256 || model == null || model.isBlank() || model.length() > 120) return;
        ollamaBaseUrl = url;
        ollamaModel = model.trim();
        save();
    }

    public static void setProviders(String groq, String gemini, String cloudflareToken, String cloudflareAccount) {
        groqApiKey = clean(groq, 512);
        geminiApiKey = clean(gemini, 512);
        cloudflareApiToken = clean(cloudflareToken, 512);
        cloudflareAccountId = clean(cloudflareAccount, 128);
        save();
    }

    /** True when at least one configured local or cloud provider can be used. */
    public static boolean hasApiKey() {
        return (ollamaEnabled && !ollamaBaseUrl.isBlank() && !ollamaModel.isBlank())
                || !geminiApiKey.isBlank() || !groqApiKey.isBlank()
                || (!cloudflareApiToken.isBlank() && !cloudflareAccountId.isBlank());
    }

    // Compatibility values for the existing moderation queue. Model selection is automatic now.
    public static String getApiKey() { return hasApiKey() ? "configured" : ""; }
    public static String getPrimaryModel() { return "automatic"; }
    public static String getFallbackModel() { return ""; }

    public static String getMuteCommandTemplate() { return muteCommandTemplate; }
    public static void setMuteCommandTemplate(String value) {
        if (value == null || value.length() > 256) return;
        String candidate = value.trim();
        if (!candidate.startsWith("/") || !candidate.toLowerCase(Locale.ROOT).startsWith("/tempmute ")
                || !candidate.contains("{player}") || !candidate.contains("{time}")
                || !candidate.contains("{reason}")) return;
        muteCommandTemplate = candidate; save();
    }

    private static String clean(String value, int max) {
        if (value == null) return "";
        String result = value.trim();
        return result.length() <= max ? result : result.substring(0, max);
    }
    private static int clamp(int value, int min, int max) { return Math.max(min, Math.min(max, value)); }

    private static synchronized void load() {
        if (!Files.isRegularFile(FILE)) return;
        Properties props = new Properties();
        try (var reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            props.load(reader);
            enabled = Boolean.parseBoolean(props.getProperty("enabled", "false"));
            autoMuteExplicitlyConfigured = Boolean.parseBoolean(props.getProperty("auto_mute_opt_in", "false"));
            autoMuteEnabled = autoMuteExplicitlyConfigured
                    && Boolean.parseBoolean(props.getProperty("auto_mute_enabled", "false"));
            minimumConfidence = Confidence.from(props.getProperty("minimum_confidence"), Confidence.MEDIUM);
            contextMinutes = clamp(readInt(props, "context_minutes", 5), 1, 15);
            notificationSeconds = clamp(readInt(props, "notification_seconds", 15), 5, 60);
            mergeWindowSeconds = clamp(readInt(props, "merge_window_seconds", 120), 30, 600);
            groqApiKey = props.getProperty("groq_api_key", "").trim();
            geminiApiKey = props.getProperty("gemini_api_key", "").trim();
            cloudflareApiToken = props.getProperty("cloudflare_api_token", "").trim();
            cloudflareAccountId = props.getProperty("cloudflare_account_id", "").trim();
            ollamaEnabled = Boolean.parseBoolean(props.getProperty("ollama_enabled", "true"));
            String savedEndpoint = props.getProperty("ollama_endpoint", props.getProperty("ollama_base_url"));
            ollamaBaseUrl = safeEndpoint(savedEndpoint, "http://localhost:11434");
            ollamaModel = safeModel(props.getProperty("ollama_model"), "qwen3:4b");
            cloudProviderOrder = sanitizeCloudOrder(props.getProperty("cloud_provider_order",
                    "Gemini,Groq,Cloudflare"));
            // Retain the previous model values without using them; they may have been customized manually.
            primaryModel = safeModel(props.getProperty("primary_model"), primaryModel);
            fallbackModel = safeModel(props.getProperty("fallback_model"), fallbackModel);
            String template = props.getProperty("mute_command_template", muteCommandTemplate);
            if (template.startsWith("/") && template.toLowerCase(Locale.ROOT).startsWith("/tempmute ")
                    && template.contains("{player}") && template.contains("{time}")
                    && template.contains("{reason}")) muteCommandTemplate = template;
        } catch (IOException error) {
            System.err.println("[Nexium] Could not load AI moderation settings: " + error.getMessage());
        }
    }

    private static String safeEndpoint(String value, String fallback) {
        if (value == null || value.isBlank() || value.length() > 256) return fallback;
        String candidate = value.trim().replaceAll("/+$", "");
        return candidate.startsWith("http://") || candidate.startsWith("https://") ? candidate : fallback;
    }
    private static String sanitizeCloudOrder(String value) {
        java.util.LinkedHashSet<String> allowed = new java.util.LinkedHashSet<>();
        if (value != null) {
            for (String item : value.split(",")) {
                String normalized = item.trim();
                if (java.util.Set.of("Gemini", "Groq", "Cloudflare").contains(normalized))
                    allowed.add(normalized);
            }
        }
        for (String provider : new String[] {"Gemini", "Groq", "Cloudflare"}) allowed.add(provider);
        return String.join(",", allowed);
    }

    private static String safeModel(String value, String fallback) {
        return value == null || value.isBlank() || value.length() > 180 ? fallback : value.trim();
    }
    private static int readInt(Properties props, String key, int fallback) {
        try { return Integer.parseInt(props.getProperty(key, Integer.toString(fallback)).trim()); }
        catch (NumberFormatException ignored) { return fallback; }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            // Reload first so keys written by external scripts or future versions are not discarded.
            Properties props = new Properties();
            if (Files.isRegularFile(FILE)) {
                try (var reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) { props.load(reader); }
            }
            props.setProperty("enabled", Boolean.toString(enabled));
            props.setProperty("auto_mute_enabled", Boolean.toString(autoMuteEnabled));
            props.setProperty("auto_mute_opt_in", Boolean.toString(autoMuteExplicitlyConfigured));
            props.setProperty("minimum_confidence", minimumConfidence.name());
            props.setProperty("context_minutes", Integer.toString(contextMinutes));
            props.setProperty("notification_seconds", Integer.toString(notificationSeconds));
            props.setProperty("merge_window_seconds", Integer.toString(mergeWindowSeconds));
            props.setProperty("groq_api_key", groqApiKey);
            props.setProperty("gemini_api_key", geminiApiKey);
            props.setProperty("cloudflare_api_token", cloudflareApiToken);
            props.setProperty("cloudflare_account_id", cloudflareAccountId);
            props.setProperty("ollama_enabled", Boolean.toString(ollamaEnabled));
            props.setProperty("ollama_endpoint", ollamaBaseUrl);
            props.setProperty("ollama_base_url", ollamaBaseUrl);
            props.setProperty("ollama_model", ollamaModel);
            props.setProperty("cloud_provider_order", cloudProviderOrder);
            props.setProperty("primary_model", primaryModel);
            props.setProperty("fallback_model", fallbackModel);
            props.setProperty("mute_command_template", muteCommandTemplate);
            props.remove("openrouter_api_key");
            try (var writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                props.store(writer, "Nexium AI chat moderation settings - stored locally");
            }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not save AI moderation settings: " + error.getMessage());
        }
    }
}
