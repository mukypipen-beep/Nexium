package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

/** Local request and moderator-feedback counters, kept separate per model. */
public final class AiModerationStats {
    public record ModelStats(long requests, long successes, long failures, long totalLatencyMs) {
        public long averageLatencyMs() {
            return requests == 0 ? 0 : totalLatencyMs / requests;
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("nicktab").resolve("ai-stats.properties");
    private static final int DAILY_FREE_REQUEST_GUARD = 45;
    private static final Map<String, long[]> MODELS = new LinkedHashMap<>();
    private static long dailyRequests;
    private static String dailyDate = LocalDate.now().toString();
    private static long acceptedTotal;
    private static long rejectedTotal;
    private static boolean loaded;

    private AiModerationStats() {}

    /** Reserves one API request before sending it; failed attempts also count. */
    public static synchronized boolean reserveRequest() {
        loadIfNeeded();
        refreshDay();
        if (dailyRequests >= DAILY_FREE_REQUEST_GUARD) return false;
        dailyRequests++;
        save();
        return true;
    }

    public static synchronized void recordResult(String model, boolean success, long latencyMs) {
        loadIfNeeded();
        long[] values = MODELS.computeIfAbsent(model == null ? "unknown" : model,
                ignored -> new long[4]);
        values[0]++;
        if (success) values[1]++; else values[2]++;
        values[3] += Math.max(0L, latencyMs);
        save();
    }

    public static synchronized void recordFeedback(boolean accepted) {
        loadIfNeeded();
        if (accepted) acceptedTotal++; else rejectedTotal++;
        save();
    }

    public static synchronized long dailyRequests() {
        loadIfNeeded();
        refreshDay();
        return dailyRequests;
    }

    public static int dailyRequestLimit() {
        return DAILY_FREE_REQUEST_GUARD;
    }

    public static synchronized long acceptedCount() {
        loadIfNeeded();
        return acceptedTotal;
    }

    public static synchronized long rejectedCount() {
        loadIfNeeded();
        return rejectedTotal;
    }

    public static synchronized Map<String, ModelStats> modelStats() {
        loadIfNeeded();
        Map<String, ModelStats> result = new LinkedHashMap<>();
        MODELS.forEach((name, values) -> result.put(name,
                new ModelStats(values[0], values[1], values[2], values[3])));
        return Map.copyOf(result);
    }

    private static void refreshDay() {
        String today = LocalDate.now().toString();
        if (!today.equals(dailyDate)) {
            dailyDate = today;
            dailyRequests = 0;
            save();
        }
    }

    private static void loadIfNeeded() {
        if (loaded) return;
        loaded = true;
        if (!Files.isRegularFile(FILE)) return;
        Properties props = new Properties();
        try (var reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            props.load(reader);
            dailyDate = props.getProperty("daily_date", dailyDate);
            dailyRequests = readLong(props, "daily_requests", 0);
            acceptedTotal = readLong(props, "accepted", 0);
            rejectedTotal = readLong(props, "rejected", 0);
            for (String key : props.stringPropertyNames()) {
                if (!key.startsWith("model.")) continue;
                String model = key.substring("model.".length());
                String[] values = props.getProperty(key, "0,0,0,0").split(",");
                if (values.length != 4) continue;
                long[] counters = new long[4];
                for (int i = 0; i < 4; i++) {
                    try { counters[i] = Math.max(0, Long.parseLong(values[i])); }
                    catch (NumberFormatException ignored) { counters[i] = 0; }
                }
                MODELS.put(model, counters);
            }
            refreshDay();
        } catch (IOException error) {
            System.err.println("[Nexium] Could not load AI statistics: " + error.getMessage());
        }
    }

    private static long readLong(Properties props, String key, long fallback) {
        try { return Math.max(0L, Long.parseLong(props.getProperty(key, Long.toString(fallback)))); }
        catch (NumberFormatException ignored) { return fallback; }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            Properties props = new Properties();
            props.setProperty("daily_date", dailyDate);
            props.setProperty("daily_requests", Long.toString(dailyRequests));
            props.setProperty("accepted", Long.toString(acceptedTotal));
            props.setProperty("rejected", Long.toString(rejectedTotal));
            MODELS.forEach((name, values) -> props.setProperty("model." + name,
                    values[0] + "," + values[1] + "," + values[2] + "," + values[3]));
            try (var writer = Files.newBufferedWriter(FILE, StandardCharsets.UTF_8)) {
                props.store(writer, "Nexium AI moderation statistics");
            }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not save AI statistics: " + error.getMessage());
        }
    }
}
