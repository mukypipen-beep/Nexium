package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Persistent local-only UUID -> pseudonym mapping. The mapping is never sent to a model. */
public final class AiPseudonymStore {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("nicktab").resolve("ai-pseudonyms.dat");
    private static final Map<UUID, String> BY_UUID = new LinkedHashMap<>();
    private static int nextNumber = 1;
    private static boolean loaded;

    private AiPseudonymStore() {
    }

    public static synchronized String pseudonym(UUID uuid) {
        if (uuid == null) return "Player_Unknown";
        loadIfNeeded();
        String existing = BY_UUID.get(uuid);
        if (existing != null) return existing;
        String value = String.format(java.util.Locale.ROOT, "Player_%04d", nextNumber++);
        BY_UUID.put(uuid, value);
        save();
        return value;
    }

    public static synchronized int size() {
        loadIfNeeded();
        return BY_UUID.size();
    }

    private static void loadIfNeeded() {
        if (loaded) return;
        loaded = true;
        if (!Files.isRegularFile(FILE)) return;
        try {
            for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
                String[] fields = line.split("\\|", -1);
                if (fields.length != 2) continue;
                try {
                    UUID uuid = UUID.fromString(fields[0]);
                    String alias = decode(fields[1]);
                    if (alias.startsWith("Player_")) {
                        BY_UUID.putIfAbsent(uuid, alias);
                        int number = Integer.parseInt(alias.substring("Player_".length()));
                        nextNumber = Math.max(nextNumber, number + 1);
                    }
                } catch (RuntimeException ignored) {
                }
            }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not load AI pseudonyms: " + error.getMessage());
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FILE.getParent());
            StringBuilder data = new StringBuilder();
            for (Map.Entry<UUID, String> entry : BY_UUID.entrySet()) {
                data.append(entry.getKey()).append('|')
                        .append(encode(entry.getValue())).append('\n');
            }
            Files.writeString(FILE, data, StandardCharsets.UTF_8);
        } catch (IOException error) {
            System.err.println("[Nexium] Could not save AI pseudonyms: " + error.getMessage());
        }
    }

    private static String encode(String value) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }
}
