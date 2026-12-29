package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.HashMap;
import java.util.Map;

/** Stores only examples explicitly confirmed or rejected by the moderator. */
public final class AiExperienceStore {
    public record Example(
            long timestamp,
            boolean accepted,
            String confidence,
            String rulesVersion,
            String pseudonym,
            String message,
            String context,
            List<String> ruleNumbers,
            String muteDuration,
            String source
    ) {
        public Example(long timestamp, boolean accepted, String confidence,
                       String rulesVersion, String pseudonym, String message,
                       String context, List<String> ruleNumbers, String muteDuration) {
            this(timestamp, accepted, confidence, rulesVersion, pseudonym, message,
                    context, ruleNumbers, muteDuration,
                    accepted ? "AI_CONFIRMED" : "AI_REJECTED");
        }

        public Example {
            source = source == null || source.isBlank()
                    ? (accepted ? "AI_CONFIRMED" : "AI_REJECTED") : source;
            ruleNumbers = ruleNumbers == null ? List.of() : List.copyOf(ruleNumbers);
        }
    }

    private static final Path FILE = FabricLoader.getInstance().getConfigDir()
            .resolve("nicktab").resolve("ai-experience.jsonl");
    private static final List<Example> EXAMPLES = new ArrayList<>();
    // Tokenize stored examples once so large imported datasets remain cheap to query.
    private static final Map<Example, Set<String>> TOKEN_CACHE = new HashMap<>();
    private static boolean loaded;

    private AiExperienceStore() {
    }

    public static synchronized void add(Example example) {
        if (example == null) return;
        loadIfNeeded();
        EXAMPLES.add(example);
        TOKEN_CACHE.put(example, tokens(example.message()));
        append(example);
    }

    /** Adds an example only once, using the stable historical identity key. */
    public static synchronized boolean addIfAbsent(Example example) {
        if (example == null) return false;
        loadIfNeeded();
        String key = uniqueKey(example);
        for (Example existing : EXAMPLES) {
            if (uniqueKey(existing).equals(key)) return false;
        }
        EXAMPLES.add(example);
        TOKEN_CACHE.put(example, tokens(example.message()));
        append(example);
        return true;
    }

    public static synchronized List<Example> recent() {
        loadIfNeeded();
        return List.copyOf(EXAMPLES);
    }

    public static synchronized int size() {
        loadIfNeeded();
        return EXAMPLES.size();
    }

    public static synchronized int acceptedCount() {
        loadIfNeeded();
        return (int) EXAMPLES.stream()
                .filter(example -> "AI_CONFIRMED".equals(example.source())
                        || "AI_CORRECTED".equals(example.source())).count();
    }

    public static synchronized int rejectedCount() {
        loadIfNeeded();
        return (int) EXAMPLES.stream()
                .filter(example -> "AI_REJECTED".equals(example.source())).count();
    }

