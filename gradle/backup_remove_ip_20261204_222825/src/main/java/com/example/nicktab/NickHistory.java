package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class NickHistory {
    private static final int MAX_ENTRIES = 20;
    private static final Set<String> NICK_COMMANDS = Set.of(
            "tp", "tpa", "tpahere", "tphere", "teleport", "tpo",
            "ban", "tempban", "unban", "ipban", "banip",
            "mute", "tempmute", "unmute",
            "kick", "warn", "tempwarn", "unwarn",
            "jail", "unjail", "freeze", "unfreeze",
            "history", "checkban", "checkmute", "check", "invsee", "ec", "dupeip"
    );

    private static final Path HISTORY_FILE = FabricLoader.getInstance()
            .getConfigDir().resolve("nicktab-history.txt");
    private static final Map<String, String> RECENT_NAMES = new LinkedHashMap<>();

    static {
        load();
    }

    private NickHistory() {
    }

    public static synchronized List<String> getRecentNames() {
        List<String> recent = new ArrayList<>(RECENT_NAMES.values());
        Collections.reverse(recent);
        return recent;
    }

    public static synchronized void recordFromCommand(String message) {
        if (message == null) {
            return;
        }

        String trimmed = message.trim();
        if (!trimmed.startsWith("/")) {
            return;
        }

        String[] parts = trimmed.substring(1).split("\\s+", 3);
        if (parts.length < 2) {
            return;
        }

        String command = parts[0].toLowerCase(Locale.ROOT);
        int colon = command.lastIndexOf(':');
        if (colon >= 0) {
            command = command.substring(colon + 1);
        }
        if (!NICK_COMMANDS.contains(command)) {
            return;
        }

        String nickname = parts[1].trim();
        if (nickname.isEmpty() || nickname.startsWith("@") || nickname.startsWith("~")) {
            return;
        }

        String key = nickname.toLowerCase(Locale.ROOT);
        RECENT_NAMES.remove(key);
        RECENT_NAMES.put(key, nickname);
        while (RECENT_NAMES.size() > MAX_ENTRIES) {
            String oldest = RECENT_NAMES.keySet().iterator().next();
            RECENT_NAMES.remove(oldest);
        }
        save();
    }

    private static synchronized void load() {
        if (!Files.exists(HISTORY_FILE)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(HISTORY_FILE, StandardCharsets.UTF_8);
            for (String line : lines) {
                String nickname = line.trim();
                if (!nickname.isEmpty()) {
                    String key = nickname.toLowerCase(Locale.ROOT);
                    RECENT_NAMES.remove(key);
                    RECENT_NAMES.put(key, nickname);
                }
            }
            while (RECENT_NAMES.size() > MAX_ENTRIES) {
                String oldest = RECENT_NAMES.keySet().iterator().next();
                RECENT_NAMES.remove(oldest);
            }
        } catch (IOException error) {
            System.err.println("[NickTab] Could not load nickname history: " + error.getMessage());
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(HISTORY_FILE.getParent());
            Files.write(HISTORY_FILE, RECENT_NAMES.values(), StandardCharsets.UTF_8);
        } catch (IOException error) {
            System.err.println("[NickTab] Could not save nickname history: " + error.getMessage());
        }
    }
}