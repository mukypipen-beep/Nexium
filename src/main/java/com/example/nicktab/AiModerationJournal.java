package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/** Durable local index of AI detections and the moderator's final decision. */
public final class AiModerationJournal {
    public record Entry(long timestamp, String nickname, String pseudonym, String message,
                        String rules, String confidence, String muteDuration,
                        String status, List<String> screenshots, String rulesVersion) {}
    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("nicktab").resolve("ai-detection-journal.dat");
    private static final List<Entry> ENTRIES = new ArrayList<>();
    private static boolean loaded;
    private AiModerationJournal() {}

    public static synchronized void add(Entry entry) {
        if (entry == null) return;
        loadIfNeeded();
        ENTRIES.add(0, entry);
        append(entry);
    }
    public static synchronized List<Entry> all() {
        loadIfNeeded();
        return List.copyOf(ENTRIES);
    }

    /** Removes a journal row only; punishment history and screenshot evidence files are untouched. */
    public static synchronized boolean remove(Entry entry) {
        if (entry == null) return false;
        loadIfNeeded();
        int index = ENTRIES.indexOf(entry);
        if (index < 0) return false;
        Entry removed = ENTRIES.remove(index);
        if (rewrite()) return true;
        ENTRIES.add(index, removed);
        return false;
    }

    public static synchronized int size() {
        loadIfNeeded();
        return ENTRIES.size();
    }
    private static void loadIfNeeded() {
        if (loaded) return;
        loaded = true;
        if (!Files.isRegularFile(FILE)) return;
        try {
            for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
                Entry entry = decode(line);
                if (entry != null) ENTRIES.add(entry);
            }
            ENTRIES.sort(java.util.Comparator.comparingLong(Entry::timestamp).reversed());
        } catch (IOException error) {
            System.err.println("[Nexium] Could not load AI detection journal: " + error.getMessage());
        }
    }
    private static void append(Entry entry) {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, encode(entry) + System.lineSeparator(), StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException error) {
            System.err.println("[Nexium] Could not save AI detection journal: " + error.getMessage());
        }
    }
    private static boolean rewrite() {
        Path temporary = FILE.resolveSibling(FILE.getFileName() + ".tmp");
        try {
            Files.createDirectories(FILE.getParent());
            Files.write(temporary, ENTRIES.stream().map(AiModerationJournal::encode).toList(),
                    StandardCharsets.UTF_8);
            try {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unsupportedAtomicMove) {
                Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException error) {
            try { Files.deleteIfExists(temporary); } catch (IOException ignored) {}
            System.err.println("[Nexium] Could not update AI detection journal: " + error.getMessage());
            return false;
        }
    }
    private static String encode(Entry e) {
        return e.timestamp() + "|" + enc(e.nickname()) + "|" + enc(e.pseudonym()) + "|"
                + enc(e.message()) + "|" + enc(e.rules()) + "|" + enc(e.confidence()) + "|"
                + enc(e.muteDuration()) + "|" + enc(e.status()) + "|"
                + enc(String.join("\n", e.screenshots())) + "|" + enc(e.rulesVersion());
    }
    private static Entry decode(String line) {
        try {
            String[] f = line.split("\\|", -1);
            if (f.length != 10) return null;
            String paths = dec(f[8]);
            List<String> screenshotList = paths.isBlank() ? List.of() : List.of(paths.split("\n"));
            return new Entry(Long.parseLong(f[0]), dec(f[1]), dec(f[2]), dec(f[3]), dec(f[4]),
                    dec(f[5]), dec(f[6]), dec(f[7]), screenshotList, dec(f[9]));
        } catch (RuntimeException ignored) { return null; }
    }
    private static String enc(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                (value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
    }
    private static String dec(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }
}