    public static synchronized void clear() {
        loadIfNeeded();
        EXAMPLES.clear();
        TOKEN_CACHE.clear();
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, "", StandardCharsets.UTF_8);
        } catch (IOException error) {
            System.err.println("[Nexium] Could not clear AI experience: " + error.getMessage());
        }
    }

    public static synchronized Path exportTo(Path target) throws IOException {
        loadIfNeeded();
        if (target == null) throw new IOException("Export path is not set");
        Files.createDirectories(target.toAbsolutePath().normalize().getParent());
        if (!Files.exists(FILE)) Files.writeString(FILE, "", StandardCharsets.UTF_8);
        return Files.copy(FILE, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    /** Imports only new examples; existing history remains unchanged. */
    public static synchronized int importFrom(Path source) throws IOException {
        loadIfNeeded();
        if (source == null || !Files.isRegularFile(source)) {
            throw new IOException("Import file does not exist");
        }
        java.util.Set<String> known = new java.util.HashSet<>();
        for (Example example : EXAMPLES) known.add(uniqueKey(example));
        int imported = 0;
        for (String line : Files.readAllLines(source, StandardCharsets.UTF_8)) {
            Example example = decodeLine(line);
            if (example == null) continue;
            if (known.add(uniqueKey(example))) {
                EXAMPLES.add(example);
                TOKEN_CACHE.put(example, tokens(example.message()));
                append(example);
                imported++;
            }
        }
        return imported;
    }

    private static String uniqueKey(Example example) {
        return example.timestamp() + "|" + example.source() + "|"
                + example.pseudonym() + "|" + example.message();
    }

    /** Returns up to eight reviewed examples, balancing accepted and rejected moderator feedback. */
    public static synchronized List<Example> findRelevant(
            String message, List<String> candidateRules, int limit) {
        return findRelevant(message, candidateRules, null, limit);
    }

    /** RAG retrieval for one ruleset. Unverified manual history is never treated as a label. */
    public static synchronized List<Example> findRelevant(
            String message, List<String> candidateRules, String rulesVersion, int limit) {
        loadIfNeeded();
        int count = Math.max(0, Math.min(8, limit));
        if (count == 0 || EXAMPLES.isEmpty()) return List.of();

        Set<String> queryTokens = tokens(message);
        Set<String> rules = new LinkedHashSet<>(candidateRules == null ? List.of() : candidateRules);
        Comparator<Example> ranking = Comparator
                .comparingInt((Example e) -> sameRuleCount(e.ruleNumbers(), rules)).reversed()
                .thenComparing(Comparator.comparingInt(
                        (Example e) -> overlap(queryTokens,
                                TOKEN_CACHE.computeIfAbsent(e, key -> tokens(key.message())))).reversed())
                .thenComparing(Example::timestamp, Comparator.reverseOrder());

        List<Example> candidates = new ArrayList<>(count);
        for (Example example : EXAMPLES) {
            if ("MANUAL_PUNISHMENT".equals(example.source())) continue;
            if (rulesVersion != null && !rulesVersion.equals(example.rulesVersion())) continue;
            int insertAt = 0;
            while (insertAt < candidates.size()
                    && ranking.compare(candidates.get(insertAt), example) <= 0) insertAt++;
            if (insertAt < count) {
                candidates.add(insertAt, example);
                if (candidates.size() > count) candidates.remove(candidates.size() - 1);
            } else if (candidates.size() < count) {
                candidates.add(example);
            }
        }
        List<Example> chosen = new ArrayList<>();
        Example positive = candidates.stream().filter(Example::accepted).findFirst().orElse(null);
        Example negative = candidates.stream().filter(e -> !e.accepted()).findFirst().orElse(null);
        if (positive != null) chosen.add(positive);
        if (negative != null && chosen.size() < count) chosen.add(negative);
        for (Example example : candidates) {
            if (chosen.size() >= count) break;
            if (!chosen.contains(example)) chosen.add(example);
        }
        return List.copyOf(chosen);
    }

    private static int sameRuleCount(List<String> exampleRules, Set<String> requested) {
        if (requested.isEmpty() || exampleRules == null) return 0;
        int count = 0;
        for (String rule : exampleRules) if (requested.contains(rule)) count++;
        return count;
    }

    private static Set<String> tokens(String value) {
        Set<String> result = new LinkedHashSet<>();
        if (value == null) return result;
        for (String token : value.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (token.length() >= 3) result.add(token);
        }
        return result;
    }

    private static int overlap(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0;
        int count = 0;
        for (String token : a) if (b.contains(token)) count++;
        return count;
    }

    private static void loadIfNeeded() {
        if (loaded) return;
        loaded = true;
        if (!Files.isRegularFile(FILE)) return;
        try {
            for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
                Example example = decodeLine(line);
                if (example != null) {
                    EXAMPLES.add(example);
                    TOKEN_CACHE.put(example, tokens(example.message()));
                }
            }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not load AI experience: " + error.getMessage());
        }
    }

    private static void append(Example example) {
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, encodeLine(example) + System.lineSeparator(),
                    StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE,
                    java.nio.file.StandardOpenOption.APPEND);
        } catch (IOException error) {
            System.err.println("[Nexium] Could not save AI experience: " + error.getMessage());
        }
    }

    private static String encodeLine(Example e) {
        return e.timestamp() + "|"
                + (e.accepted() ? "1" : "0") + "|"
                + enc(e.confidence()) + "|"
                + enc(e.rulesVersion()) + "|"
                + enc(e.pseudonym()) + "|"
                + enc(e.message()) + "|"
                + enc(e.context()) + "|"
                + enc(String.join("+", e.ruleNumbers())) + "|"
                + enc(e.muteDuration()) + "|"
                + enc(e.source());
    }

    private static Example decodeLine(String line) {
        try {
            String[] f = line.split("\\|", -1);
            if (f.length != 9 && f.length != 10) return null;
            String ruleValue = dec(f[7]);
            List<String> rules = ruleValue.isBlank()
                    ? List.of() : List.of(ruleValue.split("\\+"));
            boolean accepted = "1".equals(f[1]);
            String source = f.length == 10 ? dec(f[9])
                    : accepted ? "AI_CONFIRMED" : "AI_REJECTED";
            return new Example(Long.parseLong(f[0]), accepted,
                    dec(f[2]), dec(f[3]), dec(f[4]), dec(f[5]), dec(f[6]),
                    rules, dec(f[8]), source);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static String enc(String value) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(
                (value == null ? "" : value).getBytes(StandardCharsets.UTF_8));
    }

    private static String dec(String value) {
        return new String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8);
    }
}
