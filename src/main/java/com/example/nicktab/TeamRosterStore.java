package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Persistent local cache of staff nicknames and their recognized chat ranks. */
public final class TeamRosterStore {
    public record Member(String nickname, String rank) {}
    private static final Path FOLDER = FabricLoader.getInstance().getConfigDir().resolve("nicktab");
    private static final Path FILE = FOLDER.resolve("team-ranks.properties");
    private static final Properties DATA = new Properties();
    static { load(); }
    private TeamRosterStore() {}

    public static synchronized String getRank(String nickname) {
        if (nickname == null) return null;
        String value = DATA.getProperty(key(nickname));
        return value == null || value.isBlank() ? null : value;
    }

    public static synchronized void remember(String nickname, String rank) {
        if (nickname == null || nickname.isBlank() || rank == null || rank.isBlank()) return;
        DATA.setProperty(key(nickname), nickname.trim() + "|" + rank.trim());
        save();
    }

    public static synchronized void forget(String nickname) {
        if (nickname != null && DATA.remove(key(nickname)) != null) save();
    }

    public static synchronized List<Member> members() {
        List<Member> result = new ArrayList<>();
        for (String value : DATA.stringPropertyNames()) {
            String[] parts = DATA.getProperty(value, "").split("\\|", 2);
            if (parts.length == 2) result.add(new Member(parts[0], parts[1]));
        }
        result.sort(Comparator.comparing(Member::rank, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Member::nickname, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(result);
    }

    public static synchronized int size() { return DATA.size(); }
    public static Path folder() { return FOLDER; }

    public static synchronized void clear() {
        DATA.clear();
        save();
    }

    private static String key(String nickname) { return nickname.trim().toLowerCase(Locale.ROOT); }

    private static synchronized void load() {
        if (!Files.isRegularFile(FILE)) return;
        try (var reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            DATA.load(reader);
        } catch (IOException error) {
            System.err.println("[Nexium] Could not load team-ranks cache: " + error.getMessage());
        }
    }

    private static synchronized void save() {
        try {
            Files.createDirectories(FOLDER);
            Path temp = FILE.resolveSibling(FILE.getFileName() + ".tmp");
            try (var writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                DATA.store(writer, "Nexium detected team ranks; local cache");
            }
            try { Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (IOException ignored) { Files.move(temp, FILE, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not save team-ranks cache: " + error.getMessage());
        }
    }
}
