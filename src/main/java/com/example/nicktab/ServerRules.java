package com.example.nicktab;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ServerRules {
    private static final String RULES_URL = "https://shop.vexworld.ru/rules";

    private static final long DAILY_REFRESH_INTERVAL = 24 * 60 * 60 * 1000L;
    private static final long RETRY_INTERVAL = 5 * 60 * 1000L;
    private static volatile long lastFetchAttempt;
    private static volatile long nextRefreshAt;
    private static volatile long lastSuccessfulFetch;
    private static volatile boolean fetchInProgress;
    private static volatile boolean cacheLoaded;
    private static volatile RulesData currentRules;
    private static volatile String currentVersion = "";

    private static final Pattern RULE_LINE =
        Pattern.compile("^(\\d+(?:\\.\\d+)*)\\s+(.+)$");

    private static final Pattern HEADING =
        Pattern.compile("(?is)<h[1-2]\\b[^>]*>(.*?)</h[1-2]\\s*>");

    private static final Pattern PARAGRAPH =
        Pattern.compile("(?is)<p\\b[^>]*>(.*?)</p\\s*>");

    private static final Pattern DURATION = Pattern.compile(
        "(?iu)(\\d+)\\s*(мин(?:ут(?:ы)?)?|минута|час(?:а|ов)?|ч|дн(?:я|ей)?|день|д|недел(?:я|и|ь)|месяц(?:а|ев)?)(?![а-я])\\.?"
    );

    private static final String[] SECTION_NAMES = {
        "Основные положения",
        "Правила чата",
        "Аккаунты и названия",
        "Игровые правила",
        "Моды и клиенты",
        "Проверка на читы",
        "Платные услуги"
    };

    private static final String[] NAV_NAMES = {
        "Общие", "Чат", "Аккаунт", "Игровые",
        "Моды", "Проверка", "Донат"
    };

    private ServerRules() {
    }

    public record RulesData(
        String[] sectionNames,
        String[] navNames,
        List<List<String>> sections
    ) {
    }

    private record PunishmentRule(
        String number,
        String penalty,
        List<String> durations
    ) {
    }

    public static void load(Consumer<RulesData> callback) {
        loadInternal(callback, changed -> { }, false, null);
    }

    public static void loadOnOpen(
        Consumer<RulesData> callback,
        Consumer<Boolean> updateNotice
    ) {
        loadInternal(callback, updateNotice, true, null);
    }

    private static void loadInternal(
        Consumer<RulesData> callback,
        Consumer<Boolean> updateNotice,
        boolean forceRefresh,
        Runnable onComplete
    ) {
        Path cache = FabricLoader.getInstance().getConfigDir()
            .resolve("nicktab").resolve("server-rules.txt");

        if (!cacheLoaded) {
            synchronized (ServerRules.class) {
                if (!cacheLoaded) {
                    cacheLoaded = true;
                    try {
                        if (Files.exists(cache)) {
                            String cachedHtml = Files.readString(cache, StandardCharsets.UTF_8);
                            RulesData cached = parse(cachedHtml);
                            if (cached != null) {
                                currentRules = cached;
                                currentVersion = sha256(cachedHtml);
                                lastSuccessfulFetch = Files.getLastModifiedTime(cache).toMillis();
                                nextRefreshAt = lastSuccessfulFetch + DAILY_REFRESH_INTERVAL;
                                publish(callback, cached);
                            }
                        }
                    } catch (Exception ignored) {
                    }
                }
            }
        }

        synchronized (ServerRules.class) {
            long now = System.currentTimeMillis();
            if (fetchInProgress || (!forceRefresh && now < nextRefreshAt)) {
                if (currentRules != null) publish(callback, currentRules);
                publish(onComplete);
                return;
            }
            fetchInProgress = true;
            lastFetchAttempt = now;
        }

        CompletableFuture.runAsync(() -> {
            HttpURLConnection connection = null;
            boolean success = false;
            try {
                connection = (HttpURLConnection) new URL(RULES_URL).openConnection();
                connection.setRequestMethod("GET");
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(12000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", "Mozilla/5.0 Nexium/5.08");

                if (connection.getResponseCode() != 200) return;

                String content = new String(
                    connection.getInputStream().readAllBytes(), StandardCharsets.UTF_8
                );
                RulesData data = parse(content);
                if (data == null) return;

                String version = sha256(content);
                RulesData previous = currentRules;
                boolean changed = previous != null && !sameRules(previous, data);

                if (changed && Files.exists(cache)) {
                    archivePreviousVersion(cache);
                }

                currentRules = data;
                currentVersion = version;
                lastSuccessfulFetch = System.currentTimeMillis();

                Files.createDirectories(cache.getParent());
                Files.writeString(cache, content, StandardCharsets.UTF_8);
                Files.writeString(cache.resolveSibling("server-rules.version"), version,
                        StandardCharsets.UTF_8);
                synchronized (ServerRules.class) {
                    nextRefreshAt = System.currentTimeMillis() + DAILY_REFRESH_INTERVAL;
                }
                success = true;
                publish(callback, data);
                if (changed) publish(updateNotice, true);
            } catch (Exception error) {
                System.err.println("[Nexium] Could not refresh server rules: "
                        + error.getClass().getSimpleName());
            } finally {
                if (connection != null) connection.disconnect();
                synchronized (ServerRules.class) {
                    if (!success) {
                        nextRefreshAt = System.currentTimeMillis() + RETRY_INTERVAL;
                    }
                    fetchInProgress = false;
                }
                publish(onComplete);
            }
        });
    }

    private static void archivePreviousVersion(Path cache) {
        try {
            String previous = Files.readString(cache, StandardCharsets.UTF_8);
            String version = sha256(previous);
            Path archive = FabricLoader.getInstance().getConfigDir()
                    .resolve("nicktab").resolve("rules-archive");
            Files.createDirectories(archive);
            Path target = archive.resolve("rules-" + version + ".html");
            if (!Files.exists(target)) {
                Files.writeString(target, previous, StandardCharsets.UTF_8);
            }
        } catch (IOException error) {
            System.err.println("[Nexium] Could not archive previous rules: " + error.getMessage());
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (java.security.NoSuchAlgorithmException impossible) {
            return Integer.toHexString(value.hashCode());
        }
    }

    public static boolean isAvailable() {
        return currentRules != null;
    }

    public static boolean isRefreshing() {
        return fetchInProgress;
    }

    public static String currentVersion() {
        return currentVersion;
    }

    public static long lastSuccessfulFetch() {
        return lastSuccessfulFetch;
    }

    public static void tickRefresh() {
        if (currentRules == null || System.currentTimeMillis() >= nextRefreshAt) {
            load(data -> { });
        }
    }

    public enum PunishmentKind { MUTE, BAN, OTHER, NONE }

    public record RuleInfo(
            String number,
            String description,
            String penalty,
            PunishmentKind kind,
            List<String> durations
    ) { }

    /** Structured rule index exposed to the AI classifier. */
    public static List<RuleInfo> allRuleInfo() {
        RulesData data = currentRules;
        if (data == null) return List.of();
        List<RuleInfo> result = new ArrayList<>();
        for (List<String> section : data.sections()) {
            for (String raw : section) {
                Matcher matcher = RULE_LINE.matcher(raw.trim());
                if (!matcher.matches()) continue;
                String number = matcher.group(1);
                String fullText = matcher.group(2).trim();
                int marker = indexOfIgnoreCase(fullText, "Наказание:");
                String description = marker < 0 ? fullText : fullText.substring(0, marker).trim();
                String penalty = marker < 0 ? "" : fullText.substring(marker + "Наказание:".length())
                        .replace("[", "").replace("]", "").trim();
                String lower = penalty.toLowerCase(Locale.ROOT);
                boolean mute = lower.contains("мут");
                boolean ban = lower.contains("бан");
                boolean other = lower.contains("предупреж") || lower.contains("варн")
                        || lower.contains("warn") || lower.contains("кик");
                PunishmentKind kind = mute && !ban && !other ? PunishmentKind.MUTE
                        : ban ? PunishmentKind.BAN
                        : other ? PunishmentKind.OTHER
                        : PunishmentKind.NONE;
                List<String> durations = extractDurations(penalty);
                result.add(new RuleInfo(number, description, penalty, kind, durations));
            }
        }
        return List.copyOf(result);
    }

    public static RuleInfo ruleInfo(String number) {
        if (number == null) return null;
        for (RuleInfo info : allRuleInfo()) {
            if (info.number().equals(number)) return info;
        }
        return null;
    }

    public static long durationMillis(String token) {
        String normalized = normalizeDuration(token);
        if (normalized == null) return -1L;
        Matcher matcher = Pattern.compile("^(\\d+)(m|h|d)$").matcher(normalized);
        if (!matcher.matches()) return -1L;
        try {
            long amount = Long.parseLong(matcher.group(1));
            long multiplier = switch (matcher.group(2)) {
                case "m" -> 60_000L;
                case "h" -> 3_600_000L;
                default -> 86_400_000L;
            };
            return Math.multiplyExact(amount, multiplier);
        } catch (ArithmeticException | NumberFormatException error) {
            return -1L;
        }
    }


    /**
     * Validates a model-selected mute duration against the penalty text.
     * Exact penalties accept only listed values; explicit ranges accept any value within bounds.
     */
    public static boolean isAllowedMuteDuration(String ruleNumber, String selected) {
        RuleInfo info = ruleInfo(ruleNumber);
        String normalized = normalizeDuration(selected);
        if (info == null || info.kind() != PunishmentKind.MUTE || normalized == null
                || info.durations().isEmpty()) return false;

        if (!isExplicitDurationRange(info.penalty()) || info.durations().size() < 2) {
            return info.durations().contains(normalized);
        }

        long first = durationMillis(info.durations().get(0));
        long last = durationMillis(info.durations().get(info.durations().size() - 1));
        long value = durationMillis(normalized);
        if (first <= 0L || last <= 0L || value <= 0L) return false;
        return value >= Math.min(first, last) && value <= Math.max(first, last);
    }

    /** Describes exact choices or a selectable range to the classifier. */
    public static String durationPrompt(RuleInfo info) {
        if (info == null || info.durations().isEmpty()) return "";
        if (isExplicitDurationRange(info.penalty()) && info.durations().size() >= 2) {
            return "допустимый диапазон: " + info.durations().get(0) + "–"
                    + info.durations().get(info.durations().size() - 1)
                    + " (выбери конкретный срок внутри диапазона)";
        }
        return "допустимые сроки: " + String.join(", ", info.durations());
    }

    private static boolean isExplicitDurationRange(String penalty) {
        if (penalty == null) return false;
        String value = penalty.toLowerCase(Locale.ROOT);
        if (Pattern.compile("(?iu)\\bот\\b.*?\\bдо\\b").matcher(value).find()) return true;
        return Pattern.compile("(?iu)\\d+\\s*(?:мин(?:ут(?:ы)?)?|минута|час(?:а|ов)?|ч|дн(?:я|ей)?|день|д|недел(?:я|и|ь)|месяц(?:а|ев)?)\\s*[-–—]\\s*\\d+\\s*(?:мин(?:ут(?:ы)?)?|минута|час(?:а|ов)?|ч|дн(?:я|ей)?|день|д|недел(?:я|и|ь)|месяц(?:а|ев)?)")
                .matcher(value).find();
    }

    private static boolean sameRules(RulesData first, RulesData second) {
        return java.util.Arrays.equals(first.sectionNames(), second.sectionNames())
            && java.util.Arrays.equals(first.navNames(), second.navNames())
            && first.sections().equals(second.sections());
    }

    public static void ensureLoaded() {
        load(data -> { });
    }

    /** Load the startup rules cache and refresh it off-thread, then notify the client once. */
    public static void ensureLoaded(Runnable onComplete) {
        Thread worker = new Thread(
            () -> loadInternal(data -> { }, changed -> { }, false, onComplete),
            "nexium-startup-initialization"
        );
        worker.setDaemon(true);
        worker.start();
    }

    /** Returns the descriptive text for a numbered server rule, without its penalty suffix. */
    public static String ruleDescription(String number) {
        if (number == null || number.isBlank()) return "";
        RulesData data = currentRules;
        if (data == null) return "";

        for (List<String> section : data.sections()) {
            for (String raw : section) {
                Matcher matcher = RULE_LINE.matcher(raw.trim());
                if (!matcher.matches() || !matcher.group(1).equals(number)) continue;

                String description = matcher.group(2).trim();
                int penaltyMarker = indexOfIgnoreCase(description, "[Наказание:");
                if (penaltyMarker >= 0) {
                    description = description.substring(0, penaltyMarker).trim();
                }
                return description;
            }
        }
        return "";
    }

    public static List<String> ruleNumbers(String query) {
        String q = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        RulesData data = currentRules;

        if (data == null) {
            return List.of();
        }

        Set<String> result = new LinkedHashSet<>();
        for (List<String> section : data.sections()) {
            for (String raw : section) {
                Matcher matcher = RULE_LINE.matcher(raw.trim());
                if (matcher.matches()
                    && matcher.group(1).toLowerCase(Locale.ROOT).startsWith(q)) {
                    result.add(matcher.group(1));
                }
            }
        }

        return List.copyOf(result);
    }

    public static List<String> punishmentDurations(String command) {
        Set<String> result = new LinkedHashSet<>();

        for (PunishmentRule rule : punishmentIndex(command)) {
            result.addAll(rule.durations());
        }

        return List.copyOf(result);
    }

    public static List<String> punishmentRuleNumbers(
        String command,
        String duration
    ) {
        String selected = normalizeDuration(duration);
        if (selected == null) {
            return List.of();
        }

        List<String> result = new ArrayList<>();
        for (PunishmentRule rule : punishmentIndex(command)) {
            if (rule.durations().contains(selected)) {
                result.add(rule.number());
            }
        }

        return List.copyOf(result);
    }

    private static List<PunishmentRule> punishmentIndex(String command) {
        RulesData data = currentRules;
        if (data == null) {
            return List.of();
        }

        List<PunishmentRule> result = new ArrayList<>();

        for (List<String> section : data.sections()) {
            for (String raw : section) {
                Matcher ruleMatcher = RULE_LINE.matcher(raw.trim());
                if (!ruleMatcher.matches()) {
                    continue;
                }

                String ruleText = ruleMatcher.group(2);
                int marker = indexOfIgnoreCase(ruleText, "Наказание:");
                if (marker < 0) {
                    continue;
                }

                String penalty = ruleText
                    .substring(marker + "Наказание:".length())
                    .replace("[", "")
                    .replace("]", "")
                    .trim();

                if (!matchesCommand(command, penalty)) {
                    continue;
                }

                List<String> durations = extractDurations(penalty);
                if (!durations.isEmpty()) {
                    result.add(new PunishmentRule(
                        ruleMatcher.group(1),
                        penalty,
                        durations
                    ));
                }
            }
        }

        return result;
    }

    private static boolean matchesCommand(String command, String penalty) {
        String value = penalty.toLowerCase(Locale.ROOT);

        return switch (command) {
            case "tempban" ->
                value.contains("бан") && !value.contains("разбан");
            case "tempmute" ->
                value.contains("мут");
            case "tempwarn" ->
                value.contains("предупреж")
                    || value.contains("варн")
                    || value.contains("warn");
            default -> false;
        };
    }

    private static List<String> extractDurations(String penalty) {
        Set<String> result = new LinkedHashSet<>();
        Matcher matcher = DURATION.matcher(penalty);

        while (matcher.find()) {
            try {
                long amount = Long.parseLong(matcher.group(1));
                String unit = matcher.group(2).toLowerCase(Locale.ROOT);
                String token;

                if (unit.startsWith("мин")) {
                    token = amount + "m";
                } else if (unit.startsWith("ч") || unit.startsWith("час")) {
                    token = amount + "h";
                } else if (unit.startsWith("недел")) {
                    token = Math.multiplyExact(amount, 7) + "d";
                } else if (unit.startsWith("месяц")) {
                    token = Math.multiplyExact(amount, 30) + "d";
                } else {
                    token = amount + "d";
                }

                result.add(token);
            } catch (ArithmeticException | NumberFormatException ignored) {
            }
        }

        return List.copyOf(result);
    }

    private static String normalizeDuration(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        String q = value.trim().toLowerCase(Locale.ROOT);
        return q.matches("\\d+(?:m|h|d)") ? q : null;
    }

    private static int indexOfIgnoreCase(String source, String target) {
        return source.toLowerCase(Locale.ROOT)
            .indexOf(target.toLowerCase(Locale.ROOT));
    }

    private static void publish(Runnable callback) {
        if (callback != null) {
            Minecraft.getInstance().execute(callback);
        }
    }

    private static void publish(Consumer<RulesData> callback, RulesData data) {
        Minecraft.getInstance().execute(() -> callback.accept(data));
    }

    private static void publish(Consumer<Boolean> callback, Boolean changed) {
        Minecraft.getInstance().execute(() -> callback.accept(changed));
    }

    private static RulesData parse(String html) {
        if (html == null || html.length() < 1000) {
            return null;
        }

        List<List<String>> sections = new ArrayList<>();
        for (int i = 0; i < SECTION_NAMES.length; i++) {
            sections.add(new ArrayList<>());
        }

        Matcher headings = HEADING.matcher(html);
        List<Matcher> foundHeadings = new ArrayList<>();

        while (headings.find()) {
            // Store heading boundaries for section extraction.
            Matcher copy = HEADING.matcher(html);
            copy.region(headings.start(), headings.end());
            if (copy.find()) {
                foundHeadings.add(copy);
            }
        }

        boolean[] foundSections = new boolean[SECTION_NAMES.length];

        for (int h = 0; h < foundHeadings.size(); h++) {
            Matcher heading = foundHeadings.get(h);
            String title = cleanHtml(heading.group(1))
                .replaceFirst("[:：]\\s*$", "")
                .trim();

            int sectionIndex = -1;
            for (int i = 0; i < SECTION_NAMES.length; i++) {
                if (SECTION_NAMES[i].equalsIgnoreCase(title)) {
                    sectionIndex = i;
                    break;
                }
            }

            if (sectionIndex < 0) {
                continue;
            }

            int blockEnd = h + 1 < foundHeadings.size()
                ? foundHeadings.get(h + 1).start()
                : html.length();

            String sectionHtml = html.substring(heading.end(), blockEnd);
            Matcher paragraphs = PARAGRAPH.matcher(sectionHtml);

            List<String> lines = sections.get(sectionIndex);

            while (paragraphs.find()) {
                String paragraph = paragraphs.group(1)
                    .replaceAll("(?i)<br\\s*/?>", "\n");

                String plainText = cleanHtml(paragraph);

                for (String rawLine : plainText.split("\\R")) {
                    String line = rawLine.trim();
                    if (line.isEmpty()) {
                        continue;
                    }

                    // The website sometimes puts punishment on a separate line.
                    // Attach it to the preceding numbered rule for the UI and command index.
                    if (line.matches("(?iu)^\\[\\s*Наказание\\s*:.*")
                        && !lines.isEmpty()) {
                        int last = lines.size() - 1;
                        lines.set(last, lines.get(last) + " " + line);
                    } else {
                        lines.add(line);
                    }
                }
            }

            foundSections[sectionIndex] = !sections.get(sectionIndex).isEmpty();
        }

        for (boolean found : foundSections) {
            if (!found) {
                return null;
            }
        }

        List<List<String>> immutable = sections.stream()
            .map(List::copyOf)
            .toList();

        return new RulesData(
            SECTION_NAMES.clone(),
            NAV_NAMES.clone(),
            immutable
        );
    }

    private static String cleanHtml(String html) {
        String text = html
            .replaceAll("(?is)<script\\b[^>]*>.*?</script>", " ")
            .replaceAll("(?is)<style\\b[^>]*>.*?</style>", " ")
            .replaceAll("(?i)</(?:div|li|ul|ol)>", "\n")
            .replaceAll("<[^>]+>", " ");

        return decodeHtmlEntities(text)
            .replaceAll("[ \\t\\x0B\\f]+", " ")
            .replaceAll(" *\\n *", "\n")
            .trim();
    }

    private static String decodeHtmlEntities(String text) {
        Pattern entityPattern = Pattern.compile(
            "&(#x[0-9a-fA-F]+|#\\d+|[a-zA-Z]+);"
        );
        Matcher matcher = entityPattern.matcher(text);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String entity = matcher.group(1).toLowerCase(Locale.ROOT);
            String decoded;

            try {
                if (entity.startsWith("#x")) {
                    decoded = new String(Character.toChars(
                        Integer.parseInt(entity.substring(2), 16)
                    ));
                } else if (entity.startsWith("#")) {
                    decoded = new String(Character.toChars(
                        Integer.parseInt(entity.substring(1))
                    ));
                } else {
                    decoded = switch (entity) {
                        case "nbsp" -> " ";
                        case "amp" -> "&";
                        case "lt" -> "<";
                        case "gt" -> ">";
                        case "quot" -> "\"";
                        case "apos" -> "'";
                        default -> matcher.group();
                    };
                }
            } catch (IllegalArgumentException ignored) {
                decoded = matcher.group();
            }

            matcher.appendReplacement(
                result,
                Matcher.quoteReplacement(decoded)
            );
        }

        matcher.appendTail(result);
        return result.toString();
    }
}